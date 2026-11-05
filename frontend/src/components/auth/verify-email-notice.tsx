import { useQueryClient } from '@tanstack/react-query'
import { getGetMeQueryKey, useResendEmailVerification } from '@/api/generated'
import { useMe } from '@/api/me'
import { readProblem } from '@/api/problem'
import { Button } from '@/components/core'
import { Notice } from '@/components/feedback'

/**
 * Плашка «Подтвердите почту» над экранами круга (AUTH-01). Войти можно и без подтверждения,
 * но без него не принять приглашение и не получать письма. Повторное письмо — не чаще раза в минуту.
 */
export function VerifyEmailNotice() {
  const me = useMe()
  const queryClient = useQueryClient()
  const resend = useResendEmailVerification({
    mutation: {
      onError: (error) => {
        // 409 — почту уже подтвердили (например, в другой вкладке): обновим профиль, плашка уйдёт
        if (readProblem(error).status === 409) {
          queryClient.invalidateQueries({ queryKey: getGetMeQueryKey() })
        }
      },
    },
  })

  if (me.emailVerified) return null

  const status = resend.isError ? readProblem(resend.error).status : undefined
  const text = resend.isSuccess
    ? `Отправили новое письмо на ${me.email}. Ссылка в нём действует 24 часа.`
    : status === 429
      ? 'Письмо уже отправлено — следующее можно запросить через минуту.'
      : resend.isError
        ? readProblem(resend.error).message
        : `Мы отправили письмо на ${me.email}. Откройте ссылку из него.`

  return (
    <Notice
      tone="attention"
      label="Подтвердите почту"
      text={text}
      action={
        !resend.isSuccess && (
          <Button
            variant="quiet"
            size="sm"
            loading={resend.isPending}
            onClick={() => resend.mutate()}
          >
            Отправить ещё раз
          </Button>
        )
      }
    />
  )
}
