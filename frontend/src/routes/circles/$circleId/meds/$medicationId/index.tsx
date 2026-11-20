import { createFileRoute, Link, useRouter } from '@tanstack/react-router'
import { getGetMedicationQueryOptions, useGetMedicationSuspense } from '@/api/generated'
import { readProblem } from '@/api/problem'
import { useCurrentCircle } from '@/components/circles/use-current-circle'
import { buttonVariants } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { EmptyState, LoadError } from '@/components/feedback'
import { MedicationForm } from '@/components/meds/medication-form'

export const Route = createFileRoute('/circles/$circleId/meds/$medicationId/')({
  staticData: { subScreen: true },
  loader: ({ context, params }) =>
    context.queryClient.ensureQueryData(
      getGetMedicationQueryOptions(params.circleId, params.medicationId),
    ),
  component: MedicationPage,
  errorComponent: MedicationError,
})

/** Препарат: семья его меняет, сиделка и подопечный видят расписание и фото упаковки (MED-01–03) */
function MedicationPage() {
  const circle = useCurrentCircle()
  const { medicationId } = Route.useParams()
  const medication = useGetMedicationSuspense(circle.id, medicationId).data
  // key: после перехода к другому препарату форма начинается с его данных
  return <MedicationForm key={medication.id} circle={circle} medication={medication} />
}

/** Отменённый или чужой препарат сервер отдаёт `404` */
function MedicationError({ error }: { error: unknown }) {
  const router = useRouter()
  const { circleId } = Route.useParams()

  if (readProblem(error).status === 404) {
    return (
      <>
        <PageHeader eyebrow="Лекарства" title="Лекарство не найдено" />
        <EmptyState
          title="Такого лекарства нет"
          text="Возможно, его уже отменили. Действующие препараты — в разделе «Лекарства»."
          action={
            <Link
              to="/circles/$circleId/meds"
              params={{ circleId }}
              className={buttonVariants({ variant: 'secondary' })}
            >
              К лекарствам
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
