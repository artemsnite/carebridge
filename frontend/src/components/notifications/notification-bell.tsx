import { Link } from '@tanstack/react-router'
import { Notification03Icon } from '@/components/icons/bulk/notification-03'
import { cn } from '@/lib/utils'
import { useUnreadCount } from './use-notifications'

/**
 * Колокольчик со счётчиком непрочитанных (NOTIF-01). Ведёт в центр уведомлений — оттуда
 * одно нажатие до приёма или тревоги, второе — само действие (UX-03).
 */
export function NotificationBell({ className }: { className?: string }) {
  const count = useUnreadCount() ?? 0
  const label = count > 0 ? `Уведомления, непрочитанных: ${count}` : 'Уведомления'

  return (
    <Link
      to="/notifications"
      aria-label={label}
      title={label}
      className={cn('cb-iconbtn text-ink no-underline', className)}
      activeProps={{ className: 'bg-band' }}
    >
      <Notification03Icon size={24} className="cb-icon" />
      {count > 0 && (
        <span className="cb-iconbtn__count" aria-hidden="true">
          {count > 99 ? '99+' : count}
        </span>
      )}
    </Link>
  )
}
