import { HttpResponse, http } from 'msw'
import type {
  AsNeededIntakeRequest,
  EscalationStep,
  Intake,
  MarkIntakeRequest,
  UserRef,
} from '@/api/generated/model'
import { circleFor, me, membersFor } from './circles'
import { medicationsFor } from './meds'

/**
 * Приёмы за сегодня для dev-моков — из препаратов круга (`meds.ts`), по часам подопечного.
 * Что было больше часа назад — уже «принято мамой»; что наступило в последний час — ждёт отметку
 * и идёт по цепочке эскалации; остальное — впереди. Отметки и записи «по необходимости»
 * запоминаются, так что экран ведёт себя как с настоящим сервером.
 */
const marks = new Map<string, Pick<Intake, 'status' | 'markedBy' | 'markedAt' | 'note'>>()
const asNeeded = new Map<string, Intake[]>()

const MINUTE = 60_000

/** «ГГГГ-ММ-ДД» и минуты от полуночи в поясе подопечного */
function localNow(timeZone: string, now: Date) {
  const parts = Object.fromEntries(
    new Intl.DateTimeFormat('en-GB', {
      timeZone,
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      hourCycle: 'h23',
    })
      .formatToParts(now)
      .map((part) => [part.type, part.value]),
  )
  const date = `${parts.year}-${parts.month}-${parts.day}`
  return {
    date,
    // 1 — понедельник … 7 — воскресенье, как в расписании
    weekday: ((new Date(`${date}T12:00:00Z`).getUTCDay() + 6) % 7) + 1,
    minutes: Number(parts.hour) * 60 + Number(parts.minute),
  }
}

function minutesOf(time: string) {
  const [hours = 0, minutes = 0] = time.split(':').map(Number)
  return hours * 60 + minutes
}

export function intakesFor(circleId: string, now = new Date()): Intake[] {
  const circle = circleFor(circleId)
  const members = membersFor(circleId)
  const recipient = members.find((member) => member.role === 'RECIPIENT')
  const asRef = (member: (typeof members)[number] | undefined): UserRef[] =>
    member ? [{ id: member.userId, name: member.name }] : []
  const owner = members.find((member) => member.role === 'OWNER')
  const others = members.filter(
    (member) => member.role === 'RELATIVE' || member.role === 'CAREGIVER',
  )
  const step = (circle.escalationMinutes ?? 30) * MINUTE
  const local = localNow(circle.timeZone, now)

  const scheduled = medicationsFor(circleId).flatMap((medication) => {
    const { schedule } = medication
    if (schedule.asNeeded) return []
    const days = schedule.daysOfWeek ?? []
    if (days.length > 0 && !days.includes(local.weekday)) return []
    if (schedule.startDate > local.date || (schedule.endDate && schedule.endDate < local.date))
      return []

    return (schedule.times ?? []).map((time): Intake => {
      // свой id у каждого препарата, времени и дня: «xxxxxxxx-0001-4000-8000-<№ препарата><ЧЧММ><ГГММДД>»
      const id = `${medication.id.slice(0, 23)}-${medication.id.slice(-2)}${time.replace(':', '')}${local.date.replaceAll('-', '').slice(2)}`
      const scheduledAt = new Date(now.getTime() + (minutesOf(time) - local.minutes) * MINUTE)
      scheduledAt.setSeconds(0, 0)
      const base = {
        id,
        medicationId: medication.id,
        medicationName: medication.name,
        dosage: medication.dosage,
        amount: medication.amount,
        mealRelation: medication.mealRelation,
        scheduledAt: scheduledAt.toISOString(),
        localTime: time,
      }
      const passed = local.minutes - minutesOf(time)

      // давно прошедший приём — подопечная отметила сама через 12 минут
      if (passed > 60 && !marks.has(id)) {
        marks.set(id, {
          status: 'TAKEN',
          markedBy: asRef(recipient)[0],
          markedAt: new Date(scheduledAt.getTime() + 12 * MINUTE).toISOString(),
        })
      }
      const mark = marks.get(id)
      if (mark) return { ...base, ...mark, escalation: [] }
      if (passed < 0) return { ...base, status: 'SCHEDULED', escalation: [] }

      const waves: UserRef[][] = [asRef(recipient), asRef(owner), others.flatMap(asRef)]
      const escalation: EscalationStep[] = waves.map((recipients, wave) => {
        const at = new Date(scheduledAt.getTime() + wave * step)
        return { wave, at: at.toISOString(), done: at <= now, recipients }
      })
      return { ...base, status: 'DUE', escalation }
    })
  })

  return [...scheduled, ...(asNeeded.get(circleId) ?? [])].sort((a, b) =>
    a.scheduledAt.localeCompare(b.scheduledAt),
  )
}

const path = '/api/v1/circles/:circleId/intakes'

export const intakeHandlers = [
  http.get(path, ({ params }) => HttpResponse.json(intakesFor(String(params.circleId)))),
  http.post(`${path}/:intakeId/mark`, async ({ params, request }) => {
    const circleId = String(params.circleId)
    const body = (await request.json()) as MarkIntakeRequest
    const found = intakesFor(circleId).find((intake) => intake.id === params.intakeId)
    if (!found) return HttpResponse.json({ title: 'Приём не найден', status: 404 }, { status: 404 })
    const mark = {
      status: body.status,
      note: body.note,
      markedBy: { id: me.id, name: me.name },
      markedAt: new Date().toISOString(),
    }
    marks.set(found.id, mark)
    return HttpResponse.json({ ...found, ...mark, escalation: [] })
  }),
  http.post(path, async ({ params, request }) => {
    const circleId = String(params.circleId)
    const body = (await request.json()) as AsNeededIntakeRequest
    const medication = medicationsFor(circleId).find((item) => item.id === body.medicationId)
    if (!medication)
      return HttpResponse.json({ title: 'Препарат не найден', status: 404 }, { status: 404 })
    const takenAt = body.takenAt ?? new Date().toISOString()
    const local = new Intl.DateTimeFormat('en-GB', {
      timeZone: circleFor(circleId).timeZone,
      hour: '2-digit',
      minute: '2-digit',
      hourCycle: 'h23',
    }).format(new Date(takenAt))
    const intake: Intake = {
      id: crypto.randomUUID(),
      medicationId: medication.id,
      medicationName: medication.name,
      dosage: medication.dosage,
      amount: medication.amount,
      mealRelation: medication.mealRelation,
      scheduledAt: takenAt,
      localTime: local,
      status: 'TAKEN',
      markedBy: { id: me.id, name: me.name },
      markedAt: takenAt,
      note: body.note,
      escalation: [],
    }
    asNeeded.set(circleId, [...(asNeeded.get(circleId) ?? []), intake])
    return HttpResponse.json(intake, { status: 201 })
  }),
]
