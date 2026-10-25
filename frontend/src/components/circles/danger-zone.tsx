import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from '@tanstack/react-router'
import { useState } from 'react'
import { getListCirclesQueryKey, removeCircleMember } from '@/api/generated'
import type { Circle } from '@/api/generated/model'
import { readProblem } from '@/api/problem'
import { Button } from '@/components/core'
import { Dialog } from '@/components/feedback'
import { SectionRule } from '@/components/navigation'
import { forgetLastCircle, readLastCircle } from '@/lib/last-circle'

const row =
  'flex flex-wrap items-center justify-between gap-x-4 gap-y-3 border-b border-rule px-(--gutter) py-3.5'
const text = 'flex min-w-50 flex-1 flex-col gap-0.5 text-sm text-ink-2'

/**
 * «Круг» внизу настроек: выйти из круга и удалить тетрадь.
 *
 * Выйти — `DELETE /circles/{id}/members/{свой userId}`; владельцу нельзя, сначала он передаёт права.
 * Удалить тетрадь — операции в API пока нет, кнопка неактивна до её появления.
 */
export function DangerZone({ circle, meId }: { circle: Circle; meId: string }) {
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  const [asking, setAsking] = useState(false)
  const isOwner = circle.role === 'OWNER'

  const leave = useMutation({
    mutationFn: () => removeCircleMember(circle.id, meId),
    onSuccess: () => {
      if (readLastCircle() === circle.id) forgetLastCircle()
      queryClient.removeQueries({ queryKey: [`/circles/${circle.id}`] })
      queryClient.invalidateQueries({ queryKey: getListCirclesQueryKey() })
      navigate({ to: '/circles' })
    },
  })

  return (
    <>
      <SectionRule label="Круг" />

      <div className={row}>
        <div className={text}>
          <b className="text-base font-semibold text-ink">Выйти из круга</b>
          <span>
            {isOwner
              ? 'Организатор не может выйти — сначала передайте права другому участнику.'
              : 'Вы перестанете видеть эту тетрадь. Остальные продолжат.'}
          </span>
        </div>
        <Button variant="secondary" disabled={isOwner} onClick={() => setAsking(true)}>
          Выйти из круга
        </Button>
      </div>

      {isOwner && (
        <div className={row}>
          <div className={text}>
            <b className="text-base font-semibold text-ink">Удалить тетрадь</b>
            <span>Все записи удалятся для всех участников. Это нельзя отменить.</span>
          </div>
          {/* DELETE /circles/{circleId} в openapi.json ещё нет */}
          <Button variant="danger" disabled title="Пока недоступно">
            Удалить тетрадь
          </Button>
        </div>
      )}

      <Dialog
        open={asking}
        placement="center"
        onClose={() => setAsking(false)}
        title={`Выйти из круга «${circle.name}»?`}
        text="Вы перестанете получать напоминания и тревоги. Вернуться можно только по новому приглашению."
        actions={
          <>
            {leave.isError && (
              <p role="alert" className="text-sm font-semibold text-clay">
                {readProblem(leave.error).message}
              </p>
            )}
            <Button variant="danger" block loading={leave.isPending} onClick={() => leave.mutate()}>
              Выйти из круга
            </Button>
            <Button variant="secondary" block onClick={() => setAsking(false)}>
              Не сейчас
            </Button>
          </>
        }
      />
    </>
  )
}
