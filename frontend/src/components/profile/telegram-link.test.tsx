import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HttpResponse, http } from 'msw'
import { server } from '@/mocks/server'
import { renderWithProviders } from '@/test/render'
import { TelegramLink } from './telegram-link'

describe('TelegramLink', () => {
  it('выдаёт код, открывает бота и ждёт привязки', async () => {
    let linked = false
    server.use(
      http.get('*/api/v1/me/telegram', () =>
        HttpResponse.json(linked ? { linked: true, username: 'anna_petrova' } : { linked: false }),
      ),
      http.post('*/api/v1/me/telegram/link-code', () =>
        HttpResponse.json(
          {
            code: 'Kq7mZ2xPa9',
            deepLink: 'https://t.me/carebridge_bot?start=Kq7mZ2xPa9',
            expiresAt: '2026-10-20T18:40:00Z',
          },
          { status: 201 },
        ),
      ),
    )
    const open = vi.spyOn(window, 'open').mockReturnValue(null)
    await renderWithProviders(<TelegramLink />)

    await userEvent.click(await screen.findByRole('button', { name: 'Привязать Telegram' }))
    expect(open).toHaveBeenCalledWith(
      'https://t.me/carebridge_bot?start=Kq7mZ2xPa9',
      '_blank',
      'noopener',
    )
    expect(await screen.findByText(/Ждём, когда вы нажмёте/)).toBeInTheDocument()

    // пользователь нажал «Старт» — следующий опрос увидит привязку
    linked = true
    expect(await screen.findByText('Telegram привязан', {}, { timeout: 5000 })).toBeInTheDocument()
    expect(screen.getByText(/@anna_petrova/)).toBeInTheDocument()
  })
})
