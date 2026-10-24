import { cn } from '@/lib/utils'

/** Словесный знак. Логотипа нет: имя набрано Literata 600 — это заглушка, а не знак, свой не рисуем. */
export function Logo({ className }: { className?: string }) {
  return (
    <span
      className={cn('font-serif text-2xl font-semibold tracking-[-0.015em] text-ink', className)}
    >
      CareBridge
    </span>
  )
}
