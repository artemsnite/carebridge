import type { ReactNode } from 'react'
import { Logo } from '@/components/logo'
import { NotebookPage } from './notebook'

/**
 * Общий экран входа и регистрации: слева обещание продукта, справа лист тетради с формой.
 * На телефоне остаются знак и лист: обещание и сноска не помещаются над формой.
 */
export function AuthLayout({ children }: { children: ReactNode }) {
  return (
    <div className="flex h-dvh w-full flex-col md:grid md:grid-cols-2">
      <aside className="flex flex-col px-5 pt-5.5 pb-2 md:self-stretch md:p-10">
        <Logo className="text-[22px] md:text-xl" />
        <div className="my-auto max-md:hidden">
          <h1 className="max-w-[18ch] font-serif text-3xl leading-tight font-semibold tracking-tight text-ink">
            Таблетки, визиты, давление и дела&nbsp;— в одной тетради на всю семью.
          </h1>
          <p className="mt-6 max-w-[28ch] font-serif text-lg leading-(--type-lead-leading) text-ink-2">
            Отмечаете вы, видят все. Если приём пропущен&nbsp;— напомним маме и сообщим вам.
          </p>
        </div>

        <p className="text-sm text-ink-2 max-md:hidden">
          CareBridge не медицинское изделие и не даёт советов по лечению.
        </p>
      </aside>
      <NotebookPage className="min-h-0 flex-1 md:size-full">{children}</NotebookPage>
    </div>
  )
}
