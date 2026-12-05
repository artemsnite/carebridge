import { createFileRoute, Link, redirect } from '@tanstack/react-router'
import { format } from 'date-fns'
import { ru } from 'date-fns/locale'
import { useEffect } from 'react'
import { getGetCircleQueryOptions, useListMedications } from '@/api/generated'
import { useMe } from '@/api/me'
import { presenceLines } from '@/components/calendar/presence'
import { usePeriod } from '@/components/calendar/use-calendar'
import { useCurrentCircle } from '@/components/circles/use-current-circle'
import { buttonVariants } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { WellbeingBlock } from '@/components/diary/wellbeing-block'
import { FeedList, useFeedPages } from '@/components/feed/feed-list'
import { LoadError, Skeleton, SkeletonList, StaleNotice } from '@/components/feedback'
import { intakeSummary } from '@/components/meds/day-lines'
import { DoseList, usePeople } from '@/components/meds/dose-list'
import { useDayIntakes } from '@/components/meds/intakes'
import { todayIn } from '@/components/meds/labels'
import { SectionRule } from '@/components/navigation'
import { DaySummary } from '@/components/record/day-summary'
import { RaiseSos } from '@/components/sos/raise-sos'
import { TasksBlock } from '@/components/tasks/tasks-block'
import { stringParam } from '@/lib/search'

export interface TodaySearch {
  /** Приём, к которому пришли из уведомления: строка подсвечена и прокручена к середине экрана */
  intake?: string
  /** Тревога из уведомления — её открывает AlarmLayer */
  alert?: string
}

const searchSchema = (search: Record<string, unknown>): TodaySearch => ({
  intake: stringParam(search.intake),
  alert: stringParam(search.alert),
})

export const Route = createFileRoute('/circles/$circleId/today/')({
  validateSearch: searchSchema,
  // Подопечный входит в свой режим — крупный экран без меню (SENIOR-01)
  beforeLoad: async ({ context, params }) => {
    const circle = await context.queryClient.ensureQueryData(
      getGetCircleQueryOptions(params.circleId),
    )
    if (circle.role === 'RECIPIENT') {
      throw redirect({ to: '/elder/$circleId', params, replace: true })
    }
  },
  component: TodayPage,
})

/**
 * «Сегодня» (MED-04, MED-05): сводка дня словами — кто дежурит и кто придёт (CAL-03), приёмы;
 * «День по часам» — приёмы с отметкой в одно нажатие, ниже — «Лента круга» (FEED-01); справа —
 * «Самочувствие» (LOG-01), «Дела» (TASK-01–03) и SOS. На компьютере две колонки, как в макете.
 */
function TodayPage() {
  const circle = useCurrentCircle()
  const people = usePeople(circle)
  const intakes = useDayIntakes(circle.id)
  const medications = useListMedications(circle.id)
  const me = useMe()
  const day = todayIn(circle.timeZone)
  const period = usePeriod(circle.id, day, day)
  const feed = useFeedPages(circle.id, 5)
  const feedItems = feed.data?.pages[0]?.items ?? []
  // «четверг, 23 октября» → «Четверг, 23 октября»
  const date = format(new Date(), 'EEEE, d MMMM', { locale: ru })
  const list = intakes.data ?? []
  const loaded = intakes.data !== undefined && medications.data !== undefined
  const highlighted = Route.useSearch().intake
  const found = list.some((intake) => intake.id === highlighted)

  // из уведомления — сразу к строке приёма: следующее нажатие — «Мама приняла» (UX-03)
  useEffect(() => {
    if (found)
      document.getElementById(`intake-${highlighted}`)?.scrollIntoView?.({ block: 'center' })
  }, [found, highlighted])

  return (
    <>
      <PageHeader eyebrow={circle.name} title={date.charAt(0).toUpperCase() + date.slice(1)} />
      {loaded ? (
        <DaySummary
          lines={[
            ...presenceLines({
              shifts: period.shifts.data ?? [],
              events: period.events.data ?? [],
              now: new Date(),
              calledAs: circle.careRecipientName,
              meId: me.id,
            }).filter(() => period.shifts.isSuccess),
            ...intakeSummary(list, people, (medications.data?.length ?? 0) > 0),
          ]}
        />
      ) : (
        <div className="flex flex-col gap-2.5 px-(--gutter)">
          <Skeleton width="60%" height={16} />
          <Skeleton width="45%" height={16} />
        </div>
      )}

      <div className="pb-7 md:grid md:grid-cols-[minmax(0,1.35fr)_minmax(0,1fr)] md:items-start">
        <div>
          <section aria-label="День по часам">
            <SectionRule
              label="День по часам"
              action={
                <Link
                  to="/circles/$circleId/meds"
                  params={{ circleId: circle.id }}
                  className={buttonVariants({ variant: 'quiet', size: 'sm' })}
                >
                  Лекарства
                </Link>
              }
            />
            <StaleNotice query={intakes} />
            {intakes.isPending && <SkeletonList />}
            {intakes.isError && intakes.data === undefined && (
              <LoadError onRetry={() => intakes.refetch()} retrying={intakes.isFetching} />
            )}
            {intakes.isSuccess && list.length === 0 && (
              <p className="px-(--gutter) py-3 text-base text-ink-2">
                Сегодня по расписанию ничего нет.
              </p>
            )}
            {highlighted && intakes.isSuccess && !found && (
              <p className="px-(--gutter) py-3 text-base text-ink-2">
                Этого приёма нет в сегодняшнем дне — возможно, он был вчера или препарат отменили.
              </p>
            )}
            {list.length > 0 && (
              <DoseList circle={circle} intakes={list} highlightedId={highlighted} />
            )}
          </section>
          {feedItems.length > 0 && (
            <section aria-label="Лента круга">
              <SectionRule
                label="Лента круга"
                action={
                  <Link
                    to="/circles/$circleId/feed"
                    params={{ circleId: circle.id }}
                    className={buttonVariants({ variant: 'quiet', size: 'sm' })}
                  >
                    Вся лента
                  </Link>
                }
              />
              <FeedList
                circleId={circle.id}
                items={feedItems}
                timeZone={me.timeZone}
                byDay={false}
              />
            </section>
          )}
        </div>

        <div className="md:border-l md:border-rule">
          <WellbeingBlock circle={circle} />
          <TasksBlock circle={circle} />
          <section aria-label="Тревога">
            <SectionRule label="Если нужна помощь" />
            <RaiseSos circleId={circle.id} />
          </section>
        </div>
      </div>
    </>
  )
}
