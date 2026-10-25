import { createFileRoute } from '@tanstack/react-router'
import { BrandSection } from '@/components/design-system/brand-section'
import { ColorsSection } from '@/components/design-system/colors-section'
import { FormsSection } from '@/components/design-system/forms-section'

export const Route = createFileRoute('/design/')({
  component: DesignSystemPage,
})

/** Справочник дизайн-системы «Тетрадь»: разделы собраны из локальных токенов и компонентов. */
function DesignSystemPage() {
  return (
    <main className="mx-auto max-w-4xl pb-16">
      <header className="flex flex-col gap-0.5 px-(--gutter) pt-6 pb-4.5">
        <div className="cb-eyebrow">Дизайн-система</div>
        <h1 className="font-serif text-2xl leading-tight font-semibold tracking-[-0.015em]">
          CareBridge «Тетрадь»
        </h1>
      </header>
      <BrandSection />
      <ColorsSection />
      <FormsSection />
    </main>
  )
}
