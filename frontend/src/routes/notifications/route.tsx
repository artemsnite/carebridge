import { createFileRoute, Outlet } from '@tanstack/react-router'
import { requireSession } from '@/api/session'
import { DashboardLayout } from '@/components/dashboard/dashboard-layout'

/** Центр уведомлений — из всех кругов сразу, поэтому вне круга, но в той же раскладке */
export const Route = createFileRoute('/notifications')({
  beforeLoad: ({ context }) => requireSession(context.queryClient),
  staticData: { subScreen: true },
  component: () => (
    <DashboardLayout>
      <Outlet />
    </DashboardLayout>
  ),
})
