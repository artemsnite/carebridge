import type { ReactNode } from 'react'

/** Шапка экрана — типографская, не полоса: подпись сверху, заголовок с засечками, действия справа. */
export function PageHeader({
  eyebrow,
  title,
  actions,
}: {
  eyebrow: string
  title: string
  actions?: ReactNode
}) {
  return (
    <header className="flex items-end justify-between gap-6 px-(--gutter) pt-8 pb-5">
      <div className="flex flex-col gap-0.5">
        <span className="cb-eyebrow">{eyebrow}</span>
        <h1 className="font-serif text-(length:--type-page-title-size) leading-(--type-page-title-leading) font-semibold tracking-(--tracking-tight) text-ink">
          {title}
        </h1>
      </div>
      {actions && <div className="flex items-center gap-3">{actions}</div>}
    </header>
  )
}
