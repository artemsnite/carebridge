import { type ReactNode, useEffect } from 'react'
import { cn } from '@/lib/utils'

export interface DialogProps {
  open: boolean
  onClose: () => void
  title: string
  text?: ReactNode
  /** Кнопки столбиком: главное действие первым */
  actions?: ReactNode
  /** sheet — лист снизу, center — по центру, auto — лист на телефоне и по центру на компьютере */
  placement?: 'sheet' | 'center' | 'auto'
  /** false — нельзя закрыть по подложке и Escape (подтверждение закрытия тревоги) */
  dismissible?: boolean
  className?: string
  children?: ReactNode
}

/** Диалог подтверждения. Только для необратимого: остальное подтверждается отменой в течение 6 с. */
export function Dialog({
  open,
  onClose,
  title,
  text,
  actions,
  placement = 'auto',
  dismissible = true,
  className,
  children,
}: DialogProps) {
  useEffect(() => {
    if (!open || !dismissible) return
    const onKey = (event: KeyboardEvent) => {
      if (event.key === 'Escape') onClose()
    }
    document.addEventListener('keydown', onKey)
    return () => document.removeEventListener('keydown', onKey)
  }, [open, dismissible, onClose])

  if (!open) return null

  return (
    // biome-ignore lint/a11y/noStaticElementInteractions: клик по подложке дублирует Escape и кнопку «Не сейчас»
    // biome-ignore lint/a11y/useKeyWithClickEvents: с клавиатуры диалог закрывается по Escape
    <div
      className={cn(
        'cb-overlay',
        placement === 'center' && 'cb-overlay--center',
        placement === 'auto' && 'cb-overlay--auto',
      )}
      onClick={dismissible ? onClose : undefined}
    >
      {/* biome-ignore lint/a11y/useKeyWithClickEvents: клик только не даёт закрыть диалог по подложке */}
      <div
        className={cn('cb-dialog', className)}
        role="dialog"
        aria-modal="true"
        aria-label={title}
        onClick={(event) => event.stopPropagation()}
      >
        <h2 className="cb-dialog__title">{title}</h2>
        {text && <p className="cb-dialog__text">{text}</p>}
        {children && <div className="cb-dialog__body">{children}</div>}
        {actions && <div className="cb-dialog__actions">{actions}</div>}
      </div>
    </div>
  )
}
