import { useQueryClient } from '@tanstack/react-query'
import { useListDutyShifts, useListEvents } from '@/api/generated'
import type { Circle, DutyShift, EventOccurrence } from '@/api/generated/model'

/** События и дежурства периода — одним вызовом для недели, месяца и «Сегодня» */
export function usePeriod(circleId: string, from: string, to: string) {
  const events = useListEvents(circleId, { from, to })
  const shifts = useListDutyShifts(circleId, { from, to })
  return { events, shifts }
}

/** Всё, что относится к одному дню, — для строки недели и клетки месяца */
export function byDay(events: EventOccurrence[], shifts: DutyShift[]) {
  const days = new Map<string, { events: EventOccurrence[]; shifts: DutyShift[] }>()
  const day = (date: string) => {
    let entry = days.get(date)
    if (!entry) {
      entry = { events: [], shifts: [] }
      days.set(date, entry)
    }
    return entry
  }
  for (const event of events) day(event.date).events.push(event)
  for (const shift of shifts) day(shift.date).shifts.push(shift)
  return days
}

/** После правки события или дежурства перечитываем все периоды календаря */
export function useRefreshCalendar(circleId: string) {
  const queryClient = useQueryClient()
  return () =>
    queryClient.invalidateQueries({
      predicate: (query) => {
        const [url] = query.queryKey as [unknown]
        return (
          typeof url === 'string' &&
          url.startsWith(`/circles/${circleId}/`) &&
          /\/(events|duties|duty-shifts)/.test(url)
        )
      },
    })
}

/** Кто может что в календаре — как в описании операций спеки (CAL-01–03) */
export function calendarRights(circle: Circle, meId: string) {
  const family = circle.role === 'OWNER' || circle.role === 'RELATIVE'
  const caregiver = circle.role === 'CAREGIVER'
  return {
    /** Добавлять события: все, кроме подопечного */
    addEvents: family || caregiver,
    /** Менять событие: семья — любое, сиделка — своё */
    editEvent: (createdById: string) => family || (caregiver && createdById === meId),
    /** Дежурства: семья — любому, сиделка — только себе */
    addDuties: family || caregiver,
    editDuty: (memberId: string) => family || (caregiver && memberId === meId),
    /** Сиделка выбирает в дежурстве только себя */
    dutyForOthers: family,
  }
}
