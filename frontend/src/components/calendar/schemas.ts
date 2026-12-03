import { z } from 'zod'
import type { Duty, DutyRequest, Event, EventRequest } from '@/api/generated/model'
import { EventKind } from '@/api/generated/model'

/* Правила совпадают с EventRequest и DutyRequest из openapi.json. Ошибки короткие и со строчной:
   в тетрадной форме они стоят справа от подписи. */

const TIME = /^([01][0-9]|2[0-3]):[0-5][0-9]$/

/** Как повторять: не повторять, по дням недели или каждые N дней (CAL-02) */
export type RepeatKind = 'none' | 'weekly' | 'everyN'

export const eventSchema = z
  .object({
    kind: z.enum(EventKind),
    title: z.string().trim().min(1, 'впишите, что это').max(120, 'не длиннее 120 символов'),
    date: z.string().min(1, 'укажите дату'),
    startTime: z.string().regex(TIME, 'ЧЧ:ММ'),
    endTime: z.string(),
    location: z.string().trim().max(200, 'не длиннее 200 символов'),
    note: z.string().trim().max(1000, 'не длиннее 1000 символов'),
    participantIds: z.array(z.string()),
    repeat: z.enum(['none', 'weekly', 'everyN']),
    daysOfWeek: z.array(z.number().int().min(1).max(7)),
    intervalDays: z.number({ error: 'число от 1 до 30' }).int().min(1, 'от 1').max(30, 'до 30'),
    until: z.string(),
  })
  .superRefine((values, ctx) => {
    if (values.endTime) {
      if (!TIME.test(values.endTime)) {
        ctx.addIssue({ code: 'custom', path: ['endTime'], message: 'ЧЧ:ММ' })
      } else if (values.endTime <= values.startTime) {
        ctx.addIssue({ code: 'custom', path: ['endTime'], message: 'позже начала' })
      }
    }
    if (values.repeat === 'weekly' && values.daysOfWeek.length === 0) {
      ctx.addIssue({ code: 'custom', path: ['daysOfWeek'], message: 'выберите дни' })
    }
    if (values.repeat !== 'none' && values.until && values.until < values.date) {
      ctx.addIssue({ code: 'custom', path: ['until'], message: 'раньше начала' })
    }
  })

export type EventValues = z.infer<typeof eventSchema>

/** Пустая форма: событие на выбранный день; визит — от того, кто его добавляет */
export function emptyEvent(date: string, meId: string): EventValues {
  return {
    kind: 'VISIT',
    title: '',
    date,
    startTime: '15:00',
    endTime: '',
    location: '',
    note: '',
    participantIds: [meId],
    repeat: 'none',
    daysOfWeek: [],
    intervalDays: 2,
    until: '',
  }
}

export function fromEvent(event: Event): EventValues {
  const rule = event.recurrence
  return {
    kind: event.kind,
    title: event.title,
    date: event.date,
    startTime: event.startTime,
    endTime: event.endTime ?? '',
    location: event.location ?? '',
    note: event.note ?? '',
    participantIds: event.participants.map((person) => person.id),
    repeat: !rule ? 'none' : rule.kind === 'WEEKLY' ? 'weekly' : 'everyN',
    daysOfWeek: rule?.daysOfWeek ?? [],
    intervalDays: rule?.intervalDays ?? 2,
    until: rule?.until ?? '',
  }
}

export function toEventRequest(values: EventValues): EventRequest {
  const until = values.until || undefined
  return {
    kind: values.kind,
    title: values.title.trim(),
    date: values.date,
    startTime: values.startTime,
    endTime: values.endTime || undefined,
    location: values.location.trim() || undefined,
    note: values.note.trim() || undefined,
    participantIds: values.participantIds,
    recurrence:
      values.repeat === 'weekly'
        ? { kind: 'WEEKLY', daysOfWeek: [...values.daysOfWeek].sort(), until }
        : values.repeat === 'everyN'
          ? { kind: 'EVERY_N_DAYS', intervalDays: values.intervalDays, until }
          : undefined,
  }
}

export const dutySchema = z
  .object({
    memberId: z.string().min(1, 'выберите, кто дежурит'),
    /** Повторять по дням недели; без этого — одно дежурство в день `startDate` */
    weekly: z.boolean(),
    daysOfWeek: z.array(z.number().int().min(1).max(7)),
    startDate: z.string().min(1, 'укажите дату'),
    endDate: z.string(),
    startTime: z.string().regex(TIME, 'ЧЧ:ММ'),
    endTime: z.string().regex(TIME, 'ЧЧ:ММ'),
    note: z.string().trim().max(500, 'не длиннее 500 символов'),
  })
  .superRefine((values, ctx) => {
    if (values.endTime <= values.startTime) {
      ctx.addIssue({ code: 'custom', path: ['endTime'], message: 'позже начала' })
    }
    if (values.weekly && values.daysOfWeek.length === 0) {
      ctx.addIssue({ code: 'custom', path: ['daysOfWeek'], message: 'выберите дни' })
    }
    if (values.weekly && values.endDate && values.endDate < values.startDate) {
      ctx.addIssue({ code: 'custom', path: ['endDate'], message: 'раньше начала' })
    }
  })

export type DutyValues = z.infer<typeof dutySchema>

export function emptyDuty(date: string, memberId: string): DutyValues {
  return {
    memberId,
    weekly: true,
    daysOfWeek: [1, 2, 3, 4, 5],
    startDate: date,
    endDate: '',
    startTime: '09:00',
    endTime: '18:00',
    note: '',
  }
}

export function fromDuty(duty: Duty): DutyValues {
  return {
    memberId: duty.member.id,
    weekly: duty.daysOfWeek.length > 0,
    daysOfWeek: duty.daysOfWeek,
    startDate: duty.startDate,
    endDate: duty.endDate ?? '',
    startTime: duty.startTime,
    endTime: duty.endTime,
    note: duty.note ?? '',
  }
}

export function toDutyRequest(values: DutyValues): DutyRequest {
  return {
    memberId: values.memberId,
    daysOfWeek: values.weekly ? [...values.daysOfWeek].sort() : [],
    startDate: values.startDate,
    endDate: values.weekly ? values.endDate || undefined : undefined,
    startTime: values.startTime,
    endTime: values.endTime,
    note: values.note.trim() || undefined,
  }
}
