import type { ComponentProps, ReactNode } from 'react'
import type { BulkIcon } from '@/lib/create-bulk-icon'
import { cn } from '@/lib/utils'

export type ElderActionTone = 'default' | 'primary' | 'done' | 'sos'

interface ElderActionBase {
  /** Глагол крупно: «Я выпила таблетки», «Позвонить Анне» */
  label: string
  /** Под ним — что именно: «Дневные: Метформин, 1 таблетка» */
  sub?: ReactNode
  icon?: BulkIcon
  tone?: ElderActionTone
  className?: string
}

/**
 * Одна из больших кнопок режима подопечного (макет «Elder simplified mode»): ≥ 88 px по высоте,
 * подпись ≥ 20 px, иконка справа. Со ссылкой `href` — звонок по `tel:`, иначе — кнопка.
 * Неактивная (`aria-disabled`) остаётся в фокусе и читается скринридером.
 */
export function ElderAction({
  label,
  sub,
  icon: Icon,
  tone = 'default',
  className,
  href,
  ...props
}: ElderActionBase & Omit<ComponentProps<'button'>, 'children'> & { href?: string }) {
  const classes = cn('cb-eact', tone !== 'default' && `cb-eact--${tone}`, className)
  const content = (
    <>
      <span className="cb-eact__text">
        <span className="cb-eact__label">{label}</span>
        {sub && <span className="cb-eact__sub">{sub}</span>}
      </span>
      {Icon && <Icon size={56} className="cb-icon cb-eact__icon" />}
    </>
  )

  if (href) {
    return (
      <a href={href} className={classes}>
        {content}
      </a>
    )
  }
  return (
    <button type="button" className={classes} {...props}>
      {content}
    </button>
  )
}
