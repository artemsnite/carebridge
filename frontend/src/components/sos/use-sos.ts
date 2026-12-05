import { useQueryClient } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { getListSosAlertsQueryKey, useListSosAlerts } from '@/api/generated'
import type { CircleMember, SosAlert, SosResponse } from '@/api/generated/model'

export const CANCEL_MS = 10_000

/** Тревога видна другому участнику не позже чем через 3 с (PERF-05): опрос раз в 2 с (ADR-005) */
export const SOS_POLL_MS = 2000

/**
 * Активные тревоги круга. Опрос идёт на всех экранах круга и в фоновой вкладке:
 * пропустить тревогу из-за того, что вкладка неактивна, нельзя.
 */
export function useActiveAlerts(circleId: string | undefined) {
  return useListSosAlerts(
    circleId ?? '',
    { status: 'ACTIVE' },
    {
      query: {
        enabled: Boolean(circleId),
        refetchInterval: SOS_POLL_MS,
        refetchIntervalInBackground: true,
        staleTime: 0,
      },
    },
  )
}

/** После ответа, отмены или закрытия — сразу перечитать, не ждать следующего опроса */
export function useRefreshAlerts(circleId: string) {
  const queryClient = useQueryClient()
  return () => queryClient.invalidateQueries({ queryKey: getListSosAlertsQueryKey(circleId) })
}

/** Текущее время, обновляется раз в `ms` — для «прошло с сигнала» и отсчёта отмены */
export function useNow(ms = 1000) {
  const [now, setNow] = useState(() => Date.now())
  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), ms)
    return () => clearInterval(timer)
  }, [ms])
  return now
}

/** «2:14» — сколько прошло с сигнала */
export function formatElapsed(from: string, now: number) {
  const seconds = Math.max(0, Math.floor((now - new Date(from).getTime()) / 1000))
  return `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, '0')}`
}

/** Как участник ответил — строчкой в списке «Кто откликнулся» */
export function describeResponse(response: SosResponse | undefined) {
  if (!response) return 'нет ответа'
  if (response.kind === 'GOING')
    return response.etaMinutes ? `едет, ~${response.etaMinutes} мин` : 'едет'
  if (response.kind === 'CALLING') return 'звонит'
  return 'не может'
}

/**
 * Кто поднял тревогу — так, как скажет семья: подопечного зовут по имени круга («Мама»),
 * себя — «Вы», остальных — по имени.
 */
export function whoRaised(
  alert: SosAlert,
  members: CircleMember[],
  meId: string,
  circleName: string,
) {
  if (alert.createdBy.id === meId) return 'Вы'
  const member = members.find((m) => m.userId === alert.createdBy.id)
  return member?.role === 'RECIPIENT' ? circleName : alert.createdBy.name
}
