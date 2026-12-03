import { createFileRoute, Link } from '@tanstack/react-router'
import { useListDuties } from '@/api/generated'
import { DutyForm } from '@/components/calendar/duty-form'
import { useCurrentCircle } from '@/components/circles/use-current-circle'
import { buttonVariants } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { EmptyState, LoadError, SkeletonList } from '@/components/feedback'
import { todayIn } from '@/components/meds/labels'

export const Route = createFileRoute('/circles/$circleId/calendar/duties/$dutyId/')({
  staticData: { subScreen: true },
  component: DutyPage,
})

/** Дежурство из списка круга: отдельного `GET` в спеке нет — правила дежурств короткие */
function DutyPage() {
  const circle = useCurrentCircle()
  const { dutyId } = Route.useParams()
  const duties = useListDuties(circle.id)
  const duty = duties.data?.find((item) => item.id === dutyId)

  if (duties.isPending) return <SkeletonList />
  if (duties.isError && !duties.data)
    return (
      <div className="pt-8">
        <LoadError onRetry={() => duties.refetch()} retrying={duties.isFetching} />
      </div>
    )
  if (!duty)
    return (
      <>
        <PageHeader eyebrow="Календарь" title="Дежурство не найдено" />
        <EmptyState
          title="Такого дежурства нет"
          text="Возможно, его уже удалили. Все дежурства — в календаре."
          action={
            <Link
              to="/circles/$circleId/calendar"
              params={{ circleId: circle.id }}
              search={{ view: 'duties' }}
              className={buttonVariants({ variant: 'secondary' })}
            >
              К дежурствам
            </Link>
          }
        />
      </>
    )
  return <DutyForm key={duty.id} circle={circle} duty={duty} date={todayIn(circle.timeZone)} />
}
