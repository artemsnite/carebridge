import type { MealRelation, MedicationForm, MedicationSchedule } from '@/api/generated/model'

/** Форма выпуска — как в подписи к полю (MED-01) */
export const FORM_LABELS: Record<MedicationForm, string> = {
  TABLET: 'Таблетка',
  CAPSULE: 'Капсула',
  DROPS: 'Капли',
  LIQUID: 'Раствор или сироп',
  INJECTION: 'Укол',
  INHALER: 'Ингалятор',
  OINTMENT: 'Мазь',
  OTHER: 'Другое',
}

/** Указание к приёму в выпадающем списке */
export const MEAL_LABELS: Record<MealRelation, string> = {
  BEFORE_MEAL: 'До еды',
  WITH_MEAL: 'Во время еды',
  AFTER_MEAL: 'После еды',
  ANY: 'Не важно',
}

/** То же внутри строки: «500 мг · 1 таблетка · во время еды»; «не важно» в строке не пишем */
export function mealNote(meal: MealRelation | undefined) {
  return meal && meal !== 'ANY' ? MEAL_LABELS[meal].toLowerCase() : undefined
}

/** Дни недели: 1 — понедельник … 7 — воскресенье, как в спеке */
export const WEEKDAYS = [
  { value: 1, short: 'Пн', name: 'понедельник' },
  { value: 2, short: 'Вт', name: 'вторник' },
  { value: 3, short: 'Ср', name: 'среда' },
  { value: 4, short: 'Чт', name: 'четверг' },
  { value: 5, short: 'Пт', name: 'пятница' },
  { value: 6, short: 'Сб', name: 'суббота' },
  { value: 7, short: 'Вс', name: 'воскресенье' },
] as const

/** «08:00», «08:00 и 20:00», «08:00, 13:00 и 20:00» */
export function joinWords(items: string[]) {
  if (items.length <= 1) return items.join('')
  return `${items.slice(0, -1).join(', ')} и ${items.at(-1)}`
}

/** «500 мг · 1 таблетка · во время еды» — строка под названием препарата */
export function describeDose(medication: {
  dosage: string
  amount?: string
  mealRelation?: MealRelation
}) {
  return [medication.dosage, medication.amount, mealNote(medication.mealRelation)]
    .filter(Boolean)
    .join(' · ')
}

/**
 * Расписание одной строкой (MED-02): «Каждый день в 08:00 и 20:00 · до 20 ноября»,
 * «Пн, ср, пт в 09:00», «По необходимости». Время — в поясе подопечного, как в спеке.
 */
/** «8 декабря»; без date-fns — модуль нужен и экрану подопечного (PERF-03) */
const DAY_MONTH = new Intl.DateTimeFormat('ru-RU', { day: 'numeric', month: 'long' })

export function describeSchedule(schedule: MedicationSchedule, today = new Date()) {
  const parts: string[] = []
  if (schedule.asNeeded) {
    parts.push('По необходимости')
  } else {
    const days = [...(schedule.daysOfWeek ?? [])].sort()
    const daysText =
      days.length === 0 || days.length === 7
        ? 'Каждый день'
        : WEEKDAYS.filter((day) => days.includes(day.value))
            .map((day, index) => (index === 0 ? day.short : day.short.toLowerCase()))
            .join(', ')
    const times = [...(schedule.times ?? [])].sort()
    parts.push(times.length > 0 ? `${daysText} в ${joinWords(times)}` : daysText)
  }

  const start = new Date(`${schedule.startDate}T00:00:00`)
  if (start > today) parts.push(`с ${DAY_MONTH.format(start)}`)
  if (schedule.endDate)
    parts.push(`до ${DAY_MONTH.format(new Date(`${schedule.endDate}T00:00:00`))}`)
  return parts.join(' · ')
}

/** Сегодняшняя дата «ГГГГ-ММ-ДД» в часовом поясе подопечного: курс начинается с его «сегодня» */
export function todayIn(timeZone: string, now = new Date()) {
  // en-CA даёт ровно ISO-порядок: 2026-10-23
  return new Intl.DateTimeFormat('en-CA', {
    timeZone,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(now)
}
