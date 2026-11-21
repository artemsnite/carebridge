import { HttpResponse, http } from 'msw'
import type { MarkNotificationsReadRequest, Notification } from '@/api/generated/model'
import { circleFor, mine } from './circles'
import { intakesFor } from './intakes'

/**
 * Центр уведомлений для dev-моков: несколько записей из макета по постоянным кругам, с памятью
 * «прочитано». Напоминание и эскалация ведут к настоящему приёму из `intakes.ts`, поэтому
 * переход из уведомления открывает строку, которую можно отметить.
 */
let notifications: Notification[] | undefined

function all(): Notification[] {
  if (notifications) return notifications
  const [first, second] = mine
  const now = Date.now()
  const ago = (minutes: number) => new Date(now - minutes * 60_000).toISOString()
  const calledAs = first?.name ?? 'Мама'
  const intakes = first ? intakesFor(first.id) : []
  const intake = intakes.find((item) => item.status === 'DUE') ?? intakes.at(-1)

  notifications = [
    ...(first && intake
      ? [
          {
            id: 'a0000000-0000-4000-8000-000000000001',
            circleId: first.id,
            type: 'INTAKE_ESCALATION' as const,
            title: `${calledAs}: не отмечен ${intake.medicationName}`,
            body: `Приём в ${intake.localTime}. Отметьте за подопечного, если знаете, что принято.`,
            intakeId: intake.id,
            createdAt: ago(4),
          },
          {
            id: 'a0000000-0000-4000-8000-000000000002',
            circleId: first.id,
            type: 'INTAKE_REMINDER' as const,
            title: `${calledAs}: пора принять ${intake.medicationName}`,
            body: [intake.dosage, intake.amount].filter(Boolean).join(' · '),
            intakeId: intake.id,
            createdAt: ago(34),
          },
        ]
      : []),
    ...(second
      ? [
          {
            id: 'a0000000-0000-4000-8000-000000000003',
            circleId: second.id,
            type: 'SOS_RESOLVED' as const,
            title: `${circleFor(second.id).name}: тревога закрыта`,
            body: '«Давление, приехала, всё хорошо» — Анна',
            createdAt: ago(60 * 26),
            readAt: ago(60 * 25),
          },
        ]
      : []),
    ...(first
      ? [
          {
            id: 'a0000000-0000-4000-8000-000000000004',
            circleId: first.id,
            type: 'MEMBER_JOINED' as const,
            title: 'Нина Сергеевна вступила в круг',
            body: 'Роль — сиделка: видит тетрадь и отмечает приёмы.',
            createdAt: ago(60 * 50),
            readAt: ago(60 * 49),
          },
        ]
      : []),
  ]
  return notifications
}

const unread = () => all().filter((item) => !item.readAt).length

export const notificationHandlers = [
  http.get('/api/v1/me/notifications/unread-count', () => HttpResponse.json({ count: unread() })),
  http.get('/api/v1/me/notifications', ({ request }) => {
    const url = new URL(request.url)
    const limit = Number(url.searchParams.get('limit') ?? 20)
    const cursor = Number(url.searchParams.get('cursor') ?? 0)
    const unreadOnly = url.searchParams.get('unreadOnly') === 'true'
    const list = all().filter((item) => !unreadOnly || !item.readAt)
    const items = list.slice(cursor, cursor + limit)
    const next = cursor + limit < list.length ? String(cursor + limit) : undefined
    return HttpResponse.json({ items, nextCursor: next, unreadCount: unread() })
  }),
  http.post('/api/v1/me/notifications/read', async ({ request }) => {
    const body = (await request.json()) as MarkNotificationsReadRequest
    const readAt = new Date().toISOString()
    notifications = all().map((item) =>
      !item.readAt && (body.all || body.ids?.includes(item.id)) ? { ...item, readAt } : item,
    )
    return new HttpResponse(null, { status: 204 })
  }),
]
