import { cva, type VariantProps } from 'class-variance-authority'
import type { ReactNode } from 'react'
import { cn } from '@/lib/utils'
import { Icon } from './icon'

const stampVariants = cva('cb-stamp', {
  variants: {
    /** done — фиолетовый (принято, сделано) · missed — глина (не отмечено) · neutral — чернила (пропущено) · sos */
    tone: {
      done: '',
      missed: 'cb-stamp--missed',
      neutral: 'cb-stamp--neutral',
      sos: 'cb-stamp--sos',
    },
    size: {
      md: '',
      lg: 'cb-stamp--lg',
    },
    /** Один раз проигрывает «удар печати» — сразу после подтверждения */
    fresh: {
      true: 'cb-stamp--fresh',
      false: '',
    },
  },
  defaultVariants: {
    tone: 'done',
    size: 'md',
    fresh: false,
  },
})

export interface StampProps extends VariantProps<typeof stampVariants> {
  /** Подробность после слова: «08:12 · мама» */
  meta?: ReactNode
  icon?: string
  className?: string
  /** Одно-два слова с заглавной: «Принято» */
  children: ReactNode
}

/** Двойная рамка резиновой печати — запись о подтверждённом факте. Только для того, что уже случилось. */
export function Stamp({ tone, size, fresh, meta, icon, className, children }: StampProps) {
  return (
    <span className={cn(stampVariants({ tone, size, fresh }), className)}>
      {icon && <Icon name={icon} size={size === 'lg' ? 24 : 16} />}
      <span>{children}</span>
      {meta && <span className="cb-stamp__meta">{meta}</span>}
    </span>
  )
}
