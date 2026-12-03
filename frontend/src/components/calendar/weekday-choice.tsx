import { WEEKDAYS } from '@/components/meds/labels'

/** Дни недели кнопками-флажками «Пн Вт Ср …», как в расписании препарата */
export function WeekdayChoice({
  value,
  onChange,
  disabled = false,
}: {
  value: number[]
  onChange: (days: number[]) => void
  disabled?: boolean
}) {
  return (
    <div className="cb-choice">
      {WEEKDAYS.map((day) => (
        <label key={day.value} className="cb-choice__item" title={day.name}>
          <input
            type="checkbox"
            aria-label={day.name}
            disabled={disabled}
            checked={value.includes(day.value)}
            onChange={(event) =>
              onChange(
                event.target.checked
                  ? [...value, day.value]
                  : value.filter((item) => item !== day.value),
              )
            }
          />
          {day.short}
        </label>
      ))}
    </div>
  )
}
