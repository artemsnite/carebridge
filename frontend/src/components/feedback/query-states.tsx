import { Button } from '@/components/core'
import { EmptyState } from './empty-state'
import { Notice } from './notice'

/** Всё, что нужно от результата useQuery, чтобы показать «не обновилось» */
interface StaleQuery {
  isError: boolean
  isFetching: boolean
  data: unknown
  dataUpdatedAt: number
  refetch: () => unknown
}

/**
 * Данные есть, но последнее обновление не прошло (макет «States», «Ошибка»):
 * показываем сохранённое и время, когда оно было свежим, плюс «Повторить».
 */
export function StaleNotice({ query }: { query: StaleQuery }) {
  if (!query.isError || query.data === undefined) return null
  return (
    <Notice
      tone="error"
      text={`Показаны данные на ${new Date(query.dataUpdatedAt).toLocaleTimeString('ru-RU', { hour: '2-digit', minute: '2-digit' })}`}
      action={
        <Button
          variant="quiet"
          size="sm"
          loading={query.isFetching}
          onClick={() => query.refetch()}
        >
          Повторить
        </Button>
      }
    />
  )
}

/** Данных нет совсем — загрузка не удалась с первого раза. */
export function LoadError({ onRetry, retrying }: { onRetry: () => void; retrying?: boolean }) {
  return (
    <EmptyState
      title="Не получилось загрузить"
      text="Проверьте интернет и попробуйте ещё раз. Если не выходит — напишите нам."
      action={
        <Button variant="secondary" loading={retrying} onClick={onRetry}>
          Повторить
        </Button>
      }
    />
  )
}
