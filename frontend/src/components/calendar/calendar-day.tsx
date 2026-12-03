import { Link } from '@tanstack/react-router'
import { Fragment } from 'react'
import type { DutyShift, EventOccurrence } from '@/api/generated/model'
import { Mark } from '@/components/core'
import { SectionRule } from '@/components/navigation'
import { firstName } from '@/lib/names'
import { dayTitle, KIND_NOTES, timeSpan } from './labels'

/**
 * Один день календаря (CAL-01, CAL-03): под датой — кто дежурит, одной строкой (она повторяется
 * изо дня в день, строками тетради её было бы слишком много); ниже — события строками: время на
 * поле, что и где — на линии. Нажатие открывает событие или дежурство.
 */
export function CalendarDay({
  circleId,
  date,
  today,
  events,
  shifts,
}: {
  circleId: string
  date: string
  today: boolean
  events: EventOccurrence[]
  shifts: DutyShift[]
}) {
  return (
    <section id={`day-${date}`} aria-label={dayTitle(date)} className="scroll-mt-20">
      <SectionRule label={dayTitle(date)} action={today ? <Mark>сегодня</Mark> : undefined} />
      {shifts.length > 0 && (
        <p className="m-0 px-(--gutter) pb-3 text-sm text-ink-2">
          {shifts.length > 1 ? 'Дежурят: ' : 'Дежурит '}
          {shifts.map((shift, index) => (
            <Fragment key={shift.dutyId}>
              {index > 0 && ', '}
              <Link
                to="/circles/$circleId/calendar/duties/$dutyId"
                params={{ circleId, dutyId: shift.dutyId }}
                className="font-semibold text-ink underline decoration-rule-strong underline-offset-4 hover:decoration-ink"
              >
                {shift.member.name}
              </Link>{' '}
              {timeSpan(shift.localStart, shift.localEnd)}
            </Fragment>
          ))}
        </p>
      )}
      {events.length === 0 ? (
        <p className="m-0 border-t border-rule px-(--gutter) py-3 text-base text-pencil">
          Событий нет
        </p>
      ) : (
        <div className="cb-list">
          {events.map((event) => (
            <Link
              key={event.eventId}
              to="/circles/$circleId/calendar/$eventId"
              params={{ circleId, eventId: event.eventId }}
              className="cb-row"
            >
              <span className="cb-row__gutter">
                <span className="cb-row__time block">{event.localStart}</span>
                {event.localEnd && <span className="cb-row__when block">до {event.localEnd}</span>}
              </span>
              <span className="cb-row__body block">
                <span className="cb-row__title block">{eventTitle(event)}</span>
                <span className="cb-row__meta block">
                  {[KIND_NOTES[event.kind], event.location, event.recurring && 'повторяется']
                    .filter(Boolean)
                    .join(' · ')}
                </span>
                {event.note && <span className="cb-note block">{event.note}</span>}
              </span>
            </Link>
          ))}
        </div>
      )}
    </section>
  )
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
