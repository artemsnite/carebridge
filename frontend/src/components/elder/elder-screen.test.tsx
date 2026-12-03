import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HttpResponse, http } from 'msw'
import type { Circle, CircleMember, Intake } from '@/api/generated/model'
import { server } from '@/mocks/server'
import { renderWithProviders } from '@/test/render'
import { ElderScreen, pillsNow } from './elder-screen'

const galina = { id: '1a2b3c4d-0000-4000-8000-000000000004', name: 'Галина Ивановна' }
const anna = { id: '1a2b3c4d-0000-4000-8000-000000000001', name: 'Анна Петрова' }

const circle: Circle = {
  id: '0b6e7c1e-0000-4000-8000-000000000001',
  name: 'Мама',
  careRecipientName: 'Галина Ивановна',
  timeZone: 'Europe/Moscow',
  role: 'RECIPIENT',
  consentRecorded: true,
  createdAt: '2026-10-20T18:30:00Z',
}

const members: CircleMember[] = [
  {
    userId: anna.id,
    name: anna.name,
    email: 'a@example.com',
    phone: '+79161234567',
    role: 'OWNER',
    joinedAt: '',
  },
  { userId: galina.id, name: galina.name, email: 'g@example.com', role: 'RECIPIENT', joinedAt: '' },
]

const due: Intake = {
  id: 'i1',
  medicationId: 'm1',
  medicationName: 'Метформин',
  dosage: '500 мг',
  amount: '1 таблетка',
  scheduledAt: new Date(Date.now() - 5 * 60_000).toISOString(),
  localTime: '13:00',
  status: 'DUE',
  escalation: [],
}

describe('Режим подопечного (SENIOR-01)', () => {
  it('«Я выпила таблетки» отмечает все ждущие приёмы одним нажатием', async () => {
    const marked: string[] = []
    let current: Intake[] = [due, { ...due, id: 'i2', medicationName: 'Кардиомагнил' }]
    server.use(
      http.get('*/api/v1/me', () =>
        HttpResponse.json({
          ...galina,
          email: 'g@example.com',
          emailVerified: true,
          timeZone: 'Europe/Moscow',
          createdAt: '2026-10-20T18:30:00Z',
        }),
      ),
      http.get('*/api/v1/circles/:id/members', () => HttpResponse.json(members)),
      http.get('*/api/v1/circles/:id/contacts', () => HttpResponse.json([])),
      http.get('*/api/v1/circles/:id/intakes', () => HttpResponse.json(current)),
      http.post('*/api/v1/circles/:id/intakes/:intakeId/mark', ({ params }) => {
        marked.push(String(params.intakeId))
        current = current.map((intake) =>
          intake.id === params.intakeId
            ? { ...intake, status: 'TAKEN', markedBy: galina, markedAt: new Date().toISOString() }
            : intake,
        )
        return HttpResponse.json(current.find((intake) => intake.id === params.intakeId))
      }),
    )
    await renderWithProviders(<ElderScreen circle={circle} />)

    // приветствие зависит от часа: «Доброе утро», «Добрый день»…
    expect(await screen.findByText(/, Галина Ивановна\./)).toBeVisible()
    const take = await screen.findByRole('button', { name: /Я выпила таблетки/ })
    expect(take).toHaveTextContent('Дневные: Метформин и Кардиомагнил')
    expect(screen.getByRole('link', { name: /Позвонить Анне/ })).toHaveAttribute(
      'href',
      'tel:+79161234567',
    )

    await userEvent.click(take)
    await waitFor(() => expect(marked.sort()).toEqual(['i1', 'i2']))
    expect(await screen.findByRole('button', { name: /Таблетки выпиты/ })).toHaveAttribute(
      'aria-disabled',
      'true',
    )
  })

  it('«Нужна помощь» открывает экран с удержанием и «Отмена»', async () => {
    server.use(
      http.get('*/api/v1/circles/:id/intakes', () => HttpResponse.json([])),
      http.get('*/api/v1/circles/:id/sos', () => HttpResponse.json([])),
    )
    await renderWithProviders(<ElderScreen circle={circle} />)

    await userEvent.click(await screen.findByRole('button', { name: /Нужна помощь/ }))
    expect(screen.getByRole('alertdialog')).toBeVisible()
    expect(screen.getByRole('button', { name: /Нажмите и держите 3 секунды/ })).toBeVisible()
    await userEvent.click(screen.getByRole('button', { name: 'Отмена' }))
    expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument()
  })
})

