import { Link, useParams } from '@tanstack/react-router'
import { useListCircles } from '@/api/generated'
import { useMe } from '@/api/me'
import { useSignOut } from '@/api/session'
import { Monogram } from '@/components/core'
import { Calendar03Icon } from '@/components/icons/bulk/calendar-03'
import { CheckListIcon } from '@/components/icons/bulk/check-list'
import { Home01Icon } from '@/components/icons/bulk/home-01'
import { Medicine02Icon } from '@/components/icons/bulk/medicine-02'
import { NoteEditIcon } from '@/components/icons/bulk/note-edit'
import { Logo } from '@/components/logo'
import { readLastCircle } from '@/lib/last-circle'
import { CircleSwitcher } from './circle-switcher'

const SECTIONS = [
  { to: '/circles/$circleId/today', label: 'Сегодня', icon: Home01Icon },
  { to: '/circles/$circleId/meds', label: 'Лекарства', icon: Medicine02Icon },
  { to: '/circles/$circleId/calendar', label: 'Календарь', icon: Calendar03Icon },
  { to: '/circles/$circleId/diary', label: 'Дневник', icon: NoteEditIcon },
  { to: '/circles/$circleId/tasks', label: 'Дела', icon: CheckListIcon },
] as const

const navItem =
  'relative flex min-h-12 w-full items-center gap-3 px-6 text-base text-ink-2 no-underline hover:bg-band hover:text-ink'
const navItemActive =
  'bg-sheet font-bold text-ink before:absolute before:inset-y-2 before:left-0 before:w-[3px] before:bg-ink'

/**
 * Боковая панель: знак, переключатель круга, разделы, кто вошёл.
 * Круг берётся из адреса; на `/circles/new` — последний открытый, чтобы разделы оставались под рукой.
 */
export function Sidebar() {
  const me = useMe()
  const signOut = useSignOut()
  const params = useParams({ strict: false })
  const circles = useListCircles().data ?? []

  const lastCircle = readLastCircle()
  const fallback = circles.find((circle) => circle.id === lastCircle) ?? circles[0]
  const circleId = params.circleId ?? fallback?.id
  // GET /circles/{id} в спринте 1 не реализован — круг берём из списка, он уже есть у сайдбара
  const current = circles.find((circle) => circle.id === circleId)

  return (
    <nav
      aria-label="Разделы"
      className="flex flex-col gap-6 border-r border-rule-strong bg-page pt-7 pb-5"
    >
      <Logo className="px-6" />

      <CircleSwitcher current={current} circles={circles} />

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

      <div className="mt-auto flex items-center gap-2.5 border-t border-rule px-6 pt-4 text-sm">
        <Monogram name={me.name} size="sm" />
        <span className="min-w-0 truncate">{me.name}</span>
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
