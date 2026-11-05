/**
 * Куда вернуть после входа или регистрации: `?redirect=/invite/<токен>`.
 * Берём только пути внутри приложения — иначе ссылка вида `?redirect=https://чужой.сайт`
 * увела бы человека со страницы входа на чужой сайт (open redirect).
 */
export function safeRedirect(value: unknown): string | undefined {
  return typeof value === 'string' && value.startsWith('/') && !value.startsWith('//')
    ? value
    : undefined
}

export const validateRedirectSearch = (search: Record<string, unknown>): { redirect?: string } => {
  const redirect = safeRedirect(search.redirect)
  return redirect ? { redirect } : {}
}
