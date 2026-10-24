import { useQueryClient } from '@tanstack/react-query'
import { getGetMeQueryKey, useGetMeSuspense, useUpdateMe } from './generated'
import type { UserProfile } from './generated/model'

/**
 * Текущий пользователь. Работает в любом компоненте под защищённым роутом:
 * данные уже лежат в кеше, потому что `beforeLoad` их загрузил.
 *
 * Возвращает профиль без `undefined` — не надо проверять загрузку на каждом экране.
 */
export function useMe(): UserProfile {
  const { data } = useGetMeSuspense()
  return data
}

/**
 * Изменение своего профиля (AUTH-05).
 *
 * `PATCH /me` отвечает полным профилем, поэтому кладём ответ в кеш напрямую —
 * второй запрос за данными не нужен, и все `useMe()` обновляются сами.
 */
export function useUpdateProfile() {
  const queryClient = useQueryClient()

  return useUpdateMe({
    mutation: {
      onSuccess: (updated) => {
        queryClient.setQueryData(getGetMeQueryKey(), updated)
      },
    },
  })
}
