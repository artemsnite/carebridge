import { createFileRoute } from '@tanstack/react-router'
import { BlankPage } from '@/components/dashboard/blank-page'

export const Route = createFileRoute('/circles/$circleId/meds/')({
  component: MedsPage,
})
