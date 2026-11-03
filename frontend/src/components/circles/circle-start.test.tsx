import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { CircleStart, parseInviteCode } from './circle-start'

describe('parseInviteCode', () => {
  it('оставляет код как есть', () => {
    expect(parseInviteCode('  KRG-4817 ')).toBe('KRG-4817')
  })

  it('достаёт код из вставленной ссылки', () => {
    expect(parseInviteCode('https://carebridge.ru/invite/abc123?utm=mail')).toBe('abc123')
  })
})

describe('CircleStart', () => {
  it('здоровается по имени и ведёт к созданию круга', async () => {
    const onCreate = vi.fn()
    render(<CircleStart name="Аня Петрова" onCreate={onCreate} onJoin={vi.fn()} />)

    expect(screen.getByRole('heading', { name: 'Здравствуйте, Аня' })).toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: 'Создать круг' }))
    expect(onCreate).toHaveBeenCalledOnce()
  })

  it('без кода не даёт присоединиться, с кодом — передаёт его', async () => {
    const onJoin = vi.fn()
    render(<CircleStart name="Аня" onCreate={vi.fn()} onJoin={onJoin} />)

    const join = screen.getByRole('button', { name: 'Присоединиться' })
    expect(join).toBeDisabled()

    await userEvent.type(screen.getByLabelText('Код из приглашения'), 'KRG-4817{Enter}')
    expect(onJoin).toHaveBeenCalledWith('KRG-4817')
  })
})
