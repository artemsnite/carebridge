import { Link } from '@tanstack/react-router'
import { useRef, useState } from 'react'
import type { Circle, Task } from '@/api/generated/model'
import { useMe } from '@/api/me'
import { readProblem } from '@/api/problem'
import { Button, Mark, Stamp } from '@/components/core'
import { Dialog } from '@/components/feedback'
import { checkPhoto } from '@/components/forms'
import { Camera01Icon } from '@/components/icons/bulk/camera-01'
import { firstName } from '@/lib/names'
import { cn } from '@/lib/utils'
import { CATEGORY_LABELS, describeDue, dueShort } from './labels'
import { type TaskActions, taskRights, useTaskActions } from './use-tasks'

/** Имя исполнителя для печати: «вы», «Олег» */
function whoName(task: Task, meId: string) {
  if (!task.assignee) return undefined
  return task.assignee.id === meId ? 'вы' : firstName(task.assignee.name)
}

/**
 * Дела строками тетради (TASK-01–03): срок на поле, на линии — что сделать и категория.
 * Открытая — «Возьму» одним нажатием; у исполнителя — «Выполнена» (с фото чека) и «Не смогу»;
 * взятая другим — печать «У Олега»; выполненная — печать «Сделано». Нажатие на название
 * открывает задачу.
 */
export function TaskList({
  circle,
  tasks,
  today,
  actions: shared,
}: {
  circle: Circle
  tasks: Task[]
  /** Сегодня у подопечного — для сроков */
  today: string
  /**
   * Общие действия, если на экране несколько списков: после «Возьму» с ответом 409 дело
   * переезжает в «В работе», и «Уже взял Олег» должно остаться у него и там
   */
  actions?: TaskActions
}) {
  const me = useMe()
  const rights = taskRights(circle, me.id)
  const own = useTaskActions(circle.id)
  const actions = shared ?? own
  const [completing, setCompleting] = useState<Task>()

  const failedFor = (
    mutation: { isError: boolean; variables?: unknown; error: unknown },
    id: string,
  ) => {
    const variables = mutation.variables as Task | { task: Task } | undefined
    const taskId = variables && ('task' in variables ? variables.task.id : variables.id)
    return mutation.isError && taskId === id ? readProblem(mutation.error).message : undefined
  }

  return (
    <div className="cb-list">
      {tasks.map((task) => {
        const due = task.status === 'DONE' ? undefined : describeDue(task.dueDate, today)
        const busyTake = actions.take.isPending && actions.take.variables?.id === task.id
        const busyRelease = actions.release.isPending && actions.release.variables?.id === task.id
        const error =
          failedFor(actions.take, task.id) ??
          failedFor(actions.release, task.id) ??
          failedFor(actions.complete, task.id)
        const who = whoName(task, me.id)

        return (
          <div
            key={task.id}
            id={`task-${task.id}`}
            className={cn(
              'cb-row',
              due?.overdue && task.status !== 'DONE' && 'cb-row--attention',
              task.status === 'DONE' && 'cb-row--later',
            )}
          >
            <div className="cb-row__gutter">
              <div className="cb-row__time text-base">
                {task.status === 'DONE' ? '✓' : (dueShort(task.dueDate, today) ?? '—')}
              </div>
              <div className="cb-row__when">{CATEGORY_LABELS[task.category].toLowerCase()}</div>
            </div>
            <div className="cb-row__body">
              <Link
                to="/circles/$circleId/tasks/$taskId"
                params={{ circleId: circle.id, taskId: task.id }}
                className="cb-row__title block text-ink no-underline hover:underline"
              >
                {task.title}
              </Link>
              {(task.description || due) && (
                <div className="cb-row__meta">
                  {[due && (due.overdue ? undefined : due.text), task.description]
                    .filter(Boolean)
                    .join(' · ')}
                </div>
              )}
              <div className="cb-row__status">
                {due?.overdue && <Mark>{due.text}</Mark>}
                {task.status === 'IN_PROGRESS' && who && (
                  <Stamp
                    tone="neutral"
                    meta={
                      task.assignedBy && task.assignedBy.id !== task.assignee?.id
                        ? `назначил(а) ${firstName(task.assignedBy.name)}`
                        : undefined
                    }
                  >
                    {who === 'вы' ? 'У вас' : `У ${genitiveName(who)}`}
                  </Stamp>
                )}
                {task.status === 'DONE' && <Stamp meta={who}>Сделано</Stamp>}
                {task.status === 'OPEN' && !rights.take(task) && <span>Ждёт, кто возьмёт</span>}
                {task.resultPhotoUrl && (
                  <a
                    href={task.resultPhotoUrl}
                    target="_blank"
                    rel="noreferrer"
                    className="font-semibold text-(--text-link) underline underline-offset-4"
                  >
                    Фото результата
                  </a>
                )}
              </div>
              {(rights.take(task) || rights.finish(task)) && (
                <div className="cb-row__actions">
                  {rights.take(task) && (
                    <Button loading={busyTake} onClick={() => actions.take.mutate(task)}>
                      Возьму
                    </Button>
                  )}
                  {rights.finish(task) && (
                    <>
                      <Button onClick={() => setCompleting(task)}>Выполнена</Button>
                      <Button
                        variant="quiet"
                        loading={busyRelease}
                        onClick={() => actions.release.mutate(task)}
                      >
                        Не смогу
                      </Button>
                    </>
                  )}
                </div>
              )}
              {error && (
                <p role="alert" className="mt-2 text-sm font-semibold text-clay">
                  {error}
                </p>
              )}
            </div>
          </div>
        )
      })}

      <CompleteDialog
        task={completing}
        pending={actions.complete.isPending}
        error={actions.complete.isError ? readProblem(actions.complete.error).message : undefined}
        onClose={() => {
          setCompleting(undefined)
          actions.complete.reset()
        }}
        onConfirm={(photo) =>
          completing &&
          actions.complete.mutate(
            { task: completing, photo },
            { onSuccess: () => setCompleting(undefined) },
          )
        }
      />
    </div>
  )
}

