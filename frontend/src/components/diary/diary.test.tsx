import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { HttpResponse, http } from 'msw'
import type { Circle, DiaryEntry, DiaryEntryRequest } from '@/api/generated/model'
import { me } from '@/mocks/circles'
import { server } from '@/mocks/server'
import { renderWithProviders } from '@/test/render'
import { DiaryForm } from './diary-form'
import { describeVitals } from './labels'
import { diarySchema, emptyDiary, parseNumber, toDiaryRequest } from './schemas'
import { diaryRights } from './use-diary'

const circle: Circle = {
  id: '0b6e7c1e-0000-4000-8000-000000000001',
  name: 'Мама',
  careRecipientName: 'Галина Ивановна',
  timeZone: 'Europe/Moscow',
  role: 'CAREGIVER',
  consentRecorded: true,
  createdAt: '2026-10-20T18:30:00Z',
}

const withVitals = (vitals: Partial<ReturnType<typeof emptyDiary>['vitals']>) => ({
  ...emptyDiary(),
  vitals: { ...emptyDiary().vitals, ...vitals },
})

describe('показатели (LOG-02)', () => {
  it('давление 300/200 не проходит — ошибка у каждого поля', () => {
    const result = diarySchema.safeParse(withVitals({ systolic: '300', diastolic: '200' }))
    expect(result.success).toBe(false)
    expect(result.error?.issues.map((issue) => issue.path.join('.'))).toEqual([
      'vitals.systolic',
      'vitals.diastolic',
    ])
  })

  it('давление — только парой', () => {
    const result = diarySchema.safeParse(withVitals({ systolic: '146' }))
    expect(result.error?.issues[0]).toMatchObject({
      path: ['vitals', 'diastolic'],
      message: 'и нижнее',
    })
  })

  it('температура с запятой', () => {
    expect(parseNumber('36,6')).toBe(36.6)
    expect(parseNumber('')).toBeUndefined()
    expect(parseNumber('abc')).toBeNaN()
    expect(
      toDiaryRequest({
        ...withVitals({ systolic: '146', diastolic: '90', pulse: '80', temperature: '36,6' }),
        text: '  Погуляли  ',
        wellbeing: 4,
      }),
    ).toEqual({
      text: 'Погуляли',
      wellbeing: 4,
      vitals: { systolic: 146, diastolic: 90, pulse: 80, temperature: 36.6 },
    })
  })

  it('пустую запись не отправить', () => {
    expect(diarySchema.safeParse(emptyDiary()).success).toBe(false)
  })

  it('строка показателей', () => {
    expect(describeVitals({ systolic: 146, diastolic: 90, pulse: 80, temperature: 36.6 })).toBe(
      'давление 146/90 · пульс 80 · температура 36,6 °C',
    )
  })
})

describe('DiaryForm (LOG-01)', () => {
  it('самочувствие, заметка и давление — на сервер', async () => {
    const sent: { body?: DiaryEntryRequest } = {}
    server.use(
      http.post('*/api/v1/circles/:id/diary', async ({ request }) => {
        sent.body = (await request.json()) as DiaryEntryRequest
        return HttpResponse.json(
          {
            id: 'd1',
            kind: 'NOTE',
            author: { id: me.id, name: me.name },
            createdAt: '2026-12-08T13:20:00Z',
            ...sent.body,
          },
          { status: 201 },
        )
      }),
    )
    await renderWithProviders(<DiaryForm circle={circle} />)

    await userEvent.click(await screen.findByLabelText(/^4/))
    await userEvent.type(screen.getByLabelText('Что было'), 'Погуляли полчаса')
    await userEvent.type(screen.getByLabelText('Верхнее давление'), '146')
    await userEvent.type(screen.getByLabelText('Нижнее давление'), '90')
    await userEvent.type(screen.getByLabelText('Пульс'), '80')
    await userEvent.click(screen.getByRole('button', { name: 'Записать' }))

    await waitFor(() => expect(sent.body).toBeDefined())
    expect(sent.body).toEqual({
      text: 'Погуляли полчаса',
      wellbeing: 4,
      vitals: { systolic: 146, diastolic: 90, pulse: 80 },
    })
  })

  it('ошибку сервера по показателю показывает у поля', async () => {
    server.use(
      http.post('*/api/v1/circles/:id/diary', () =>
        HttpResponse.json(
          {
            title: 'Проверьте поля',
            status: 400,
            errors: [{ field: 'vitals.pulse', message: 'от 30 до 220' }],
          },
          { status: 400 },
        ),
      ),
    )
    await renderWithProviders(<DiaryForm circle={circle} />)

    await userEvent.type(await screen.findByLabelText('Пульс'), '80')
    await userEvent.click(screen.getByRole('button', { name: 'Записать' }))

    expect(await screen.findByText('от 30 до 220')).toBeInTheDocument()
    expect(screen.getByLabelText('Пульс')).toHaveAttribute('aria-invalid', 'true')
  })
})

describe('права в дневнике', () => {
  const entry = (authorId: string, kind: DiaryEntry['kind'] = 'NOTE'): DiaryEntry => ({
    id: 'd1',
    kind,
    author: { id: authorId, name: 'Кто-то' },
    createdAt: '2026-12-08T13:20:00Z',
  })

  it('править — только автор, подопечный не пишет', () => {
    const nina = diaryRights(circle, 'nina')
    expect(nina.write).toBe(true)
    expect(nina.edit(entry('nina'))).toBe(true)
    expect(nina.edit(entry('anna'))).toBe(false)
    expect(nina.edit(entry('nina', 'SOS_RESOLVED'))).toBe(false)
    expect(diaryRights({ ...circle, role: 'RECIPIENT' }, 'galina').write).toBe(false)
    expect(diaryRights({ ...circle, role: 'OWNER' }, 'anna').remove(entry('nina'))).toBe(true)
  })
})
