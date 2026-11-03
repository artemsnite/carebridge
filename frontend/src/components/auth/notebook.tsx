import type { ComponentProps, ReactNode } from 'react'
import { cn } from '@/lib/utils'

/* Формы пишутся прямо в тетради (см. NotebookPage): шаг линовки 40px, каждая строка формы —
   ровно один промежуток между линиями. Поле — это и есть промежуток: без рамки, линии сверху и снизу. */

/** Однострочный текст садится на нижнюю линию промежутка */
export const onLine = 'h-10 leading-10 translate-y-2'
/** Многострочный текст: каждая строка — свой промежуток */
export const onLines = 'min-h-10 leading-10 translate-y-2'

const field =
  '-mx-2 flex h-10 transition-colors duration-(--dur-fast) focus-within:shadow-[inset_0_-2px_0_var(--action)]'
const fieldInput =
  'h-full min-w-0 flex-1 bg-transparent px-2 pt-4 text-base leading-6 text-ink outline-none placeholder:text-pencil'

/** Лист тетради: линовка с шагом 40px (линия — нижний пиксель каждого промежутка) и розовая линия поля слева. */
export function NotebookPage({ className, children }: { className?: string; children: ReactNode }) {
  return (
    <div
      className={cn(
        'cb-paper-lined overflow-y-auto bg-sheet bg-local bg-[length:100%_40px]',
        className,
      )}
    >
      {/* На телефоне линия поля ближе к краю, иначе на 360 px форме не хватит ширины */}
      <div className="relative min-h-full pt-10 pr-5 pb-10 pl-[calc(var(--margin-col)+1.25rem)] [--margin-col:40px] md:pt-30 md:pr-10 md:pl-[calc(var(--margin-col)+2.5rem)] md:[--margin-col:88px]">
        <span
          className="pointer-events-none absolute inset-y-0 left-(--margin-col) w-[1.5px] bg-margin"
          aria-hidden="true"
        />
        {children}
      </div>
    </div>
  )
}

/** Заголовок формы на две строки тетради */
export function NotebookTitle({ children }: { children: ReactNode }) {
  return (
    <h1 className="h-20 translate-y-4.5 font-serif text-3xl leading-20 font-semibold tracking-(--tracking-tight) text-ink">
      {children}
    </h1>
  )
}

/** Строка с ошибкой — глиной, не красным: красный в продукте только у SOS */
export function NotebookError({ id, children }: { id?: string; children?: ReactNode }) {
  return (
    <p id={id} className={cn('text-sm font-semibold text-clay', onLines)}>
      {children}
    </p>
  )
}

/** Ошибка всей формы. Строка есть всегда — пустая служит отступом перед кнопкой, и вёрстка не прыгает. */
export function NotebookFormError({ children }: { children?: ReactNode }) {
  return (
    <p role="alert" className={cn('text-sm font-semibold text-clay', onLines)}>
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
    <>
      <div className={cn('flex justify-between', onLine)}>
        <label htmlFor={id} className="font-semibold text-ink">
          {label}
        </label>
        {labelAside}
      </div>
      <div className={cn(field, error && 'shadow-[inset_0_-2px_0_var(--missed)]')}>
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
    </>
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
      className="px-4 leading-6 font-semibold text-primary transition-colors duration-(--dur-fast) hover:bg-accent"
    >
      {shown ? 'Скрыть' : 'Показать'}
    </button>
  )
}