/** «У Олега», «У Нины», «У Анны» — родительный падеж имени для печати */
function genitiveName(name: string) {
  if (/[ая]$/.test(name))
    return `${name.slice(0, -1)}${/[гкхжчшщ]а$/.test(name) || name.endsWith('я') ? 'и' : 'ы'}`
  if (/[йь]$/.test(name)) return `${name.slice(0, -1)}я`
  if (/[бвгджзклмнпрстфхцчшщ]$/.test(name)) return `${name}а`
  return name
}

/** «Выполнена»: фото чека или результата по желанию (TASK-03) и подтверждение */
function CompleteDialog({
  task,
  pending,
  error,
  onClose,
  onConfirm,
}: {
  task?: Task
  pending: boolean
  error?: string
  onClose: () => void
  onConfirm: (photo?: File) => void
}) {
  const input = useRef<HTMLInputElement>(null)
  const [photo, setPhoto] = useState<File>()
  const [photoError, setPhotoError] = useState<string>()

  const close = () => {
    setPhoto(undefined)
    setPhotoError(undefined)
    onClose()
  }

  return (
    <Dialog
      open={task !== undefined}
      onClose={close}
      title={`«${task?.title ?? ''}» — выполнена?`}
      text="Можно приложить фото чека или результата — его увидят все в круге."
      actions={
        <>
          <Button block loading={pending} onClick={() => onConfirm(photo)}>
            {photo ? 'Выполнена, с фото' : 'Выполнена'}
          </Button>
          <Button variant="secondary" block onClick={close}>
            Отмена
          </Button>
          {error && (
            <p role="alert" className="text-sm font-semibold text-clay">
              {error}
            </p>
          )}
        </>
      }
    >
      <input
        ref={input}
        type="file"
        accept="image/jpeg,image/png"
        className="sr-only"
        aria-label="Фото чека или результата"
        onChange={(event) => {
          const file = event.target.files?.[0]
          if (!file) return
          const problem = checkPhoto(file)
          setPhotoError(problem)
          setPhoto(problem ? undefined : file)
        }}
      />
      <Button variant="secondary" icon={Camera01Icon} onClick={() => input.current?.click()}>
        {photo ? 'Другое фото' : 'Приложить фото'}
      </Button>
      {photo && <p className="mt-2 text-sm text-ink-2">{photo.name}</p>}
      {photoError && (
        <p role="alert" className="mt-2 text-sm font-semibold text-clay">
          {photoError}
        </p>
      )}
    </Dialog>
  )
}
