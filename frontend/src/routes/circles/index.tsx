import { createFileRoute, redirect, useNavigate } from '@tanstack/react-router'
import { getListCirclesQueryOptions } from '@/api/generated'
import { useMe } from '@/api/me'
import { CircleStart } from '@/components/circles/circle-start'
import { readLastCircle } from '@/lib/last-circle'

/**
 * `/circles` ведёт в последний открытый круг или в первый. Если кругов нет — показывает
 * экран «Без круга»: создать свой или войти по приглашению (CIRCLE-01).
 */
export const Route = createFileRoute('/circles/')({
  staticData: { subScreen: true },
  beforeLoad: async ({ context }) => {
    const circles = await context.queryClient.ensureQueryData(getListCirclesQueryOptions())
    const last = readLastCircle()
    const target = circles.find((circle) => circle.id === last) ?? circles[0]

    if (target) {
      throw redirect({
        to: '/circles/$circleId/today',
        params: { circleId: target.id },
        replace: true,
      })
    }
  },
  component: CircleStartPage,
})

function CircleStartPage() {
  const me = useMe()
  const navigate = useNavigate()

  return (
    <CircleStart
      name={me.name}
      onCreate={() => navigate({ to: '/circles/new' })}
      onJoin={(token) => navigate({ to: '/invite/$token', params: { token } })}
    />
  )
}
