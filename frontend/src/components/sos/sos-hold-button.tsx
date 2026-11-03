import { type KeyboardEvent, useEffect, useRef, useState } from 'react'
import { cn } from '@/lib/utils'

/** Сколько держать, чтобы тревога ушла (решение спринта 3: по дизайну, а не «нажатие без удержания») */
export const HOLD_MS = 3000

/**
 * Полоса «Нужна помощь» (SOS-01): тревога уходит, только если держать её 3 секунды.
 * Отпустил раньше — ничего не отправлено. Заливка показывает, сколько осталось; с клавиатуры —
 * так же: держать пробел или Enter.
 */
export function SOSHoldButton({
  onTrigger,
  disabled = false,
  size = 'md',
  label = 'Нужна помощь',
}: {
  onTrigger: () => void
  disabled?: boolean
  size?: 'md' | 'lg'
  label?: string
}) {
  const [progress, setProgress] = useState(0)
  const started = useRef<number | null>(null)
  const frame = useRef<number>(0)

  const stop = () => {
    cancelAnimationFrame(frame.current)
    started.current = null
    setProgress(0)
  }

  const start = () => {
    if (disabled || started.current !== null) return
    started.current = performance.now()
    const tick = (now: number) => {
      if (started.current === null) return
      const value = Math.min((now - started.current) / HOLD_MS, 1)
      setProgress(value)
      if (value >= 1) {
        stop()
        onTrigger()
        return
      }
      frame.current = requestAnimationFrame(tick)
    }
    frame.current = requestAnimationFrame(tick)
  }

  // ушли с экрана посреди удержания — не оставляем таймер
  useEffect(() => () => cancelAnimationFrame(frame.current), [])

  const isHoldKey = (event: KeyboardEvent) => event.key === ' ' || event.key === 'Enter'
  const left = Math.ceil((1 - progress) * (HOLD_MS / 1000))
  const holding = progress > 0

  return (
    <button
      type="button"
      className={cn('cb-sos', size === 'lg' && 'cb-sos--lg')}
      disabled={disabled}
      aria-label={`${label}. Нажмите и держите 3 секунды`}
      onPointerDown={(event) => {
        // палец может съехать с полосы — удержание продолжается, пока его не отпустили
        event.currentTarget.setPointerCapture?.(event.pointerId)
        start()
      }}
      onPointerUp={stop}
      onPointerCancel={stop}
      onLostPointerCapture={stop}
      onKeyDown={(event) => {
        if (!isHoldKey(event)) return
        event.preventDefault()
        if (!event.repeat) start()
      }}
      onKeyUp={(event) => isHoldKey(event) && stop()}
      onBlur={stop}
      onContextMenu={(event) => event.preventDefault()}
    >
      <span className="cb-sos__fill" style={{ transform: `scaleX(${progress})` }} aria-hidden />
      <span className="cb-sos__text">
        <span className="cb-sos__label">{label}</span>
        <span className="cb-sos__hint">
          {holding ? 'Держите — тревога уйдёт всему кругу' : 'Нажмите и держите 3 секунды'}
        </span>
      </span>
      <span className="cb-sos__count" aria-hidden>
        {holding ? left : 'SOS'}
      </span>
    </button>
  )
}
