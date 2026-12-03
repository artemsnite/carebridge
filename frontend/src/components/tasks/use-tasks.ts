import { useMutation, useQueryClient } from '@tanstack/react-query'
import {
  completeTask,
  getGetTaskQueryKey,
  getListTasksQueryKey,
  releaseTask,
  takeTask,
  uploadTaskPhoto,
  useListTasks,
} from '@/api/generated'
import type { Circle, Task } from '@/api/generated/model'

/** «Дела» и блок на «Сегодня» опрашивают задачи раз в 30 с (ADR-005) */
export const TASKS_POLL_MS = 30_000

export function useCircleTasks(circleId: string) {
  return useListTasks(circleId, undefined, { query: { refetchInterval: TASKS_POLL_MS } })
}

export function useRefreshTasks(circleId: string) {
  const queryClient = useQueryClient()
  return () => queryClient.invalidateQueries({ queryKey: getListTasksQueryKey(circleId) })
}

/** Кто может что в делах — как в описании операций спеки (TASK-01–03) */
export function taskRights(circle: Circle, meId: string) {
  const member = circle.role !== 'RECIPIENT'
  const family = circle.role === 'OWNER' || circle.role === 'RELATIVE'
  return {
    /** Добавлять и брать дела: все, кроме подопечного */
    add: member,
    take: (task: Task) => member && task.status === 'OPEN',
    /** «Выполнена», «Не смогу» и фото — только исполнитель */
    finish: (task: Task) => task.status === 'IN_PROGRESS' && task.assignee?.id === meId,
    /** Название, срок, удаление — автор и владелец */
    edit: (task: Task) => task.createdBy.id === meId || circle.role === 'OWNER',
    /** Назначить исполнителя — автор, владелец и родственник */
    assign: (task: Task) => task.status !== 'DONE' && (family || task.createdBy.id === meId),
  }
}

/**
 * Действия со строкой задачи. «Возьму» — без гонки на сервере: если задачу уже взяли, ответ `409`
 * с тем, кто взял (`TaskTakenProblem`), — показываем «Уже взял Олег» и перечитываем список.
 */
export function useTaskActions(circleId: string) {
  const queryClient = useQueryClient()
  const key = getListTasksQueryKey(circleId)
  const store = (task: Task) => {
    queryClient.setQueryData<Task[]>(key, (list) =>
      list?.map((item) => (item.id === task.id ? task : item)),
    )
    queryClient.setQueryData(getGetTaskQueryKey(circleId, task.id), task)
    queryClient.invalidateQueries({ queryKey: key })
  }
  // при ошибке (409 «Уже взял Олег») перечитываем и список, и открытую задачу
  const reload = (_error: unknown, variables: Task | { task: Task }) => {
    const task = 'task' in variables ? variables.task : variables
    queryClient.invalidateQueries({ queryKey: key })
    queryClient.invalidateQueries({ queryKey: getGetTaskQueryKey(circleId, task.id) })
  }
  const settle = { onSuccess: store, onError: reload }

  const take = useMutation({ mutationFn: (task: Task) => takeTask(circleId, task.id), ...settle })
  const release = useMutation({
    mutationFn: (task: Task) => releaseTask(circleId, task.id),
    ...settle,
  })
  const complete = useMutation({
    mutationFn: async ({ task, photo }: { task: Task; photo?: File }) => {
      if (photo) await uploadTaskPhoto(circleId, task.id, { file: photo })
      return completeTask(circleId, task.id)
    },
    ...settle,
  })
  return { take, release, complete }
}

export type TaskActions = ReturnType<typeof useTaskActions>
