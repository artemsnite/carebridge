import type { FieldError, ValidationProblem } from './generated/model'
import { isHttpError } from './http-client'

/** Ошибка запроса, разобранная до того, что можно показать человеку. */
export interface ProblemInfo {
  /** HTTP-статус; нет — значит, ответа не было вовсе */
  status?: number
  /** Готовая фраза на русском */
  message: string
  /** Ошибки по полям от Bean Validation (400) */
  fieldErrors: FieldError[]
}

const NO_CONNECTION = 'Нет связи с сервером. Проверьте интернет и попробуйте ещё раз.'
const SERVER_DOWN = 'Сервер не ответил. Попробуйте ещё раз через минуту.'
const UNKNOWN = 'Не получилось. Попробуйте ещё раз.'

/**
 * Достаёт из ошибки запроса тело RFC 7807. Сервер пишет `title` и `detail` по-русски
 * для людей, поэтому их показываем как есть; сеть и 5xx заменяем своими фразами.
 */
export function readProblem(error: unknown): ProblemInfo {
  if (!isHttpError<ValidationProblem>(error)) {
    return { message: UNKNOWN, fieldErrors: [] }
  }

  const { response } = error
  if (!response) {
    return { message: NO_CONNECTION, fieldErrors: [] }
  }

  const { status, data } = response
  if (status >= 500 || typeof data !== 'object' || data === null) {
    return { status, message: SERVER_DOWN, fieldErrors: [] }
  }

  return {
    status,
    message: data.detail ?? data.title ?? UNKNOWN,
    fieldErrors: data.errors ?? [],
  }
}
