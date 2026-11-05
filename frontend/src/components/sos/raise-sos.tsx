import { useRef, useState } from 'react'
import { useCancelSosAlert, useCreateSosAlert } from '@/api/generated'
import type { SosAlert } from '@/api/generated/model'
import { readProblem } from '@/api/problem'
import { Button } from '@/components/core'
import { SOSHoldButton } from './sos-hold-button'
import { useNow, useRefreshAlerts } from './use-sos'

/** Сколько можно отменить тревогу после отправки (SOS-01) */
export const CANCEL_MS = 10_000

/**
 * Поднять тревогу: удержание 3 с → тревога уходит → 10 секунд доступна «Отменить, всё хорошо».
 * Ключ идемпотентности — один на удержание: повтор того же запроса не создаст вторую тревогу.
 */
export function RaiseSos({ circleId }: { circleId: string }) {
  const now = useNow(250)
  const refresh = useRefreshAlerts(circleId)
  const [sent, setSent] = useState<{ alert: SosAlert; at: number }>()
  const key = useRef<string>('')
  const create = useCreateSosAlert({
    mutation: {
      onSuccess: (alert) => {
        setSent({ alert, at: Date.now() })
        refresh()
      },
    },
  })
  const cancel = useCancelSosAlert({
    mutation: {
      onSuccess: () => {
        setSent(undefined)
        refresh()
      },
    },
  })

  const trigger = () => {
    key.current = crypto.randomUUID()
    create.mutate({ circleId, headers: { 'Idempotency-Key': key.current } })
  }

  const left = sent ? Math.ceil((sent.at + CANCEL_MS - now) / 1000) : 0
  const problem = create.error ?? cancel.error

  return (
    <div className="flex flex-col gap-2.5 px-(--gutter) pt-2 pb-6">
      {sent ? (
        <div className="cb-sos cb-sos--sent flex-wrap" role="status">
          <span className="cb-sos__text">
            <span className="cb-sos__label">Тревога отправлена</span>
            <span className="cb-sos__hint">
              {left > 0
                ? `Круг увидит её в течение пары секунд. Отменить можно ещё ${left} с`
                : 'Круг видит тревогу. Ответы — на красной полосе сверху'}
            </span>
          </span>
          {left > 0 ? (
            <Button
              variant="on-sos-outline"
              loading={cancel.isPending}
              onClick={() => cancel.mutate({ circleId, alertId: sent.alert.id })}
            >
              Отменить, всё хорошо
            </Button>
          ) : (
            <Button variant="on-sos-outline" size="sm" onClick={() => setSent(undefined)}>
              Понятно
            </Button>
          )}
        </div>
      ) : (
        <SOSHoldButton onTrigger={trigger} disabled={create.isPending} />
      )}
      {problem && (
        <p role="alert" className="text-sm font-semibold text-clay">
          {readProblem(problem).message} {create.isError && 'Позвоните 112, если нужна помощь.'}
        </p>
      )}
    </div>
  )
}
