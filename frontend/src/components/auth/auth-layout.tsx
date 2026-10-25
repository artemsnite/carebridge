import type { ReactNode } from 'react'
import { Logo } from '@/components/logo'
import { NotebookPage } from './notebook'

/** Общий экран входа и регистрации: слева обещание продукта, справа лист тетради с формой. */
export function AuthLayout({ children }: { children: ReactNode }) {
  return (
    <div className="grid grid-cols-2 w-full h-dvh justify-center items-center">
      <aside className="flex flex-col self-stretch p-10">
        <Logo className="text-xl" />
        <div className="my-auto">
          <h1 className="max-w-[18ch] font-serif text-3xl leading-tight font-semibold tracking-tight text-ink">
            Таблетки, визиты, давление и дела&nbsp;— в одной тетради на всю семью.
          </h1>
          <p className="mt-6 max-w-[28ch] font-serif text-lg leading-(--type-lead-leading) text-ink-2">
            Отмечаете вы, видят все. Если приём пропущен&nbsp;— напомним маме и сообщим вам.
          </p>
        </div>

        <p className="text-sm text-ink-2">
          CareBridge не медицинское изделие и не даёт советов по лечению.
        </p>
      </aside>
      <NotebookPage className="size-full">{children}</NotebookPage>
    </div>
  )
}
