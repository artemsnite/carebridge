import { HttpResponse, http } from 'msw'
import type { AssignTaskRequest, Task, TaskRequest, UserRef } from '@/api/generated/model'
import { circleFor, me, membersFor, created as newCircles } from './circles'
import { addDays, localDate } from './time'

/**
 * Дела с памятью для dev-моков (TASK-01–03). «Поменять лампочку» в списке открыта, но на «сервере»
 * её только что взял Олег: «Возьму» получит `409` «Уже взял Олег» — так на моках виден случай
 * одновременного нажатия из сценария защиты.
 */
const tasks = new Map<string, Task[]>()
/** Задачи, которые «на сервере» уже взяли, а список ещё не перечитали */
const takenElsewhere = new Map<string, UserRef>()

function people(circleId: string) {
  const members = membersFor(circleId)
  const ref = (role: string): UserRef => {
    const member = members.find((item) => item.role === role)
    return { id: member?.userId ?? me.id, name: member?.name ?? me.name }
  }
  return { anna: { id: me.id, name: me.name }, oleg: ref('RELATIVE'), nina: ref('CAREGIVER') }
}

export function tasksFor(circleId: string): Task[] {
  let list = tasks.get(circleId)
  // новый круг из мастера (ONB-01) — пустой
  if (!list && newCircles.has(circleId)) return []
  if (!list) {
    const { anna, oleg, nina } = people(circleId)
    const today = localDate(circleFor(circleId).timeZone)
    const prefix = circleId.slice(0, 8)
    const id = (n: number) => `${prefix}-0007-4000-8000-${String(n).padStart(12, '0')}`
    const created = (days: number) => new Date(Date.now() - days * 86_400_000).toISOString()
    list = [
      {
        id: id(1),
        title: 'Купить продукты',
        description: 'Молоко, творог, хлеб, яблоки',
        category: 'SHOPPING',
        dueDate: addDays(today, 2),
        status: 'OPEN',
        createdBy: anna,
        createdAt: created(1),
      },
      {
        id: id(2),
        title: 'Оплатить ЖКХ',
        category: 'PAYMENT',
        dueDate: addDays(today, 7),
        status: 'IN_PROGRESS',
        assignee: oleg,
        assignedBy: anna,
        takenAt: created(1),
        createdBy: anna,
        createdAt: created(2),
      },
      {
        id: id(3),
        title: 'Поменять лампочку в коридоре',
        category: 'REPAIR',
        status: 'OPEN',
        createdBy: nina,
        createdAt: created(0.2),
      },
      {
        id: id(4),
        title: 'Забрать выписку из поликлиники',
        category: 'DOCUMENTS',
        dueDate: addDays(today, 1),
        status: 'IN_PROGRESS',
        assignee: anna,
        assignedBy: anna,
        takenAt: created(0.5),
        createdBy: oleg,
        createdAt: created(3),
      },
      {
        id: id(5),
        title: 'Записать к кардиологу',
        category: 'MEDICAL',
        status: 'DONE',
        assignee: nina,
        assignedBy: nina,
        takenAt: created(3),
        completedAt: created(2),
        createdBy: anna,
        createdAt: created(4),
      },
    ]
    tasks.set(circleId, list)
    takenElsewhere.set(id(3), oleg)
  }
  return list
}

function save(circleId: string, task: Task) {
  tasks.set(
    circleId,
    tasksFor(circleId).map((item) => (item.id === task.id ? task : item)),
  )
  return HttpResponse.json(task)
}

function find(circleId: string, taskId: unknown) {
  return tasksFor(circleId).find((task) => task.id === taskId)
}

const notFound = () =>
  HttpResponse.json({ title: 'Задача не найдена', status: 404 }, { status: 404 })
const conflict = (detail: string, assignee?: UserRef) =>
  HttpResponse.json(
    {
      type: 'https://carebridge.ru/problems/task-taken',
      title: 'Задачу уже взяли',
      status: 409,
      detail,
      assignee,
    },
    { status: 409 },
  )
const forbidden = (detail: string) =>
  HttpResponse.json({ title: 'Нет доступа', status: 403, detail }, { status: 403 })

function refFor(circleId: string, userId: string | undefined): UserRef | undefined {
  const member = membersFor(circleId).find((item) => item.userId === userId)
  return member ? { id: member.userId, name: member.name } : undefined
}

/** Открытые и в работе — по сроку (без срока — в конце), затем выполненные, сначала новые */
function ordered(list: Task[]) {
  const active = list
    .filter((task) => task.status !== 'DONE')
    .sort((a, b) => (a.dueDate ?? '9999').localeCompare(b.dueDate ?? '9999'))
  const done = list
    .filter((task) => task.status === 'DONE')
    .sort((a, b) => (b.completedAt ?? '').localeCompare(a.completedAt ?? ''))
  return [...active, ...done]
}

const path = '/api/v1/circles/:circleId/tasks'

