import { screen } from '@testing-library/react'
import type { Circle, CircleRole, MedicalCard } from '@/api/generated/model'
import { renderWithProviders } from '@/test/render'
import { CircleForm } from './circle-form'

const circle = (role: CircleRole): Circle => ({
  id: '0b6e7c1e-0000-4000-8000-000000000001',
  name: 'Мама',
  careRecipientName: 'Галина Ивановна',
  careRecipientAddress: 'ул. Лесная, 12, кв. 45',
  timeZone: 'Europe/Moscow',
  role,
  consentRecorded: true,
  createdAt: '2026-10-20T18:30:00Z',
})

const card: MedicalCard = { diagnoses: ['Гипертония'], allergies: [], bloodType: 'A_POSITIVE' }

describe('CircleForm — права по ролям (CIRCLE-05)', () => {
  it('сиделка видит подопечного и медкарточку без правки', async () => {
    await renderWithProviders(<CircleForm circle={circle('CAREGIVER')} medicalCard={card} />)

    expect(await screen.findByLabelText('Адрес')).toHaveAttribute('readonly')
    expect(screen.getByLabelText('Диагнозы')).toHaveValue('Гипертония')
    expect(screen.getByLabelText('Группа крови')).toHaveValue('A(II) Rh+')
    expect(screen.queryByRole('button', { name: 'Сохранить' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Добавить контакт' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Загрузить фото/ })).not.toBeInTheDocument()
  })

  it('родственник правит подопечного, но не участников', async () => {
    await renderWithProviders(<CircleForm circle={circle('RELATIVE')} medicalCard={card} />)

    expect(await screen.findByLabelText('Адрес')).not.toHaveAttribute('readonly')
    expect(screen.getByRole('button', { name: 'Сохранить' })).toBeInTheDocument()
    expect(await screen.findByRole('button', { name: 'Добавить контакт' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Пригласить' })).not.toBeInTheDocument()
  })
})
