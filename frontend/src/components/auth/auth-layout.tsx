import type { ReactNode } from 'react'
import { Logo } from '@/components/logo'
import { NotebookPage } from './notebook'

/**
 * Общий экран входа и регистрации: слева обещание продукта, справа лист тетради с формой.
 * На телефоне и планшете остаются знак и лист: обещание и сноска не помещаются над формой,
 * а в половине экрана шириной 768–1023 px после полей тетради на форму остаётся ~200 px —
 * заголовки («Регистрация», «Приглашение не действует») не влезают даже по слову.
 */
export function AuthLayout({ children }: { children: ReactNode }) {
  return (
    <div className="flex h-dvh w-full flex-col lg:grid lg:grid-cols-2">
      <aside className="flex flex-col px-5 pt-5.5 pb-2 md:px-10 lg:self-stretch lg:p-10">
        <Logo className="text-[22px] md:text-xl" />
        <div className="my-auto max-lg:hidden">
          <h1 className="max-w-[18ch] font-serif text-3xl leading-tight font-semibold tracking-tight text-ink">
            Таблетки, визиты, давление и дела&nbsp;— в одной тетради на всю семью.
          </h1>
          <p className="mt-6 max-w-[28ch] font-serif text-lg leading-(--type-lead-leading) text-ink-2">
            Отмечаете вы, видят все. Если приём пропущен&nbsp;— напомним маме и сообщим вам.
          </p>
        </div>

        <p className="text-sm text-ink-2 max-lg:hidden">
          CareBridge не медицинское изделие и не даёт советов по лечению.
        </p>
      </aside>
      <NotebookPage className="min-h-0 flex-1 lg:size-full">{children}</NotebookPage>
    </div>
  )
}
