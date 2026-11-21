import { useSearch } from '@tanstack/react-router'
import { format } from 'date-fns'
import { useState } from 'react'
import { useListCircleMembers } from '@/api/generated'
import type { Circle, SosAlert } from '@/api/generated/model'
import { useMe } from '@/api/me'
import { AlarmScreen } from './alarm-screen'
import { describeResponse, useActiveAlerts, whoRaised } from './use-sos'

/**
 * Тревога поверх всех экранов круга. Новая чужая тревога сразу занимает весь экран;
 * свёрнутая остаётся красной полосой сверху (AlarmBar), пока тревогу не закроют.
 * Свою тревогу не разворачиваем сами: у поднявшего 10 секунд на отмену на месте кнопки.
 */
export function AlarmLayer({ circle }: { circle: Circle }) {
  const me = useMe()
  const alerts = useActiveAlerts(circle.id)
  const members = useListCircleMembers(circle.id).data ?? []
  const [minimized, setMinimized] = useState<string[]>([])
  const [opened, setOpened] = useState<string>()
  // пришли из уведомления о тревоге — экран тревоги открыт сразу, даже свою (UX-03)
  const requested = useSearch({ strict: false }).alert

  // самая свежая активная тревога; сервер отдаёт сначала новые
  const alert = alerts.data?.[0]
  if (!alert) return null

  const isOpen =
    opened === alert.id ||
    (!minimized.includes(alert.id) && (alert.createdBy.id !== me.id || requested === alert.id))

  return (
    <>
      <AlarmBar
        alert={alert}
        title={`${whoRaised(alert, members, me.id, circle.name)}: SOS`}
        onOpen={() => setOpened(alert.id)}
      />
      {isOpen && (
        <AlarmScreen
          alert={alert}
          circle={circle}
          members={members}
          meId={me.id}
          onMinimize={() => {
            setOpened(undefined)
            setMinimized((ids) => [...ids, alert.id])
          }}
        />
      )}
    </>
  )
}

/** Красная полоса активной тревоги: кто, когда, последний ответ, «Открыть» */
function AlarmBar({
  alert,
  title,
  onOpen,
}: {
  alert: SosAlert
  title: string
  onOpen: () => void
}) {
  const last = alert.responses.at(-1)
  const meta = [
    format(new Date(alert.createdAt), 'HH:mm'),
    last && `${last.user.name} ${describeResponse(last)}`,
  ]
    .filter(Boolean)
    .join(' · ')

  return (
    <button type="button" className="cb-alarmbar sticky top-0 z-(--z-header)" onClick={onOpen}>
      <span className="cb-alarmbar__tag">SOS</span>
      <span className="cb-alarmbar__body">
        <span className="cb-alarmbar__title">{title}</span>
        <span className="cb-alarmbar__meta">{meta}</span>
      </span>
      <span className="cb-alarmbar__cta">Открыть</span>
    </button>
  )
}
