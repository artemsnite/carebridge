import type { DiaryEntry, Vitals } from '@/api/generated/model'

/** Самочувствие 1–5 словами (LOG-01) — так его и говорят: «хорошо», «так себе» */
export const WELLBEING_WORDS: Record<number, string> = {
  1: 'очень плохо',
  2: 'плохо',
  3: 'так себе',
  4: 'хорошо',
  5: 'отлично',
}

/** Показатель: подпись, единица и допустимый диапазон — тот же, что в `Vitals` спеки (LOG-02) */
export interface VitalField {
  key: Exclude<keyof Vitals, 'diastolic'>
  label: string
  unit: string
  min: number
  max: number
  /** Шаг ввода: 0.1 — для температуры, сахара и веса */
  step: number
}

export const VITAL_FIELDS: VitalField[] = [
  { key: 'pulse', label: 'Пульс', unit: 'уд/мин', min: 30, max: 220, step: 1 },
  { key: 'temperature', label: 'Температура', unit: '°C', min: 34, max: 42.5, step: 0.1 },
  { key: 'glucose', label: 'Сахар', unit: 'ммоль/л', min: 1, max: 35, step: 0.1 },
  { key: 'weight', label: 'Вес', unit: 'кг', min: 20, max: 300, step: 0.1 },
  { key: 'saturation', label: 'Сатурация', unit: '%', min: 50, max: 100, step: 1 },
]

/** Давление — двумя полями, верхнее и нижнее */
export const PRESSURE = {
  systolic: { min: 50, max: 260 },
  diastolic: { min: 30, max: 160 },
}

/** «36,6»: дробные — с запятой, как пишут по-русски */
export function formatNumber(value: number) {
  return String(value).replace('.', ',')
}

/** «давление 146/90 · пульс 80 · температура 36,7 °C» — строка показателей под записью */
export function describeVitals(vitals: Vitals | undefined) {
  if (!vitals) return undefined
  const parts: string[] = []
  if (vitals.systolic !== undefined && vitals.diastolic !== undefined)
    parts.push(`давление ${vitals.systolic}/${vitals.diastolic}`)
  for (const field of VITAL_FIELDS) {
    const value = vitals[field.key]
    if (value === undefined) continue
    const unit = field.key === 'pulse' ? '' : field.unit === '%' ? '%' : ` ${field.unit}`
    parts.push(`${field.label.toLowerCase()} ${formatNumber(value)}${unit}`)
  }
  return parts.length > 0 ? parts.join(' · ') : undefined
}

/** Что за запись — заголовок строки дневника */
export function entryTitle(entry: DiaryEntry, recipientCalledAs: string) {
  switch (entry.kind) {
    case 'WELLBEING':
      return `${recipientCalledAs}: самочувствие ${WELLBEING_WORDS[entry.wellbeing ?? 3] ?? ''}`.trim()
    case 'SOS_RESOLVED':
      return 'Тревога закрыта'
    default:
      return entry.author.name
  }
}
