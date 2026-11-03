import type { ReactNode } from 'react'
import { cn } from '@/lib/utils'

/** Пустая страница: что здесь будет и одно действие. Лист в клетку, текст слева. */
export function EmptyState({
  title,
  text,
  action,
  className,
}: {
  title: string
  text?: ReactNode
  action?: ReactNode
  className?: string
}) {
  return (
    <div className={cn('cb-empty cb-paper-grid', className)}>
      <h2 className="cb-empty__title">{title}</h2>
      {text && <p className="cb-empty__text">{text}</p>}
      {action && <div className="cb-empty__action">{action}</div>}
    </div>
  )
}
