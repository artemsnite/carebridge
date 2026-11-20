import { HttpResponse, http } from 'msw'
import { getGetCircleResponseMock } from '@/api/generated/circles/circles.msw'
import { getGetMeResponseMock } from '@/api/generated/me/me.msw'
import type { Circle, CircleMember, UpdateCircleRequest, UserProfile } from '@/api/generated/model'

/**
 * Круг из адреса — с тем же id, что в адресе, и один и тот же на каждый запрос.
 * Сгенерированный мок отдавал случайный id: экраны строили ссылки и запросы от `circle.id`
 * и уходили в чужой круг («Лекарство не найдено» сразу после перехода к препарату).
 */
const circles = new Map<string, Circle>()

export function circleFor(circleId: string) {
  let circle = circles.get(circleId)
  if (!circle) {
    circle = { ...getGetCircleResponseMock({ id: circleId }), careRecipientPhotoUrl: undefined }
    circles.set(circleId, circle)
  }
  return circle
}

/** Круги, в которых состоит вошедший: два постоянных, чтобы переключатель и разделы вели в них же */
export const mine = [
  circleFor('7c1e0b6e-0000-4000-8000-000000000001'),
  {
    ...circleFor('7c1e0b6e-0000-4000-8000-000000000002'),
    name: 'Папа',
    careRecipientName: 'Иван Петрович',
  },
]
circles.set(mine[1].id, mine[1])

/** Кто вошёл — один и тот же: по нему экраны узнают свои отметки («вы») и свою тревогу */
export const me: UserProfile = { ...getGetMeResponseMock(), photoUrl: undefined }

/** Участники круга из макета «Family app»: Анна (это вы), Олег, сиделка Нина и сама подопечная */
export function membersFor(circleId: string): CircleMember[] {
  const circle = circleFor(circleId)
  const joinedAt = '2026-10-20T18:30:00Z'
  const prefix = circleId.slice(0, 8)
  return [
    {
      userId: me.id,
      name: me.name,
      email: me.email,
      phone: me.phone,
      role: 'OWNER',
      joinedAt,
    },
    {
      userId: `${prefix}-0002-4000-8000-000000000002`,
      name: 'Олег Петров',
      email: 'oleg@example.com',
      phone: '+79161234500',
      role: 'RELATIVE',
      joinedAt,
    },
    {
      userId: `${prefix}-0002-4000-8000-000000000003`,
      name: 'Нина Сергеевна',
      email: 'nina@example.com',
      role: 'CAREGIVER',
      joinedAt,
    },
    {
      userId: `${prefix}-0002-4000-8000-000000000004`,
      name: circle.careRecipientName,
      email: 'galina@example.com',
      role: 'RECIPIENT',
      joinedAt,
    },
  ]
}

export const circleHandlers = [
  http.get('/api/v1/me', () => HttpResponse.json(me)),
  http.get('/api/v1/circles', () =>
    HttpResponse.json(mine.map((circle) => circles.get(circle.id) ?? circle)),
  ),
  http.get('/api/v1/circles/:circleId', ({ params }) =>
    HttpResponse.json(circleFor(String(params.circleId))),
  ),
  // интервал эскалации и профиль подопечного — запоминаем, чтобы экран видел сохранённое
  http.patch('/api/v1/circles/:circleId', async ({ params, request }) => {
    const circleId = String(params.circleId)
    const body = (await request.json()) as UpdateCircleRequest
    const next = { ...circleFor(circleId) } as Record<string, unknown>
    for (const [key, value] of Object.entries(body)) {
      if (value === null) delete next[key]
      else if (value !== undefined) next[key] = value
    }
    circles.set(circleId, next as unknown as Circle)
    return HttpResponse.json(next)
  }),
  http.get('/api/v1/circles/:circleId/members', ({ params }) =>
    HttpResponse.json(membersFor(String(params.circleId))),
  ),
]
