import type { ReactNode } from 'react'
import { ArrowLeft02SharpIcon } from '@/components/icons/bulk/arrow-left-02-sharp'
import { cn } from '@/lib/utils'

/**
 * Шапка экрана — типографская, не полоса: подпись сверху, заголовок с засечками, действия.
 * На компьютере действия справа от заголовка, на телефоне — в одной строке с подписью над ним.
 * `onBack` — кнопка «Назад» для вложенных экранов на телефоне; на компьютере есть боковая панель.
 */
export function PageHeader({
  eyebrow,
  title,
  actions,
  onBack,
}: {
  eyebrow: string
  title: string
  actions?: ReactNode
  onBack?: () => void
}) {
  return (
    <header className="grid grid-cols-[minmax(0,1fr)_auto] gap-x-2 px-(--gutter) pt-1 pb-4.5 md:gap-x-6 md:pt-8 md:pb-5">
      {onBack && (
        <button
          type="button"
          onClick={onBack}
          className="col-span-2 -ml-3 inline-flex min-h-(--touch-min) items-center gap-1.5 justify-self-start rounded-sm pr-3 pl-2 text-base font-semibold text-ink hover:bg-band md:hidden"
        >
          <ArrowLeft02SharpIcon size={24} className="cb-icon" />
          Назад
        </button>
      )}
      {/* Без «Назад» строка с подписью — верхняя строка шапки: её высота как у кнопок действий */}
      <span
        className={cn('cb-eyebrow flex items-center', !onBack && 'min-h-(--touch-min) md:min-h-0')}
      >
        {eyebrow}
      </span>
      {actions && (
        <div className="-mr-3 flex items-center gap-3 md:row-span-2 md:mr-0 md:self-end">
          {actions}
        </div>
      )}
      <h1 className="col-span-2 font-serif text-(length:--type-page-title-size) leading-(--type-page-title-leading) font-semibold tracking-(--tracking-tight) text-ink md:col-span-1 md:col-start-1 md:mt-0.5">
        {title}
      </h1>
    </header>
  )
}
