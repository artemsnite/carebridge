import { createFileRoute } from '@tanstack/react-router'
import { EventForm } from '@/components/calendar/event-form'
import { useCurrentCircle } from '@/components/circles/use-current-circle'
import { todayIn } from '@/components/meds/labels'
import { dateParam } from '@/lib/search'

const searchSchema = (search: Record<string, unknown>): { date?: string } => ({
  date: dateParam(search.date),
})

export const Route = createFileRoute('/circles/$circleId/calendar/new/')({
  staticData: { subScreen: true },
  validateSearch: searchSchema,
  component: NewEventPage,
})

/** Новое событие (CAL-01, CAL-02) на день, с которого открыли форму. Подопечный видит форму только для чтения. */
function NewEventPage() {
  const circle = useCurrentCircle()
  const date = Route.useSearch().date ?? todayIn(circle.timeZone)
  return <EventForm circle={circle} date={date} />
}
