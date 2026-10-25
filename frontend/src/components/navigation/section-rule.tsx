import type { ReactNode } from 'react'
import { cn } from '@/lib/utils'

export interface SectionRuleProps {
  /** С заглавной, без капса: «Подопечный», «Участники · 5» */
  label: ReactNode
  /** Справа, обычно подчёркнутое слово: <Button variant="quiet" size="sm">Все</Button> */
  action?: ReactNode
  className?: string
}

/** Начало раздела: подпись, линия до края и необязательное действие. Вместо карточек-разделов. */
export function SectionRule({ label, action, className }: SectionRuleProps) {
  return (
    <div className={cn('cb-section', className)}>
      <h2 className="cb-eyebrow">{label}</h2>
      <span className="cb-section__line" aria-hidden="true" />
      {action}
    </div>
  )
}
