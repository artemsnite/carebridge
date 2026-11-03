import { createFileRoute } from '@tanstack/react-router'
import { CircleForm } from '@/components/circles/circle-form'
import { useCurrentCircle } from '@/components/circles/use-current-circle'

export const Route = createFileRoute('/circles/$circleId/settings/')({
  staticData: { subScreen: true },
  component: CircleSettingsPage,
})

/** Настройки круга: подопечный, участники и роли, выход из круга (US-04, US-06, CIRCLE-02, CIRCLE-03) */
function CircleSettingsPage() {
  const circle = useCurrentCircle()
  // key: при переходе в другой круг форма начинается с его данных, а не с черновика прошлого
  return <CircleForm key={circle.id} circle={circle} />
}
