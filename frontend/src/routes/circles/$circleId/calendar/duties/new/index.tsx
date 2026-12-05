import { createFileRoute } from '@tanstack/react-router'
import { DutyForm } from '@/components/calendar/duty-form'
import { useCurrentCircle } from '@/components/circles/use-current-circle'
import { todayIn } from '@/components/meds/labels'

export const Route = createFileRoute('/circles/$circleId/calendar/duties/new/')({
  staticData: { subScreen: true },
  component: NewDutyPage,
})

/** Новое дежурство (CAL-03): семья — любому участнику, сиделка — себе */
function NewDutyPage() {
  const circle = useCurrentCircle()
  return <DutyForm circle={circle} date={todayIn(circle.timeZone)} />
}
