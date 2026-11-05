import { useQueryClient } from '@tanstack/react-query'
import { Link } from '@tanstack/react-router'
import { useEffect, useRef } from 'react'
import { getGetMeQueryKey, useVerifyEmail } from '@/api/generated'
import { NotebookText, NotebookTitle, onLine } from './notebook'

/**
 * Страница по ссылке из письма (AUTH-01): подтверждает почту сразу, без кнопки.
 * Открыть её можно и в другом браузере, без входа, — поэтому дальше ведём на главную, а не в круг.
 */
export function VerifyEmail({ token }: { token: string }) {
  const queryClient = useQueryClient()
  const verify = useVerifyEmail({
    mutation: {
      // плашка «Подтвердите почту» смотрит на emailVerified в профиле — обновим его
      onSuccess: () => queryClient.invalidateQueries({ queryKey: getGetMeQueryKey() }),
    },
  })

  // Токен одноразовый: в StrictMode эффект срабатывает дважды, второй запрос получил бы «уже использован»
  const sent = useRef(false)
  useEffect(() => {
    if (!token || sent.current) return
    sent.current = true
    verify.mutate({ data: { token } })
  }, [token, verify])

  if (verify.isSuccess) {
    return (
      <Result title="Почта подтверждена" link="Открыть тетрадь">
        Спасибо! Теперь вам будут приходить приглашения и письма о тревогах.
      </Result>
    )
  }

  if (!token || verify.isError) {
    return (
      <Result title="Ссылка не подошла" link="На главную">
        Ссылка действует 24 часа и только один раз. Войдите — вверху страницы будет кнопка
        «Отправить ещё раз».
      </Result>
    )
  }

  return (
    <div className="w-full max-w-sm" role="status" aria-busy="true">
      <NotebookTitle>Подтверждаем почту…</NotebookTitle>
    </div>
  )
}

function Result({ title, link, children }: { title: string; link: string; children: string }) {
  return (
    <div className="w-full max-w-sm">
      <NotebookTitle>{title}</NotebookTitle>
      <NotebookText>{children}</NotebookText>
      <div className="h-6 md:h-10" aria-hidden="true" />
      <p className={onLine}>
        <Link to="/" className="font-semibold">
          {link}
        </Link>
      </p>
    </div>
  )
}
