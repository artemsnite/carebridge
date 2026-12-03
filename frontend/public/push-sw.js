// Service worker для Web Push (NOTIF-02, ADR-018). Без PWA: ничего не кеширует, только
// показывает уведомление и по нажатию открывает приём или тревогу (UX-03).
// Область — /push/, чтобы не мешать другим воркерам (в разработке на / работает MSW);
// push и нажатия приходят воркеру независимо от области, окна ищем среди всех вкладок сайта.

self.addEventListener('install', () => self.skipWaiting())
self.addEventListener('activate', (event) => event.waitUntil(self.clients.claim()))

self.addEventListener('push', (event) => {
  let payload = {}
  try {
    payload = event.data ? event.data.json() : {}
  } catch {
    payload = { title: event.data ? event.data.text() : '' }
  }
  const title = payload.title || 'CareBridge'
  event.waitUntil(
    self.registration.showNotification(title, {
      body: payload.body,
      // повтор события с тем же ключом заменяет уведомление, а не копит их (NOTIF-07)
      tag: payload.tag,
      renotify: Boolean(payload.tag),
      // тревога остаётся на экране, пока её не откроют
      requireInteraction: payload.type === 'SOS_ALERT',
      data: { url: payload.url || '/' },
    }),
  )
})

self.addEventListener('notificationclick', (event) => {
  event.notification.close()
  const url = new URL(event.notification.data?.url || '/', self.location.origin).href
  event.waitUntil(
    (async () => {
      const windows = await self.clients.matchAll({ type: 'window', includeUncontrolled: true })
      const open = windows.find((client) => new URL(client.url).origin === self.location.origin)
      if (open) {
        await open.focus()
        return open.navigate(url)
      }
      return self.clients.openWindow(url)
    })(),
  )
})
