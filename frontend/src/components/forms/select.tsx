import { type ComponentProps, useId } from 'react'
import { cn } from '@/lib/utils'

export interface SelectProps extends ComponentProps<'select'> {
  label?: string
  /** value → подпись; порядок — порядок в списке */
  options: Record<string, string>
}

/** Выбор из списка в поле с рамкой — как Input, но <select>. Подпись всегда над полем. */
export function Select({ label, options, id, className, ...props }: SelectProps) {
  const autoId = useId()
  const fieldId = id ?? autoId

  return (
    <div className={cn('cb-field', className)}>
      {label && (
        <label className="cb-field__label" htmlFor={fieldId}>
          {label}
        </label>
      )}
      <div className="cb-field__control">
        <select id={fieldId} className="cb-field__input" {...props}>
          {Object.entries(options).map(([value, text]) => (
            <option key={value} value={value}>
              {text}
            </option>
          ))}
        </select>
      </div>
    </div>
  )
}