describe('pillsNow', () => {
  const now = Date.parse('2026-10-23T10:30:00Z')
  const at = (iso: string, extra: Partial<Intake>): Intake => ({
    ...due,
    scheduledAt: iso,
    ...extra,
  })

  it('после отметки — «выпиты», через пару часов — следующий приём', () => {
    const taken = at('2026-10-23T10:00:00Z', {
      status: 'TAKEN',
      markedAt: '2026-10-23T10:05:00Z',
    })
    const evening = at('2026-10-23T17:00:00Z', {
      id: 'i3',
      status: 'SCHEDULED',
      localTime: '20:00',
    })
    expect(pillsNow([taken, evening], now).kind).toBe('done')
    expect(pillsNow([taken, evening], now + 3 * 60 * 60_000).kind).toBe('next')
    expect(pillsNow([], now).kind).toBe('none')
  })

  it('за 2 часа до приёма кнопка уже есть, раньше — только строка слева', () => {
    const lunch = at('2026-10-23T12:00:00Z', { status: 'SCHEDULED', localTime: '15:00' })
    expect(pillsNow([lunch], Date.parse('2026-10-23T10:30:00Z')).kind).toBe('soon')
    expect(pillsNow([lunch], Date.parse('2026-10-23T09:30:00Z')).kind).toBe('next')
  })
})

describe('Ранняя отметка', () => {
  it('сервер ответил 409 — «Ещё рано», без кнопки-заглушки на месте следующего приёма', async () => {
    const soon: Intake = {
      ...due,
      status: 'SCHEDULED',
      scheduledAt: new Date(Date.now() + 30 * 60_000).toISOString(),
    }
    server.use(
      http.get('*/api/v1/circles/:id/members', () => HttpResponse.json(members)),
      http.get('*/api/v1/circles/:id/contacts', () => HttpResponse.json([])),
      http.get('*/api/v1/circles/:id/intakes', () => HttpResponse.json([soon])),
      http.post('*/api/v1/circles/:id/intakes/:intakeId/mark', () =>
        HttpResponse.json({ title: 'Рано', status: 409 }, { status: 409 }),
      ),
    )
    await renderWithProviders(<ElderScreen circle={circle} />)

    const take = await screen.findByRole('button', { name: /Я выпила таблетки/ })
    expect(take).not.toHaveAttribute('aria-disabled')
    expect(
      screen.getByText(/Уже выпили\? Нажмите «Я выпила таблетки» — можно и раньше/),
    ).toBeVisible()
    await userEvent.click(take)
    expect(await screen.findByRole('alert')).toHaveTextContent(/Ещё рано — отметьте ближе к/)
  })
})

describe('Режим подопечного (SENIOR-02)', () => {
  const recipientMe = () =>
    http.get('*/api/v1/me', () =>
      HttpResponse.json({
        ...galina,
        email: 'g@example.com',
        emailVerified: true,
        timeZone: 'Europe/Moscow',
        createdAt: '2026-10-20T18:30:00Z',
      }),
    )

  it('«Как я себя чувствую»: три лица, «Плохо» уходит в дневник', async () => {
    const sent: { mood?: string } = {}
    server.use(
      recipientMe(),
      http.get('*/api/v1/circles/:id/members', () => HttpResponse.json(members)),
      http.get('*/api/v1/circles/:id/contacts', () => HttpResponse.json([])),
      http.get('*/api/v1/circles/:id/intakes', () => HttpResponse.json([])),
      http.get('*/api/v1/circles/:id/diary', () => HttpResponse.json({ items: [] })),
      http.post('*/api/v1/circles/:id/diary/wellbeing', async ({ request }) => {
        Object.assign(sent, await request.json())
        return HttpResponse.json(
          {
            id: 'w1',
            kind: 'WELLBEING',
            author: galina,
            createdAt: new Date().toISOString(),
            wellbeing: 1,
          },
          { status: 201 },
        )
      }),
    )
    await renderWithProviders(<ElderScreen circle={circle} />)

    await userEvent.click(await screen.findByRole('button', { name: /Как я себя чувствую/ }))
    expect(screen.getByRole('dialog', { name: 'Как вы себя чувствуете?' })).toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: 'Плохо' }))

    await waitFor(() => expect(sent.mood).toBe('BAD'))
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    expect(await screen.findByText(/Сегодня: плохо/)).toBeInTheDocument()
    expect(screen.getByText(/Семья увидит, что вам нехорошо/)).toBeInTheDocument()
  })

  it('сводка о визитах: «В … придёт Олег»', async () => {
    const later = new Date(Date.now() + 2 * 60 * 60_000)
    server.use(
      recipientMe(),
      http.get('*/api/v1/circles/:id/members', () => HttpResponse.json(members)),
      http.get('*/api/v1/circles/:id/contacts', () => HttpResponse.json([])),
      http.get('*/api/v1/circles/:id/intakes', () => HttpResponse.json([])),
      http.get('*/api/v1/circles/:id/duty-shifts', () => HttpResponse.json([])),
      http.get('*/api/v1/circles/:id/events', () =>
        HttpResponse.json([
          {
            eventId: 'e1',
            kind: 'VISIT',
            title: 'Олег',
            participants: [{ id: 'o', name: 'Олег Петров' }],
            createdBy: anna,
            date: '2026-12-08',
            localStart: '15:00',
            localEnd: '17:00',
            startsAt: later.toISOString(),
            endsAt: new Date(later.getTime() + 60 * 60_000).toISOString(),
            recurring: false,
          },
        ]),
      ),
    )
    await renderWithProviders(<ElderScreen circle={circle} />)

    expect(await screen.findByText('В 15:00 придёт Олег.')).toBeInTheDocument()
  })
})
