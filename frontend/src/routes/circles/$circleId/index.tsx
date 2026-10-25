import { createFileRoute, redirect } from '@tanstack/react-router'

/** У каждого раздела свой адрес; голый адрес круга ведёт на «Сегодня». */
export const Route = createFileRoute('/circles/$circleId/')({
  beforeLoad: ({ params }) => {
    throw redirect({ to: '/circles/$circleId/today', params, replace: true })
  },
})