export const taskHandlers = [
  http.get(path, ({ params, request }) => {
    const status = new URL(request.url).searchParams.get('status')
    const list = ordered(tasksFor(String(params.circleId)))
    return HttpResponse.json(status ? list.filter((task) => task.status === status) : list)
  }),
  http.post(path, async ({ params, request }) => {
    const circleId = String(params.circleId)
    const body = (await request.json()) as TaskRequest
    const assignee = refFor(circleId, body.assigneeId)
    const now = new Date().toISOString()
    const task: Task = {
      id: crypto.randomUUID(),
      title: body.title.trim(),
      description: body.description?.trim() || undefined,
      category: body.category,
      dueDate: body.dueDate,
      status: assignee ? 'IN_PROGRESS' : 'OPEN',
      assignee,
      assignedBy: assignee ? { id: me.id, name: me.name } : undefined,
      takenAt: assignee ? now : undefined,
      createdBy: { id: me.id, name: me.name },
      createdAt: now,
    }
    tasks.set(circleId, [...tasksFor(circleId), task])
    return HttpResponse.json(task, { status: 201 })
  }),
  http.get(`${path}/:taskId`, ({ params }) => {
    const task = find(String(params.circleId), params.taskId)
    return task ? HttpResponse.json(task) : notFound()
  }),
  http.put(`${path}/:taskId`, async ({ params, request }) => {
    const circleId = String(params.circleId)
    const task = find(circleId, params.taskId)
    if (!task) return notFound()
    const body = (await request.json()) as TaskRequest
    return save(circleId, {
      ...task,
      title: body.title.trim(),
      description: body.description?.trim() || undefined,
      category: body.category,
      dueDate: body.dueDate,
    })
  }),
  http.delete(`${path}/:taskId`, ({ params }) => {
    const circleId = String(params.circleId)
    tasks.set(
      circleId,
      tasksFor(circleId).filter((task) => task.id !== params.taskId),
    )
    return new HttpResponse(null, { status: 204 })
  }),
  http.post(`${path}/:taskId/assign`, async ({ params, request }) => {
    const circleId = String(params.circleId)
    const task = find(circleId, params.taskId)
    if (!task) return notFound()
    if (task.status === 'DONE') return conflict('Задача уже выполнена')
    const body = (await request.json()) as AssignTaskRequest
    const assignee = refFor(circleId, body.assigneeId)
    return save(circleId, {
      ...task,
      status: assignee ? 'IN_PROGRESS' : 'OPEN',
      assignee,
      assignedBy: assignee ? { id: me.id, name: me.name } : undefined,
      takenAt: assignee ? new Date().toISOString() : undefined,
    })
  }),
  http.post(`${path}/:taskId/take`, ({ params }) => {
    const circleId = String(params.circleId)
    const task = find(circleId, params.taskId)
    if (!task) return notFound()
    const other = takenElsewhere.get(task.id)
    if (other) {
      takenElsewhere.delete(task.id)
      save(circleId, {
        ...task,
        status: 'IN_PROGRESS',
        assignee: other,
        assignedBy: other,
        takenAt: new Date().toISOString(),
      })
      return conflict(`Уже взял ${other.name.split(' ')[0]}`, other)
    }
    if (task.status !== 'OPEN' && task.assignee)
      return conflict(`Уже взял ${task.assignee.name.split(' ')[0]}`, task.assignee)
    const self = { id: me.id, name: me.name }
    return save(circleId, {
      ...task,
      status: 'IN_PROGRESS',
      assignee: self,
      assignedBy: self,
      takenAt: new Date().toISOString(),
    })
  }),
  http.post(`${path}/:taskId/release`, ({ params }) => {
    const circleId = String(params.circleId)
    const task = find(circleId, params.taskId)
    if (!task) return notFound()
    if (task.assignee?.id !== me.id) return forbidden('Отказаться может только исполнитель')
    return save(circleId, {
      ...task,
      status: 'OPEN',
      assignee: undefined,
      assignedBy: undefined,
      takenAt: undefined,
    })
  }),
  http.post(`${path}/:taskId/complete`, ({ params }) => {
    const circleId = String(params.circleId)
    const task = find(circleId, params.taskId)
    if (!task) return notFound()
    if (task.status === 'OPEN') return conflict('Сначала возьмите задачу')
    if (task.assignee?.id !== me.id) return forbidden('Выполнить может только исполнитель')
    return save(circleId, { ...task, status: 'DONE', completedAt: new Date().toISOString() })
  }),
  http.put(`${path}/:taskId/photo`, async ({ params, request }) => {
    const circleId = String(params.circleId)
    const task = find(circleId, params.taskId)
    if (!task) return notFound()
    const file = (await request.formData()).get('file')
    // ссылка на сам файл в браузере — как подписанная ссылка из хранилища
    const url = file instanceof Blob ? URL.createObjectURL(file) : undefined
    return save(circleId, { ...task, resultPhotoUrl: url })
  }),
]
