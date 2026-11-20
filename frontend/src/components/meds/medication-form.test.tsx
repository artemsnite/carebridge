import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HttpResponse, http } from 'msw'
import type { Circle, Medication, MedicationRequest } from '@/api/generated/model'
import { server } from '@/mocks/server'
import { renderWithProviders } from '@/test/render'
import { describeSchedule } from './labels'
import { MedicationForm } from './medication-form'

const circle: Circle = {
  id: '0b6e7c1e-0000-4000-8000-000000000001',
  name: 'Мама',
  careRecipientName: 'Галина Ивановна',
  timeZone: 'Europe/Moscow',
  role: 'OWNER',
  consentRecorded: true,
  createdAt: '2026-10-20T18:30:00Z',
}

/** Перехватывает POST препарата и возвращает тело запроса */
function captureCreate() {
  const sent: { body?: MedicationRequest } = {}
  server.use(
    http.post('*/api/v1/circles/:id/medications', async ({ request }) => {
      sent.body = (await request.json()) as MedicationRequest
      return HttpResponse.json(
        { ...sent.body, id: 'm1', circleId: circle.id, createdAt: '2026-10-23T10:00:00Z' },
        { status: 201 },
      )
    }),
  )
  return sent
}

async function fillBasics() {
  await userEvent.type(screen.getByLabelText('Название'), 'Метформин')
  await userEvent.type(screen.getByLabelText('Дозировка'), '500 мг')
  await userEvent.type(screen.getByLabelText('Сколько за раз'), '1 таблетка')
  await userEvent.selectOptions(screen.getByLabelText('Еда'), 'WITH_MEAL')
}

describe('MedicationForm (MED-01–03)', () => {
  it('каждый день в 13:00 и 20:00, курсом до даты', async () => {
    const sent = captureCreate()
    await renderWithProviders(<MedicationForm circle={circle} />)
    await fillBasics()

    const first = screen.getByLabelText('Время приёма 1')
    await userEvent.clear(first)
    await userEvent.type(first, '13:00')
    await userEvent.click(screen.getByRole('button', { name: 'Добавить время' }))
    await userEvent.type(screen.getByLabelText('Время приёма 2'), '20:00')
    await userEvent.click(screen.getByLabelText('Курсом до даты'))
    await userEvent.clear(screen.getByLabelText('Начало'))
    await userEvent.type(screen.getByLabelText('Начало'), '2026-10-23')
    await userEvent.type(screen.getByLabelText('Последний день'), '2026-11-20')
    await userEvent.click(screen.getByRole('button', { name: 'Добавить лекарство' }))

    await waitFor(() => expect(sent.body).toBeDefined())
    expect(sent.body).toEqual({
      name: 'Метформин',
      form: 'TABLET',
      dosage: '500 мг',
      amount: '1 таблетка',
      mealRelation: 'WITH_MEAL',
      schedule: {
        asNeeded: false,
        times: ['13:00', '20:00'],
        daysOfWeek: [],
        startDate: '2026-10-23',
        endDate: '2026-11-20',
      },
    })
  })

  it('по дням недели: без выбранного дня не сохраняет', async () => {
    const sent = captureCreate()
    await renderWithProviders(<MedicationForm circle={circle} />)
    await fillBasics()

    await userEvent.click(screen.getByLabelText('По дням недели'))
    await userEvent.click(screen.getByRole('button', { name: 'Добавить лекарство' }))
    expect(await screen.findByText('Выберите хотя бы один день')).toBeInTheDocument()
    expect(sent.body).toBeUndefined()

    await userEvent.click(screen.getByLabelText('пятница'))
    await userEvent.click(screen.getByLabelText('понедельник'))
    await userEvent.click(screen.getByRole('button', { name: 'Добавить лекарство' }))

    await waitFor(() => expect(sent.body?.schedule.daysOfWeek).toEqual([1, 5]))
    expect(sent.body?.schedule.times).toEqual(['08:00'])
    expect(sent.body?.schedule.endDate).toBeUndefined()
  })

  it('«по необходимости» — без времени и дней', async () => {
    const sent = captureCreate()
    await renderWithProviders(<MedicationForm circle={circle} />)
    await fillBasics()

    await userEvent.click(screen.getByLabelText('По необходимости'))
    expect(screen.queryByLabelText('Время приёма 1')).not.toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: 'Добавить лекарство' }))

    await waitFor(() => expect(sent.body?.schedule.asNeeded).toBe(true))
    expect(sent.body?.schedule.times).toEqual([])
    expect(sent.body?.schedule.daysOfWeek).toEqual([])
  })

  it('сиделке — только чтение, без кнопок правки', async () => {
    const medication: Medication = {
      id: 'm1',
      circleId: circle.id,
      name: 'Метформин',
      form: 'TABLET',
      dosage: '500 мг',
      mealRelation: 'WITH_MEAL',
      schedule: { asNeeded: false, times: ['13:00'], daysOfWeek: [], startDate: '2026-10-01' },
      createdAt: '2026-10-20T18:30:00Z',
    }
    await renderWithProviders(
      <MedicationForm circle={{ ...circle, role: 'CAREGIVER' }} medication={medication} />,
    )

    expect(screen.getByLabelText('Название')).toHaveAttribute('readonly')
    expect(screen.queryByRole('button', { name: 'Сохранить' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Отменить препарат' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /фото/ })).not.toBeInTheDocument()
  })
})

describe('describeSchedule', () => {
  const today = new Date('2026-10-23T10:00:00Z')

  it('пишет расписание одной строкой', () => {
    expect(
      describeSchedule(
        {
          asNeeded: false,
          times: ['20:00', '08:00'],
          startDate: '2026-10-01',
          endDate: '2026-11-20',
        },
        today,
      ),
    ).toBe('Каждый день в 08:00 и 20:00 · до 20 ноября')
    expect(
      describeSchedule(
        { asNeeded: false, times: ['09:00'], daysOfWeek: [5, 1, 3], startDate: '2026-10-01' },
        today,
      ),
    ).toBe('Пн, ср, пт в 09:00')
    expect(describeSchedule({ asNeeded: true, startDate: '2026-11-01' }, today)).toBe(
      'По необходимости · с 1 ноября',
    )
  })
})
