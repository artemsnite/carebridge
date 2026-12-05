import { format } from 'date-fns'
import { ru } from 'date-fns/locale'
import type { DutyShift, EventOccurrence } from '@/api/generated/model'
import { WEEKDAYS } from '@/components/meds/labels'
import { firstName } from '@/lib/names'
import { cn } from '@/lib/utils'
import { eventTitle } from './kinds'
import { daysOf, fromIso } from './labels'

/**
 * Месяц сеткой (CAL-03): неделя с понедельника, в клетке — число, кто дежурит и события.
 * На телефоне клетка узкая — вместо текста точки и число событий. Нажатие открывает неделю
 * с этим днём.
 */
export function MonthGrid({
  from,
  to,
  month,
  today,
  days,
  onPick,
}: {
  from: string
  to: string
  /** Любой день показываемого месяца — дни соседних месяцев бледнее */
  month: string
  today: string
  days: Map<string, { events: EventOccurrence[]; shifts: DutyShift[] }>
  onPick: (date: string) => void
}) {
  const monthKey = month.slice(0, 7)

  return (
    <div className="px-(--gutter) pt-3 pb-6">
      <div className="grid grid-cols-7 border-b border-rule-strong" aria-hidden="true">
        {WEEKDAYS.map((day) => (
          <span
            key={day.value}
            className={cn(
              'px-1.5 pb-1.5 text-xs font-semibold',
              day.value > 5 ? 'text-pencil' : 'text-ink-2',
            )}
          >
            {day.short}
          </span>
        ))}
      </div>
      <div className="grid grid-cols-7 border-l border-rule">
        {daysOf(from, to).map((date) => {
          const entry = days.get(date)
          const events = entry?.events ?? []
          const shifts = entry?.shifts ?? []
          const outside = date.slice(0, 7) !== monthKey
          const isToday = date === today
          const label = [
            format(fromIso(date), 'd MMMM, EEEE', { locale: ru }),
            shifts.length > 0 &&
              `дежурит ${shifts.map((shift) => firstName(shift.member.name)).join(', ')}`,
            events.length > 0 && `событий: ${events.length}`,
          ]
            .filter(Boolean)
            .join(' · ')

          return (
            <button
              key={date}
              type="button"
              aria-label={label}
              aria-current={isToday ? 'date' : undefined}
              onClick={() => onPick(date)}
              className={cn(
                'flex min-h-16 min-w-0 cursor-pointer flex-col items-start gap-0.5 border-r border-b border-rule p-1.5 text-left hover:bg-band md:min-h-28',
                outside ? 'text-pencil' : 'text-ink',
                isToday ? 'bg-band' : 'bg-transparent',
              )}
            >
              <span
                className={cn(
                  'font-serif text-base leading-none font-semibold tabular-nums',
                  isToday && 'cb-mark px-0.5',
                )}
              >
                {Number(date.slice(8))}
              </span>
              {/* телефон: точки — синяя за дежурство, чернильная за событие */}
              <span className="mt-auto flex flex-wrap gap-1 md:hidden" aria-hidden="true">
                {shifts.length > 0 && <span className="size-1.5 rounded-full bg-primary" />}
                {events.slice(0, 3).map((event) => (
                  <span key={event.eventId} className="size-1.5 rounded-full bg-ink" />
                ))}
              </span>
              {/* компьютер: строки, как в бумажном календаре */}
              <span className="hidden w-full min-w-0 flex-col gap-0.5 md:flex" aria-hidden="true">
                {shifts.map((shift) => (
                  <span key={shift.dutyId} className="truncate text-xs text-primary">
                    {firstName(shift.member.name)}
                  </span>
                ))}
                {events.slice(0, 3).map((event) => (
                  <span key={event.eventId} className="truncate text-xs font-semibold">
                    {event.localStart} {eventTitle(event)}
                  </span>
                ))}
                {events.length > 3 && (
                  <span className="text-xs text-ink-2">ещё {events.length - 3}</span>
                )}
              </span>
            </button>
          )
        })}
      </div>
    </div>
  )
}
