import { createFileRoute, Link, useRouter } from '@tanstack/react-router'
import { getGetEventQueryOptions, useGetEventSuspense } from '@/api/generated'
import { readProblem } from '@/api/problem'
import { EventForm } from '@/components/calendar/event-form'
import { useCurrentCircle } from '@/components/circles/use-current-circle'
import { buttonVariants } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { EmptyState, LoadError } from '@/components/feedback'

export const Route = createFileRoute('/circles/$circleId/calendar/$eventId/')({
  staticData: { subScreen: true },
  loader: ({ context, params }) =>
    context.queryClient.ensureQueryData(getGetEventQueryOptions(params.circleId, params.eventId)),
  component: EventPage,
  errorComponent: EventError,
})

/** Событие или серия повторений: правят семья и тот, кто добавил; остальные смотрят */
function EventPage() {
  const circle = useCurrentCircle()
  const { eventId } = Route.useParams()
  const event = useGetEventSuspense(circle.id, eventId).data
  return <EventForm key={event.id} circle={circle} event={event} date={event.date} />
}

/** Удалённое или чужое событие сервер отдаёт `404` */
function EventError({ error }: { error: unknown }) {
  const router = useRouter()
  const { circleId } = Route.useParams()

  if (readProblem(error).status === 404) {
    return (
      <>
        <PageHeader eyebrow="Календарь" title="Событие не найдено" />
        <EmptyState
          title="Такого события нет"
          text="Возможно, его уже удалили. Всё запланированное — в календаре."
          action={
            <Link
              to="/circles/$circleId/calendar"
              params={{ circleId }}
              className={buttonVariants({ variant: 'secondary' })}
            >
              К календарю
            </Link>
          }
        />
      </>
    )
  }
  return (
    <div className="pt-8">
      <LoadError onRetry={() => router.invalidate()} />
    </div>
  )
}
