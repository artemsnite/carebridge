import { createFileRoute } from '@tanstack/react-router'
import { BlankPage } from '@/components/dashboard/blank-page'

export const Route = createFileRoute('/circles/$circleId/calendar/')({
  component: CalendarPage,
})

/** Раздел появится в следующих спринтах */
function CalendarPage() {
  return <BlankPage title="Календарь" />
}
