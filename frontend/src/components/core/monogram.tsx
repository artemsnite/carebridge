import type { CSSProperties } from 'react'
import { cn } from '@/lib/utils'

export interface MonogramProps {
  /** Полное имя — из него берутся инициалы и доступное имя */
  name: string
  /** Фото участника; без него — инициалы */
  src?: string
  /** sm 32 · md 40 · lg 64 · xl 128 */
  size?: 'sm' | 'md' | 'lg' | 'xl'
  className?: string
  style?: CSSProperties
}

function initials(name: string) {
  const [first = '', second = ''] = name.trim().split(/\s+/)
  return (first.charAt(0) + second.charAt(0)).toUpperCase()
}

/** Квадратная монограмма вместо пастельного аватара — там, где правда нужно лицо. */
export function Monogram({ name, src, size = 'md', className, style }: MonogramProps) {
  return (
    <span
      className={cn('cb-mono', size !== 'md' && `cb-mono--${size}`, className)}
      style={style}
      role="img"
      aria-label={name}
    >
      {src ? <img src={src} alt="" /> : <span aria-hidden="true">{initials(name)}</span>}
    </span>
  )
}
