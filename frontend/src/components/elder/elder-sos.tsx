import { useRef, useState } from 'react'
import { useCancelSosAlert, useCreateSosAlert } from '@/api/generated'
import type { SosAlert } from '@/api/generated/model'
import { readProblem } from '@/api/problem'
import { Button } from '@/components/core'
import { joinWords } from '@/components/meds/labels'
import { CANCEL_MS } from '@/components/sos/raise-sos'
import { SOSHoldButton } from '@/components/sos/sos-hold-button'
import { useActiveAlerts, useNow, useRefreshAlerts } from '@/components/sos/use-sos'
import { firstName } from '@/lib/names'

/**
 * «Нужна помощь» в режиме подопечного (SOS-01): красный экран поверх всего, полоса удержания
 * 3 секунды, потом 10 секунд на «Отменить, всё хорошо» и ответ семьи крупно: «Аня едет к вам».
 * Ключ идемпотентности — один на удержание, как на «Сегодня».
 */
export function ElderSos({
  circleId,
  family,
  onClose,
}: {
  circleId: string
  /** Кому уйдёт сигнал — имена для «Аня, Олег и Нина получили сигнал» */
  family: string[]
  onClose: () => void
}) {
  const now = useNow(250)
  const refresh = useRefreshAlerts(circleId)
  const alerts = useActiveAlerts(circleId)
  const [sent, setSent] = useState<{ alert: SosAlert; at: number }>()
  const key = useRef('')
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
        refresh()
        onClose()
      },
    },
  })

  const left = sent ? Math.ceil((sent.at + CANCEL_MS - now) / 1000) : 0
  const live = alerts.data?.find((alert) => alert.id === sent?.alert.id) ?? sent?.alert
  const going = live?.responses.find((response) => response.kind === 'GOING')
  const calling = live?.responses.find((response) => response.kind === 'CALLING')
  const problem = create.error ?? cancel.error

  return (
    <div
      className="cb-elder-over"
      role="alertdialog"
      aria-modal="true"
      aria-labelledby="elder-sos-title"
    >
      {!sent ? (
        <>
          <h1 id="elder-sos-title" className="cb-elder-over__title">
            Держите красную кнопку, пока она не заполнится
          </h1>
          <div className="cb-elder-over__sos">
            <SOSHoldButton
              size="lg"
              disabled={create.isPending}
              onTrigger={() => {
                key.current = crypto.randomUUID()
                create.mutate({ circleId, headers: { 'Idempotency-Key': key.current } })
              }}
            />
          </div>
          <Button variant="on-sos-outline" onClick={onClose}>
            Отмена
          </Button>
        </>
      ) : (
        <>
          <div className="cb-elder-over__sos">
            <div className="cb-sos cb-sos--lg cb-sos--sent" role="status">
              <span className="cb-sos__text">
                <span id="elder-sos-title" className="cb-sos__label">
                  Сигнал отправлен
                </span>
                <span className="cb-sos__hint">
                  {family.length > 0
                    ? `Сигнал ушёл: ${joinWords(family)}`
                    : 'Семья получила сигнал'}
                </span>
              </span>
              <span className="cb-sos__count" aria-hidden>
                SOS
              </span>
            </div>
          </div>
          {left > 0 ? (
            <Button
              variant="on-sos-outline"
              loading={cancel.isPending}
              onClick={() => cancel.mutate({ circleId, alertId: sent.alert.id })}
            >
              Отменить, всё хорошо · {left}
            </Button>
          ) : (
            <>
              <div className="cb-elder-answer" aria-live="polite">
                {going ? (
                  <>
                    <b>{firstName(going.user.name)} едет к вам.</b>
                    {going.etaMinutes ? ` Будет примерно через ${going.etaMinutes} минут.` : ''}
                  </>
                ) : calling ? (
                  <>
                    <b>{firstName(calling.user.name)} звонит вам.</b> Возьмите трубку.
                  </>
                ) : (
                  <>
                    <b>Семья видит сигнал.</b> Ждём, кто ответит. Если плохо — звоните 112.
                  </>
                )}
              </div>
              <Button variant="on-sos-outline" onClick={onClose}>
                Закрыть
              </Button>
            </>
          )}
        </>
      )}
      {problem && (
        <p role="alert" className="text-(length:--elder-text-sm) font-semibold">
          {readProblem(problem).message} {create.isError && 'Позвоните 112, если нужна помощь.'}
        </p>
      )}
    </div>
  )
}
