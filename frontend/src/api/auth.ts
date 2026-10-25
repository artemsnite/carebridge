import { useQueryClient } from '@tanstack/react-query'
import { getGetMeQueryKey, useLogin, useRegister } from './generated'
import type { UserProfile } from './generated/model'

/**
 * Вход и регистрация (AUTH-01).
 *
 * Оба запроса открывают сессию в cookie и отвечают профилем, поэтому кладём его
 * в кеш `GET /me` — следующий экран получит `useMe()` без лишнего запроса.
 */
function useRememberMe() {
  const queryClient = useQueryClient()
  return (profile: UserProfile) => queryClient.setQueryData(getGetMeQueryKey(), profile)
}

export function useSignIn() {
  const rememberMe = useRememberMe()
  return useLogin({ mutation: { onSuccess: rememberMe } })
}

export function useSignUp() {
  const rememberMe = useRememberMe()
  return useRegister({ mutation: { onSuccess: rememberMe } })
}
