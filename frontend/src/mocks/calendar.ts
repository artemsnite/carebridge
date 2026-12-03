import { HttpResponse, http } from 'msw'
import type {
  Duty,
  DutyRequest,
  DutyShift,
  Event,
  EventOccurrence,
  EventRequest,
  UserRef,
} from '@/api/generated/model'
import { circleFor, me, membersFor, created as newCircles } from './circles'
import { addDays, daysBetween, localDate, weekday, zonedInstant } from './time'

/**
 * Календарь с памятью для dev-моков: события с повторениями и дежурства круга. Начальный набор —
 * из сценария защиты (sprint-5.md): Нина дежурит пн–пт 09:00–18:00, Олег — по вторникам; сегодня
 * в 15:00 придёт Олег, завтра — приём у кардиолога. Повторения разворачиваются так же, как на
 * сервере: по дням недели или каждые N дней, от первого дня до `until`.
 */
const events = new Map<string, Event[]>()
const duties = new Map<string, Duty[]>()

function people(circleId: string) {
  const members = membersFor(circleId)
  const ref = (role: string, index = 0): UserRef => {
    const member = members.filter((item) => item.role === role)[index]
    return { id: member?.userId ?? me.id, name: member?.name ?? me.name }
  }
  return { owner: ref('OWNER'), oleg: ref('RELATIVE'), nina: ref('CAREGIVER') }
}

function idFor(circleId: string, kind: string, n: number) {
  return `${circleId.slice(0, 8)}-${kind}-4000-8000-${String(n).padStart(12, '0')}`
}

export function eventsFor(circleId: string): Event[] {
  let list = events.get(circleId)
  // новый круг из мастера (ONB-01) — пустой
  if (!list && newCircles.has(circleId)) return []
  if (!list) {
    const { owner, oleg } = people(circleId)
    const today = localDate(circleFor(circleId).timeZone)
    const createdAt = '2026-11-20T09:00:00Z'
    list = [
      {
        id: idFor(circleId, '0003', 1),
        kind: 'VISIT',
        title: 'Олег',
        date: today,
        startTime: '15:00',
        endTime: '17:00',
        note: 'Привезёт продукты',
        participants: [oleg],
        createdBy: oleg,
        createdAt,
      },
      {
        id: idFor(circleId, '0003', 2),
        kind: 'VISIT',
        title: 'Олег',
        date: '2026-11-03',
        startTime: '18:00',
        endTime: '20:00',
        participants: [oleg],
        recurrence: { kind: 'WEEKLY', daysOfWeek: [2] },
        createdBy: oleg,
        createdAt,
      },
      {
        id: idFor(circleId, '0003', 3),
        kind: 'DOCTOR_APPOINTMENT',
        title: 'Приём у кардиолога',
        date: addDays(today, 1),
        startTime: '11:00',
        endTime: '12:00',
        location: 'Поликлиника № 12, каб. 305',
        note: 'Взять выписку и последние анализы',
        participants: [owner],
        createdBy: owner,
        createdAt,
      },
      {
        id: idFor(circleId, '0003', 4),
        kind: 'EXAMINATION',
        title: 'Анализ крови',
        date: addDays(today, 9),
        startTime: '08:30',
        location: 'Лаборатория на Лесной',
        note: 'Натощак',
        participants: [owner],
        createdBy: owner,
        createdAt,
      },
    ]
    events.set(circleId, list)
  }
  return list
}

export function dutiesFor(circleId: string): Duty[] {
  let list = duties.get(circleId)
  // новый круг из мастера (ONB-01) — пустой
  if (!list && newCircles.has(circleId)) return []
  if (!list) {
    const { oleg, nina } = people(circleId)
    list = [
      {
        id: idFor(circleId, '0004', 1),
        member: nina,
        daysOfWeek: [1, 2, 3, 4, 5],
        startDate: '2026-11-02',
        startTime: '09:00',
        endTime: '18:00',
      },
      {
        id: idFor(circleId, '0004', 2),
        member: oleg,
        daysOfWeek: [2],
        startDate: '2026-11-03',
        startTime: '18:00',
        endTime: '21:00',
        note: 'Вечер после работы',
      },
    ]
    duties.set(circleId, list)
  }
  return list
}

