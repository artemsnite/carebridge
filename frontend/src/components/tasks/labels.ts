import { differenceInCalendarDays, format, getISODay, parseISO } from 'date-fns'
import { ru } from 'date-fns/locale'
import type { TaskCategory } from '@/api/generated/model'

/** Категории дел (TASK-01) */
export const CATEGORY_LABELS: Record<TaskCategory, string> = {
  SHOPPING: 'Покупки',
  PAYMENT: 'Оплата',
  REPAIR: 'Ремонт',
  DOCUMENTS: 'Документы',
  MEDICAL: 'Медицина',
}

/** «до понедельника» … «до воскресенья» */
const UNTIL_WEEKDAY = [
  'понедельника',
  'вторника',
  'среды',
  'четверга',
  'пятницы',
  'субботы',
  'воскресенья',
]

/**
 * Срок словами относительно сегодняшнего дня подопечного: «сегодня», «завтра», «до пятницы»,
 * «до 11 декабря»; прошедший — «просрочено, 1 декабря». `overdue` — для жёлтого маркера.
 */
export function describeDue(dueDate: string | undefined, today: string) {
  if (!dueDate) return undefined
  const due = parseISO(`${dueDate}T12:00:00`)
  const days = differenceInCalendarDays(due, parseISO(`${today}T12:00:00`))
  if (days < 0)
    return { text: `просрочено, ${format(due, 'd MMMM', { locale: ru })}`, overdue: true }
  if (days === 0) return { text: 'сегодня', overdue: true }
  if (days === 1) return { text: 'до завтра', overdue: false }
  if (days < 7) return { text: `до ${UNTIL_WEEKDAY[getISODay(due) - 1]}`, overdue: false }
  return { text: `до ${format(due, 'd MMMM', { locale: ru })}`, overdue: false }
}

/** Короткая дата на поле строки: «11 дек», «сегодня» */
export function dueShort(dueDate: string | undefined, today: string) {
  if (!dueDate) return undefined
  if (dueDate === today) return 'сегодня'
  return format(parseISO(`${dueDate}T12:00:00`), 'd MMM', { locale: ru }).replace('.', '')
}
