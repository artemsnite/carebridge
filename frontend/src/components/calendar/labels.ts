import {
  addDays,
  endOfMonth,
  endOfWeek,
  format,
  parseISO,
  startOfMonth,
  startOfWeek,
} from 'date-fns'
import { ru } from 'date-fns/locale'
import type { EventKind, Recurrence } from '@/api/generated/model'
import { joinWords, WEEKDAYS } from '@/components/meds/labels'

/** Что за событие — как в форме (CAL-01) */
export const KIND_LABELS: Record<EventKind, string> = {
  VISIT: 'Визит',
  DOCTOR_APPOINTMENT: 'Приём у врача',
  DOCTOR_HOME_VISIT: 'Врач на дом',
  EXAMINATION: 'Обследование',
}

/** Подпись в строке календаря: у визита название — кто придёт, поэтому пишем «придёт» */
export const KIND_NOTES: Record<EventKind, string> = {
  VISIT: 'визит',
  DOCTOR_APPOINTMENT: 'приём у врача',
  DOCTOR_HOME_VISIT: 'врач на дом',
  EXAMINATION: 'обследование',
}

/** «ГГГГ-ММ-ДД» без часового пояса: дни календаря — дни подопечного */
export function isoDate(date: Date) {
  return format(date, 'yyyy-MM-dd')
}

/** Строку «ГГГГ-ММ-ДД» читаем как полдень, чтобы смена пояса не перескочила на соседний день */
export function fromIso(date: string) {
  return parseISO(`${date}T12:00:00`)
}

export function shiftIso(date: string, days: number) {
  return isoDate(addDays(fromIso(date), days))
}

/** Неделя с понедельника, в которую попадает день */
export function weekRange(date: string) {
  const day = fromIso(date)
  return {
    from: isoDate(startOfWeek(day, { weekStartsOn: 1 })),
    to: isoDate(endOfWeek(day, { weekStartsOn: 1 })),
  }
}

/** Сетка месяца: от понедельника первой недели до воскресенья последней — до 42 дней */
export function monthRange(date: string) {
  const day = fromIso(date)
  return {
    from: isoDate(startOfWeek(startOfMonth(day), { weekStartsOn: 1 })),
    to: isoDate(endOfWeek(endOfMonth(day), { weekStartsOn: 1 })),
  }
}

/** Все дни периода по порядку */
export function daysOf(from: string, to: string) {
  const days: string[] = []
  for (let day = from; day <= to; day = shiftIso(day, 1)) days.push(day)
  return days
}

/** «Понедельник, 7 декабря» */
export function dayTitle(date: string) {
  const text = format(fromIso(date), 'EEEE, d MMMM', { locale: ru })
  return text.charAt(0).toUpperCase() + text.slice(1)
}

/** «7–13 декабря», «30 ноября – 6 декабря» */
export function weekTitle(from: string, to: string) {
  const start = fromIso(from)
  const end = fromIso(to)
  if (start.getMonth() === end.getMonth())
    return `${format(start, 'd')}–${format(end, 'd MMMM', { locale: ru })}`
  return `${format(start, 'd MMMM', { locale: ru })} – ${format(end, 'd MMMM', { locale: ru })}`
}

/** «Декабрь 2026» */
export function monthTitle(date: string) {
  const text = format(fromIso(date), 'LLLL yyyy', { locale: ru })
  return text.charAt(0).toUpperCase() + text.slice(1)
}

/** «15:00–17:00» или «15:00» */
export function timeSpan(start: string, end?: string) {
  return end ? `${start}–${end}` : start
}

/** «Пн–пт», «Вт», «Пн, ср, пт», «Каждый день» */
export function describeDays(days: number[]) {
  const sorted = [...days].sort()
  if (sorted.length === 7) return 'Каждый день'
  if (
    sorted.length >= 3 &&
    sorted.every((day, index) => index === 0 || day === sorted[index - 1] + 1)
  ) {
    const first = WEEKDAYS[sorted[0] - 1]
    const last = WEEKDAYS[sorted[sorted.length - 1] - 1]
    return `${first.short}–${last.short.toLowerCase()}`
  }
  return WEEKDAYS.filter((day) => sorted.includes(day.value))
    .map((day, index) => (index === 0 ? day.short : day.short.toLowerCase()))
    .join(', ')
}

/** «Каждый вторник», «каждую среду» — по дню недели, 1 — понедельник */
const EVERY_WEEKDAY = [
  'Каждый понедельник',
  'Каждый вторник',
  'Каждую среду',
  'Каждый четверг',
  'Каждую пятницу',
  'Каждую субботу',
  'Каждое воскресенье',
]

/** Повторение словами (CAL-02): «Каждый вторник», «Через день», «Каждые 3 дня · до 31 мая» */
export function describeRecurrence(rule: Recurrence | undefined) {
  if (!rule) return undefined
  let text: string
  if (rule.kind === 'WEEKLY') {
    const days = rule.daysOfWeek ?? []
    text = days.length === 1 ? EVERY_WEEKDAY[days[0] - 1] : describeDays(days)
  } else {
    const every = rule.intervalDays ?? 1
    text =
      every === 1
        ? 'Каждый день'
        : every === 2
          ? 'Через день'
          : `Каждые ${every} ${daysWord(every)}`
  }
  if (rule.until) text += ` · до ${format(fromIso(rule.until), 'd MMMM', { locale: ru })}`
  return text
}

/** «2 дня», «5 дней», «21 день» */
export function daysWord(count: number) {
  const tens = count % 100
  const ones = count % 10
  if (tens >= 11 && tens <= 14) return 'дней'
  if (ones === 1) return 'день'
  if (ones >= 2 && ones <= 4) return 'дня'
  return 'дней'
}

/** Имена через запятую и «и»: «Олег и Нина» */
export function namesList(names: string[]) {
  return joinWords(names)
}
