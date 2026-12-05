import { HttpResponse, http } from 'msw'
import type { Medication, MedicationRequest } from '@/api/generated/model'
import { created } from './circles'

/**
 * Препараты с памятью для dev-моков. Сгенерированный мок отдаёт на каждый запрос новый случайный
 * список — добавленный препарат пропадал бы сразу после «Сохранить». Здесь у круга свой список:
 * сначала — набор из макета «Family app», дальше всё, что добавили через интерфейс.
 */
const medications = new Map<string, Medication[]>()

function seed(circleId: string): Medication[] {
  const base = {
    circleId,
    createdAt: '2026-10-20T18:30:00Z',
  }
  const startDate = '2026-10-01'
  return [
    {
      ...base,
      id: `${circleId.slice(0, 8)}-0001-4000-8000-000000000001`,
      name: 'Эналаприл',
      form: 'TABLET',
      dosage: '10 мг',
      amount: '1 таблетка',
      mealRelation: 'AFTER_MEAL',
      schedule: { asNeeded: false, times: ['08:00'], daysOfWeek: [], startDate },
    },
    {
      ...base,
      id: `${circleId.slice(0, 8)}-0001-4000-8000-000000000002`,
      name: 'Метформин',
      form: 'TABLET',
      dosage: '500 мг',
      amount: '1 таблетка',
      mealRelation: 'WITH_MEAL',
      schedule: { asNeeded: false, times: ['13:00', '20:00'], daysOfWeek: [], startDate },
    },
    {
      ...base,
      id: `${circleId.slice(0, 8)}-0001-4000-8000-000000000003`,
      name: 'Аторвастатин',
      form: 'TABLET',
      dosage: '20 мг',
      amount: '1 таблетка',
      mealRelation: 'ANY',
      schedule: { asNeeded: false, times: ['20:00'], daysOfWeek: [1, 3, 5], startDate },
    },
    {
      ...base,
      id: `${circleId.slice(0, 8)}-0001-4000-8000-000000000004`,
      name: 'Нитроглицерин',
      form: 'TABLET',
      dosage: '0,5 мг',
      amount: '1 таблетка под язык',
      mealRelation: 'ANY',
      note: 'При боли в груди. Если через 5 минут не прошло — звонить 112',
      schedule: { asNeeded: true, times: [], daysOfWeek: [], startDate },
    },
  ]
}

/** Список препаратов круга — его же читают моки приёмов */
export function medicationsFor(circleId: string) {
  let list = medications.get(circleId)
  if (!list) {
    list = created.has(circleId) ? [] : seed(circleId)
    medications.set(circleId, list)
  }
  return list
}

const byName = (a: Medication, b: Medication) => a.name.localeCompare(b.name, 'ru')

const notFound = () =>
  HttpResponse.json({ title: 'Препарат не найден', status: 404 }, { status: 404 })

function save(circleId: string, next: Medication) {
  const list = medicationsFor(circleId).filter((item) => item.id !== next.id)
  medications.set(circleId, [...list, next].sort(byName))
  return next
}

function photoUrlOf(file: unknown) {
  try {
    return file instanceof Blob ? URL.createObjectURL(file) : undefined
  } catch {
    return undefined
  }
}

const path = '/api/v1/circles/:circleId/medications'

export const medsHandlers = [
  http.get(path, ({ params }) =>
    HttpResponse.json([...medicationsFor(String(params.circleId))].sort(byName)),
  ),
  http.post(path, async ({ params, request }) => {
    const circleId = String(params.circleId)
    const body = (await request.json()) as MedicationRequest
    const created = save(circleId, {
      ...body,
      id: crypto.randomUUID(),
      circleId,
      createdAt: new Date().toISOString(),
    })
    return HttpResponse.json(created, { status: 201 })
  }),
  http.get(`${path}/:medicationId`, ({ params }) => {
    const found = medicationsFor(String(params.circleId)).find(
      (item) => item.id === params.medicationId,
    )
    return found ? HttpResponse.json(found) : notFound()
  }),
  http.put(`${path}/:medicationId`, async ({ params, request }) => {
    const circleId = String(params.circleId)
    const found = medicationsFor(circleId).find((item) => item.id === params.medicationId)
    if (!found) return notFound()
    const body = (await request.json()) as MedicationRequest
    // целиком: чего нет в запросе — стирается, фото и даты создания это не касается
    return HttpResponse.json(
      save(circleId, {
        ...body,
        id: found.id,
        circleId,
        photoUrl: found.photoUrl,
        createdAt: found.createdAt,
      }),
    )
  }),
  http.delete(`${path}/:medicationId`, ({ params }) => {
    const circleId = String(params.circleId)
    medications.set(
      circleId,
      medicationsFor(circleId).filter((item) => item.id !== params.medicationId),
    )
    return new HttpResponse(null, { status: 204 })
  }),
  http.put(`${path}/:medicationId/photo`, async ({ params, request }) => {
    const circleId = String(params.circleId)
    const found = medicationsFor(circleId).find((item) => item.id === params.medicationId)
    if (!found) return notFound()
    const form = await request.formData()
    return HttpResponse.json(save(circleId, { ...found, photoUrl: photoUrlOf(form.get('file')) }))
  }),
  http.delete(`${path}/:medicationId/photo`, ({ params }) => {
    const circleId = String(params.circleId)
    const found = medicationsFor(circleId).find((item) => item.id === params.medicationId)
    if (!found) return notFound()
    save(circleId, { ...found, photoUrl: undefined })
    return new HttpResponse(null, { status: 204 })
  }),
]
