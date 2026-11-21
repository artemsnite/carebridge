import type { ReactNode } from 'react'
import { Button, Mark, Stamp } from '@/components/core'
import { cn } from '@/lib/utils'

/**
 * later — время не пришло · due — пора принять · late — ждём отметку, идёт эскалация ·
 * taken — принято · skipped — пропущено
 */
export type DoseStatus = 'later' | 'due' | 'late' | 'taken' | 'skipped'

export interface EscalationTrailItem {
  /** «13:30» — когда отправлено или будет отправлено */
  time: string
  /** «написали вам»; у будущего шага — «напишем Олегу», «далее:» добавит строка */
  label: string
  done: boolean
}

export interface DoseRowProps {
  id?: string
  /** Время на поле слева, «13:00» */
  time: string
  /** Под временем: «день», «у мамы 13:00» */
  when?: string
  name: string
  /** «500 мг · 1 таблетка · во время еды» */
  meta?: string
  /** Указания и комментарий к отметке — курсивом, как запись от руки */
  note?: ReactNode
  status: DoseStatus
  /** «мама», «Нина», «вы» */
  takenBy?: string
  takenAt?: string
  escalation?: EscalationTrailItem[]
  /** Только что отмечено — печать «ударяет» один раз */
  fresh?: boolean
  /** Подсветка строки, к которой пришли из уведомления */
  highlighted?: boolean
  confirmLabel?: string
  confirming?: boolean
  skipping?: boolean
  onConfirm?: () => void
  onSkip?: () => void
  /** Ошибка отметки — под кнопками */
  error?: string
  className?: string
}

const ROW: Partial<Record<DoseStatus, string>> = {
  due: 'cb-row--attention',
  late: 'cb-row--attention',
  later: 'cb-row--later',
}

/**
 * Строка приёма в тетради (MED-04, MED-05): время на поле, препарат на линии, статус печатью или
 * маркером, у неотмеченного — цепочка «кого уже предупредили» и одна кнопка отметки.
 */
export function DoseRow({
  id,
  time,
  when,
  name,
  meta,
  note,
  status,
  takenBy,
  takenAt,
  escalation,
  fresh = false,
  highlighted = false,
  confirmLabel = 'Отметить приём',
  confirming = false,
  skipping = false,
  onConfirm,
  onSkip,
  error,
  className,
}: DoseRowProps) {
  const waiting = status === 'due' || status === 'late'

  return (
    <div
      id={id}
      className={cn('cb-row', ROW[status], highlighted && 'cb-row--highlight', className)}
    >
      <div className="cb-row__gutter">
        <div className="cb-row__time">{waiting ? <Mark>{time}</Mark> : time}</div>
        {when && <div className="cb-row__when">{when}</div>}
      </div>
      <div className="cb-row__body">
        <div className="cb-row__title">{name}</div>
        {meta && <div className="cb-row__meta">{meta}</div>}
        {note && <p className="cb-note">{note}</p>}

        {status === 'taken' && (
          <div className="cb-row__status">
            <Stamp fresh={fresh} meta={[takenAt, takenBy].filter(Boolean).join(' · ')}>
              Принято
            </Stamp>
          </div>
        )}
        {status === 'skipped' && (
          <div className="cb-row__status">
            <Stamp tone="neutral" fresh={fresh} meta={takenBy}>
              Пропущено
            </Stamp>
          </div>
        )}
        {status === 'due' && (
          <div className="cb-row__status">
            <Mark>Пора принять</Mark>
          </div>
        )}
        {status === 'late' && (
          <div className="cb-row__status">
            <Mark>Ждём отметку</Mark>
          </div>
        )}
        {waiting && escalation && escalation.length > 0 && (
          <ul className="cb-row__trail" aria-label="Кого уже предупредили">
            {escalation.map((step) => (
              <li
                key={`${step.time}-${step.label}`}
                className={cn('cb-row__trail-item', !step.done && 'cb-row__trail-item--next')}
              >
                <b>{step.time}</b>
                <span>{step.done ? step.label : `далее: ${step.label}`}</span>
              </li>
            ))}
          </ul>
        )}

        {waiting && onConfirm && (
          <div className="cb-row__actions">
            <Button loading={confirming} disabled={skipping} onClick={onConfirm}>
              {confirmLabel}
            </Button>
            {onSkip && (
              <Button variant="quiet" loading={skipping} disabled={confirming} onClick={onSkip}>
                Пропустить
              </Button>
            )}
          </div>
        )}
        {error && (
          <p role="alert" className="mt-2 text-sm font-semibold text-clay">
            {error}
          </p>
        )}
      </div>
    </div>
  )
}
