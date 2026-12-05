import { useNavigate } from '@tanstack/react-router'
import { format, isToday, isYesterday } from 'date-fns'
import { ru } from 'date-fns/locale'
import type { Notification, NotificationType } from '@/api/generated/model'
import { Mark } from '@/components/core'
import { formatTime } from '@/components/meds/intakes'
import { SectionRule } from '@/components/navigation'
import { cn } from '@/lib/utils'

/** Что откроется по нажатию — подпись под уведомлением */
const ACTION: Record<NotificationType, string> = {
  INTAKE_REMINDER: 'Открыть приём',
  INTAKE_ESCALATION: 'Открыть приём',
  SOS_ALERT: 'Открыть тревогу',
  SOS_RESPONSE: 'Открыть тревогу',
  SOS_RESOLVED: 'Открыть «Сегодня»',
  MEMBER_JOINED: 'Участники круга',
  EVENT_REMINDER: 'Открыть календарь',
  TASK_ASSIGNED: 'Открыть дела',
}

/** «Сегодня», «Вчера», «18 ноября» — раздел по дню, как в дневнике */
function dayLabel(iso: string) {
  const date = new Date(iso)
  if (isToday(date)) return 'Сегодня'
  if (isYesterday(date)) return 'Вчера'
  return format(date, 'd MMMM', { locale: ru })
}

/**
 * Уведомления строками тетради, по дням (NOTIF-01): время на поле, текст на линии, непрочитанные —
 * жирным с маркером «новое». Нажатие отмечает прочитанным и ведёт к приёму (строка подсвечена,
 * «Мама приняла» — следующее нажатие) или к тревоге (экран тревоги сразу открыт) — UX-03.
 */
export function NotificationList({
  notifications,
  circleNames,
  timeZone,
  onOpen,
}: {
  notifications: Notification[]
  /** Имя круга по id — показываем, только если кругов больше одного */
  circleNames: Map<string, string>
  timeZone: string
  onOpen: (notification: Notification) => void
}) {
  const navigate = useNavigate()
  const days = new Map<string, Notification[]>()
  for (const notification of notifications) {
    const day = dayLabel(notification.createdAt)
    days.set(day, [...(days.get(day) ?? []), notification])
  }

  const open = (notification: Notification) => {
    onOpen(notification)
    const params = { circleId: notification.circleId }
    switch (notification.type) {
      case 'INTAKE_REMINDER':
      case 'INTAKE_ESCALATION':
        navigate({
          to: '/circles/$circleId/today',
          params,
          search: { intake: notification.intakeId },
        })
        return
      case 'SOS_ALERT':
      case 'SOS_RESPONSE':
        navigate({
          to: '/circles/$circleId/today',
          params,
          search: { alert: notification.alertId },
        })
        return
      case 'MEMBER_JOINED':
        navigate({ to: '/circles/$circleId/settings', params })
        return
      case 'EVENT_REMINDER':
        navigate({ to: '/circles/$circleId/calendar', params })
        return
      case 'TASK_ASSIGNED':
        navigate({ to: '/circles/$circleId/tasks', params })
        return
      default:
        navigate({ to: '/circles/$circleId/today', params })
    }
  }

  return (
    <>
      {[...days].map(([day, items]) => (
        <section key={day} aria-label={day}>
          <SectionRule label={day} />
          <ul className="cb-list m-0 list-none p-0">
            {items.map((notification) => {
              const unread = !notification.readAt
              const circleName =
                circleNames.size > 1 ? circleNames.get(notification.circleId) : undefined
              return (
                <li key={notification.id}>
                  <button
                    type="button"
                    className="cb-row w-full cursor-pointer border-x-0 border-t-0 bg-transparent text-left text-ink hover:bg-band"
                    onClick={() => open(notification)}
                  >
                    <span className="cb-row__gutter">
                      <span className="cb-row__time block">
                        {formatTime(notification.createdAt, timeZone)}
                      </span>
                      {unread && (
                        <span className="cb-row__when block">
                          <Mark>новое</Mark>
                        </span>
                      )}
                    </span>
                    <span className="cb-row__body block">
                      {circleName && <span className="cb-eyebrow block">{circleName}</span>}
                      <span className={cn('cb-row__title block', !unread && 'font-medium')}>
                        {notification.title}
                      </span>
                      {notification.body && (
                        <span className="cb-row__meta block">{notification.body}</span>
                      )}
                      <span className="mt-2 block text-sm font-semibold text-(--text-link) underline decoration-2 underline-offset-4">
                        {ACTION[notification.type]}
                      </span>
                    </span>
                  </button>
                </li>
              )
            })}
          </ul>
        </section>
      ))}
    </>
  )
}
