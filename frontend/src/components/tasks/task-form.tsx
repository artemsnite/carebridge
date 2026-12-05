import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from '@tanstack/react-router'
import { useEffect, useId, useState } from 'react'
import { useForm } from 'react-hook-form'
import { z } from 'zod'
import {
  assignTask,
  createTask,
  deleteTask,
  getGetTaskQueryKey,
  updateTask,
  useListCircleMembers,
} from '@/api/generated'
import type { Circle, Task, TaskRequest } from '@/api/generated/model'
import { TaskCategory } from '@/api/generated/model'
import { useMe } from '@/api/me'
import { readProblem } from '@/api/problem'
import { applyServerErrors } from '@/components/auth/server-errors'
import { Button } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { Dialog } from '@/components/feedback'
import { Input, NotebookField, NotebookForm } from '@/components/forms'
import { Delete02Icon } from '@/components/icons/bulk/delete-02'
import { todayIn } from '@/components/meds/labels'
import { SectionRule } from '@/components/navigation'
import { CATEGORY_LABELS } from './labels'
import { TaskList } from './task-list'
import { taskRights, useRefreshTasks } from './use-tasks'

/* Правила совпадают с TaskRequest из openapi.json */
const taskSchema = z.object({
  title: z.string().trim().min(1, 'что сделать').max(120, 'не длиннее 120 символов'),
  description: z.string().trim().max(2000, 'не длиннее 2000 символов'),
  category: z.enum(TaskCategory),
  dueDate: z.string(),
  /** Пусто — задача открыта, её берут «Беру на себя» */
  assigneeId: z.string(),
})

type TaskValues = z.infer<typeof taskSchema>

function fromTask(task?: Task): TaskValues {
  return {
    title: task?.title ?? '',
    description: task?.description ?? '',
    category: task?.category ?? 'SHOPPING',
    dueDate: task?.dueDate ?? '',
    assigneeId: task?.assignee?.id ?? '',
  }
}

function toTaskRequest(values: TaskValues): TaskRequest {
  return {
    title: values.title.trim(),
    description: values.description.trim() || undefined,
    category: values.category,
    dueDate: values.dueDate || undefined,
    assigneeId: values.assigneeId || undefined,
  }
}

/**
 * Задача (TASK-01–03): что сделать, категория, срок и исполнитель. Исполнителя можно назначить
 * сразу — тогда задача «В работе» и ему придёт уведомление, — или оставить пустым: её возьмут
 * «Возьму». У сохранённой задачи сверху — её строка с действиями, ниже — правка для автора и
 * владельца; исполнителя меняют автор, владелец и родственники.
 */
