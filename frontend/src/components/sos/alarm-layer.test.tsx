import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HttpResponse, http } from 'msw'
import type { Circle, SosAlert } from '@/api/generated/model'
import { server } from '@/mocks/server'
import { renderWithProviders } from '@/test/render'
import { AlarmLayer } from './alarm-layer'

const anna = { id: '1a2b3c4d-0000-4000-8000-000000000001', name: 'Анна Петрова' }
const boris = { id: '1a2b3c4d-0000-4000-8000-000000000002', name: 'Борис' }
const circle: Circle = {
  id: '0b6e7c1e-0000-4000-8000-000000000001',
  name: 'Мама',
  careRecipientName: 'Галина Ивановна',
  careRecipientAddress: 'ул. Лесная, 12, кв. 45',
  careRecipientPhone: '+74951234567',
  timeZone: 'Europe/Moscow',
  role: 'OWNER',
  consentRecorded: true,
  createdAt: '2026-10-20T18:30:00Z',
}
const alert: SosAlert = {
  id: '5e5e5e5e-0000-4000-8000-000000000001',
  circleId: circle.id,
  status: 'ACTIVE',
  createdBy: boris,
  createdAt: new Date().toISOString(),
  responses: [],
}

describe('AlarmLayer (SOS-05)', () => {
  it('чужая тревога занимает весь экран, «Я еду» уходит на сервер', async () => {
    let answered: unknown
    server.use(
      http.get('*/api/v1/me', () =>
        HttpResponse.json({
          ...anna,
          email: 'anna@example.com',
          emailVerified: true,
          timeZone: 'Europe/Moscow',
          createdAt: '2026-10-20T18:30:00Z',
        }),
      ),
      http.get('*/api/v1/circles/:id/sos', () => HttpResponse.json([alert])),
      http.get('*/api/v1/circles/:id/members', () =>
        HttpResponse.json([
          {
            userId: anna.id,
            name: anna.name,
            email: 'anna@example.com',
            role: 'OWNER',
            joinedAt: '2026-10-20T18:30:00Z',
          },
          {
            userId: boris.id,
            name: boris.name,
            email: 'boris@example.com',
            role: 'CAREGIVER',
            joinedAt: '2026-10-20T18:30:00Z',
          },
        ]),
      ),
      http.post('*/api/v1/circles/:id/sos/:alertId/responses', async ({ request }) => {
        answered = await request.json()
        return HttpResponse.json({
          ...alert,
          responses: [{ user: anna, kind: 'GOING', respondedAt: new Date().toISOString() }],
        })
      }),
    )
    await renderWithProviders(<AlarmLayer circle={circle} />)

    const screenAlarm = await screen.findByRole('alertdialog')
    expect(within(screenAlarm).getByRole('heading')).toHaveTextContent('Борис: SOS')
    expect(within(screenAlarm).getByText(/ул. Лесная/)).toBeInTheDocument()
    expect(within(screenAlarm).getByRole('link', { name: /Позвонить/ })).toHaveAttribute(
      'href',
      'tel:+74951234567',
    )
    expect(within(screenAlarm).getByRole('link', { name: '112' })).toHaveAttribute(
      'href',
      'tel:112',
    )

    await userEvent.click(within(screenAlarm).getByRole('button', { name: 'Я еду' }))
    await waitFor(() => expect(answered).toEqual({ kind: 'GOING' }))

    // свернули — остаётся полоса над экранами
    await userEvent.click(within(screenAlarm).getByRole('button', { name: 'Свернуть' }))
    expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: /SOS.*Открыть/ })).toBeInTheDocument()
  })

  it('свёрнутая тревога не разворачивается на следующих опросах, новая — разворачивается', async () => {
    let current = [alert]
    server.use(
      http.get('*/api/v1/me', () =>
        HttpResponse.json({
          ...anna,
          email: 'anna@example.com',
          emailVerified: true,
          timeZone: 'Europe/Moscow',
          createdAt: '2026-10-20T18:30:00Z',
        }),
      ),
      http.get('*/api/v1/circles/:id/sos', () => HttpResponse.json(current)),
      http.get('*/api/v1/circles/:id/members', () => HttpResponse.json([])),
    )
    const { queryClient } = await renderWithProviders(<AlarmLayer circle={circle} />)

    await userEvent.click(
      within(await screen.findByRole('alertdialog')).getByRole('button', { name: 'Свернуть' }),
    )

    // та же тревога пришла снова, уже с ответом — экран остаётся свёрнутым
    current = [
      {
        ...alert,
        responses: [{ user: boris, kind: 'CALLING', respondedAt: new Date().toISOString() }],
      },
    ]
    await queryClient.refetchQueries()
    await screen.findByText(/Борис/, { selector: '.cb-alarmbar__meta' })
    expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument()

    current = [{ ...alert, id: '5e5e5e5e-0000-4000-8000-000000000002' }, alert]
    await queryClient.refetchQueries()
    expect(await screen.findByRole('alertdialog')).toBeInTheDocument()
  })
})
