import { HttpResponse, http } from 'msw'
import type {
  DiaryEntry,
  DiaryEntryRequest,
  FieldError,
  Vitals,
  WellbeingRequest,
} from '@/api/generated/model'
import { circleFor, me, membersFor, created as newCircles } from './circles'

/**
 * Дневник с памятью для dev-моков (LOG-01, LOG-02): записи сиделки, родных и подопечной, закрытая
 * тревога. Показатели проверяются по тем же допустимым диапазонам, что в спеке (`Vitals`): давление
 * 300/200 сервер отклоняет `400` с ошибкой по полю `vitals.systolic`.
 */
const diaries = new Map<string, DiaryEntry[]>()

/** Допустимые диапазоны из `Vitals` в openapi.json */
export const VITAL_RANGES: Record<keyof Vitals, [number, number]> = {
  systolic: [50, 260],
  diastolic: [30, 160],
  pulse: [30, 220],
  temperature: [34, 42.5],
  glucose: [1, 35],
  weight: [20, 300],
  saturation: [50, 100],
}

function seed(circleId: string): DiaryEntry[] {
  const members = membersFor(circleId)
  const ref = (role: string) => {
    const member = members.find((item) => item.role === role)
    return { id: member?.userId ?? me.id, name: member?.name ?? me.name }
  }
  const now = Date.now()
  const ago = (hours: number) => new Date(now - hours * 3_600_000).toISOString()
  const prefix = circleId.slice(0, 8)
  const id = (n: number) => `${prefix}-0005-4000-8000-${String(n).padStart(12, '0')}`
  return [
    {
      id: id(1),
      kind: 'NOTE',
      author: ref('CAREGIVER'),
      createdAt: ago(2),
      text: 'Погуляли полчаса во дворе, пообедала хорошо. Жаловалась, что болит колено.',
      wellbeing: 4,
      vitals: { systolic: 146, diastolic: 90, pulse: 80 },
    },
    {
      id: id(2),
      kind: 'WELLBEING',
      author: ref('RECIPIENT'),
      createdAt: ago(6),
      wellbeing: 5,
    },
    {
      id: id(3),
      kind: 'NOTE',
      author: { id: me.id, name: me.name },
      createdAt: ago(27),
      text: 'Созвонились вечером, голос бодрый. Попросила привезти журнал с кроссвордами.',
      wellbeing: 4,
    },
    {
      id: id(4),
      kind: 'NOTE',
      author: ref('CAREGIVER'),
      createdAt: ago(30),
      vitals: { systolic: 152, diastolic: 94, pulse: 84, temperature: 36.7 },
    },
    {
      id: id(5),
      kind: 'SOS_RESOLVED',
      author: ref('RELATIVE'),
      createdAt: ago(52),
      text: 'Упала в коридоре, не ударилась. Приехал, помог встать, всё хорошо.',
      alertId: `${prefix}-0006-4000-8000-000000000001`,
    },
    {
      id: id(6),
      kind: 'NOTE',
      author: ref('CAREGIVER'),
      createdAt: ago(54),
      text: 'Спала днём дольше обычного.',
      wellbeing: 3,
      vitals: {
        systolic: 138,
        diastolic: 86,
        pulse: 76,
        glucose: 6.4,
        weight: 64.5,
        saturation: 96,
      },
    },
  ]
}

export function diaryFor(circleId: string): DiaryEntry[] {
  let list = diaries.get(circleId)
  // новый круг из мастера (ONB-01) — пустой
  if (!list && newCircles.has(circleId)) return []
  if (!list) {
    list = seed(circleId)
    diaries.set(circleId, list)
  }
  return list
}

/** Ошибки по полям, как Bean Validation на сервере */
function checkEntry(body: DiaryEntryRequest): FieldError[] {
  const errors: FieldError[] = []
  const vitals = body.vitals ?? {}
  for (const [key, [min, max]] of Object.entries(VITAL_RANGES)) {
    const value = vitals[key as keyof Vitals]
    if (value !== undefined && (value < min || value > max))
      errors.push({ field: `vitals.${key}`, message: `от ${min} до ${max}` })
  }
  if ((vitals.systolic === undefined) !== (vitals.diastolic === undefined))
    errors.push({ field: 'vitals.diastolic', message: 'давление — двумя числами' })
  if (!body.text?.trim() && body.wellbeing === undefined && Object.keys(vitals).length === 0)
    errors.push({ field: 'text', message: 'напишите хоть что-то' })
  return errors
}

