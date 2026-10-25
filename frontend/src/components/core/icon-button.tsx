import type { ComponentProps } from 'react'
import type { BulkIcon } from '@/lib/create-bulk-icon'
import { cn } from '@/lib/utils'

export interface IconButtonProps extends Omit<ComponentProps<'button'>, 'children'> {
  /** Иконка Hugeicons: icon={PencilIcon} */
  icon: BulkIcon
  /** Обязательное доступное имя: «Уведомления», «Назад» */
  label: string
  outline?: boolean
  /** Счётчик на маркере, например непрочитанные */
  count?: number
  iconSize?: number
}

/** Квадратная кнопка 48×48 с одной иконкой — для шапки и редких действий. */
export function IconButton({
  icon: Icon,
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
      <Icon size={iconSize} className="cb-icon" />
      {count ? (
        <span className="cb-iconbtn__count" aria-hidden="true">
          {count}
        </span>
      ) : null}
    </button>
  )
}
