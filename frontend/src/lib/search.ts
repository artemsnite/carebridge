/*
 * Проверка параметров адреса без zod: `validateSearch` попадает в точку входа, и zod тянул бы
 * 23 КБ gzip во все экраны, включая экран подопечного (PERF-03). Неверное значение — как нет.
 */

export function stringParam(value: unknown) {
  return typeof value === 'string' && value !== '' ? value : undefined
}

export function oneOfParam<T extends string>(value: unknown, values: readonly T[]) {
  return values.includes(value as T) ? (value as T) : undefined
}

/** `2026-12-08` */
export function dateParam(value: unknown) {
  return typeof value === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(value) ? value : undefined
}
