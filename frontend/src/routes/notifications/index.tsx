import { createFileRoute, useRouter } from '@tanstack/react-router'
import { NotificationCenter } from '@/components/notifications/notification-center'

export const Route = createFileRoute('/notifications/')({
  component: NotificationsPage,
})

function NotificationsPage() {
  const router = useRouter()
  return <NotificationCenter onBack={() => router.history.back()} />
}
