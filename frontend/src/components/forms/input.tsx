import { type ComponentProps, useId } from 'react'
import { AlertCircleIcon } from '@/components/icons/bulk/alert-circle'
import { cn } from '@/lib/utils'

export interface InputProps extends Omit<ComponentProps<'input'>, 'size'> {
  label?: string
  hint?: string
  /** Заменяет подсказку; говорит, что ввести, а не что сломалось */
  error?: string
  /** «мм рт. ст.», «уд/мин», «ммоль/л» */
  unit?: string
  /** lg — серифные цифры для показаний */
  size?: 'md' | 'lg'
}

/** Поле в рамке: рамка 2px чернилами, подпись всегда над полем. Для показаний, диалогов и строк. */
export function Input({
  label,
  hint,
  error,
  unit,
  size = 'md',
  id,
  disabled = false,
  className,
  ...props
}: InputProps) {
  const autoId = useId()
  const fieldId = id ?? autoId
  const describedBy = error ? `${fieldId}-error` : hint ? `${fieldId}-hint` : undefined

  return (
    <div
      className={cn(
        'cb-field',
        error && 'cb-field--error',
        disabled && 'cb-field--disabled',
        className,
      )}
    >
      {label && (
        <label className="cb-field__label" htmlFor={fieldId}>
          {label}
        </label>
      )}
      <div className="cb-field__control">
        <input
          id={fieldId}
          className={cn('cb-field__input', size === 'lg' && 'cb-field__input--lg')}
          disabled={disabled}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy}
          {...props}
        />
        {unit && <span className="cb-field__adorn">{unit}</span>}
      </div>
      {error ? (
        <div className="cb-field__error" id={`${fieldId}-error`}>
          <AlertCircleIcon size={18} className="cb-icon" />
          {error}
        </div>
      ) : (
        hint && (
          <div className="cb-field__hint" id={`${fieldId}-hint`}>
            {hint}
          </div>
        )
      )}
    </div>
  )
}