function invalid(errors: FieldError[]) {
  return HttpResponse.json(
    { title: 'Проверьте поля', status: 400, detail: 'Некоторые поля заполнены неверно', errors },
    { status: 400 },
  )
}

const MOOD_SCORE = { GOOD: 5, OK: 3, BAD: 1 } as const

const path = '/api/v1/circles/:circleId/diary'

export const diaryHandlers = [
  http.get(path, ({ params, request }) => {
    const url = new URL(request.url)
    const limit = Number(url.searchParams.get('limit') ?? 30)
    const start = Number(url.searchParams.get('cursor') ?? 0)
    const sorted = [...diaryFor(String(params.circleId))].sort((a, b) =>
      b.createdAt.localeCompare(a.createdAt),
    )
    const items = sorted.slice(start, start + limit)
    const next = start + limit < sorted.length ? String(start + limit) : undefined
    return HttpResponse.json({ items, nextCursor: next })
  }),
  http.post(path, async ({ params, request }) => {
    const circleId = String(params.circleId)
    const body = (await request.json()) as DiaryEntryRequest
    const errors = checkEntry(body)
    if (errors.length > 0) return invalid(errors)
    const entry: DiaryEntry = {
      id: crypto.randomUUID(),
      kind: 'NOTE',
      author: { id: me.id, name: me.name },
      createdAt: new Date().toISOString(),
      text: body.text?.trim() || undefined,
      wellbeing: body.wellbeing,
      vitals: body.vitals && Object.keys(body.vitals).length > 0 ? body.vitals : undefined,
    }
    diaries.set(circleId, [...diaryFor(circleId), entry])
    return HttpResponse.json(entry, { status: 201 })
  }),
  http.post(`${path}/wellbeing`, async ({ params, request }) => {
    const circleId = String(params.circleId)
    const body = (await request.json()) as WellbeingRequest
    const recipient = membersFor(circleId).find((member) => member.role === 'RECIPIENT')
    const entry: DiaryEntry = {
      id: crypto.randomUUID(),
      kind: 'WELLBEING',
      author: {
        id: recipient?.userId ?? me.id,
        name: recipient?.name ?? circleFor(circleId).careRecipientName,
      },
      createdAt: new Date().toISOString(),
      wellbeing: MOOD_SCORE[body.mood],
    }
    diaries.set(circleId, [...diaryFor(circleId), entry])
    return HttpResponse.json(entry, { status: 201 })
  }),
  http.put(`${path}/:entryId`, async ({ params, request }) => {
    const circleId = String(params.circleId)
    const found = diaryFor(circleId).find((entry) => entry.id === params.entryId)
    if (!found)
      return HttpResponse.json({ title: 'Запись не найдена', status: 404 }, { status: 404 })
    if (found.author.id !== me.id)
      return HttpResponse.json(
        { title: 'Нет доступа', status: 403, detail: 'Менять запись может только её автор' },
        { status: 403 },
      )
    const body = (await request.json()) as DiaryEntryRequest
    const errors = checkEntry(body)
    if (errors.length > 0) return invalid(errors)
    const entry: DiaryEntry = {
      ...found,
      text: body.text?.trim() || undefined,
      wellbeing: body.wellbeing,
      vitals: body.vitals && Object.keys(body.vitals).length > 0 ? body.vitals : undefined,
      updatedAt: new Date().toISOString(),
    }
    diaries.set(
      circleId,
      diaryFor(circleId).map((item) => (item.id === entry.id ? entry : item)),
    )
    return HttpResponse.json(entry)
  }),
  http.delete(`${path}/:entryId`, ({ params }) => {
    const circleId = String(params.circleId)
    diaries.set(
      circleId,
      diaryFor(circleId).filter((entry) => entry.id !== params.entryId),
    )
    return new HttpResponse(null, { status: 204 })
  }),
]
