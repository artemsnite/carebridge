import { z } from 'zod'
import type { DiaryEntry, DiaryEntryRequest, Vitals } from '@/api/generated/model'
import { formatNumber, PRESSURE, VITAL_FIELDS } from './labels'

/* Поля показателей — строки: в них пишут «36,6» с запятой. Диапазоны — из `Vitals` в openapi.json,
   сервер проверяет их ещё раз и ответит `400` с ошибкой по полю `vitals.<имя>`. */

const KEYS = ['systolic', 'diastolic', ...VITAL_FIELDS.map((field) => field.key)] as const
type VitalKey = (typeof KEYS)[number]

const RANGES: Record<VitalKey, { min: number; max: number }> = {
  ...PRESSURE,
  ...Object.fromEntries(VITAL_FIELDS.map((field) => [field.key, field])),
} as Record<VitalKey, { min: number; max: number }>

/** «36,6» → 36.6; пусто → undefined; не число → NaN */
export function parseNumber(text: string) {
  const trimmed = text.trim().replace(',', '.')
  if (trimmed === '') return undefined
  return /^\d+(\.\d+)?$/.test(trimmed) ? Number(trimmed) : Number.NaN
}

const INTEGER: VitalKey[] = ['systolic', 'diastolic', 'pulse', 'saturation']

export const diarySchema = z
  .object({
    text: z.string().max(2000, 'не длиннее 2000 символов'),
    wellbeing: z.number().int().min(1).max(5).nullable(),
    vitals: z.object(
      Object.fromEntries(KEYS.map((key) => [key, z.string()])) as Record<VitalKey, z.ZodString>,
    ),
  })
  .superRefine((values, ctx) => {
    for (const key of KEYS) {
      const value = parseNumber(values.vitals[key])
      if (value === undefined) continue
      const { min, max } = RANGES[key]
      if (Number.isNaN(value) || (INTEGER.includes(key) && !Number.isInteger(value))) {
        ctx.addIssue({ code: 'custom', path: ['vitals', key], message: 'число' })
      } else if (value < min || value > max) {
        ctx.addIssue({
          code: 'custom',
          path: ['vitals', key],
          message: `от ${formatNumber(min)} до ${formatNumber(max)}`,
        })
      }
    }
    const top = values.vitals.systolic.trim()
    const bottom = values.vitals.diastolic.trim()
    if (top && !bottom)
      ctx.addIssue({ code: 'custom', path: ['vitals', 'diastolic'], message: 'и нижнее' })
    if (bottom && !top)
      ctx.addIssue({ code: 'custom', path: ['vitals', 'systolic'], message: 'и верхнее' })
    const hasVitals = KEYS.some((key) => values.vitals[key].trim() !== '')
    if (!values.text.trim() && values.wellbeing === null && !hasVitals)
      ctx.addIssue({
        code: 'custom',
        path: ['text'],
        message: 'Напишите заметку, отметьте самочувствие или впишите показатели',
      })
  })

export type DiaryValues = z.infer<typeof diarySchema>

const emptyVitals = () =>
  Object.fromEntries(KEYS.map((key) => [key, ''])) as Record<VitalKey, string>

export function emptyDiary(): DiaryValues {
  return { text: '', wellbeing: null, vitals: emptyVitals() }
}

export function fromEntry(entry: DiaryEntry): DiaryValues {
  const vitals = emptyVitals()
  for (const key of KEYS) {
    const value = entry.vitals?.[key]
    if (value !== undefined) vitals[key] = formatNumber(value)
  }
  return { text: entry.text ?? '', wellbeing: entry.wellbeing ?? null, vitals }
}

export function toDiaryRequest(values: DiaryValues): DiaryEntryRequest {
  const vitals: Vitals = {}
  for (const key of KEYS) {
    const value = parseNumber(values.vitals[key])
    if (value !== undefined) vitals[key] = value
  }
  return {
    text: values.text.trim() || undefined,
    wellbeing: values.wellbeing ?? undefined,
    vitals: Object.keys(vitals).length > 0 ? vitals : undefined,
  }
}
