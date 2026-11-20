import type { ReactNode } from 'react'
import { cn } from '@/lib/utils'

/**
 * Сводка дня словами — как записка на холодильнике: что было, что ждёт, что дальше.
 * Серифом, без таблиц и цифр-плиток (макет «Family app», «Сегодня»).
 */
export function DaySummary({ lines, className }: { lines: ReactNode[]; className?: string }) {
  return (
    <div className={cn('cb-summary', className)} aria-live="polite">
      {lines.map((line, index) => (
        // строки сводки не переставляются и не удаляются по одной
        // biome-ignore lint/suspicious/noArrayIndexKey: порядок строк постоянный
        <p key={index}>{line}</p>
      ))}
    </div>
  )
}
