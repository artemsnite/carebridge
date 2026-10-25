import type { ComponentProps } from 'react'
import { cn } from '@/lib/utils'
import { Icon } from './icon'

export interface IconButtonProps extends Omit<ComponentProps<'button'>, 'children'> {
  /** Имя иконки Material Symbols */
  icon: string
  /** Обязательное доступное имя: «Уведомления», «Назад» */
  label: string
  outline?: boolean
  /** Счётчик на маркере, например непрочитанные */
  count?: number
  iconSize?: number
}

/** Квадратная кнопка 48×48 с одной иконкой — для шапки и редких действий. */
export function IconButton({
  icon,
  label,
  outline = false,
  count,
  iconSize = 24,
  type = 'button',
  className,
  ...props
}: IconButtonProps) {
  return (
    <button
      type={type}
      className={cn('cb-iconbtn', outline && 'cb-iconbtn--outline', className)}
      aria-label={label}
      title={label}
      {...props}
    >
      <Icon name={icon} size={iconSize} />
      {count ? (
        <span className="cb-iconbtn__count" aria-hidden="true">
          {count}
        </span>
      ) : null}
    </button>
  )
}
