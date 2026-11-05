import { cn } from '@/lib/utils'

/** Короткое подтверждение полосой внизу экрана; действие — обычно «Отменить». */
export function Toast({
  message,
  actionLabel,
  onAction,
  className,
}: {
  message: string
  actionLabel?: string
  onAction?: () => void
  className?: string
}) {
  return (
    <div className={cn('cb-toast', className)} role="status" aria-live="polite">
      <div className="cb-toast__msg">{message}</div>
      {actionLabel && (
        <button type="button" className="cb-toast__action" onClick={onAction}>
          {actionLabel}
        </button>
      )}
    </div>
  )
}
