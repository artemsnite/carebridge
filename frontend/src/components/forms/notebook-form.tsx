import type { ComponentProps } from 'react'
import { cn } from '@/lib/utils'

export interface NotebookFormProps extends ComponentProps<'form'> {
  /** Колонки полей; 2 схлопываются в одну уже ~560px. По умолчанию 2 */
  columns?: 1 | 2
  /** Настоящая <form> — для отправки; по умолчанию div */
  as?: 'div' | 'form' | 'fieldset'
}

/**
 * Линованный лист для тетрадных форм: шаг 40px, розовое поле, одна пустая линейка внизу.
 * Для данных, которые вводят один раз и читают часто: подопечный, аккаунт, круг.
 * Показания (давление, сахар), диалоги и строки остаются с обычным полем в рамке.
 */
export function NotebookForm({ columns = 2, as = 'div', className, ...props }: NotebookFormProps) {
  // У всех вариантов `as` одни и те же нужные нам атрибуты; для типов достаточно form.
  const Comp = as as 'form'

  return <Comp className={cn('cb-nb', columns === 1 && 'cb-nb--1', className)} {...props} />
}
