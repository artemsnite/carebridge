import { cn } from '@/lib/utils'

export interface TabsOption<T extends string> {
  value: T
  label: string
  /** Жёлтый счётчик «ждёт»; 0 не показывается */
  count?: number
}

/** Подчёркнутые текстовые вкладки над листом: «Сегодня · Все назначения» */
export function Tabs<T extends string>({
  value,
  options,
  onChange,
  label,
  className,
}: {
  value: T
  options: TabsOption<T>[]
  onChange: (value: T) => void
  /** Доступное имя группы вкладок: «Период» */
  label: string
  className?: string
}) {
  return (
    <div role="tablist" aria-label={label} className={cn('cb-tabs shrink-0', className)}>
      {options.map((option) => (
        <button
          key={option.value}
          type="button"
          role="tab"
          aria-selected={option.value === value}
          className="cb-tabs__item"
          onClick={() => onChange(option.value)}
        >
          {option.label}
          {option.count ? <span className="cb-tabs__count">{option.count}</span> : null}
        </button>
      ))}
    </div>
  )
}
