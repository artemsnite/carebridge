import { Link } from '@tanstack/react-router'
import { isToday } from 'date-fns'
import type { Circle } from '@/api/generated/model'
import { useMe } from '@/api/me'
import { buttonVariants } from '@/components/core'
import { LoadError, Skeleton } from '@/components/feedback'
import { formatTime } from '@/components/meds/intakes'
import { SectionRule } from '@/components/navigation'
import { firstName, lowerFirst, pastTense } from '@/lib/names'
import { describeVitals, WELLBEING_WORDS } from './labels'
import { diaryRights, useDiaryPages } from './use-diary'

/**
 * «Самочувствие» на «Сегодня» (LOG-01, LOG-02): последняя оценка за день и последние показатели —
 * кто и когда записал. Ниже — «Запись в дневник» одним нажатием.
 */
export function WellbeingBlock({ circle }: { circle: Circle }) {
  const me = useMe()
  const pages = useDiaryPages(circle.id)
  const today = (pages.data?.pages[0]?.items ?? []).filter((entry) =>
    isToday(new Date(entry.createdAt)),
  )
  const mood = today.find((entry) => entry.wellbeing !== undefined)
  const vitals = today.find((entry) => describeVitals(entry.vitals))
  /** «Нина в 13:20»; своя запись — «Вы в 13:20» */
  const who = (author: { id: string; name: string }, iso: string) =>
    `${author.id === me.id ? 'Вы' : firstName(author.name)} в ${formatTime(iso, me.timeZone)}`

  return (
    <section aria-label="Самочувствие">
      <SectionRule
        label="Самочувствие"
        action={
          <Link
            to="/circles/$circleId/diary"
            params={{ circleId: circle.id }}
            className={buttonVariants({ variant: 'quiet', size: 'sm' })}
          >
            Дневник
          </Link>
        }
      />
      <div className="flex flex-col gap-3 px-(--gutter) pt-1 pb-5">
        {pages.isPending && (
          <>
            <Skeleton width="50%" height={28} />
            <Skeleton width="70%" height={16} />
          </>
        )}
        {pages.isError && !pages.data && (
          <LoadError onRetry={() => pages.refetch()} retrying={pages.isFetching} />
        )}
        {pages.isSuccess && !mood && !vitals && (
          <p className="m-0 text-base text-ink-2">
            Сегодня о самочувствии ещё не писали. Как {lowerFirst(circle.name)}?
          </p>
        )}
        {mood?.wellbeing !== undefined && (
          <div>
            <p className="m-0 font-serif text-2xl font-semibold">
              {mood.wellbeing} из 5 · {WELLBEING_WORDS[mood.wellbeing]}
            </p>
            <p className="m-0 text-sm text-ink-2">
              {mood.kind === 'WELLBEING'
                ? `${circle.name} — ${pastTense(circle.name, 'сам', 'сама')}, в ${formatTime(mood.createdAt, me.timeZone)}`
                : who(mood.author, mood.createdAt)}
            </p>
          </div>
        )}
        {vitals && (
          <div>
            <p className="m-0 text-base font-semibold">{describeVitals(vitals.vitals)}</p>
            <p className="m-0 text-sm text-ink-2">{who(vitals.author, vitals.createdAt)}</p>
          </div>
        )}
        {diaryRights(circle, me.id).write && (
          <div>
            <Link
              to="/circles/$circleId/diary/new"
              params={{ circleId: circle.id }}
              className={buttonVariants({ variant: 'secondary' })}
            >
              Запись в дневник
            </Link>
          </div>
        )}
      </div>
    </section>
  )
}
