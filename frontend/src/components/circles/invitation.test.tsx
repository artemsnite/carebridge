import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HttpResponse, http } from 'msw'
import { server } from '@/mocks/server'
import { renderWithProviders } from '@/test/render'
import { Invitation } from './invitation'

const preview = {
  circleName: 'Мама',
  careRecipientName: 'Галиной Ивановной',
  role: 'RELATIVE',
  invitedBy: 'Анна Петрова',
  expiresAt: '2026-10-27T18:30:00Z',
}
const token = 'b7f3c1d2e4a5b6c7d8e9f0a1'

describe('Invitation', () => {
  it('без входа показывает, куда зовут, и ведёт на регистрацию с возвратом сюда', async () => {
    server.use(
      http.get('*/api/v1/invitations/:token', () => HttpResponse.json(preview)),
      http.get('*/api/v1/me', () => HttpResponse.json({ status: 401 }, { status: 401 })),
    )
    await renderWithProviders(<Invitation token={token} />)

    expect(await screen.findByText(/приглашает вас в круг «Мама»/)).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Создать аккаунт и вступить' })).toHaveAttribute(
      'href',
      `/register?redirect=%2Finvite%2F${token}`,
    )
  })

  it('отозванное приглашение — понятная ошибка', async () => {
    server.use(
      http.get('*/api/v1/invitations/:token', () =>
        HttpResponse.json({ status: 404 }, { status: 404 }),
      ),
    )
    await renderWithProviders(<Invitation token={token} />)

    expect(
      await screen.findByRole('heading', { name: 'Приглашение не действует' }),
    ).toBeInTheDocument()
  })

  it('вошедший с подтверждённой почтой вступает одной кнопкой', async () => {
    const circleId = '0b6e7c1e-0000-4000-8000-000000000001'
    server.use(
      http.get('*/api/v1/invitations/:token', () => HttpResponse.json(preview)),
      http.get('*/api/v1/me', () =>
        HttpResponse.json({
          id: '1a2b3c4d-0000-4000-8000-000000000002',
          email: 'boris@example.com',
          emailVerified: true,
          name: 'Борис',
          timeZone: 'Europe/Moscow',
          createdAt: '2026-10-20T18:30:00Z',
        }),
      ),
      http.post('*/api/v1/invitations/:token/accept', () =>
        HttpResponse.json({
          id: circleId,
          name: 'Мама',
          careRecipientName: 'Галина Ивановна',
          timeZone: 'Europe/Moscow',
          role: 'RELATIVE',
          consentRecorded: false,
          createdAt: '2026-10-20T18:30:00Z',
        }),
      ),
    )
    const { router } = await renderWithProviders(<Invitation token={token} />)

    await userEvent.click(await screen.findByRole('button', { name: 'Вступить в круг' }))
    await waitFor(() => expect(router.state.location.pathname).toBe(`/circles/${circleId}/today`))
  })
})
