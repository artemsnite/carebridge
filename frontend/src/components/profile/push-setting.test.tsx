import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HttpResponse, http } from 'msw'
import type { PushSubscriptionRequest } from '@/api/generated/model'
import { vapidKeyBytes } from '@/lib/push'
import { server } from '@/mocks/server'
import { renderWithProviders } from '@/test/render'
import { PushSetting } from './push-setting'

/** Браузер с PushManager: подписка живёт в замыкании, как у настоящего push-сервиса */
function stubBrowser(
  permission: NotificationPermission,
  answer: NotificationPermission = 'granted',
) {
  let subscription: PushSubscription | null = null
  const pushManager = {
    getSubscription: async () => subscription,
    subscribe: vi.fn(async () => {
      subscription = {
        endpoint: 'https://push.example/abc',
        toJSON: () => ({ keys: { p256dh: 'P256', auth: 'AUTH' } }),
        unsubscribe: async () => {
          subscription = null
          return true
        },
      } as unknown as PushSubscription
      return subscription
    }),
  }
  const registration = { pushManager }
  vi.stubGlobal('PushManager', function PushManager() {})
  vi.stubGlobal('Notification', { permission, requestPermission: vi.fn(async () => answer) })
  Object.defineProperty(navigator, 'serviceWorker', {
    configurable: true,
    value: {
      getRegistration: async () => (subscription ? registration : undefined),
      register: vi.fn(async () => registration),
    },
  })
  return pushManager
}

afterEach(() => {
  vi.unstubAllGlobals()
  Reflect.deleteProperty(navigator, 'serviceWorker')
})

describe('уведомления в браузере (NOTIF-02)', () => {
  it('без PushManager — объясняем, куда придут уведомления', async () => {
    await renderWithProviders(<PushSetting />)
    expect(await screen.findByText(/не умеет получать уведомления/)).toBeInTheDocument()
  })

  it('включение: разрешение, подписка у браузера и на сервере', async () => {
    const sent: { body?: PushSubscriptionRequest } = {}
    server.use(
      http.post('*/api/v1/me/push-subscriptions', async ({ request }) => {
        sent.body = (await request.json()) as PushSubscriptionRequest
        return new HttpResponse(null, { status: 204 })
      }),
    )
    const pushManager = stubBrowser('default')
    await renderWithProviders(<PushSetting />)

    await userEvent.click(
      await screen.findByRole('button', { name: 'Включить на этом устройстве' }),
    )

    expect(await screen.findByText('Включены на этом устройстве')).toBeInTheDocument()
    expect(pushManager.subscribe).toHaveBeenCalledWith(
      expect.objectContaining({ userVisibleOnly: true }),
    )
    expect(sent.body).toMatchObject({
      endpoint: 'https://push.example/abc',
      keys: { p256dh: 'P256', auth: 'AUTH' },
    })
  })

  it('отказ в разрешении — понятный текст, а не тишина', async () => {
    stubBrowser('default', 'denied')
    await renderWithProviders(<PushSetting />)

    await userEvent.click(
      await screen.findByRole('button', { name: 'Включить на этом устройстве' }),
    )
    expect(await screen.findByText(/запрещены в настройках браузера/)).toBeInTheDocument()
  })

  it('выключение забывает подписку на сервере', async () => {
    const forgot: string[] = []
    server.use(
      http.post('*/api/v1/me/push-subscriptions/unsubscribe', async ({ request }) => {
        forgot.push(((await request.json()) as { endpoint: string }).endpoint)
        return new HttpResponse(null, { status: 204 })
      }),
    )
    stubBrowser('default')
    await renderWithProviders(<PushSetting />)
    await userEvent.click(
      await screen.findByRole('button', { name: 'Включить на этом устройстве' }),
    )
    await userEvent.click(await screen.findByRole('button', { name: 'Выключить' }))

    await waitFor(() => expect(forgot).toEqual(['https://push.example/abc']))
    expect(await screen.findByRole('button', { name: 'Включить на этом устройстве' })).toBeVisible()
  })

  it('ключ VAPID из base64url', () => {
    expect([...vapidKeyBytes('AQID_w')]).toEqual([1, 2, 3, 255])
  })
})
