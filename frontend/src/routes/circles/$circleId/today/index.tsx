import { createFileRoute, useParams } from '@tanstack/react-router'
import { format } from 'date-fns'
import { ru } from 'date-fns/locale'
import { useCreateSosAlert } from '@/api/generated'
import { readProblem } from '@/api/problem'
import { Button } from '@/components/core/button'
import { PageHeader } from '@/components/dashboard/page-header'

export const Route = createFileRoute('/circles/$circleId/today/')({
  component: TodayPage,
})

/** «Сегодня» — пока только шапка с датой; день по часам появится вместе с лекарствами и дневником. */
function TodayPage() {
  const { circleId } = useParams({ from: '/circles/$circleId' })
  const sos = useCreateSosAlert()
  // «четверг, 23 октября» → «Четверг, 23 октября»
  const date = format(new Date(), 'EEEE, d MMMM', { locale: ru })

  return (
    <>
      <PageHeader
        eyebrow="Круг заботы"
        title={date.charAt(0).toUpperCase() + date.slice(1)}
        actions={
          <Button
            variant="sos"
            loading={sos.isPending}
            onClick={() =>
              // новый ключ на каждое нажатие: повтор этого же запроса не создаст вторую тревогу
              sos.mutate({ circleId, headers: { 'Idempotency-Key': crypto.randomUUID() } })
            }
          >
            SOS
          </Button>
        }
      />
      {sos.isSuccess && (
        <p role="status" className="px-(--gutter) text-sm font-semibold text-clay">
          Тревога отправлена.
        </p>
      )}
      {sos.isError && (
        <p role="alert" className="px-(--gutter) text-sm font-semibold text-clay">
          {readProblem(sos.error).message}
        </p>
      )}
    </>
  )
}
