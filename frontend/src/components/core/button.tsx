import { cva, type VariantProps } from 'class-variance-authority'
import type { ComponentProps } from 'react'
import { LoadingIcon } from '@/components/icons/bulk/loading'
import type { BulkIcon } from '@/lib/create-bulk-icon'
import { cn } from '@/lib/utils'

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
  /** Иконка Hugeicons слева от текста: icon={PlusSignIcon} */
  icon?: BulkIcon
  iconRight?: BulkIcon
  loading?: boolean
}

/** Прямоугольная кнопка: углы 3px, рамка 2px, без теней. Текст — глагол: «Мама приняла», «Возьму». */
export function Button({
  variant,
  size,
  block,
  icon: LeadingIcon,
  iconRight: TrailingIcon,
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
        <LoadingIcon size={iconSize} className="cb-icon cb-btn__spin" />
      ) : (
        LeadingIcon && <LeadingIcon size={iconSize} className="cb-icon" />
      )}
      {children && <span>{children}</span>}
      {TrailingIcon && !loading && <TrailingIcon size={iconSize} className="cb-icon" />}
    </button>
  )
}
