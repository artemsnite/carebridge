import { cn } from '@/lib/utils'

/**
 * Словесный знак. Логотипа нет: имя набрано Literata 600 — это заглушка, а не знак, свой не рисуем.
 * Размер и цвет — отдельными свойствами, а не через `className`: `cn` не снимает конфликты классов.
 */
export function Logo({
  className,
  size = 'text-2xl',
  color = 'text-ink',
}: {
  className?: string
  /** Класс размера: `text-2xl`, `text-[22px] md:text-xl` */
  size?: string
  color?: string
}) {
  return (
    <span className={cn('font-serif font-semibold tracking-[-0.015em]', size, color, className)}>
      CareBridge
    </span>
  )
}
