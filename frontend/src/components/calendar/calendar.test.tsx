import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HttpResponse, http } from 'msw'
import type { Circle, Event, EventRequest } from '@/api/generated/model'
import { me } from '@/mocks/circles'
import { server } from '@/mocks/server'
import { renderWithProviders } from '@/test/render'
import { eventTitle } from './calendar-day'
import { EventForm } from './event-form'
import { describeDays, describeRecurrence, monthRange, weekRange, weekTitle } from './labels'
import { emptyEvent, eventSchema, toEventRequest } from './schemas'
import { calendarRights } from './use-calendar'

const circle: Circle = {
  id: '0b6e7c1e-0000-4000-8000-000000000001',
  name: 'Мама',
  careRecipientName: 'Галина Ивановна',
  timeZone: 'Europe/Moscow',
  role: 'OWNER',
  consentRecorded: true,
  createdAt: '2026-10-20T18:30:00Z',
}

describe('подписи календаря (CAL-02, CAL-03)', () => {
  it('повторения словами', () => {
    expect(describeRecurrence({ kind: 'WEEKLY', daysOfWeek: [2] })).toBe('Каждый вторник')
    expect(describeRecurrence({ kind: 'WEEKLY', daysOfWeek: [3] })).toBe('Каждую среду')
    expect(describeRecurrence({ kind: 'EVERY_N_DAYS', intervalDays: 2 })).toBe('Через день')
    expect(describeRecurrence({ kind: 'EVERY_N_DAYS', intervalDays: 5, until: '2027-05-31' })).toBe(
      'Каждые 5 дней · до 31 мая',
    )
    expect(describeDays([1, 2, 3, 4, 5])).toBe('Пн–пт')
    expect(describeDays([1, 3, 5])).toBe('Пн, ср, пт')
  })

  it('неделя с понедельника, месяц — целыми неделями', () => {
    expect(weekRange('2026-12-03')).toEqual({ from: '2026-11-30', to: '2026-12-06' })
    expect(weekTitle('2026-11-30', '2026-12-06')).toBe('30 ноября – 6 декабря')
    expect(monthRange('2026-12-15')).toEqual({ from: '2026-11-30', to: '2027-01-03' })
  })

  it('визит называется по тем, кто придёт', () => {
    const oleg = { id: 'u2', name: 'Олег Петров' }
    expect(eventTitle({ kind: 'VISIT', title: 'Олег', participants: [oleg] })).toBe('Придёт Олег')
    expect(eventTitle({ kind: 'VISIT', title: 'Олег с детьми', participants: [oleg] })).toBe(
      'Олег с детьми',
    )
    expect(
      eventTitle({ kind: 'DOCTOR_APPOINTMENT', title: 'Кардиолог', participants: [oleg] }),
    ).toBe('Кардиолог')
  })
})

describe('форма события', () => {
  it('конец раньше начала не проходит', () => {
    const values = { ...emptyEvent('2026-12-08', 'u1'), title: 'Олег', endTime: '14:00' }
    const result = eventSchema.safeParse(values)
    expect(result.success).toBe(false)
    expect(result.error?.issues[0]).toMatchObject({ path: ['endTime'], message: 'позже начала' })
  })

  it('«по дням недели» без дней не проходит', () => {
    const values = { ...emptyEvent('2026-12-08', 'u1'), title: 'Олег', repeat: 'weekly' as const }
    expect(eventSchema.safeParse(values).success).toBe(false)
  })

  it('«через день» уходит правилом EVERY_N_DAYS', () => {
    const values = {
      ...emptyEvent('2026-12-08', 'u1'),
      title: ' Нина ',
      repeat: 'everyN' as const,
      intervalDays: 2,
    }
    expect(toEventRequest(values)).toEqual({
      kind: 'VISIT',
      title: 'Нина',
      date: '2026-12-08',
      startTime: '15:00',
      participantIds: ['u1'],
      recurrence: { kind: 'EVERY_N_DAYS', intervalDays: 2 },
    })
  })

  it('каждый вторник — на сервер', async () => {
    const sent: { body?: EventRequest } = {}
    server.use(
      http.post('*/api/v1/circles/:id/events', async ({ request }) => {
        sent.body = (await request.json()) as EventRequest
        return HttpResponse.json(
          {
            ...sent.body,
            id: 'e1',
            participants: [],
            createdBy: { id: me.id, name: me.name },
            createdAt: '2026-12-03T09:00:00Z',
          },
          { status: 201 },
        )
      }),
    )
    await renderWithProviders(<EventForm circle={circle} date="2026-12-08" />)

    await userEvent.type(await screen.findByLabelText('Название'), 'Олег')
    await userEvent.click(screen.getByLabelText('По дням недели'))
    await userEvent.click(screen.getByLabelText('вторник'))
    await userEvent.click(screen.getByRole('button', { name: 'Добавить событие' }))

    await waitFor(() => expect(sent.body).toBeDefined())
    expect(sent.body).toMatchObject({
      kind: 'VISIT',
      title: 'Олег',
      date: '2026-12-08',
      startTime: '15:00',
      participantIds: [me.id],
      recurrence: { kind: 'WEEKLY', daysOfWeek: [2] },
    })
  })

  it('сиделка не меняет чужое событие — кнопок правки нет', async () => {
    const event: Event = {
      id: 'e1',
      kind: 'DOCTOR_APPOINTMENT',
      title: 'Приём у кардиолога',
      date: '2026-12-08',
      startTime: '11:00',
      participants: [],
      createdBy: { id: 'someone-else', name: 'Анна Петрова' },
      createdAt: '2026-12-03T09:00:00Z',
    }
    await renderWithProviders(
      <EventForm circle={{ ...circle, role: 'CAREGIVER' }} event={event} date={event.date} />,
    )

    expect(await screen.findByText(/Менять это событие может семья/)).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Сохранить' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Удалить событие' })).not.toBeInTheDocument()
  })
})

describe('права в календаре (CAL-01–03)', () => {
  it('сиделка — свои события и своё дежурство, подопечный только смотрит', () => {
    const caregiver = calendarRights({ ...circle, role: 'CAREGIVER' }, 'nina')
    expect(caregiver.addEvents).toBe(true)
    expect(caregiver.editEvent('nina')).toBe(true)
    expect(caregiver.editEvent('anna')).toBe(false)
    expect(caregiver.editDuty('anna')).toBe(false)
    expect(caregiver.dutyForOthers).toBe(false)

    const recipient = calendarRights({ ...circle, role: 'RECIPIENT' }, 'galina')
    expect(recipient.addEvents).toBe(false)
    expect(recipient.addDuties).toBe(false)

    const relative = calendarRights({ ...circle, role: 'RELATIVE' }, 'oleg')
    expect(relative.editEvent('anna')).toBe(true)
    expect(relative.editDuty('nina')).toBe(true)
  })
})
