import { useQueryClient } from '@tanstack/react-query'
import { format } from 'date-fns'
import { ru } from 'date-fns/locale'
import {
  getGetTelegramLinkQueryKey,
  useCreateTelegramLinkCode,
  useGetTelegramLink,
  useUnlinkTelegram,
} from '@/api/generated'
import { readProblem } from '@/api/problem'
import { Button, buttonVariants, Stamp } from '@/components/core'
import { LoadError, SkeletonList } from '@/components/feedback'
import { TelegramIcon } from '@/components/icons/bulk/telegram'

/** Пока ждём «Старт» в боте, спрашиваем статус раз в 3 с (как в описании getTelegramLink) */
const POLL_MS = 3000

/**
 * Привязка Telegram (ADR-008). Кнопка выдаёт одноразовый код на 10 минут и открывает бота;
 * пользователь жмёт «Старт», бот передаёт код бэкенду — здесь появляется «Привязан».
 */
export function TelegramLink() {
  const queryClient = useQueryClient()
  const code = useCreateTelegramLinkCode()
  const waiting = code.isSuccess
  const link = useGetTelegramLink({
    query: { refetchInterval: (query) => (waiting && !query.state.data?.linked ? POLL_MS : false) },
  })
  const unlink = useUnlinkTelegram({
    mutation: {
      onSuccess: () => {
        code.reset()
        queryClient.invalidateQueries({ queryKey: getGetTelegramLinkQueryKey() })
      },
    },
  })

  if (link.isPending) return <SkeletonList rows={1} />
  if (link.isError) return <LoadError onRetry={() => link.refetch()} retrying={link.isFetching} />

  const status = link.data

  if (status.linked) {
    return (
      <div className="flex flex-wrap items-center justify-between gap-3 px-(--gutter) py-4">
        <div className="flex flex-col items-start gap-1">
          <Stamp>Telegram привязан</Stamp>
          <span className="text-sm text-ink-2">
            {status.username ? `@${status.username}` : 'Аккаунт без имени пользователя'}
            {status.linkedAt &&
              ` · с ${format(new Date(status.linkedAt), 'd MMMM yyyy', { locale: ru })}`}
          </span>
        </div>
        <Button variant="secondary" loading={unlink.isPending} onClick={() => unlink.mutate()}>
          Отвязать
        </Button>
      </div>
    )
  }

  const open = () =>
    code.mutate(undefined, {
      // ссылку открываем сразу — бот ждёт «Старт»; если окно не открылось, ниже есть та же ссылка
      onSuccess: (data) => window.open(data.deepLink, '_blank', 'noopener'),
    })

  return (
    <div className="flex flex-col gap-3 px-(--gutter) py-4">
      <p className="max-w-[36em] text-base text-ink-2">
        Тревоги и пропущенные приёмы лекарств будут приходить в Telegram — даже когда приложение
        закрыто.
      </p>

      {waiting ? (
        <div role="status" className="flex flex-col gap-2 text-base">
          <p>
            Ждём, когда вы нажмёте <b>«Старт»</b> в боте. Ссылка действует до{' '}
            {format(new Date(code.data.expiresAt), 'HH:mm')}.
          </p>
          <a
            href={code.data.deepLink}
            target="_blank"
            rel="noopener noreferrer"
            className={buttonVariants({ variant: 'secondary', className: 'self-start' })}
          >
            <TelegramIcon size={20} className="cb-icon" />
            <span>Открыть бота ещё раз</span>
          </a>
        </div>
      ) : (
        <div className="flex flex-col items-start gap-2">
          <Button icon={TelegramIcon} loading={code.isPending} onClick={open}>
            Привязать Telegram
          </Button>
          {code.isError && (
            <p role="alert" className="text-sm font-semibold text-clay">
              {readProblem(code.error).message}
            </p>
          )}
        </div>
      )}
    </div>
  )
}
