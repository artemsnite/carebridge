import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HttpResponse, http } from 'msw'
import type { Circle, CreateInvitationRequest, Medication } from '@/api/generated/model'
import { CircleForm } from '@/components/circles/circle-form'
import { me } from '@/mocks/circles'
import { server } from '@/mocks/server'
import { renderWithProviders } from '@/test/render'
import { InviteStep, MedsStep } from './setup-steps'

const circle: Circle = {
  id: '0b6e7c1e-0000-4000-8000-0000000000aa',
  name: 'Бабушка',
  careRecipientName: 'Валентина Петровна',
  timeZone: 'Europe/Moscow',
  role: 'OWNER',
  consentRecorded: false,
  createdAt: '2026-12-03T10:00:00Z',
}

describe('мастер первого круга (ONB-01)', () => {
  it('шаг 1: после «Дальше: лекарства» круг создан и открыт шаг 2', async () => {
    const { router } = await renderWithProviders(<CircleForm />, { path: '/circles/new' })

    await userEvent.type(await screen.findByLabelText('Имя и отчество'), 'Валентина Петровна')
    await userEvent.type(screen.getByLabelText('Как вы называете'), 'Бабушка')
    // участников зовут на шаге 3, а не здесь
    expect(screen.queryByLabelText('Почта нового участника')).not.toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: 'Дальше: лекарства' }))

    await waitFor(() =>
      expect(router.state.location.pathname).toMatch(/^\/circles\/[0-9a-f-]+\/setup$/),
    )
  })

  it('шаг 2 без лекарств можно пропустить', async () => {
    server.use(http.get('*/api/v1/circles/:id/medications', () => HttpResponse.json([])))
    const onNext = vi.fn()
    await renderWithProviders(<MedsStep circle={circle} onNext={onNext} />)

    expect(await screen.findByText('Какие лекарства пьёт бабушка')).toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: 'Пропустить' }))
    expect(onNext).toHaveBeenCalled()
  })

  it('шаг 2: добавленное видно списком, «Пропустить» больше нет', async () => {
    const medication = {
      id: 'm1',
      name: 'Эналаприл',
      dosage: '10 мг',
      form: 'TABLET',
      schedule: { asNeeded: false, times: ['08:00'], daysOfWeek: [], startDate: '2026-12-03' },
      active: true,
    } as unknown as Medication
    server.use(http.get('*/api/v1/circles/:id/medications', () => HttpResponse.json([medication])))
    await renderWithProviders(<MedsStep circle={circle} onNext={() => {}} />)

    expect(await screen.findByText('Эналаприл')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Ещё лекарство' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Пропустить' })).not.toBeInTheDocument()
  })

  it('шаг 3: приглашение уходит сразу', async () => {
    const sent: { body?: CreateInvitationRequest } = {}
    server.use(
      http.get('*/api/v1/circles/:id/invitations', () => HttpResponse.json([])),
      http.post('*/api/v1/circles/:id/invitations', async ({ request }) => {
        sent.body = (await request.json()) as CreateInvitationRequest
        return HttpResponse.json(
          {
            id: 'i1',
            circleId: circle.id,
            status: 'PENDING',
            expiresAt: '2026-12-10T10:00:00Z',
            createdBy: { id: me.id, name: me.name },
            createdAt: '2026-12-03T10:00:00Z',
            token: 't',
            ...sent.body,
          },
          { status: 201 },
        )
      }),
    )
    await renderWithProviders(<InviteStep circle={circle} onNext={() => {}} />)

    await userEvent.type(await screen.findByLabelText('Почта нового участника'), 'oleg@example.com')
    await userEvent.keyboard('{Enter}')

    await waitFor(() => expect(sent.body).toEqual({ email: 'oleg@example.com', role: 'RELATIVE' }))
  })
})
