import { getVapidPublicKey, subscribePush, unsubscribePush } from '@/api/generated'

/*
 * Web Push в браузере (NOTIF-02, ADR-018): свой service worker `/push-sw.js` с областью `/push/`
 * и стандартный PushManager, без библиотек. На iPhone без установки на экран push не работает —
 * это P1 (ADR-014), там остаются Telegram и центр уведомлений.
 */

const WORKER = '/push-sw.js'
const SCOPE = '/push/'

export type PushState = 'unsupported' | 'denied' | 'off' | 'on'

export function pushSupported() {
  return (
    typeof window !== 'undefined' &&
    'serviceWorker' in navigator &&
    'PushManager' in window &&
    'Notification' in window
  )
}

async function registration() {
  return (
    (await navigator.serviceWorker.getRegistration(SCOPE)) ??
    navigator.serviceWorker.register(WORKER, { scope: SCOPE })
  )
}

/** Есть ли подписка на этом устройстве и что с разрешением */
export async function pushState(): Promise<PushState> {
  if (!pushSupported()) return 'unsupported'
  if (Notification.permission === 'denied') return 'denied'
  const existing = await navigator.serviceWorker.getRegistration(SCOPE)
  const subscription = await existing?.pushManager.getSubscription()
  return subscription && Notification.permission === 'granted' ? 'on' : 'off'
}

/** base64url → байты: так PushManager принимает публичный ключ VAPID */
export function vapidKeyBytes(base64url: string) {
  const base64 = (base64url + '='.repeat((4 - (base64url.length % 4)) % 4))
    .replaceAll('-', '+')
    .replaceAll('_', '/')
  return Uint8Array.from(atob(base64), (char) => char.charCodeAt(0))
}

/** Включить: разрешение → воркер → подписка у push-сервиса браузера → подписка на сервере */
export async function enablePush(): Promise<PushState> {
  const permission = await Notification.requestPermission()
  if (permission === 'denied') return 'denied'
  if (permission !== 'granted') return 'off'

  const worker = await registration()
  const { publicKey } = await getVapidPublicKey()
  const subscription =
    (await worker.pushManager.getSubscription()) ??
    (await worker.pushManager.subscribe({
      userVisibleOnly: true,
      applicationServerKey: vapidKeyBytes(publicKey),
    }))
  const json = subscription.toJSON()
  await subscribePush({
    endpoint: subscription.endpoint,
    keys: { p256dh: json.keys?.p256dh ?? '', auth: json.keys?.auth ?? '' },
    userAgent: navigator.userAgent.slice(0, 300),
  })
  return 'on'
}

/** Выключить на этом устройстве: сервер забывает адрес, браузер — подписку */
export async function disablePush(): Promise<PushState> {
  const existing = await navigator.serviceWorker.getRegistration(SCOPE)
  const subscription = await existing?.pushManager.getSubscription()
  if (subscription) {
    await unsubscribePush({ endpoint: subscription.endpoint })
    await subscription.unsubscribe()
  }
  return 'off'
}
