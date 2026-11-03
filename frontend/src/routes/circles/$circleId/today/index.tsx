import { createFileRoute } from '@tanstack/react-router'
import { format } from 'date-fns'
import { ru } from 'date-fns/locale'
import { useCurrentCircle } from '@/components/circles/use-current-circle'
import { PageHeader } from '@/components/dashboard/page-header'
import { RaiseSos } from '@/components/sos/raise-sos'

export const Route = createFileRoute('/circles/$circleId/today/')({
  component: TodayPage,
})

/** «Сегодня» — пока шапка с датой и SOS; день по часам появится вместе с лекарствами и дневником. */
function TodayPage() {
  const circle = useCurrentCircle()
  // «четверг, 23 октября» → «Четверг, 23 октября»
  const date = format(new Date(), 'EEEE, d MMMM', { locale: ru })

  return (
    <>
      <PageHeader eyebrow={circle.name} title={date.charAt(0).toUpperCase() + date.slice(1)} />
      <RaiseSos circleId={circle.id} />
    </>
  )
}
