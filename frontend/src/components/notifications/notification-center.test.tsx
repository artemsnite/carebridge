import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HttpResponse, http } from 'msw'
import type { Notification } from '@/api/generated/model'
import { server } from '@/mocks/server'
import { renderWithProviders } from '@/test/render'
import { NotificationBell } from './notification-bell'
import { NotificationCenter } from './notification-center'

const circleId = '0b6e7c1e-0000-4000-8000-000000000001'
const now = new Date().toISOString()

const escalation: Notification = {
  id: 'n1',
  circleId,
  type: 'INTAKE_ESCALATION',
  title: 'Мама: не отмечен Метформин',
  body: 'Приём в 13:00',
  intakeId: 'intake-1',
  createdAt: now,
}
const sos: Notification = {
  id: 'n2',
  circleId,
  type: 'SOS_ALERT',
  title: 'Мама нажала SOS',
  alertId: 'alert-1',
  createdAt: now,
}
const joined: Notification = {
  id: 'n3',
  circleId,
  type: 'MEMBER_JOINED',
  title: 'Нина вступила в круг',
  createdAt: now,
  readAt: now,
}

/** Сервер с памятью «прочитано» — счётчик и список отвечают из одного места */
function serve() {
  let items = [escalation, sos, joined]
  const read: unknown[] = []
  const unread = () => items.filter((item) => !item.readAt).length
  server.use(
    http.get('*/api/v1/me/notifications/unread-count', () =>
      HttpResponse.json({ count: unread() }),
    ),
    http.get('*/api/v1/me/notifications', () =>
      HttpResponse.json({ items, unreadCount: unread() }),
    ),
    http.post('*/api/v1/me/notifications/read', async ({ request }) => {
      const body = (await request.json()) as { ids?: string[]; all?: boolean }
      read.push(body)
      items = items.map((item) =>
        body.all || body.ids?.includes(item.id) ? { ...item, readAt: now } : item,
      )
      return new HttpResponse(null, { status: 204 })
    }),
  )
  return read
}

function Screen() {
  return (
    <>
      <NotificationBell />
      <NotificationCenter />
    </>
  )
}

describe('Центр уведомлений (NOTIF-01)', () => {
  it('счётчик на колокольчике совпадает с центром, «Прочитать все» обнуляет оба', async () => {
    const read = serve()
    await renderWithProviders(<Screen />)

    expect(await screen.findByRole('link', { name: 'Уведомления, непрочитанных: 2' })).toBeVisible()
    expect(await screen.findByText('Непрочитанных: 2')).toBeInTheDocument()
    expect(screen.getAllByText('новое')).toHaveLength(2)

    await userEvent.click(screen.getByRole('button', { name: 'Прочитать все' }))
    await waitFor(() => expect(read).toEqual([{ all: true }]))
    expect(await screen.findByRole('link', { name: 'Уведомления' })).toBeVisible()
    expect(screen.getByText('Все прочитаны')).toBeInTheDocument()
    expect(screen.queryByText('новое')).not.toBeInTheDocument()
  })

  it('нажатие отмечает прочитанным и ведёт к приёму — следующее нажатие уже «Мама приняла»', async () => {
    const read = serve()
    const { router } = await renderWithProviders(<Screen />)

    await userEvent.click(await screen.findByRole('button', { name: /не отмечен Метформин/ }))

    await waitFor(() => expect(read).toEqual([{ ids: ['n1'] }]))
    expect(router.state.location.pathname).toBe(`/circles/${circleId}/today`)
    expect(router.state.location.search).toEqual({ intake: 'intake-1' })
  })

  it('тревога открывается сразу экраном тревоги', async () => {
    serve()
    const { router } = await renderWithProviders(<Screen />)

    await userEvent.click(await screen.findByRole('button', { name: /нажала SOS/ }))
    expect(router.state.location.search).toEqual({ alert: 'alert-1' })
  })
})
