import { useState } from 'react'
import { useListCircleMembers, useMarkIntake } from '@/api/generated'
import type { Circle, Intake, MarkIntakeRequestStatus } from '@/api/generated/model'
import { useMe } from '@/api/me'
import { readProblem } from '@/api/problem'
import { DoseRow } from '@/components/record/dose-row'
import { type People, toDoseRow, useStoreIntake } from './intakes'

/** Кто смотрит и кого как называть — для строк приёма и сводки */
export function usePeople(circle: Circle): People {
  const me = useMe()
  const members = useListCircleMembers(circle.id).data ?? []
  return { circle, members, meId: me.id, timeZone: me.timeZone }
}

/**
 * Приёмы строками тетради с отметкой в одно нажатие (MED-04, MED-05): «Мама приняла» —
 * отметка за подопечного, сервер запишет, кто отметил. «Пропустить» — тоже одно нажатие.
 */
export function DoseList({
  circle,
  intakes,
  highlightedId,
}: {
  circle: Circle
  intakes: Intake[]
  /** Приём, к которому пришли из уведомления */
  highlightedId?: string
}) {
  const people = usePeople(circle)
  const store = useStoreIntake(circle.id)
  const [fresh, setFresh] = useState<string[]>([])
  const mark = useMarkIntake({
    mutation: {
      onSuccess: (intake) => {
        setFresh((ids) => [...ids, intake.id])
        store(intake)
      },
    },
  })

  const markAs = (intake: Intake, status: MarkIntakeRequestStatus) =>
    mark.mutate({ circleId: circle.id, intakeId: intake.id, data: { status } })

  return (
    <div className="cb-list">
      {intakes.map((intake) => {
        const busy = mark.isPending && mark.variables?.intakeId === intake.id
        const failed = mark.isError && mark.variables?.intakeId === intake.id
        return (
          <DoseRow
            key={intake.id}
            {...toDoseRow(intake, people)}
            fresh={fresh.includes(intake.id)}
            highlighted={intake.id === highlightedId}
            confirming={busy && mark.variables?.data.status === 'TAKEN'}
            skipping={busy && mark.variables?.data.status === 'SKIPPED'}
            onConfirm={() => markAs(intake, 'TAKEN')}
            onSkip={() => markAs(intake, 'SKIPPED')}
            error={failed ? readProblem(mark.error).message : undefined}
          />
        )
      })}
    </div>
  )
}
