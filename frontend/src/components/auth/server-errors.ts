import type { FieldValues, Path, UseFormSetError } from 'react-hook-form'
import { readProblem } from '@/api/problem'

/**
 * Раскладывает ошибку запроса по полям формы. Что не легло ни на одно поле,
 * уходит в `root.server` — его показывает NotebookFormError над кнопкой.
 *
 * `byStatus` переносит ошибку без списка полей на конкретное поле: 409 при регистрации — это про email.
 */
export function applyServerErrors<T extends FieldValues>(
  error: unknown,
  setError: UseFormSetError<T>,
  fields: readonly Path<T>[],
  byStatus: Partial<Record<number, Path<T>>> = {},
) {
  const problem = readProblem(error)
  const isFormField = (field: string): field is Path<T> => fields.some((name) => name === field)

  const statusField = problem.status === undefined ? undefined : byStatus[problem.status]
  if (statusField) {
    setError(statusField, { type: 'server', message: problem.message })
    return
  }

  const known = problem.fieldErrors.filter(({ field }) => isFormField(field))
  for (const { field, message } of known) {
    if (isFormField(field)) setError(field, { type: 'server', message })
  }

  if (known.length === 0 || known.length < problem.fieldErrors.length) {
    setError('root.server', { type: 'server', message: problem.message })
  }
}
