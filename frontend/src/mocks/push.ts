import { HttpResponse, http } from 'msw'
import type { PushSubscriptionRequest, PushUnsubscribeRequest } from '@/api/generated/model'

/*
 * Web Push на моках (NOTIF-02): публичный ключ — настоящая точка P-256, иначе браузер не даст
 * подписаться; закрытой части нет, поэтому сообщения с моками не придут — только подписка.
 * Подписки храним, чтобы профиль видел «включено» так же, как с бэкендом.
 */
const VAPID_PUBLIC_KEY =
  'BFf5Y40ZS_u4vChcufnQMqvN8eF74tI3kcJ8M47cC8teDK8SbSqcMJJPOWznE7LST1RtPa9-sbiQ9AbvOVu1hvI'

const subscriptions = new Set<string>()

export const pushHandlers = [
  http.get('/api/v1/push/vapid-public-key', () =>
    HttpResponse.json({ publicKey: VAPID_PUBLIC_KEY }),
  ),
  http.post('/api/v1/me/push-subscriptions', async ({ request }) => {
    const body = (await request.json()) as PushSubscriptionRequest
    subscriptions.add(body.endpoint)
    return new HttpResponse(null, { status: 204 })
  }),
  http.post('/api/v1/me/push-subscriptions/unsubscribe', async ({ request }) => {
    const body = (await request.json()) as PushUnsubscribeRequest
    subscriptions.delete(body.endpoint)
    return new HttpResponse(null, { status: 204 })
  }),
]