/** Попадает ли повторяющееся событие на этот день */
function occursOn(event: Event, date: string) {
  if (date < event.date) return false
  const rule = event.recurrence
  if (!rule) return date === event.date
  if (rule.until && date > rule.until) return false
  if (rule.kind === 'WEEKLY') return (rule.daysOfWeek ?? []).includes(weekday(date))
  return daysBetween(event.date, date) % (rule.intervalDays ?? 1) === 0
}

/** События периода с развёрнутыми повторениями — как `listEvents` */
export function occurrencesFor(circleId: string, from: string, to: string): EventOccurrence[] {
  const { timeZone } = circleFor(circleId)
  const result: EventOccurrence[] = []
  for (let date = from; date <= to; date = addDays(date, 1)) {
    for (const event of eventsFor(circleId)) {
      if (!occursOn(event, date)) continue
      result.push({
        eventId: event.id,
        kind: event.kind,
        title: event.title,
        date,
        startsAt: zonedInstant(date, event.startTime, timeZone),
        endsAt: event.endTime ? zonedInstant(date, event.endTime, timeZone) : undefined,
        localStart: event.startTime,
        localEnd: event.endTime,
        location: event.location,
        note: event.note,
        participants: event.participants,
        recurring: Boolean(event.recurrence),
        createdBy: event.createdBy,
      })
    }
  }
  return result.sort((a, b) => a.startsAt.localeCompare(b.startsAt))
}

/** Дежурства периода по дням — как `listDutyShifts` */
export function shiftsFor(circleId: string, from: string, to: string): DutyShift[] {
  const { timeZone } = circleFor(circleId)
  const result: DutyShift[] = []
  for (let date = from; date <= to; date = addDays(date, 1)) {
    for (const duty of dutiesFor(circleId)) {
      if (date < duty.startDate || (duty.endDate && date > duty.endDate)) continue
      const once = duty.daysOfWeek.length === 0
      if (once ? date !== duty.startDate : !duty.daysOfWeek.includes(weekday(date))) continue
      result.push({
        dutyId: duty.id,
        member: duty.member,
        date,
        startsAt: zonedInstant(date, duty.startTime, timeZone),
        endsAt: zonedInstant(date, duty.endTime, timeZone),
        localStart: duty.startTime,
        localEnd: duty.endTime,
      })
    }
  }
  return result.sort((a, b) => a.startsAt.localeCompare(b.startsAt))
}

const notFound = (title: string) => HttpResponse.json({ title, status: 404 }, { status: 404 })

function refsFor(circleId: string, ids: string[] | undefined): UserRef[] {
  return membersFor(circleId)
    .filter((member) => ids?.includes(member.userId))
    .map((member) => ({ id: member.userId, name: member.name }))
}

function toEvent(
  circleId: string,
  body: EventRequest,
  base: Pick<Event, 'id' | 'createdBy' | 'createdAt'>,
): Event {
  return {
    ...base,
    kind: body.kind,
    title: body.title,
    date: body.date,
    startTime: body.startTime,
    endTime: body.endTime || undefined,
    location: body.location || undefined,
    note: body.note || undefined,
    participants: refsFor(circleId, body.participantIds),
    recurrence: body.recurrence,
  }
}

function toDuty(circleId: string, body: DutyRequest, id: string): Duty | undefined {
  const [member] = refsFor(circleId, [body.memberId])
  if (!member) return undefined
  return {
    id,
    member,
    daysOfWeek: body.daysOfWeek ?? [],
    startDate: body.startDate,
    endDate: body.endDate || undefined,
    startTime: body.startTime,
    endTime: body.endTime,
    note: body.note || undefined,
  }
}