export function TaskForm({ circle, task }: { circle: Circle; task?: Task }) {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const formId = useId()
  const me = useMe()
  const refresh = useRefreshTasks(circle.id)
  const rights = taskRights(circle, me.id)
  const isNew = task === undefined
  const canEdit = isNew ? rights.add : rights.edit(task)
  const canAssign = isNew ? rights.add : rights.assign(task)
  const members = (useListCircleMembers(circle.id).data ?? []).filter(
    (member) => member.role !== 'RECIPIENT',
  )
  const [confirmDelete, setConfirmDelete] = useState(false)

  const {
    register,
    handleSubmit,
    watch,
    setError,
    reset,
    formState: { errors, isDirty, dirtyFields },
  } = useForm<TaskValues>({
    resolver: zodResolver(taskSchema),
    mode: 'onTouched',
    defaultValues: fromTask(task),
  })
  const title = watch('title').trim()

  // дело поменялось у других (взяли, назначили, опрос раз в 30 с) — нетронутая форма догоняет
  useEffect(() => {
    if (task && !isDirty) reset(fromTask(task))
  }, [task, isDirty, reset])

  const back = () => navigate({ to: '/circles/$circleId/tasks', params: { circleId: circle.id } })

  const save = useMutation({
    mutationFn: async (values: TaskValues) => {
      const body = toTaskRequest(values)
      if (!task) return createTask(circle.id, body)
      let saved = task
      // название и срок меняет автор; исполнителя — отдельной операцией (assignTask)
      if (
        canEdit &&
        (dirtyFields.title ||
          dirtyFields.description ||
          dirtyFields.category ||
          dirtyFields.dueDate)
      )
        saved = await updateTask(circle.id, task.id, body)
      if (canAssign && dirtyFields.assigneeId)
        saved = await assignTask(circle.id, task.id, { assigneeId: body.assigneeId })
      return saved
    },
    onSuccess: (saved) => {
      queryClient.setQueryData(getGetTaskQueryKey(circle.id, saved.id), saved)
      refresh()
      if (isNew) back()
      else reset(fromTask(saved))
    },
  })

  const remove = useMutation({
    mutationFn: () => deleteTask(circle.id, task?.id ?? ''),
    onSuccess: () => {
      refresh()
      back()
    },
  })

  const onSubmit = handleSubmit((values) =>
    save.mutate(values, {
      onError: (error) =>
        applyServerErrors(error, setError, ['title', 'description', 'dueDate', 'assigneeId']),
    }),
  )

  const editable = canEdit || canAssign

  return (
    <div className="flex flex-1 flex-col">
      <PageHeader
        eyebrow={isNew ? 'Новое дело' : CATEGORY_LABELS[task.category]}
        title={title || (isNew ? 'Добавить дело' : task.title)}
        onBack={back}
      />

      {task && <TaskList circle={circle} tasks={[task]} today={todayIn(circle.timeZone)} />}

      <SectionRule label={isNew ? 'Что сделать' : 'Подробности'} />
      <NotebookForm as="form" id={formId} onSubmit={onSubmit} noValidate>
        <NotebookField
          label="Что сделать"
          placeholder="Купить продукты"
          autoComplete="off"
          readOnly={!canEdit}
          error={errors.title?.message}
          {...register('title')}
        />
        <NotebookField id={`${formId}-category`} label="Категория">
          <select
            id={`${formId}-category`}
            className="cb-nb__input"
            disabled={!canEdit}
            {...register('category')}
          >
            {Object.entries(CATEGORY_LABELS).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
        </NotebookField>
        <NotebookField
          label="Подробности"
          hint="список, адрес, сумма"
          placeholder="Молоко, творог, хлеб, яблоки"
          autoComplete="off"
          wide
          readOnly={!canEdit}
          error={errors.description?.message}
          {...register('description')}
        />
        <NotebookField
          id={`${formId}-assignee`}
          label="Кто делает"
          hint={canAssign ? 'можно оставить пустым' : undefined}
          error={errors.assigneeId?.message}
        >
          <select
            id={`${formId}-assignee`}
            className="cb-nb__input"
            disabled={!canAssign || task?.status === 'DONE'}
            {...register('assigneeId')}
          >
            <option value="">Никто — возьмёт, кто сможет</option>
            {members.map((member) => (
              <option key={member.userId} value={member.userId}>
                {member.userId === me.id ? `${member.name} (вы)` : member.name}
              </option>
            ))}
          </select>
        </NotebookField>
      </NotebookForm>

      <div className="flex flex-col gap-4 px-(--gutter) pt-4 pb-6">
        <Input
          type="date"
          label="Срок"
          hint="можно не указывать"
          className="w-48"
          disabled={!canEdit}
          error={errors.dueDate?.message}
          {...register('dueDate')}
        />
        {isNew && (
          <p className="text-sm text-ink-2">
            Назначенному исполнителю придёт уведомление. Без исполнителя дело увидят все — первый,
            кто нажмёт «Возьму», станет исполнителем.
          </p>
        )}
        {!isNew && canEdit && (
          <div className="flex flex-col items-start gap-1 border-t border-rule pt-4">
            <Button variant="danger" icon={Delete02Icon} onClick={() => setConfirmDelete(true)}>
              Удалить дело
            </Button>
          </div>
        )}
        {!editable && (
          <p className="text-sm text-ink-2">
            {circle.role === 'RECIPIENT'
              ? 'Дела ведёт семья.'
              : 'Менять дело может тот, кто его добавил, или организатор.'}
          </p>
        )}
      </div>

      {editable && (
        <div className="sticky bottom-0 z-2 mt-auto flex flex-wrap items-center gap-3 border-t border-rule-strong bg-sheet px-(--gutter) py-3.5">
          <Button
            type="submit"
            form={formId}
            loading={save.isPending}
            disabled={!isNew && !isDirty}
          >
            {isNew ? 'Добавить дело' : 'Сохранить'}
          </Button>
          <Button variant="quiet" onClick={back}>
            {isNew ? 'Отмена' : 'К делам'}
          </Button>
          {(errors.root?.server || save.isError) && (
            <p role="alert" className="text-sm font-semibold text-clay">
              {errors.root?.server?.message ?? readProblem(save.error).message}
            </p>
          )}
        </div>
      )}

      <Dialog
        open={confirmDelete}
        onClose={() => setConfirmDelete(false)}
        title={`Удалить «${task?.title ?? 'дело'}»?`}
        text="Дело пропадёт у всех в круге."
        actions={
          <>
            <Button
              variant="danger"
              block
              loading={remove.isPending}
              onClick={() => remove.mutate()}
            >
              Да, удалить
            </Button>
            <Button variant="secondary" block onClick={() => setConfirmDelete(false)}>
              Нет, оставить
            </Button>
            {remove.isError && (
              <p role="alert" className="text-sm font-semibold text-clay">
                {readProblem(remove.error).message}
              </p>
            )}
          </>
        }
      />
    </div>
  )
}
