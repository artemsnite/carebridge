import { format } from 'date-fns'
import { useState } from 'react'
import { useResolveSosAlert, useRespondToSosAlert } from '@/api/generated'
import type { Circle, CircleMember, SosAlert, SosResponseKind } from '@/api/generated/model'
import { readProblem } from '@/api/problem'
import { Button, buttonVariants, IconButton } from '@/components/core'
import { Dialog } from '@/components/feedback'
import { Input } from '@/components/forms'
import { ArrowDown01SharpIcon } from '@/components/icons/bulk/arrow-down-01-sharp'
import { CallIcon } from '@/components/icons/bulk/call'
import { Car01Icon } from '@/components/icons/bulk/car-01'
import { Tick02Icon } from '@/components/icons/bulk/tick-02'
import { cn } from '@/lib/utils'
import { describeResponse, formatElapsed, useNow, useRefreshAlerts, whoRaised } from './use-sos'

/**
 * Красный экран тревоги на всё окно (SOS-05, SOS-07, SOS-08): сколько прошло, где подопечный,
 * «Позвонить», «Я еду», «112», кто как откликнулся, закрытие с комментарием и подтверждением.
 * Подопечный тревогу видит, но не отвечает и не закрывает — это делает семья.
 */
export function AlarmScreen({
  alert,
  circle,
  members,
  meId,
  onMinimize,
}: {
  alert: SosAlert
  circle: Circle
  members: CircleMember[]
  meId: string
  onMinimize: () => void
}) {
  const now = useNow()
  const refresh = useRefreshAlerts(circle.id)
  const [confirm, setConfirm] = useState(false)
  const [comment, setComment] = useState('')
  const respond = useRespondToSosAlert({ mutation: { onSuccess: refresh } })
  const resolve = useResolveSosAlert({ mutation: { onSuccess: refresh } })

  const canAct = circle.role !== 'RECIPIENT'
  const mine = alert.responses.find((response) => response.user.id === meId)
  const going = mine?.kind === 'GOING'
  const who = whoRaised(alert, members, meId, circle.name)
  const answer = (kind: SosResponseKind) =>
    respond.mutate({ circleId: circle.id, alertId: alert.id, data: { kind } })

  // Кому звонить: подопечному, а если его телефона нет — тому, кто поднял тревогу
  const raiser = members.find((member) => member.userId === alert.createdBy.id)
  const callTo = circle.careRecipientPhone
    ? { phone: circle.careRecipientPhone, name: circle.name }
    : raiser?.phone && raiser.userId !== meId
      ? { phone: raiser.phone, name: raiser.name }
      : undefined

  // Все, кроме того, кто поднял тревогу; «Вы» — первым
  const people = members
    .filter((member) => member.userId !== alert.createdBy.id && member.role !== 'RECIPIENT')
    .sort((a, b) => Number(b.userId === meId) - Number(a.userId === meId))
    .map((member) => {
      const response = alert.responses.find((r) => r.user.id === member.userId)
      return {
        id: member.userId,
        name: member.userId === meId ? 'Вы' : member.name,
        status: describeResponse(response),
        pending: !response,
      }
    })

  const problem = respond.error ?? resolve.error

  return (
    <div className="cb-alarm" role="alertdialog" aria-modal="true" aria-labelledby="alarm-title">
      <div className="cb-alarm__top">
        <span className="cb-alarm__tag">SOS · тревога</span>
        <IconButton icon={ArrowDown01SharpIcon} label="Свернуть" onClick={onMinimize} />
      </div>

      <div>
        {/* секунды тикают — скринридеру их не зачитываем, время сигнала есть в заголовке */}
        <div className="cb-alarm__elapsed" aria-hidden>
          {formatElapsed(alert.createdAt, now)}
        </div>
        <div className="cb-alarm__since">прошло с сигнала</div>
        <h1 id="alarm-title" className="cb-alarm__title">
          {who}: SOS в {format(new Date(alert.createdAt), 'HH:mm')}
        </h1>
        <div className="cb-alarm__place">
          {circle.careRecipientAddress
            ? `Дома · ${circle.careRecipientAddress}`
            : 'Адрес не указан в профиле'}
          {alert.comment && <div className="mt-1 font-semibold">«{alert.comment}»</div>}
        </div>

        <div className="cb-alarm__actions">
          {callTo && (
            <a
              href={`tel:${callTo.phone}`}
              className={buttonVariants({ variant: 'on-sos', size: 'lg', block: true })}
            >
              <CallIcon size={24} className="cb-icon" />
              <span>Позвонить · {callTo.name}</span>
            </a>
          )}
          <div className="cb-alarm__row">
            {canAct && (
              <Button
                variant="on-sos-outline"
                size="lg"
                icon={going ? Tick02Icon : Car01Icon}
                aria-pressed={going}
                loading={respond.isPending && respond.variables?.data.kind === 'GOING'}
                onClick={() => answer('GOING')}
              >
                {going ? 'Вы едете' : 'Я еду'}
              </Button>
            )}
            <a
              href="tel:112"
              className={buttonVariants({
                variant: 'on-sos-outline',
                size: 'lg',
                className: cn(!canAct && 'col-span-2'),
              })}
            >
              112
            </a>
          </div>
          {canAct && (
            <div className="cb-alarm__row">
              <Button
                variant="on-sos-outline"
                size="sm"
                aria-pressed={mine?.kind === 'CALLING'}
                onClick={() => answer('CALLING')}
              >
                {mine?.kind === 'CALLING' ? 'Вы звоните' : 'Звоню'}
              </Button>
              <Button
                variant="on-sos-outline"
                size="sm"
                aria-pressed={mine?.kind === 'UNAVAILABLE'}
                onClick={() => answer('UNAVAILABLE')}
              >
                Не могу
              </Button>
            </div>
          )}
          {problem && (
            <p role="alert" className="font-semibold">
              {readProblem(problem).message}
            </p>
          )}
        </div>
      </div>

      <div>
        <div className="cb-alarm__people">
          <div className="cb-alarm__ph">Кто откликнулся</div>
          {people.map((person) => (
            <div key={person.id} className={cn('cb-alarm__person', person.pending && 'is-pending')}>
              <b>{person.name}</b>
              <span>{person.status}</span>
            </div>
          ))}
        </div>
        <p className="cb-alarm__note">
          CareBridge не вызывает скорую сам. Если нужна помощь врачей — звоните 112.
        </p>
        {canAct && (
          <button type="button" className="cb-alarm__resolve" onClick={() => setConfirm(true)}>
            Помощь больше не нужна
          </button>
        )}
      </div>

      <Dialog
        open={confirm}
        dismissible={false}
        onClose={() => setConfirm(false)}
        title="Закрыть тревогу для всех?"
        text="Все в круге увидят, что помощь больше не нужна."
        actions={
          <>
            <Button
              block
              loading={resolve.isPending}
              onClick={() =>
                resolve.mutate(
                  {
                    circleId: circle.id,
                    alertId: alert.id,
                    data: comment.trim() ? { comment: comment.trim() } : {},
                  },
                  { onSuccess: () => setConfirm(false) },
                )
              }
            >
              Да, всё в порядке
            </Button>
            <Button variant="secondary" block onClick={() => setConfirm(false)}>
              Нет, тревога продолжается
            </Button>
          </>
        }
      >
        <Input
          label="Что случилось"
          placeholder="Давление, приехала, всё хорошо"
          maxLength={500}
          value={comment}
          onChange={(event) => setComment(event.target.value)}
        />
      </Dialog>
    </div>
  )
}
