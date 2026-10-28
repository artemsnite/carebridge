import { useMutation } from '@tanstack/react-query'
import { createFileRoute, useParams } from '@tanstack/react-router'
import { format } from 'date-fns'
import { ru } from 'date-fns/locale'
import type { SosAlert } from '@/api/generated/model'
import { api } from '@/api/http-client'
import { readProblem } from '@/api/problem'
import { Button } from '@/components/core/button'
import { PageHeader } from '@/components/dashboard/page-header'

export const Route = createFileRoute('/circles/$circleId/today/')({
  component: TodayPage,
})

/** «Сегодня» — пока только шапка с датой; день по часам появится вместе с лекарствами и дневником. */
function TodayPage() {
  const { circleId } = useParams({ from: '/circles/$circleId' })
  const sos = useMutation({
    mutationFn: async ({ circleId: id }: { circleId: string }) => {
      const response = await api.post<SosAlert>(`/circles/${id}/sos`, undefined, {
        headers: { 'Idempotency-Key': crypto.randomUUID() },
      })
      return response.data
    },
  })
  // «четверг, 23 октября» → «Четверг, 23 октября»
  const date = format(new Date(), 'EEEE, d MMMM', { locale: ru })

  return (
    <>
      <PageHeader
        eyebrow="Круг заботы"
        title={date.charAt(0).toUpperCase() + date.slice(1)}
        actions={
          <Button variant="sos" loading={sos.isPending} onClick={() => sos.mutate({ circleId })}>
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
