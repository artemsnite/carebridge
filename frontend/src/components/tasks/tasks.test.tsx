import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HttpResponse, http } from 'msw'
import type { Circle, Task, TaskRequest } from '@/api/generated/model'
import { presenceLines } from '@/components/calendar/presence'
import { me } from '@/mocks/circles'
import { server } from '@/mocks/server'
import { renderWithProviders } from '@/test/render'
import { describeDue } from './labels'
import { TaskForm } from './task-form'
import { TaskList } from './task-list'
import { taskRights } from './use-tasks'

const circle: Circle = {
  id: '0b6e7c1e-0000-4000-8000-000000000001',
  name: 'Мама',
  careRecipientName: 'Галина Ивановна',
  timeZone: 'Europe/Moscow',
  role: 'OWNER',
  consentRecorded: true,
  createdAt: '2026-10-20T18:30:00Z',
}
const oleg = { id: '0b6e7c1e-0002-4000-8000-000000000002', name: 'Олег Петров' }

const task = (patch: Partial<Task> = {}): Task => ({
  id: 't1',
  title: 'Поменять лампочку',
  category: 'REPAIR',
  status: 'OPEN',
  createdBy: { id: me.id, name: me.name },
  createdAt: '2026-12-01T09:00:00Z',
  ...patch,
})

describe('права в делах', () => {
  it('подопечный не берёт и не добавляет', () => {
    const rights = taskRights({ ...circle, role: 'RECIPIENT' }, me.id)
    expect(rights.add).toBe(false)
    expect(rights.take(task())).toBe(false)
  })

  it('«Выполнена» — только у исполнителя, назначать — семья и автор', () => {
    const mine = task({ status: 'IN_PROGRESS', assignee: { id: me.id, name: me.name } })
    const olegs = task({ status: 'IN_PROGRESS', assignee: oleg })
    const caregiver = taskRights({ ...circle, role: 'CAREGIVER' }, 'someone')
    expect(taskRights(circle, me.id).finish(mine)).toBe(true)
    expect(taskRights(circle, me.id).finish(olegs)).toBe(false)
    expect(caregiver.assign(olegs)).toBe(false)
    expect(caregiver.take(task())).toBe(true)
    expect(taskRights({ ...circle, role: 'RELATIVE' }, 'someone').assign(olegs)).toBe(true)
  })
})

describe('срок дела', () => {
  const today = '2026-12-08' // вторник
  it('словами', () => {
    expect(describeDue(undefined, today)).toBeUndefined()
    expect(describeDue('2026-12-08', today)).toEqual({ text: 'сегодня', overdue: true })
    expect(describeDue('2026-12-09', today)).toEqual({ text: 'до завтра', overdue: false })
    expect(describeDue('2026-12-11', today)?.text).toBe('до пятницы')
    expect(describeDue('2026-12-06', today)).toEqual({
      text: 'просрочено, 6 декабря',
      overdue: true,
    })
  })
})

describe('TaskList (TASK-02)', () => {
  it('«Возьму» на уже взятом деле — «Уже взял Олег»', async () => {
    server.use(
      http.post('*/api/v1/circles/:id/tasks/:taskId/take', () =>
        HttpResponse.json({ title: 'Уже взял Олег', status: 409, assignee: oleg }, { status: 409 }),
      ),
    )
    await renderWithProviders(<TaskList circle={circle} tasks={[task()]} today="2026-12-08" />)

    await userEvent.click(await screen.findByRole('button', { name: 'Возьму' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('Уже взял Олег')
  })
})

describe('TaskForm (TASK-01)', () => {
  it('новое дело сразу с исполнителем', async () => {
    const sent: { body?: TaskRequest } = {}
    server.use(
      http.post('*/api/v1/circles/:id/tasks', async ({ request }) => {
        sent.body = (await request.json()) as TaskRequest
        return HttpResponse.json(task({ ...sent.body, id: 't2' }), { status: 201 })
      }),
    )
    await renderWithProviders(<TaskForm circle={circle} />)

    await userEvent.type(await screen.findByLabelText('Что сделать'), 'Оплатить ЖКХ')
    await userEvent.selectOptions(screen.getByLabelText('Категория'), 'PAYMENT')
    const assignee = screen.getByLabelText('Кто делает')
    await waitFor(() => expect(assignee.querySelectorAll('option').length).toBeGreaterThan(1))
    await userEvent.selectOptions(assignee, 'Олег Петров')
    await userEvent.click(screen.getByRole('button', { name: 'Добавить дело' }))

    await waitFor(() => expect(sent.body).toBeDefined())
    expect(sent.body).toMatchObject({
      title: 'Оплатить ЖКХ',
      category: 'PAYMENT',
      assigneeId: expect.stringMatching(/-0002-4000-8000-000000000002$/),
    })
  })
})

describe('кто рядом сегодня (CAL-03)', () => {
  it('дежурная сейчас и визит позже', () => {
    const lines = presenceLines({
      now: new Date('2026-12-08T09:00:00Z'), // 12:00 по Москве
      calledAs: 'Мама',
      meId: me.id,
      shifts: [
        {
          dutyId: 'd1',
          member: { id: 'n', name: 'Нина Сергеевна' },
          date: '2026-12-08',
          localStart: '09:00',
          localEnd: '18:00',
          startsAt: '2026-12-08T06:00:00Z',
          endsAt: '2026-12-08T15:00:00Z',
        },
      ],
      events: [
        {
          eventId: 'e1',
          kind: 'VISIT',
          title: 'Олег',
          participants: [oleg],
          date: '2026-12-08',
          localStart: '15:00',
          localEnd: '17:00',
          startsAt: '2026-12-08T12:00:00Z',
          endsAt: '2026-12-08T14:00:00Z',
          recurring: false,
          createdBy: oleg,
        },
      ],
    })
    expect(lines).toEqual(['Сейчас с ней Нина Сергеевна — до 18:00.', 'В 15:00 придёт Олег.'])
  })
})
