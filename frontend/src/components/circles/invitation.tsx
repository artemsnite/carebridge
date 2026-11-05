import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useNavigate } from '@tanstack/react-router'
import { format } from 'date-fns'
import { ru } from 'date-fns/locale'
import {
  getGetCircleQueryKey,
  getGetMeQueryOptions,
  getListCirclesQueryKey,
  useAcceptInvitation,
  useGetInvitationPreview,
} from '@/api/generated'
import type { InvitationPreview, UserProfile } from '@/api/generated/model'
import { readProblem } from '@/api/problem'
import { useSignOut } from '@/api/session'
import { NotebookText, NotebookTitle, notebookSubmit, onLine } from '@/components/auth/notebook'
import { VerifyEmailNotice } from '@/components/auth/verify-email-notice'
import { Button, buttonVariants } from '@/components/core'
import { rememberLastCircle } from '@/lib/last-circle'
import { ROLE_LABELS } from './roles'

/**
 * Страница по ссылке-приглашению (CIRCLE-02): превью → вход или регистрация → подтверждение
 * почты → вступление. Превью доступно без входа; принять может только вошедший с подтверждённой почтой.
 */
export function Invitation({ token }: { token: string }) {
  const preview = useGetInvitationPreview(token, {
    query: { retry: (count, error) => readProblem(error).status !== 404 && count < 1 },
  })
  // Вошёл ли человек: 401 здесь — обычный ответ, не ошибка
  const me = useQuery({ ...getGetMeQueryOptions(), retry: false })

  if (preview.isPending || me.isPending) {
    return (
      <div className="w-full max-w-sm" role="status" aria-busy="true">
        <NotebookTitle>Открываем приглашение…</NotebookTitle>
      </div>
    )
  }

  if (preview.isError) {
    const gone = readProblem(preview.error).status === 404
    return (
      <div className="w-full max-w-sm">
        <NotebookTitle>{gone ? 'Приглашение не действует' : 'Не получилось открыть'}</NotebookTitle>
        <NotebookText>
          {gone
            ? 'Его отозвали, им уже воспользовались или прошло 7 дней. Попросите того, кто вас звал, прислать новое.'
            : readProblem(preview.error).message}
        </NotebookText>
        <div className="h-6 md:h-10" aria-hidden="true" />
        <p className={onLine}>
          <Link to="/" className="font-semibold">
            На главную
          </Link>
        </p>
      </div>
    )
  }

  return (
    <div className="w-full max-w-sm">
      <NotebookTitle>Вас зовут в круг</NotebookTitle>
      <Summary preview={preview.data} />
      <div className="h-4 md:h-10" aria-hidden="true" />
      {me.data ? (
        <Join token={token} me={me.data} preview={preview.data} />
      ) : (
        <SignInFirst token={token} />
      )}
    </div>
  )
}

function Summary({ preview }: { preview: InvitationPreview }) {
  return (
    <>
      <NotebookText>
        <b className="font-semibold text-ink">{preview.invitedBy}</b> приглашает вас в круг «
        {preview.circleName}» — вместе заботиться о {preview.careRecipientName}.
      </NotebookText>
      <NotebookText>
        Ваша роль — {ROLE_LABELS[preview.role].toLowerCase()}. Приглашение действует до{' '}
        {format(new Date(preview.expiresAt), 'd MMMM', { locale: ru })}.
      </NotebookText>
    </>
  )
}

function SignInFirst({ token }: { token: string }) {
  const redirect = `/invite/${token}`
  return (
    <div className="flex flex-col gap-3 md:gap-0">
      <Link
        to="/register"
        search={{ redirect }}
        className={buttonVariants({ block: true, className: notebookSubmit })}
      >
        Создать аккаунт и вступить
      </Link>
      <p className={onLine}>
        Уже есть аккаунт?{' '}
        <Link to="/login" search={{ redirect }} className="font-semibold">
          Войти
        </Link>
      </p>
    </div>
  )
}

function Join({
  token,
  me,
  preview,
}: {
  token: string
  me: UserProfile
  preview: InvitationPreview
}) {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const signOut = useSignOut()
  const accept = useAcceptInvitation({
    mutation: {
      onSuccess: async (circle) => {
        queryClient.setQueryData(getGetCircleQueryKey(circle.id), circle)
        rememberLastCircle(circle.id)
        await queryClient.invalidateQueries({ queryKey: getListCirclesQueryKey() })
        navigate({ to: '/circles/$circleId/today', params: { circleId: circle.id } })
      },
    },
  })

  if (!me.emailVerified) {
    return (
      <div className="-mx-5 md:mx-0">
        {/* по контракту без подтверждённой почты приглашение не принять */}
        <VerifyEmailNotice />
        <p className="px-5 pt-3 text-sm text-ink-2 md:px-0">
          Подтвердите почту и вернитесь по этой же ссылке — вступить можно будет одной кнопкой.
        </p>
      </div>
    )
  }

  const status = accept.isError ? readProblem(accept.error).status : undefined
  const wrongEmail = status === 403

  return (
    <div className="flex flex-col gap-3 md:gap-0">
      <div className="rounded-sm bg-sheet">
        <Button
          block
          className={notebookSubmit}
          loading={accept.isPending}
          disabled={wrongEmail}
          onClick={() => accept.mutate({ token })}
        >
          Вступить в круг
        </Button>
      </div>
      {accept.isError && (
        <p role="alert" className="text-sm font-semibold text-clay md:py-2">
          {wrongEmail
            ? `Приглашение выписано на ${preview.email ?? 'другую почту'}, а вы вошли как ${me.email}.`
            : status === 409
              ? 'Вы уже в этом круге.'
              : readProblem(accept.error).message}
        </p>
      )}
      {wrongEmail && (
        <Button variant="quiet" onClick={() => signOut.mutate()}>
          Выйти и войти под другой почтой
        </Button>
      )}
      {status === 409 && (
        <Link to="/circles" className="font-semibold">
          Открыть мои круги
        </Link>
      )}
    </div>
  )
}
