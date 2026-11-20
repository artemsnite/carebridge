import { useMatches } from '@tanstack/react-router'
import type { ReactNode } from 'react'
import { VerifyEmailNotice } from '@/components/auth/verify-email-notice'
import { Notice } from '@/components/feedback'
import { useWaitingCount } from '@/components/meds/intakes'
import { TabBar } from '@/components/navigation'
import { NotificationBell } from '@/components/notifications/notification-bell'
import { AlarmLayer } from '@/components/sos/alarm-layer'
import { useOnline } from '@/lib/use-online'
import { AccountMenu } from './account-menu'
import { CircleSwitcher } from './circle-switcher'
import { SECTIONS } from './sections'
import { Sidebar } from './sidebar'
import { useNavCircle } from './use-nav-circle'

declare module '@tanstack/react-router' {
  interface StaticDataRouteOption {
    /**
     * Вложенный экран (настройки круга, новый круг, «Без круга»): на телефоне без панели вкладок
     * и верхней строки, со своей кнопкой «Назад» в шапке — как в макете «Family app».
     */
    subScreen?: boolean
  }
}

/**
 * Семейное приложение. На компьютере (от 768 px): слева панель разделов на бумаге страницы,
 * справа лист с экраном раздела. На телефоне (COMP-02): сверху круг и аккаунт, внизу вкладки
 * разделов; поля уже, колонка времени у́же.
 */
export function DashboardLayout({ children }: { children: ReactNode }) {
  const subScreen = useMatches({ select: (matches) => matches.some((m) => m.staticData.subScreen) })
  const { circles, circleId, current } = useNavCircle()
  const online = useOnline()
  // жёлтый счётчик у «Лекарств» — сколько приёмов ждёт отметки (MED-04)
  const waiting = useWaitingCount(circleId)

  return (
    <div className="flex h-dvh flex-col md:grid md:grid-cols-[248px_minmax(0,1fr)]">
      <Sidebar className="max-md:hidden" />

      <main className="flex min-h-0 min-w-0 flex-1 flex-col overflow-y-auto bg-sheet [--gutter:20px] [--margin-col:88px] md:[--gutter:32px] md:[--margin-col:104px]">
        {!subScreen && (
          <div className="flex items-center gap-1 border-b border-rule py-1 pr-1 pl-1.5 md:hidden">
            <CircleSwitcher current={current} circles={circles} className="min-w-0 flex-1" />
            <NotificationBell />
            <AccountMenu />
          </div>
        )}
        {/* тревога — поверх всех экранов круга, пока её не закроют (SOS-05) */}
        {current && <AlarmLayer circle={current} />}
        {!online && (
          <Notice
            tone="offline"
            text="Показаны последние загруженные данные. Изменения не сохранятся, пока нет интернета"
            className="sticky top-0 z-(--z-nav)"
          />
        )}
        <VerifyEmailNotice />
        {children}
      </main>

      {!subScreen && circleId && (
        <TabBar
          className="md:hidden"
          items={SECTIONS.map(({ to, label, icon }) => ({
            to,
            label,
            icon,
            params: { circleId },
            count: to === '/circles/$circleId/meds' ? waiting : undefined,
          }))}
        />
      )}
    </div>
  )
}
