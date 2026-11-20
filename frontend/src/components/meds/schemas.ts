import { z } from 'zod'
import type { Medication, MedicationRequest } from '@/api/generated/model'
import { MealRelation, MedicationForm } from '@/api/generated/model'

/* Правила совпадают с MedicationRequest из openapi.json. Ошибки в тетрадной форме стоят справа
   от подписи и обрезаются, поэтому короткие и со строчной — как в настройках круга. */

/** Как принимать: каждый день, по дням недели или «по необходимости» (MED-02) */
export type ScheduleKind = 'daily' | 'weekdays' | 'asNeeded'

const TIME = /^([01][0-9]|2[0-3]):[0-5][0-9]$/

export const medicationSchema = z
  .object({
    name: z.string().trim().min(1, 'впишите название').max(150, 'не длиннее 150 символов'),
    form: z.enum(MedicationForm),
    dosage: z.string().trim().min(1, 'как на упаковке').max(50, 'не длиннее 50 символов'),
    amount: z.string().trim().max(50, 'не длиннее 50 символов'),
    mealRelation: z.enum(MealRelation),
    note: z.string().trim().max(500, 'не длиннее 500 символов'),
    kind: z.enum(['daily', 'weekdays', 'asNeeded']),
    times: z.array(z.object({ value: z.string() })).max(12, 'не больше 12 приёмов'),
    daysOfWeek: z.array(z.number().int().min(1).max(7)),
    startDate: z.string().min(1, 'укажите дату'),
    /** Курс с датой окончания; без него — принимать постоянно */
    course: z.boolean(),
    endDate: z.string(),
  })
  .superRefine((values, ctx) => {
    if (values.kind !== 'asNeeded') {
      if (values.times.length === 0) {
        ctx.addIssue({ code: 'custom', path: ['times'], message: 'добавьте время приёма' })
      }
      values.times.forEach((time, index) => {
        if (!TIME.test(time.value)) {
          ctx.addIssue({ code: 'custom', path: ['times', index, 'value'], message: 'ЧЧ:ММ' })
        } else if (values.times.findIndex((other) => other.value === time.value) !== index) {
          ctx.addIssue({ code: 'custom', path: ['times', index, 'value'], message: 'уже есть' })
        }
      })
    }
    if (values.kind === 'weekdays' && values.daysOfWeek.length === 0) {
      ctx.addIssue({ code: 'custom', path: ['daysOfWeek'], message: 'выберите дни' })
    }
    if (values.course) {
      if (!values.endDate) {
        ctx.addIssue({ code: 'custom', path: ['endDate'], message: 'укажите дату' })
      } else if (values.endDate < values.startDate) {
        ctx.addIssue({ code: 'custom', path: ['endDate'], message: 'раньше начала' })
      }
    }
  })

export type MedicationValues = z.infer<typeof medicationSchema>

/** Пустая форма: курс начинается сегодня в поясе подопечного */
export function emptyMedication(startDate: string): MedicationValues {
  return {
    name: '',
    form: 'TABLET',
    dosage: '',
    amount: '',
    mealRelation: 'ANY',
    note: '',
    kind: 'daily',
    times: [{ value: '08:00' }],
    daysOfWeek: [],
    startDate,
    course: false,
    endDate: '',
  }
}

/** Значения формы из препарата */
export function fromMedication(medication: Medication): MedicationValues {
  const { schedule } = medication
  const days = schedule.daysOfWeek ?? []
  return {
    name: medication.name,
    form: medication.form,
    dosage: medication.dosage,
    amount: medication.amount ?? '',
    mealRelation: medication.mealRelation,
    note: medication.note ?? '',
    kind: schedule.asNeeded
      ? 'asNeeded'
      : days.length > 0 && days.length < 7
        ? 'weekdays'
        : 'daily',
    times: (schedule.times ?? []).map((value) => ({ value })),
    daysOfWeek: days,
    startDate: schedule.startDate,
    course: Boolean(schedule.endDate),
    endDate: schedule.endDate ?? '',
  }
}

/**
 * Тело PUT/POST: препарат сохраняется целиком, пустое необязательное поле не отправляем —
 * сервер его сотрёт. У «по необходимости» нет времени и дней.
 */
export function toMedicationRequest(values: MedicationValues): MedicationRequest {
  const asNeeded = values.kind === 'asNeeded'
  return {
    name: values.name,
    form: values.form,
    dosage: values.dosage,
    ...(values.amount && { amount: values.amount }),
    mealRelation: values.mealRelation,
    ...(values.note && { note: values.note }),
    schedule: {
      asNeeded,
      times: asNeeded ? [] : [...new Set(values.times.map((time) => time.value))].sort(),
      daysOfWeek: values.kind === 'weekdays' ? [...values.daysOfWeek].sort() : [],
      startDate: values.startDate,
      ...(values.course && values.endDate && { endDate: values.endDate }),
    },
  }
}
