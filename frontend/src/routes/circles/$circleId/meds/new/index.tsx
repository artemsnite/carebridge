import { createFileRoute, Link } from '@tanstack/react-router'
import { useCurrentCircle } from '@/components/circles/use-current-circle'
import { buttonVariants } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { EmptyState } from '@/components/feedback'
import { MedicationForm } from '@/components/meds/medication-form'

export const Route = createFileRoute('/circles/$circleId/meds/new/')({
  staticData: { subScreen: true },
  component: NewMedicationPage,
})

/** Новый препарат с расписанием (MED-01, MED-02). Сиделка и подопечный сюда попадают только по ссылке. */
function NewMedicationPage() {
  const circle = useCurrentCircle()
  if (circle.role === 'OWNER' || circle.role === 'RELATIVE')
    return <MedicationForm circle={circle} />

  return (
    <>
      <PageHeader eyebrow={circle.name} title="Добавить лекарство" />
      <EmptyState
        title="Лекарства добавляет семья"
        text="Добавлять и менять препараты могут организатор и родственники. Расписание — в разделе «Лекарства»."
        action={
          <Link
            to="/circles/$circleId/meds"
            params={{ circleId: circle.id }}
            className={buttonVariants({ variant: 'secondary' })}
          >
            К лекарствам
          </Link>
        }
      />
    </>
  )
}