/** Конец раньше начала сервер отклоняет `400` с ошибкой по полю */
function badEnd(field: string) {
  return HttpResponse.json(
    {
      title: 'Проверьте поля',
      status: 400,
      errors: [{ field, message: 'позже начала' }],
    },
    { status: 400 },
  )
}

const base = '/api/v1/circles/:circleId'

export const calendarHandlers = [
  http.get(`${base}/events`, ({ params, request }) => {
    const url = new URL(request.url)
    const from = url.searchParams.get('from') ?? ''
    const to = url.searchParams.get('to') ?? from
    return HttpResponse.json(occurrencesFor(String(params.circleId), from, to))
  }),
  http.post(`${base}/events`, async ({ params, request }) => {
    const circleId = String(params.circleId)
    const body = (await request.json()) as EventRequest
    if (body.endTime && body.endTime <= body.startTime) return badEnd('endTime')
    const event = toEvent(circleId, body, {
      id: crypto.randomUUID(),
      createdBy: { id: me.id, name: me.name },
      createdAt: new Date().toISOString(),
    })
    events.set(circleId, [...eventsFor(circleId), event])
    return HttpResponse.json(event, { status: 201 })
  }),
  http.get(`${base}/events/:eventId`, ({ params }) => {
    const event = eventsFor(String(params.circleId)).find((item) => item.id === params.eventId)
    return event ? HttpResponse.json(event) : notFound('Событие не найдено')
  }),
  http.put(`${base}/events/:eventId`, async ({ params, request }) => {
    const circleId = String(params.circleId)
    const found = eventsFor(circleId).find((item) => item.id === params.eventId)
    if (!found) return notFound('Событие не найдено')
    const body = (await request.json()) as EventRequest
    if (body.endTime && body.endTime <= body.startTime) return badEnd('endTime')
    const event = toEvent(circleId, body, found)
    events.set(
      circleId,
      eventsFor(circleId).map((item) => (item.id === found.id ? event : item)),
    )
    return HttpResponse.json(event)
  }),
  http.delete(`${base}/events/:eventId`, ({ params }) => {
    const circleId = String(params.circleId)
    events.set(
      circleId,
      eventsFor(circleId).filter((item) => item.id !== params.eventId),
    )
    return new HttpResponse(null, { status: 204 })
  }),

  http.get(`${base}/duties`, ({ params }) => HttpResponse.json(dutiesFor(String(params.circleId)))),
  http.post(`${base}/duties`, async ({ params, request }) => {
    const circleId = String(params.circleId)
    const body = (await request.json()) as DutyRequest
    if (body.endTime <= body.startTime) return badEnd('endTime')
    const duty = toDuty(circleId, body, crypto.randomUUID())
    if (!duty) return notFound('Участник не найден')
    duties.set(circleId, [...dutiesFor(circleId), duty])
    return HttpResponse.json(duty, { status: 201 })
  }),
  http.put(`${base}/duties/:dutyId`, async ({ params, request }) => {
    const circleId = String(params.circleId)
    const body = (await request.json()) as DutyRequest
    if (body.endTime <= body.startTime) return badEnd('endTime')
    const duty = toDuty(circleId, body, String(params.dutyId))
    if (!duty || !dutiesFor(circleId).some((item) => item.id === duty.id))
      return notFound('Дежурство не найдено')
    duties.set(
      circleId,
      dutiesFor(circleId).map((item) => (item.id === duty.id ? duty : item)),
    )
    return HttpResponse.json(duty)
  }),
  http.delete(`${base}/duties/:dutyId`, ({ params }) => {
    const circleId = String(params.circleId)
    duties.set(
      circleId,
      dutiesFor(circleId).filter((item) => item.id !== params.dutyId),
    )
    return new HttpResponse(null, { status: 204 })
  }),
  http.get(`${base}/duty-shifts`, ({ params, request }) => {
    const url = new URL(request.url)
    const from = url.searchParams.get('from') ?? ''
    const to = url.searchParams.get('to') ?? from
    return HttpResponse.json(shiftsFor(String(params.circleId), from, to))
  }),
]
