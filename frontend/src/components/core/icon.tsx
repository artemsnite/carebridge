import type { CSSProperties } from 'react'
import { cn } from '@/lib/utils'
import { ICONS } from './icons'

export interface IconProps {
  /** Имя Material Symbols в snake_case или kebab-case: "medication", "call", "wifi_off" */
  name: string
  /** px. 16 в печатях и плашках · 20 в кнопках · 24 по умолчанию · 48–56 в режиме для пожилых */
  size?: number
  /** Доступное имя; не задавайте, если рядом есть слова (тогда иконка aria-hidden) */
  label?: string
  className?: string
  style?: CSSProperties
}

/** Глиф Material Symbols Sharp, залитый currentColor. Иконки — редкость: слова делают работу. */
export function Icon({ name, size = 24, label, className, style }: IconProps) {
  const d = ICONS[name.replace(/-/g, '_')]
  if (!d && import.meta.env.DEV) {
    console.warn(`[CareBridge] неизвестная иконка: ${name}`)
  }

  return (
    <svg
      className={cn('cb-icon', className)}
      width={size}
      height={size}
      viewBox="0 -960 960 960"
      fill="currentColor"
      role={label ? 'img' : undefined}
      aria-label={label}
      aria-hidden={label ? undefined : true}
      focusable="false"
      style={style}
    >
      {d && <path d={d} />}
    </svg>
  )
}
