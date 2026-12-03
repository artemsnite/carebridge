import { Link } from '@tanstack/react-router'
import { format } from 'date-fns'
import { ru } from 'date-fns/locale'
import type { Duty } from '@/api/generated/model'
import { describeDays, fromIso, timeSpan } from './labels'

/** «Пн–пт · с 2 ноября», «Один день · 8 декабря» — когда действует дежурство */
export function describeDuty(duty: Duty, today: string) {
  const day = (date: string) => format(fromIso(date), 'd MMMM', { locale: ru })
  if (duty.daysOfWeek.length === 0) return `Один день · ${day(duty.startDate)}`
  const parts = [describeDays(duty.daysOfWeek)]
  if (duty.startDate > today) parts.push(`с ${day(duty.startDate)}`)
  if (duty.endDate) parts.push(`по ${day(duty.endDate)}`)
  return parts.join(' · ')
}

/** Правила дежурств круга строками: часы на поле, кто и по каким дням — на линии (CAL-03) */
export function DutyList({
  circleId,
  duties,
  today,
}: {
  circleId: string
  duties: Duty[]
  today: string
}) {
  const sorted = [...duties].sort(
    (a, b) => a.startTime.localeCompare(b.startTime) || a.member.name.localeCompare(b.member.name),
  )
  return (
    <div className="cb-list">
      {sorted.map((duty) => {
        const ended =
          Boolean(duty.endDate && duty.endDate < today) ||
          (duty.daysOfWeek.length === 0 && duty.startDate < today)
        return (
          <Link
            key={duty.id}
            to="/circles/$circleId/calendar/duties/$dutyId"
            params={{ circleId, dutyId: duty.id }}
            className={ended ? 'cb-row cb-row--later' : 'cb-row'}
          >
            <span className="cb-row__gutter">
              <span className="cb-row__time block">{duty.startTime}</span>
              <span className="cb-row__when block">до {duty.endTime}</span>
            </span>
            <span className="cb-row__body block">
              <span className="cb-row__title block">{duty.member.name}</span>
              <span className="cb-row__meta block">
                {describeDuty(duty, today)} · {timeSpan(duty.startTime, duty.endTime)}
                {ended && ' · закончилось'}
              </span>
              {duty.note && <span className="cb-note block">{duty.note}</span>}
            </span>
          </Link>
        )
      })}
    </div>
  )
}
