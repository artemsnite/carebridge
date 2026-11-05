import type { ReactNode } from 'react'
import { RefreshIcon } from '@/components/icons/bulk/refresh'
import { WifiOff01Icon } from '@/components/icons/bulk/wifi-off-01'
import type { BulkIcon } from '@/lib/create-bulk-icon'
import { cn } from '@/lib/utils'

export type NoticeTone = 'info' | 'error' | 'attention' | 'done' | 'offline'

const LABELS: Record<NoticeTone, string> = {
  info: 'К сведению',
  error: 'Не обновилось',
  attention: 'Нужно внимание',
  done: 'Готово',
  offline: 'Нет связи',
}

const ICONS: Partial<Record<NoticeTone, BulkIcon>> = {
  offline: WifiOff01Icon,
  error: RefreshIcon,
}

export interface NoticeProps {
  tone?: NoticeTone
  /** Подпись сверху; по умолчанию своя у каждого тона: «Нет связи», «Не обновилось» … */
  label?: string
  title?: ReactNode
  text?: ReactNode
  /** Справа, обычно подчёркнутое слово: «Повторить» */
  action?: ReactNode
  className?: string
}

/** Плашка во всю ширину листа: нет связи, не обновилось, к сведению. Не всплывает и не закрывается. */
export function Notice({ tone = 'info', label, title, text, action, className }: NoticeProps) {
  const Icon = ICONS[tone]
  return (
    <div
      className={cn('cb-notice', `cb-notice--${tone}`, className)}
      role={tone === 'error' ? 'alert' : 'status'}
    >
      <div className="cb-notice__body">
        <div className="cb-notice__label cb-eyebrow">
          {Icon && <Icon size={16} className="cb-icon" />}
          {label ?? LABELS[tone]}
        </div>
        {title && <div className="cb-notice__title">{title}</div>}
        {text && <div>{text}</div>}
      </div>
      {action && <div className="cb-notice__action">{action}</div>}
    </div>
  )
}
