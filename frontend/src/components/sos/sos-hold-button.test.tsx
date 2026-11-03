import { act, fireEvent, render, screen } from '@testing-library/react'
import { HOLD_MS, SOSHoldButton } from './sos-hold-button'

describe('SOSHoldButton (SOS-01)', () => {
  beforeEach(() => {
    vi.useFakeTimers({
      toFake: ['requestAnimationFrame', 'cancelAnimationFrame', 'performance', 'setTimeout'],
    })
  })
  afterEach(() => vi.useRealTimers())

  const button = () => screen.getByRole('button', { name: /Нужна помощь/ })

  it('отпустил раньше 3 секунд — ничего не отправлено', () => {
    const onTrigger = vi.fn()
    render(<SOSHoldButton onTrigger={onTrigger} />)

    fireEvent.pointerDown(button(), { pointerId: 1 })
    act(() => vi.advanceTimersByTime(HOLD_MS - 500))
    fireEvent.pointerUp(button(), { pointerId: 1 })
    act(() => vi.advanceTimersByTime(HOLD_MS))

    expect(onTrigger).not.toHaveBeenCalled()
  })

  it('удержание 3 секунды поднимает тревогу один раз', () => {
    const onTrigger = vi.fn()
    render(<SOSHoldButton onTrigger={onTrigger} />)

    fireEvent.pointerDown(button(), { pointerId: 1 })
    act(() => vi.advanceTimersByTime(HOLD_MS + 100))
    fireEvent.pointerUp(button(), { pointerId: 1 })

    expect(onTrigger).toHaveBeenCalledOnce()
  })

  it('с клавиатуры — держать пробел', () => {
    const onTrigger = vi.fn()
    render(<SOSHoldButton onTrigger={onTrigger} />)

    fireEvent.keyDown(button(), { key: ' ' })
    act(() => vi.advanceTimersByTime(HOLD_MS + 100))

    expect(onTrigger).toHaveBeenCalledOnce()
  })
})
