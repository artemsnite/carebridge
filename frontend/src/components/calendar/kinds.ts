import type { EventKind, EventOccurrence } from '@/api/generated/model'
import { firstName } from '@/lib/names'

/*
 * Подписи событий без date-fns и компонентов: модуль нужен и экрану подопечного (PERF-03).
 */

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

/**
 * У визита в названии пишут, кто придёт, — показываем «Придёт Олег» по участникам; если участников
 * нет, или назвали иначе («Олег с детьми») — как записали.
 */
export function eventTitle(event: Pick<EventOccurrence, 'kind' | 'title' | 'participants'>) {
  if (event.kind !== 'VISIT' || event.participants.length === 0) return event.title
  const names = event.participants.map((person) => firstName(person.name))
  if (event.title.trim() !== names.join(' и ') && event.title.trim() !== names[0])
    return event.title
  return `${names.length > 1 ? 'Придут' : 'Придёт'} ${names.join(' и ')}`
}
