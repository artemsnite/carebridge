import { Link } from '@tanstack/react-router'
import { useMe } from '@/api/me'
import { useSignOut } from '@/api/session'
import { Monogram } from '@/components/core'
import { Notification03Icon } from '@/components/icons/bulk/notification-03'
import { Logo } from '@/components/logo'
import { useWaitingCount } from '@/components/meds/intakes'
import { useUnreadCount } from '@/components/notifications/use-notifications'
import { cn } from '@/lib/utils'
import { CircleSwitcher } from './circle-switcher'
import { SECTIONS } from './sections'
import { useNavCircle } from './use-nav-circle'

const navItem =
  'relative flex min-h-12 w-full items-center gap-3 px-6 text-base text-ink-2 no-underline hover:bg-band hover:text-ink'
const navItemActive =
  'bg-sheet font-bold text-ink before:absolute before:inset-y-2 before:left-0 before:w-[3px] before:bg-ink'

/** Жёлтый счётчик справа от пункта: ждущие приёмы, непрочитанные уведомления; 0 не показываем */
function NavCount({ count, label }: { count: number; label: string }) {
  if (count <= 0) return null
  return (
    <span className="ml-auto grid h-5.5 min-w-5.5 place-items-center rounded-xs bg-marker px-1.5 text-[13px] font-bold text-ink">
      {count > 99 ? '99+' : count}
      <span className="cb-sr"> {label}</span>
    </span>
  )
}

/** Боковая панель на компьютере: знак, переключатель круга, разделы, уведомления, кто вошёл. */
export function Sidebar({ className }: { className?: string }) {
  const me = useMe()
  const signOut = useSignOut()
  const { circles, circleId, current } = useNavCircle()
  const waiting = useWaitingCount(circleId)
  const unread = useUnreadCount() ?? 0

  return (
    <nav
      aria-label="Разделы"
      className={cn('flex flex-col gap-6 border-r border-rule-strong bg-page pt-7 pb-5', className)}
    >
      <Logo className="px-6" />

      <CircleSwitcher current={current} circles={circles} className="mr-2 ml-3" />

      <ul className="flex flex-col">
        {SECTIONS.map(({ to, label, icon: Icon }) => (
          <li key={to}>
            {circleId ? (
              <Link
                to={to}
                params={{ circleId }}
                className={navItem}
                activeProps={{ className: navItemActive }}
              >
                <Icon size={22} className="cb-icon" />
                <span>{label}</span>
                {to === '/circles/$circleId/meds' && (
                  <NavCount count={waiting} label="ждёт отметки" />
                )}
              </Link>
            ) : (
              // Без круга разделам нечего показывать
              <span className={`${navItem} pointer-events-none text-pencil`} aria-disabled="true">
                <Icon size={22} className="cb-icon" />
                <span>{label}</span>
              </span>
            )}
          </li>
        ))}
      </ul>

      {/* Уведомления — из всех кругов, поэтому отдельно от разделов круга и доступны без него */}
      <ul className="-mt-3 flex flex-col border-t border-rule pt-3">
        <li>
          <Link to="/notifications" className={navItem} activeProps={{ className: navItemActive }}>
            <Notification03Icon size={22} className="cb-icon" />
            <span>Уведомления</span>
            <NavCount count={unread} label="непрочитанных" />
          </Link>
        </li>
      </ul>

      <div className="mt-auto flex items-center gap-2.5 border-t border-rule px-6 pt-4 text-sm">
        <Link
          to="/profile"
          className="flex min-w-0 items-center gap-2.5 text-ink no-underline hover:underline"
          activeProps={{ className: 'font-bold' }}
        >
          <Monogram name={me.name} src={me.photoUrl} size="sm" />
          <span className="min-w-0 truncate">{me.name}</span>
        </Link>
        <button
          type="button"
          onClick={() => signOut.mutate()}
          disabled={signOut.isPending}
          className="ml-auto font-semibold text-(--text-link) underline decoration-2 underline-offset-4 hover:text-(--action-hover)"
        >
          Выйти
        </button>
      </div>
    </nav>
  )
}
