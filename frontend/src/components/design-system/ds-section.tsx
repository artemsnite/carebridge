import type { ReactNode } from 'react'
import { cn } from '@/lib/utils'

/** Раздел справочника: подпись с заглавной и линия до края — как SectionRule, без карточек-обёрток. */
export function DsSection({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section className="mt-(--section-gap)">
      <div className="flex min-h-touch items-center gap-3 px-(--gutter)">
        <h2 className="text-lg font-semibold text-ink">{title}</h2>
        <span className="h-px flex-1 bg-rule-strong" aria-hidden="true" />
      </div>
      <div className="flex flex-col gap-8 px-(--gutter) pt-4">{children}</div>
    </section>
  )
}

/** Одна карточка раздела: название, пояснение и образец. */
export function DsCard({
  name,
  note,
  className,
  children,
}: {
  name: string
  note: string
  className?: string
  children: ReactNode
}) {
  return (
    <article className={cn('flex flex-col gap-3', className)}>
      <header>
        <h3 className="font-serif text-xl font-semibold leading-tight">{name}</h3>
        <p className="mt-1 max-w-[60ch] text-sm text-ink-2">{note}</p>
      </header>
      {children}
    </article>
  )
}
