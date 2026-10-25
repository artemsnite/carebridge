import type { QueryClient } from '@tanstack/react-query'
import { useQueryClient } from '@tanstack/react-query'
import { redirect, useNavigate } from '@tanstack/react-router'
import { isAxiosError } from 'axios'
import { forgetLastCircle } from '@/lib/last-circle'
import { getGetMeQueryOptions, useLogout } from './generated'

/**
 * Для `beforeLoad` защищённых роутов: кладёт профиль в кеш `GET /me` (дальше `useMe()` берёт его
 * без загрузки), а без сессии отправляет на вход. Другие ошибки пробрасывает — их покажет роутер.
 */
export async function requireSession(queryClient: QueryClient) {
  try {
    await queryClient.ensureQueryData(getGetMeQueryOptions())
  } catch (error) {
    if (isAxiosError(error) && error.response?.status === 401) {
      throw redirect({ to: '/login' })
    }
    throw error
  }
}

/**
 * Выход (AUTH-01): сервер закрывает сессию, а мы чистим всё, что знали о пользователе, —
 * кеш запросов и последний открытый круг, чтобы следующий на этом устройстве их не увидел.
 */
export function useSignOut() {
  const queryClient = useQueryClient()
  const navigate = useNavigate()

  return useLogout({
    mutation: {
      onSettled: () => {
        queryClient.clear()
        forgetLastCircle()
        navigate({ to: '/login' })
      },
    },
  })
}
