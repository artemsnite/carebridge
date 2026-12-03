import { createFileRoute, Link } from '@tanstack/react-router'
import { useMe } from '@/api/me'
import { useCurrentCircle } from '@/components/circles/use-current-circle'
import { buttonVariants } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { EmptyState, LoadError, SkeletonList, StaleNotice } from '@/components/feedback'
import { PlusSignIcon } from '@/components/icons/bulk/plus-sign'
import { todayIn } from '@/components/meds/labels'
import { SectionRule } from '@/components/navigation'
import { TaskList } from '@/components/tasks/task-list'
import { taskRights, useCircleTasks, useTaskActions } from '@/components/tasks/use-tasks'
import { lowerFirst } from '@/lib/names'

export const Route = createFileRoute('/circles/$circleId/tasks/')({
  component: TasksPage,
})

/**
 * «Дела» (TASK-01–03): «Ждут исполнителя» — с «Возьму», «В работе» — у кого какое дело,
 * «Сделано» за 30 дней. Добавляют и берут дела все, кроме подопечного.
 */
function TasksPage() {
  const circle = useCurrentCircle()
  const me = useMe()
  const rights = taskRights(circle, me.id)
  const tasks = useCircleTasks(circle.id)
  const actions = useTaskActions(circle.id)
  const list = tasks.data ?? []
  const today = todayIn(circle.timeZone)
  const groups = [
    { key: 'open', label: 'Ждут исполнителя', items: list.filter((t) => t.status === 'OPEN') },
    {
      key: 'progress',
      label: 'В работе',
      items: list.filter((t) => t.status === 'IN_PROGRESS'),
    },
    { key: 'done', label: 'Сделано', items: list.filter((t) => t.status === 'DONE') },
  ]

  const add = (block = false) => (
    <Link
      to="/circles/$circleId/tasks/new"
      params={{ circleId: circle.id }}
      className={buttonVariants({ variant: block ? 'secondary' : 'primary', block })}
    >
      <PlusSignIcon size={20} className="cb-icon" />
      <span>Добавить дело</span>
    </Link>
  )

  return (
    <>
      <PageHeader
        eyebrow={circle.name}
        title="Дела"
        actions={
          rights.add && list.length > 0 ? <div className="max-md:hidden">{add()}</div> : undefined
        }
      />
      <StaleNotice query={tasks} />
      {tasks.isPending && <SkeletonList />}
      {tasks.isError && !tasks.data && (
        <LoadError onRetry={() => tasks.refetch()} retrying={tasks.isFetching} />
      )}
      {tasks.isSuccess && list.length === 0 && (
        <div className="pt-5">
          <EmptyState
            title="Дел пока нет"
            text={`Купить продукты, оплатить квартиру, забрать выписку — запишите, что нужно сделать для ${lowerFirst(circle.careRecipientName)}, и кто-нибудь из круга возьмёт.`}
            action={rights.add ? add() : undefined}
          />
        </div>
      )}
      {groups
        .filter((group) => group.items.length > 0)
        .map((group) => (
          <section key={group.key} aria-label={group.label}>
            <SectionRule label={`${group.label} · ${group.items.length}`} />
            <TaskList circle={circle} tasks={group.items} today={today} actions={actions} />
          </section>
        ))}
      {rights.add && list.length > 0 && (
        <div className="px-(--gutter) pt-6 md:hidden">{add(true)}</div>
      )}
      <div className="h-7" />
    </>
  )
}
