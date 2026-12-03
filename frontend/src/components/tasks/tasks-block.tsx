import { Link } from '@tanstack/react-router'
import type { Circle } from '@/api/generated/model'
import { buttonVariants } from '@/components/core'
import { LoadError, SkeletonList } from '@/components/feedback'
import { todayIn } from '@/components/meds/labels'
import { SectionRule } from '@/components/navigation'
import { TaskList } from './task-list'
import { useCircleTasks } from './use-tasks'

/** Сколько дел показывать на «Сегодня» — остальные в разделе «Дела» */
const LIMIT = 3

/**
 * «Дела» на «Сегодня» (TASK-01–03): ближайшие по сроку открытые и взятые — с «Возьму» и
 * «Выполнена» прямо здесь, как в макете.
 */
export function TasksBlock({ circle }: { circle: Circle }) {
  const tasks = useCircleTasks(circle.id)
  const active = (tasks.data ?? []).filter((task) => task.status !== 'DONE')

  return (
    <section aria-label="Дела">
      <SectionRule
        label={active.length > 0 ? `Дела · ${active.length}` : 'Дела'}
        action={
          <Link
            to="/circles/$circleId/tasks"
            params={{ circleId: circle.id }}
            className={buttonVariants({ variant: 'quiet', size: 'sm' })}
          >
            Все дела
          </Link>
        }
      />
      {tasks.isPending && <SkeletonList />}
      {tasks.isError && !tasks.data && (
        <LoadError onRetry={() => tasks.refetch()} retrying={tasks.isFetching} />
      )}
      {tasks.isSuccess && active.length === 0 && (
        <p className="m-0 px-(--gutter) pb-5 text-base text-ink-2">
          Открытых дел нет.{' '}
          {circle.role !== 'RECIPIENT' && (
            <Link
              to="/circles/$circleId/tasks/new"
              params={{ circleId: circle.id }}
              className="font-semibold text-(--text-link) underline underline-offset-4"
            >
              Добавить дело
            </Link>
          )}
        </p>
      )}
      {active.length > 0 && (
        <div className="pb-5">
          <TaskList
            circle={circle}
            tasks={active.slice(0, LIMIT)}
            today={todayIn(circle.timeZone)}
          />
        </div>
      )}
    </section>
  )
}
