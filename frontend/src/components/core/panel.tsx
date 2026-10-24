import type { ComponentProps } from 'react'
import { cn } from '@/lib/utils'

export interface PanelProps extends ComponentProps<'div'> {
  as?: 'div' | 'section' | 'form' | 'aside'
  /** plain · grid (клетка) · lined */
  texture?: 'plain' | 'grid' | 'lined'
  /** sheet — светлый лист с линией · band — бумага потемнее, без линии */
  variant?: 'sheet' | 'band'
  padding?: boolean
}

/** Лист бумаги на странице: тонкая линия, прямые углы, без тени. Нужен редко — в основном для форм. */
export function Panel({
  as: Tag = 'div',
  texture = 'plain',
  variant = 'sheet',
  padding = true,
  className,
  ...props
}: PanelProps) {
  // Все варианты `as` — блочные элементы с одинаковыми атрибутами; для типов достаточно div.
  const Comp = Tag as 'div'

  return (
    <Comp
      className={cn(
        'cb-panel',
        variant === 'band' && 'cb-panel--band',
        !padding && 'cb-panel--flush',
        texture === 'grid' && 'cb-paper-grid',
        texture === 'lined' && 'cb-paper-lined',
        className,
      )}
      {...props}
    />
  )
}
