import { createFileRoute } from '@tanstack/react-router'
import { useCurrentCircle } from '@/components/circles/use-current-circle'
import { TaskForm } from '@/components/tasks/task-form'

export const Route = createFileRoute('/circles/$circleId/tasks/new/')({
  staticData: { subScreen: true },
  component: NewTaskPage,
})

/** Новое дело (TASK-01): с исполнителем или открытое для «Возьму» */
function NewTaskPage() {
  const circle = useCurrentCircle()
  return <TaskForm circle={circle} />
}
