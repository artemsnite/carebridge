import { createFileRoute, redirect } from '@tanstack/react-router'
import { getListCirclesQueryOptions } from '@/api/generated'
import { readLastCircle } from '@/lib/last-circle'

/** `/circles` — без своего экрана: ведёт в последний открытый круг, в первый или к созданию круга. */
export const Route = createFileRoute('/circles/')({
  beforeLoad: async ({ context }) => {
    const circles = await context.queryClient.ensureQueryData(getListCirclesQueryOptions())
    const last = readLastCircle()
    const target = circles.find((circle) => circle.id === last) ?? circles[0]

    if (!target) {
      throw redirect({ to: '/circles/new', replace: true })
    }
    throw redirect({
      to: '/circles/$circleId/today',
      params: { circleId: target.id },
      replace: true,
    })
  },
})
