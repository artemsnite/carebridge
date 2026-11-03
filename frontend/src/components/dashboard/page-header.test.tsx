import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { PageHeader } from './page-header'

describe('PageHeader', () => {
  it('без onBack не показывает «Назад»', () => {
    render(<PageHeader eyebrow="Мамин круг" title="Настройки круга" />)

    expect(screen.getByRole('heading', { name: 'Настройки круга' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Назад' })).not.toBeInTheDocument()
  })

  it('«Назад» вызывает onBack', async () => {
    const onBack = vi.fn()
    render(<PageHeader eyebrow="Мамин круг" title="Настройки круга" onBack={onBack} />)

    await userEvent.click(screen.getByRole('button', { name: 'Назад' }))
    expect(onBack).toHaveBeenCalledOnce()
  })
})
