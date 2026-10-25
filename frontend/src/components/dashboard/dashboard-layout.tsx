import type { ReactNode } from 'react'
import { Sidebar } from './sidebar'

/**
 * Семейное приложение на компьютере: слева панель разделов на бумаге страницы,
 * справа лист — на нём экран раздела. На листе поля шире, чем на телефоне.
 */
export function DashboardLayout({ children }: { children: ReactNode }) {
  return (
    <div className="grid h-dvh grid-cols-[248px_minmax(0,1fr)]">
      <Sidebar />
      <main className="flex min-h-0 min-w-0 flex-col overflow-y-auto bg-sheet [--gutter:32px] [--margin-col:104px]">
        {children}
      </main>
    </div>
  )
}
