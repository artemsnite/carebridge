import { createFileRoute } from '@tanstack/react-router'
import { z } from 'zod'
import { EventForm } from '@/components/calendar/event-form'
import { useCurrentCircle } from '@/components/circles/use-current-circle'
import { todayIn } from '@/components/meds/labels'

const searchSchema = z.object({
  date: z
    .string()
    .regex(/^\d{4}-\d{2}-\d{2}$/)
    .optional()
    .catch(undefined),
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
