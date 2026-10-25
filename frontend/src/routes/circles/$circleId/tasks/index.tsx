import { createFileRoute } from '@tanstack/react-router'
import { BlankPage } from '@/components/dashboard/blank-page'

export const Route = createFileRoute('/circles/$circleId/tasks/')({
  component: TasksPage,
})

/** Раздел появится в следующих спринтах */
function TasksPage() {
  return <BlankPage title="Дела" />
}
