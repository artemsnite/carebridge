import { useQueryClient } from '@tanstack/react-query'
import { getGetCircleQueryKey, getListCirclesQueryKey, useUpdateCircle } from '@/api/generated'
import type { Circle } from '@/api/generated/model'
import { readProblem } from '@/api/problem'
import { Select } from '@/components/forms'
import { SectionRule } from '@/components/navigation'

/** По умолчанию — 30 минут (MED-06); для демо ставят 1 минуту — это та же настройка */
const DEFAULT_MINUTES = 30
const CHOICES = [1, 5, 10, 15, 20, 30, 45, 60, 90, 120, 180, 240]

function minutesLabel(minutes: number) {
  if (minutes < 60) return `${minutes} мин`
  return minutes % 60 === 0
    ? `${minutes / 60} ч`
    : `${Math.floor(minutes / 60)} ч ${minutes % 60} мин`
}

/**
 * Интервал эскалации круга (MED-06): если приём не отмечен, через интервал пишем организатору,
 * ещё через интервал — всему кругу. Меняет только владелец; сохраняется сразу, без «Сохранить».
 */
export function EscalationSetting({ circle }: { circle: Circle }) {
  const queryClient = useQueryClient()
  const update = useUpdateCircle({
    mutation: {
      onSuccess: (updated) => {
        queryClient.setQueryData(getGetCircleQueryKey(circle.id), updated)
        queryClient.invalidateQueries({ queryKey: getListCirclesQueryKey() })
      },
    },
  })
  const minutes = circle.escalationMinutes ?? DEFAULT_MINUTES
  const options = Object.fromEntries(
    [...new Set([...CHOICES, minutes])]
      .sort((a, b) => a - b)
      .map((value) => [String(value), minutesLabel(value)]),
  )
  const canEdit = circle.role === 'OWNER'

  return (
    <>
      <SectionRule label="Напоминания о лекарствах" />
      <div className="flex flex-col gap-3 px-(--gutter) pt-1 pb-6">
        <p className="max-w-[40em] text-base text-ink-2">
          Если приём не отмечен, через {minutesLabel(minutes)} напишем организатору, ещё через{' '}
          {minutesLabel(minutes)} — всему кругу. Отметка останавливает напоминания сразу.
        </p>
        {canEdit && (
          <Select
            label="Через сколько напоминать семье"
            className="w-60"
            options={options}
            value={String(minutes)}
            disabled={update.isPending}
            onChange={(event) =>
              update.mutate({
                circleId: circle.id,
                data: { escalationMinutes: Number(event.target.value) },
              })
            }
          />
        )}
        {update.isError && (
          <p role="alert" className="text-sm font-semibold text-clay">
            {readProblem(update.error).message}
          </p>
        )}
      </div>
    </>
  )
}
