import { createFileRoute, Outlet } from '@tanstack/react-router'
import { requireSession } from '@/api/session'
import { DashboardLayout } from '@/components/dashboard/dashboard-layout'

/** Всё семейное приложение — за входом и в одной раскладке с боковой панелью. */
export const Route = createFileRoute('/circles')({
  beforeLoad: ({ context }) => requireSession(context.queryClient),
  component: CirclesLayout,
})

function CirclesLayout() {
  return (
    <DashboardLayout>
      <Outlet />
    </DashboardLayout>
  )
}
