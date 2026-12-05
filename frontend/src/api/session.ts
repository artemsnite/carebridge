import type { QueryClient } from '@tanstack/react-query'
import { useQueryClient } from '@tanstack/react-query'
import { redirect, useNavigate } from '@tanstack/react-router'
import { forgetLastCircle } from '@/lib/last-circle'
import { getGetMeQueryOptions, useLogout } from './generated'
import { isHttpError } from './http-client'

/**
 * Для `beforeLoad` защищённых роутов: кладёт профиль в кеш `GET /me` (дальше `useMe()` берёт его
 * без загрузки), а без сессии отправляет на вход. Другие ошибки пробрасывает — их покажет роутер.
 */
export async function requireSession(queryClient: QueryClient) {
  try {
    await queryClient.ensureQueryData(getGetMeQueryOptions())
  } catch (error) {
    if (isHttpError(error) && error.response?.status === 401) {
      throw redirect({ to: '/login' })
    }
    throw error
  }
}

/**
 * Для `beforeLoad` входа и регистрации: до первой отправки формы у браузера должна быть cookie
 * `XSRF-TOKEN`, иначе POST получит 403 (CSRF). Сервер выдаёт её в ответ на любой запрос, поэтому
 * достаточно спросить `GET /me` — нам важен не ответ (без сессии это 401), а cookie в нём.
 * Не перенаправляем вошедших: с моками MSW `/me` всегда отвечает 200, и экран входа стал бы недоступен.
 */
export async function ensureCsrfCookie(queryClient: QueryClient) {
  // retry: false — 401 здесь обычный ответ; ошибки сети вход не блокируют
  await queryClient.fetchQuery({ ...getGetMeQueryOptions(), retry: false }).catch(() => undefined)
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
