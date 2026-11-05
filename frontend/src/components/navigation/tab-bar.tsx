import { Link, type LinkProps } from '@tanstack/react-router'
import type { BulkIcon } from '@/lib/create-bulk-icon'
import { cn } from '@/lib/utils'

export interface TabBarItem {
  to: LinkProps['to']
  params?: LinkProps['params']
  label: string
  icon: BulkIcon
  /** Жёлтый счётчик «ждёт отметки»; 0 не показывается */
  count?: number
}

/**
 * Нижняя панель вкладок семейного приложения на телефоне (COMP-02). Вкладки — ссылки:
 * текущую Link помечает `aria-current="page"`, по нему же рисуется линия сверху.
 */
export function TabBar({ items, className }: { items: TabBarItem[]; className?: string }) {
  return (
    <nav className={cn('cb-tabbar', className)} aria-label="Разделы">
      {items.map(({ to, params, label, icon: Icon, count }) => (
        <Link key={to} to={to} params={params} className="cb-tabbar__item">
          <Icon size={24} className="cb-icon" />
          <span className="max-w-full truncate">{label}</span>
          {count ? <span className="cb-tabbar__count">{count}</span> : null}
        </Link>
      ))}
    </nav>
  )
}
