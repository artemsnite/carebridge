import { useQueryClient } from '@tanstack/react-query'
import { getListDiaryEntriesQueryKey, useRecordWellbeing } from '@/api/generated'
import type { DiaryEntry, Mood } from '@/api/generated/model'
import { readProblem } from '@/api/problem'
import { Button } from '@/components/core'
import { NeutralIcon } from '@/components/icons/bulk/neutral'
import { Sad01Icon } from '@/components/icons/bulk/sad-01'
import { SmileIcon } from '@/components/icons/bulk/smile'
import { ElderAction } from './elder-action'

/** Три лица (LOG-01): в дневник уходит 5, 3 или 1 — как в контракте (`Mood`) */
const MOODS = [
  { mood: 'GOOD', label: 'Хорошо', icon: SmileIcon },
  { mood: 'OK', label: 'Так себе', icon: NeutralIcon },
  { mood: 'BAD', label: 'Плохо', icon: Sad01Icon },
] as const satisfies { mood: Mood; label: string; icon: unknown }[]

/**
 * «Как я себя чувствую» (SENIOR-02, LOG-01): спокойный экран поверх главного — три больших лица,
 * одно нажатие пишет запись в дневник и возвращает на главный. Семья видит её в «Самочувствии».
 */
export function ElderWellbeing({
  circleId,
  onDone,
  onClose,
}: {
  circleId: string
  onDone: (entry: DiaryEntry) => void
  onClose: () => void
}) {
  const queryClient = useQueryClient()
  const record = useRecordWellbeing({
    mutation: {
      onSuccess: (entry) => {
        queryClient.invalidateQueries({ queryKey: getListDiaryEntriesQueryKey(circleId) })
        onDone(entry)
      },
    },
  })

  return (
    <div
      className="cb-elder-over cb-elder-over--calm"
      role="dialog"
      aria-modal="true"
      aria-labelledby="elder-wellbeing-title"
    >
      <h1 id="elder-wellbeing-title" className="cb-elder-over__title">
        Как вы себя чувствуете?
      </h1>
      <div className="cb-elder-over__choices">
        {MOODS.map((item) => (
          <ElderAction
            key={item.mood}
            icon={item.icon}
            label={item.label}
            aria-busy={(record.isPending && record.variables?.data.mood === item.mood) || undefined}
            onClick={() =>
              !record.isPending && record.mutate({ circleId, data: { mood: item.mood } })
            }
          />
        ))}
      </div>
      {record.isError && (
        <p role="alert" className="text-(length:--elder-text-sm) font-semibold text-clay">
          {readProblem(record.error).message} Попробуйте ещё раз.
        </p>
      )}
      <Button variant="secondary" onClick={onClose}>
        На главный экран
      </Button>
    </div>
  )
}
