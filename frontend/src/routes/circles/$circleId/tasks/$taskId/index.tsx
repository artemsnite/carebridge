import { createFileRoute, Link, useRouter } from '@tanstack/react-router'
import { getGetTaskQueryOptions, useGetTaskSuspense } from '@/api/generated'
import { readProblem } from '@/api/problem'
import { useCurrentCircle } from '@/components/circles/use-current-circle'
import { buttonVariants } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { EmptyState, LoadError } from '@/components/feedback'
import { TaskForm } from '@/components/tasks/task-form'

export const Route = createFileRoute('/circles/$circleId/tasks/$taskId/')({
  staticData: { subScreen: true },
  loader: ({ context, params }) =>
    context.queryClient.ensureQueryData(getGetTaskQueryOptions(params.circleId, params.taskId)),
  component: TaskPage,
  errorComponent: TaskError,
})

/** Дело: действия исполнителя сверху, правка — автору и владельцу, исполнитель — и родственникам */
function TaskPage() {
  const circle = useCurrentCircle()
  const { taskId } = Route.useParams()
  const task = useGetTaskSuspense(circle.id, taskId).data
  // key: после «Возьму» или смены исполнителя форма начинается с новых данных
  return (
    <TaskForm
      key={`${task.id}-${task.status}-${task.assignee?.id ?? ''}`}
      circle={circle}
      task={task}
    />
  )
}

function TaskError({ error }: { error: unknown }) {
  const router = useRouter()
  const { circleId } = Route.useParams()

  if (readProblem(error).status === 404) {
    return (
      <>
        <PageHeader eyebrow="Дела" title="Дело не найдено" />
        <EmptyState
          title="Такого дела нет"
          text="Возможно, его уже удалили. Все дела — в разделе «Дела»."
          action={
            <Link
              to="/circles/$circleId/tasks"
              params={{ circleId }}
              className={buttonVariants({ variant: 'secondary' })}
            >
              К делам
            </Link>
          }
        />
      </>
    )
  }
  return (
    <div className="pt-8">
      <LoadError onRetry={() => router.invalidate()} />
    </div>
  )
}
