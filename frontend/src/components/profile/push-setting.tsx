import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { readProblem } from '@/api/problem'
import { Button, Stamp } from '@/components/core'
import { SkeletonList } from '@/components/feedback'
import { disablePush, enablePush, type PushState, pushState } from '@/lib/push'

const KEY = ['push-state']

/**
 * Уведомления в браузере (NOTIF-02): включаются на каждом устройстве отдельно. Приходят тревога,
 * пропущенный приём и напоминания; нажатие открывает приём или тревогу (UX-03).
 */
export function PushSetting() {
  const queryClient = useQueryClient()
  const state = useQuery({ queryKey: KEY, queryFn: pushState, staleTime: Number.POSITIVE_INFINITY })
  const change = useMutation({
    mutationFn: (on: boolean) => (on ? enablePush() : disablePush()),
    onSuccess: (next: PushState) => queryClient.setQueryData(KEY, next),
  })

  if (state.isPending) return <SkeletonList rows={1} />
  const current = state.data ?? 'unsupported'
  const failed = change.isError && (
    <p role="alert" className="m-0 text-sm font-semibold text-clay">
      {readProblem(change.error).status
        ? readProblem(change.error).message
        : 'Браузер не дал подписаться. Попробуйте ещё раз или в другом браузере.'}
    </p>
  )

  if (current === 'unsupported') {
    return (
      <p className="m-0 max-w-[36em] px-(--gutter) py-4 text-base text-ink-2">
        Этот браузер не умеет получать уведомления от сайта. На iPhone их пока нет — тревоги и
        напоминания придут в Telegram и в колокольчик.
      </p>
    )
  }

  if (current === 'on') {
    return (
      <div className="flex flex-wrap items-center justify-between gap-3 px-(--gutter) py-4">
        <div className="flex flex-col items-start gap-1">
          <Stamp>Включены на этом устройстве</Stamp>
          <span className="text-sm text-ink-2">
            Тревога, пропущенный приём и напоминания придут, даже когда вкладка закрыта.
          </span>
        </div>
        <Button variant="secondary" loading={change.isPending} onClick={() => change.mutate(false)}>
          Выключить
        </Button>
        {failed}
      </div>
    )
  }

  return (
    <div className="flex flex-col items-start gap-3 px-(--gutter) py-4">
      <p className="m-0 max-w-[36em] text-base text-ink-2">
        {current === 'denied'
          ? 'Уведомления для этого сайта запрещены в настройках браузера. Разрешите их (значок замка рядом с адресом → «Уведомления»), потом нажмите кнопку ещё раз.'
          : 'Тревога и пропущенный приём придут, даже когда вкладка закрыта. Браузер спросит разрешение.'}
      </p>
      <Button loading={change.isPending} onClick={() => change.mutate(true)}>
        Включить на этом устройстве
      </Button>
      {failed}
    </div>
  )
}
