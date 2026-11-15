import type { ComponentProps, ReactNode } from 'react'
import { cn } from '@/lib/utils'

/* На компьютере формы входа пишутся прямо в тетради (см. NotebookPage): шаг линовки 40px, каждая
   строка формы — ровно один промежуток между линиями, поле — это и есть промежуток.
   На телефоне линовки нет: поле в рамке, подпись над ним, как в макете «Вход и регистрация». */

/** Однострочный текст садится на нижнюю линию промежутка */
export const onLine = 'md:h-10 md:leading-10 md:translate-y-2'
/** Многострочный текст: каждая строка — свой промежуток */
export const onLines = 'md:min-h-10 md:leading-10 md:translate-y-2'

const field = cn(
  'flex transition-colors duration-(--dur-fast)',
  // телефон: поле в рамке 2px, фокус — синей рамкой с ореолом
  'min-h-13 rounded-sm border-2 border-(--control-border) bg-sheet focus-within:border-(--action) focus-within:shadow-[0_0_0_3px_var(--action-tint)]',
  // компьютер: промежуток между линиями, фокус — линия ручкой снизу
  'md:-mx-2 md:h-10 md:min-h-0 md:rounded-none md:border-0 md:bg-transparent md:focus-within:shadow-[inset_0_-2px_0_var(--action)]',
)
const fieldInput =
  'min-h-12 min-w-0 flex-1 bg-transparent px-3.5 text-base leading-6 text-ink outline-none placeholder:text-pencil md:h-full md:min-h-0 md:px-2 md:pt-4'

/**
 * Лист для формы входа. На компьютере — линовка с шагом 40px (линия — нижний пиксель каждого
 * промежутка) и розовая линия поля слева; на телефоне — чистый лист.
 */
export function NotebookPage({ className, children }: { className?: string; children: ReactNode }) {
  return (
    <div
      className={cn(
        'overflow-y-auto bg-sheet md:cb-paper-lined md:bg-local md:bg-[length:100%_40px]',
        className,
      )}
    >
      <div className="relative min-h-full px-5 pt-7 pb-10 md:pt-30 md:pr-10 md:pl-[calc(var(--margin-col)+2.5rem)] md:[--margin-col:88px]">
        <span
          className="pointer-events-none absolute inset-y-0 left-(--margin-col) w-[1.5px] bg-margin max-md:hidden"
          aria-hidden="true"
        />
        {children}
      </div>
    </div>
  )
}

/**
 * Заголовок формы: на компьютере — на две строки тетради, на телефоне — над подписью «Семейная тетрадь».
 * Длинный заголовок («Почта подтверждена») переносится: каждая его строка — ещё две строки тетради,
 * поэтому высота минимальная, а не фиксированная — иначе перенос наезжает на текст ниже.
 */
export function NotebookTitle({ children }: { children: ReactNode }) {
  return (
    <div className="mb-6 flex flex-col gap-0.5 md:mb-0">
      <span className="cb-eyebrow md:hidden">Семейная тетрадь</span>
      <h1 className="font-serif text-(length:--type-page-title-size) leading-(--type-page-title-leading) font-semibold tracking-(--tracking-tight) text-ink md:min-h-20 md:translate-y-4.5 md:text-3xl md:leading-20">
        {children}
      </h1>
    </div>
  )
}

/** Обычный текст на строках тетради: пояснение под заголовком, итог действия */
export function NotebookText({ children, className }: { children: ReactNode; className?: string }) {
  return <p className={cn('mb-4 text-base text-ink-2 md:mb-0', onLines, className)}>{children}</p>
}

/** Строка с ошибкой — глиной, не красным: красный в продукте только у SOS */
export function NotebookError({ id, children }: { id?: string; children?: ReactNode }) {
  return (
    <p id={id} className={cn('mt-1.5 text-sm font-semibold text-clay md:mt-0', onLines)}>
      {children}
    </p>
  )
}

/** Ошибка всей формы. Строка есть всегда — пустая служит отступом перед кнопкой, и вёрстка не прыгает. */
export function NotebookFormError({ children }: { children?: ReactNode }) {
  return (
    <p
      role="alert"
      className={cn(
        'text-sm font-semibold text-clay empty:hidden max-md:mb-4 md:empty:block',
        onLines,
      )}
    >
      {children}
    </p>
  )
}

interface NotebookFieldProps extends ComponentProps<'input'> {
  id: string
  label: string
  error?: string
  /** Справа от подписи, например «Забыли пароль?» */
  labelAside?: ReactNode
  /** Справа в строке ввода, например «Показать» */
  trailing?: ReactNode
}

/** Подпись на одной строке, ввод — на следующей, ошибка — ещё строкой ниже. */
export function NotebookField({
  id,
  label,
  error,
  labelAside,
  trailing,
  ...props
}: NotebookFieldProps) {
  const errorId = `${id}-error`

  return (
    <div className="mb-4.5 flex flex-col gap-1.5 md:contents">
      <div className={cn('flex items-baseline justify-between gap-3', onLine)}>
        <label htmlFor={id} className="text-sm font-semibold text-ink md:text-base">
          {label}
        </label>
        {labelAside}
      </div>
      <div
        className={cn(
          field,
          error &&
            'border-(--missed) md:shadow-[inset_0_-2px_0_var(--missed)] md:focus-within:shadow-[inset_0_-2px_0_var(--missed)]',
        )}
      >
        <input
          id={id}
          aria-invalid={error ? true : undefined}
          aria-describedby={error ? errorId : undefined}
          className={fieldInput}
          {...props}
        />
        {trailing}
      </div>
      {error && <NotebookError id={errorId}>{error}</NotebookError>}
    </div>
  )
}

export function ShowPasswordToggle({
  controls,
  shown,
  onToggle,
}: {
  controls: string
  shown: boolean
  onToggle: () => void
}) {
  return (
    <button
      type="button"
      onClick={onToggle}
      aria-controls={controls}
      aria-pressed={shown}
      className="min-w-12 border-l border-rule px-3.5 leading-6 font-semibold text-primary transition-colors duration-(--dur-fast) hover:bg-accent md:border-0 md:px-4"
    >
      {shown ? 'Скрыть' : 'Показать'}
    </button>
  )
}

/** Кнопка формы: на компьютере — в одну строку тетради, на телефоне — крупная, во всю ширину */
export const notebookSubmit = 'min-h-14 text-lg md:min-h-10 md:text-base'
