import { type ComponentProps, type ReactNode, useId } from 'react'
import { cn } from '@/lib/utils'

export interface NotebookFieldProps extends ComponentProps<'input'> {
  label: string
  /** Коротко, со строчной, до 4 слов — «видно при тревоге». Обрезается, не переносится */
  hint?: string
  /** Заменяет подсказку, глиной; линия значения тоже становится глиной. Говорит, что ввести */
  error?: string
  /** На обе колонки (адрес, заметки) */
  wide?: boolean
  /**
   * Свой контрол вместо встроенного input, например <select className="cb-nb__input">.
   * Передайте ему тот же `id`, что и полю, — к нему привязана подпись.
   */
  children?: ReactNode
}

/** Поле, вписанное в NotebookForm: подпись на одной линейке, значение на следующей, без рамки. */
export function NotebookField({
  label,
  hint,
  error,
  wide = false,
  disabled = false,
  id,
  className,
  children,
  ...props
}: NotebookFieldProps) {
  const autoId = useId()
  const fieldId = id ?? autoId
  const note = error || hint
  const noteId = note ? `${fieldId}-${error ? 'error' : 'hint'}` : undefined

  return (
    <div
      className={cn(
        'cb-nb__field',
        wide && 'cb-nb__field--wide',
        error && 'cb-nb__field--error',
        disabled && 'cb-nb__field--disabled',
        className,
      )}
    >
      <div className="cb-nb__slot">
        <label className="cb-nb__label" htmlFor={fieldId}>
          {label}
        </label>
        {note && (
          <span id={noteId} className="cb-nb__hint" role={error ? 'alert' : undefined}>
            {note}
          </span>
        )}
      </div>
      <div className="cb-nb__control">
        {children ?? (
          <input
            id={fieldId}
            className="cb-nb__input"
            disabled={disabled}
            aria-invalid={error ? true : undefined}
            aria-describedby={noteId}
            {...props}
          />
        )}
      </div>
    </div>
  )
}
