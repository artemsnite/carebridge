import { createFileRoute, Outlet } from '@tanstack/react-router'
import { requireSession } from '@/api/session'
import { DashboardLayout } from '@/components/dashboard/dashboard-layout'

/** Профиль — вне круга, но в той же раскладке: боковая панель остаётся под рукой */
export const Route = createFileRoute('/profile')({
  beforeLoad: ({ context }) => requireSession(context.queryClient),
  staticData: { subScreen: true },
  component: () => (
    <DashboardLayout>
      <Outlet />
    </DashboardLayout>
  ),
})
