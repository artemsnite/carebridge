import { type ClassValue, clsx } from 'clsx'
import { twMerge } from 'tailwind-merge'

/**
 * Склеивает классы Tailwind. Конфликтов (`p-2 p-4`) в коде нет — варианты выбираются условием,
 * поэтому в сборке tailwind-merge не нужен: он стоил 8 КБ gzip каждому экрану, а экран
 * подопечного ограничен 150 КБ (PERF-03). В разработке и тестах tailwind-merge проверяет каждый
 * вызов и предупреждает о конфликте; в сборку эта ветка не попадает.
 */
export function cn(...inputs: ClassValue[]) {
  const classes = clsx(inputs)
  if (import.meta.env.DEV) warnOnConflict(classes)
  return classes
}

function warnOnConflict(classes: string) {
  const merged = new Set(twMerge(classes).split(' '))
  const lost = classes.split(/\s+/).filter((name) => name && !merged.has(name))
  if (lost.length > 0) {
    console.warn(
      `cn: конфликт классов Tailwind — ${lost.join(', ')} перекрыт(ы) в «${classes}». Выберите один класс условием.`,
    )
  }
}
