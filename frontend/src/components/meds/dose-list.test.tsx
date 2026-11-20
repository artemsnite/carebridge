import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HttpResponse, http } from 'msw'
import type { Circle, CircleMember, Intake } from '@/api/generated/model'
import { DaySummary } from '@/components/record/day-summary'
import { server } from '@/mocks/server'
import { renderWithProviders } from '@/test/render'
import { intakeSummary } from './day-lines'
import { DoseList } from './dose-list'
import { describeEscalation, type People, toDoseRow, useDayIntakes } from './intakes'

const anna = { id: '1a2b3c4d-0000-4000-8000-000000000001', name: 'Анна Петрова' }
const oleg = { id: '1a2b3c4d-0000-4000-8000-000000000002', name: 'Олег Петров' }
const nina = { id: '1a2b3c4d-0000-4000-8000-000000000003', name: 'Нина Сергеевна' }
const galina = { id: '1a2b3c4d-0000-4000-8000-000000000004', name: 'Галина Ивановна' }

const circle: Circle = {
  id: '0b6e7c1e-0000-4000-8000-000000000001',
  name: 'Мама',
  careRecipientName: 'Галина Ивановна',
  timeZone: 'Europe/Moscow',
  role: 'OWNER',
  consentRecorded: true,
  createdAt: '2026-10-20T18:30:00Z',
}

const members: CircleMember[] = [
  { userId: anna.id, name: anna.name, email: 'a@example.com', role: 'OWNER', joinedAt: '' },
  { userId: oleg.id, name: oleg.name, email: 'o@example.com', role: 'RELATIVE', joinedAt: '' },
  { userId: nina.id, name: nina.name, email: 'n@example.com', role: 'CAREGIVER', joinedAt: '' },
  { userId: galina.id, name: galina.name, email: 'g@example.com', role: 'RECIPIENT', joinedAt: '' },
]

/** Как на экране: список из того же кеша, что опрашивает «Сегодня» */
function TodayList() {
  const intakes = useDayIntakes(circle.id).data
  return intakes ? <DoseList circle={circle} intakes={intakes} /> : null
}

const people: People = { circle, members, meId: anna.id, timeZone: 'Europe/Moscow' }

/** Метформин в 13:00 по Москве: напомнили маме, в 13:30 — вам, в 14:00 будет Олегу и Нине */
const due: Intake = {
  id: '9a9a9a9a-0000-4000-8000-000000000001',
  medicationId: 'm1',
  medicationName: 'Метформин',
  dosage: '500 мг',
  amount: '1 таблетка',
  mealRelation: 'WITH_MEAL',
  scheduledAt: '2026-10-23T10:00:00Z',
  localTime: '13:00',
  status: 'DUE',
  escalation: [
    { wave: 0, at: '2026-10-23T10:00:00Z', done: true, recipients: [galina] },
    { wave: 1, at: '2026-10-23T10:30:00Z', done: true, recipients: [anna] },
    { wave: 2, at: '2026-10-23T11:00:00Z', done: false, recipients: [oleg] },
  ],
}

describe('Приёмы на «Сегодня» (MED-04, MED-05)', () => {
  it('цепочка эскалации словами: напомнили маме, написали вам, далее — Олегу', () => {
    expect(describeEscalation(due.escalation, people)).toEqual([
      { time: '13:00', label: 'напомнили маме', done: true },
      { time: '13:30', label: 'написали вам', done: true },
      { time: '14:00', label: 'напишем Олегу', done: false },
    ])
  })

  it('время — в поясе родственника, рядом — время подопечного', () => {
    const row = toDoseRow(due, { ...people, timeZone: 'Asia/Yekaterinburg' })
    expect(row.time).toBe('15:00')
    expect(row.when).toBe('у них 13:00')
  })

  it('«Мама приняла» — одно нажатие, отметка с печатью «Принято · вы»', async () => {
    let sent: unknown
    let current: Intake[] = [due]
    server.use(
      http.get('*/api/v1/me', () =>
        HttpResponse.json({
          ...anna,
          email: 'a@example.com',
          emailVerified: true,
          timeZone: 'Europe/Moscow',
          createdAt: '2026-10-20T18:30:00Z',
        }),
      ),
      http.get('*/api/v1/circles/:id/members', () => HttpResponse.json(members)),
      http.get('*/api/v1/circles/:id/intakes', () => HttpResponse.json(current)),
      http.post('*/api/v1/circles/:id/intakes/:intakeId/mark', async ({ request }) => {
        sent = await request.json()
        current = [
          {
            ...due,
            status: 'TAKEN',
            markedBy: anna,
            markedAt: '2026-10-23T10:41:00Z',
            escalation: [],
          },
        ]
        return HttpResponse.json(current[0])
      }),
    )
    await renderWithProviders(<TodayList />)

    expect(await screen.findByText('Ждём отметку')).toBeInTheDocument()
    const trail = await screen.findByRole('list', { name: 'Кого уже предупредили' })
    expect(within(trail).getByText('далее: напишем Олегу')).toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Мама приняла' }))
    await waitFor(() => expect(sent).toEqual({ status: 'TAKEN' }))
    expect(await screen.findByText('Принято')).toBeInTheDocument()
    expect(screen.getByText('13:41 · вы')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Мама приняла' })).not.toBeInTheDocument()
  })

  it('сводка дня: принятое, ждущее и следующий приём', () => {
    const morning: Intake = {
      ...due,
      id: 'i0',
      medicationName: 'Эналаприл',
      scheduledAt: '2026-10-23T05:00:00Z',
      localTime: '08:00',
      status: 'TAKEN',
      markedBy: galina,
      markedAt: '2026-10-23T05:12:00Z',
      escalation: [],
    }
    const evening: Intake = {
      ...due,
      id: 'i2',
      scheduledAt: '2026-10-23T17:00:00Z',
      localTime: '20:00',
      status: 'SCHEDULED',
      escalation: [],
    }
    render(<DaySummary lines={intakeSummary([morning, due, evening], people, true)} />)

    expect(screen.getByText(/Утренние лекарства приняты в 08:12/)).toBeInTheDocument()
    expect(screen.getByText('ждём отметку с 13:00')).toBeInTheDocument()
    expect(screen.getByText(/напомнили маме и вам/)).toBeInTheDocument()
    expect(screen.getByText('Следующий приём — в 20:00: Метформин.')).toBeInTheDocument()
  })
})
