import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HttpResponse, http } from 'msw'
import { server } from '@/mocks/server'
import { renderWithProviders } from '@/test/render'
import { ForgotPasswordForm } from './forgot-password-form'

describe('ForgotPasswordForm', () => {
  it('после отправки не говорит, есть ли такой аккаунт', async () => {
    let sent: unknown
    server.use(
      http.post('*/api/v1/auth/forgot-password', async ({ request }) => {
        sent = await request.json()
        return new HttpResponse(null, { status: 202 })
      }),
    )
    await renderWithProviders(<ForgotPasswordForm />)

    await userEvent.type(screen.getByLabelText('Электронная почта'), 'anna@example.com')
    await userEvent.click(screen.getByRole('button', { name: 'Прислать ссылку' }))

    expect(await screen.findByRole('heading', { name: 'Проверьте почту' })).toBeInTheDocument()
    expect(screen.getByText(/Если аккаунт с адресом/)).toHaveTextContent('anna@example.com')
    expect(sent).toEqual({ email: 'anna@example.com' })
  })

  it('на 429 просит подождать', async () => {
    server.use(
      http.post('*/api/v1/auth/forgot-password', () =>
        HttpResponse.json(
          { title: 'Слишком много попыток', status: 429, detail: 'Попробуйте через минуту' },
          { status: 429 },
        ),
      ),
    )
    await renderWithProviders(<ForgotPasswordForm />)

    await userEvent.type(screen.getByLabelText('Электронная почта'), 'anna@example.com')
    await userEvent.click(screen.getByRole('button', { name: 'Прислать ссылку' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Попробуйте через минуту')
  })
})
