import { createFileRoute } from '@tanstack/react-router'
import { getGetMedicalCardQueryOptions, useGetMedicalCardSuspense } from '@/api/generated'
import { CircleForm } from '@/components/circles/circle-form'
import { useCurrentCircle } from '@/components/circles/use-current-circle'

export const Route = createFileRoute('/circles/$circleId/settings/')({
  staticData: { subScreen: true },
  // Медкарточка нужна форме сразу: её поля — часть общего «Сохранить»
  loader: ({ context, params }) =>
    context.queryClient.ensureQueryData(getGetMedicalCardQueryOptions(params.circleId)),
  component: CircleSettingsPage,
})

/**
 * Настройки круга: подопечный, медкарточка, контакты, участники и роли, выход из круга
 * (US-04, US-06, CIRCLE-02, CIRCLE-03, PROFILE-01–03)
 */
function CircleSettingsPage() {
  const circle = useCurrentCircle()
  const medicalCard = useGetMedicalCardSuspense(circle.id).data
  // key: при переходе в другой круг форма начинается с его данных, а не с черновика прошлого
  return <CircleForm key={circle.id} circle={circle} medicalCard={medicalCard} />
}
