import { cva, type VariantProps } from 'class-variance-authority'
import type { ComponentProps } from 'react'
import { cn } from '@/lib/utils'
import { Icon } from './icon'

/** Классы кнопки — можно повесить и на <Link>, чтобы ссылка выглядела как кнопка. */
export const buttonVariants = cva('cb-btn', {
  variants: {
    /** primary — заливка синей ручкой · secondary — обводка чернилами · quiet — подчёркнутое слово ·
     *  danger — обводка глиной · sos — только сценарий SOS · on-sos / on-sos-outline — на красном экране тревоги */
    variant: {
      primary: '',
      secondary: 'cb-btn--secondary',
      quiet: 'cb-btn--quiet',
      danger: 'cb-btn--danger',
      sos: 'cb-btn--sos',
      'on-sos': 'cb-btn--on-sos',
      'on-sos-outline': 'cb-btn--on-sos-outline',
    },
    /** sm 40 (зона нажатия добирается до 48) · md 48 · lg 56 */
    size: {
      sm: 'cb-btn--sm',
      md: '',
      lg: 'cb-btn--lg',
    },
    block: {
      true: 'cb-btn--block',
      false: '',
    },
  },
  defaultVariants: {
    variant: 'primary',
    size: 'md',
    block: false,
  },
})

export interface ButtonProps extends ComponentProps<'button'>, VariantProps<typeof buttonVariants> {
  /** Имя иконки Material Symbols слева от текста */
  icon?: string
  iconRight?: string
  loading?: boolean
}

/** Прямоугольная кнопка: углы 3px, рамка 2px, без теней. Текст — глагол: «Мама приняла», «Возьму». */
export function Button({
  variant,
  size,
  block,
  icon,
  iconRight,
  loading = false,
  disabled = false,
  type = 'button',
  className,
  children,
  ...props
}: ButtonProps) {
  const iconSize = size === 'lg' ? 24 : 20

  return (
    <button
      type={type}
      className={cn(buttonVariants({ variant, size, block }), className)}
      disabled={disabled || loading}
      aria-busy={loading || undefined}
      {...props}
    >
      {loading ? (
        <Icon name="sync" size={iconSize} className="cb-btn__spin" />
      ) : (
        icon && <Icon name={icon} size={iconSize} />
      )}
      {children && <span>{children}</span>}
      {iconRight && !loading && <Icon name={iconRight} size={iconSize} />}
    </button>
  )
}
