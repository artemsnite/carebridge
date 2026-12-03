import { createFileRoute, Link, useNavigate } from '@tanstack/react-router'
import { type ReactNode, useEffect } from 'react'
import { useListDuties } from '@/api/generated'
import { useMe } from '@/api/me'
import { CalendarDay } from '@/components/calendar/calendar-day'
import { DutyList } from '@/components/calendar/duty-list'
import {
  daysOf,
  monthRange,
  monthTitle,
  shiftIso,
  weekRange,
  weekTitle,
} from '@/components/calendar/labels'
import { MonthGrid } from '@/components/calendar/month-grid'
import { byDay, calendarRights, usePeriod } from '@/components/calendar/use-calendar'
import { useCurrentCircle } from '@/components/circles/use-current-circle'
import { Button, buttonVariants, IconButton } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { EmptyState, LoadError, SkeletonList, StaleNotice } from '@/components/feedback'
import { Tabs } from '@/components/forms'
import { ArrowLeft01SharpIcon } from '@/components/icons/bulk/arrow-left-01-sharp'
import { ArrowRight01SharpIcon } from '@/components/icons/bulk/arrow-right-01-sharp'
import { PlusSignIcon } from '@/components/icons/bulk/plus-sign'
import { todayIn } from '@/components/meds/labels'
import { SectionRule } from '@/components/navigation'
import { dateParam, oneOfParam } from '@/lib/search'

const VIEWS = ['week', 'month', 'duties'] as const

export interface CalendarSearch {
  view?: (typeof VIEWS)[number]
  /** Любой день показываемой недели или месяца; нет — сегодня у подопечного */
  date?: string
}

const searchSchema = (search: Record<string, unknown>): CalendarSearch => ({
  view: oneOfParam(search.view, VIEWS),
  date: dateParam(search.date),
})

export const Route = createFileRoute('/circles/$circleId/calendar/')({
  validateSearch: searchSchema,
  component: CalendarPage,
})

/**
 * «Календарь» (CAL-01–03): неделя — дни строками тетради с дежурствами и событиями; месяц —
 * сетка, нажатие на день открывает его неделю; «Дежурства» — кто и когда с подопечным.
 * Дни и время — по часам подопечного. Добавляют все, кроме подопечного: семья — что угодно,
 * сиделка — свои события и своё дежурство.
 */
function CalendarPage() {
  const circle = useCurrentCircle()
  const me = useMe()
  const navigate = useNavigate({ from: Route.fullPath })
  const search = Route.useSearch()
  const view = search.view ?? 'week'
  const today = todayIn(circle.timeZone)
  const date = search.date ?? today
  const rights = calendarRights(circle, me.id)

  const range = view === 'month' ? monthRange(date) : weekRange(date)
  const period = usePeriod(circle.id, range.from, range.to)
  const days = byDay(period.events.data ?? [], period.shifts.data ?? [])
  const loading = period.events.isPending || period.shifts.isPending
  const failed =
    (period.events.isError && !period.events.data) || (period.shifts.isError && !period.shifts.data)

  const go = (next: { view?: typeof view; date?: string }) =>
    navigate({
      search: {
        view: (next.view ?? view) === 'week' ? undefined : (next.view ?? view),
        date: next.date === today ? undefined : next.date,
      },
    })
  const step = view === 'month' ? 'month' : 'week'
  const move = (direction: 1 | -1) => {
    if (step === 'week') return go({ date: shiftIso(range.from, 7 * direction) })
    const [year, month] = date.split('-').map(Number)
    const first = new Date(Date.UTC(year, month - 1 + direction, 1)).toISOString().slice(0, 10)
    return go({ date: first })
  }

  // из месяца в неделю — сразу к выбранному дню
  useEffect(() => {
    if (view === 'week' && search.date && search.date !== range.from)
      document.getElementById(`day-${search.date}`)?.scrollIntoView?.({ block: 'start' })
  }, [view, search.date, range.from])

  const addEvent = (block = false) => (
    <Link
      to="/circles/$circleId/calendar/new"
      params={{ circleId: circle.id }}
      search={{ date: date < today ? today : date }}
      className={buttonVariants({ variant: block ? 'secondary' : 'primary', block })}
    >
      <PlusSignIcon size={20} className="cb-icon" />
      <span>Добавить событие</span>
    </Link>
  )
  const addDuty = (block = false) => (
    <Link
      to="/circles/$circleId/calendar/duties/new"
      params={{ circleId: circle.id }}
      className={buttonVariants({ variant: block ? 'secondary' : 'primary', block })}
    >
      <PlusSignIcon size={20} className="cb-icon" />
      <span>Добавить дежурство</span>
    </Link>
  )
  const canAdd = view === 'duties' ? rights.addDuties : rights.addEvents

  return (
    <>
      <PageHeader
        eyebrow={view === 'duties' ? circle.name : view === 'month' ? 'Месяц' : 'Неделя'}
        title="Календарь"
        actions={
          canAdd ? (
            <div className="max-md:hidden">{view === 'duties' ? addDuty() : addEvent()}</div>
          ) : undefined
        }
      />
      <Tabs
        label="Вид"
        value={view}
        onChange={(next) => go({ view: next, date: search.date })}
        options={[
          { value: 'week', label: 'Неделя' },
          { value: 'month', label: 'Месяц' },
          { value: 'duties', label: 'Дежурства' },
        ]}
      />
      {me.timeZone !== circle.timeZone && (
        <p className="px-(--gutter) pt-3 text-sm text-ink-2">
          Дни и время — по часам подопечного ({circle.timeZone}).
        </p>
      )}

      {view === 'duties' ? (
        <Duties circleId={circle.id} today={today} canAdd={rights.addDuties} addDuty={addDuty} />
      ) : (
        <>
          <div className="flex items-center gap-2 px-(--gutter) pt-4">
            <IconButton
              icon={ArrowLeft01SharpIcon}
              label={step === 'week' ? 'Прошлая неделя' : 'Прошлый месяц'}
              onClick={() => move(-1)}
            />
            <h2 className="min-w-0 flex-1 text-center font-serif text-base font-semibold md:text-lg md:flex-none md:px-2">
              {view === 'month' ? monthTitle(date) : weekTitle(range.from, range.to)}
            </h2>
            <IconButton
              icon={ArrowRight01SharpIcon}
              label={step === 'week' ? 'Следующая неделя' : 'Следующий месяц'}
              onClick={() => move(1)}
            />
            {(today < range.from || today > range.to) && (
              <Button variant="secondary" size="sm" onClick={() => go({ date: today })}>
                Сегодня
              </Button>
            )}
          </div>

          <StaleNotice query={period.events} />
          {loading && <SkeletonList />}
          {failed && (
            <LoadError
              onRetry={() => {
                period.events.refetch()
                period.shifts.refetch()
              }}
              retrying={period.events.isFetching || period.shifts.isFetching}
            />
          )}
          {!loading &&
            !failed &&
            (view === 'month' ? (
              <MonthGrid
                from={range.from}
                to={range.to}
                month={date}
                today={today}
                days={days}
                onPick={(picked) => go({ view: 'week', date: picked })}
              />
            ) : (
              <div className="pb-4 md:grid md:grid-cols-2 md:[&>section:nth-child(even)]:border-l md:[&>section:nth-child(even)]:border-rule">
                {daysOf(range.from, range.to).map((day) => (
                  <CalendarDay
                    key={day}
                    circleId={circle.id}
                    date={day}
                    today={day === today}
                    events={days.get(day)?.events ?? []}
                    shifts={days.get(day)?.shifts ?? []}
                  />
                ))}
              </div>
            ))}
          {rights.addEvents && (
            <div className="px-(--gutter) pt-2 pb-7 md:hidden">{addEvent(true)}</div>
          )}
        </>
      )}
      <div className="h-7" />
    </>
  )
}

/** Вкладка «Дежурства»: правила целиком — их меняют здесь, а неделя показывает их по дням */
function Duties({
  circleId,
  today,
  canAdd,
  addDuty,
}: {
  circleId: string
  today: string
  canAdd: boolean
  addDuty: (block?: boolean) => ReactNode
}) {
  const duties = useListDuties(circleId)
  const list = duties.data ?? []

  return (
    <>
      <StaleNotice query={duties} />
      {duties.isPending && <SkeletonList />}
      {duties.isError && !duties.data && (
        <LoadError onRetry={() => duties.refetch()} retrying={duties.isFetching} />
      )}
      {duties.isSuccess && list.length === 0 && (
        <div className="pt-5">
          <EmptyState
            title="Дежурств пока нет"
            text="Отметьте, кто и в какие часы бывает с подопечным. Тогда «Сегодня» покажет, кто сейчас рядом, а пропущенный приём сначала увидит дежурный."
            action={canAdd ? addDuty() : undefined}
          />
        </div>
      )}
      {list.length > 0 && (
        <>
          <SectionRule label={`Дежурства · ${list.length}`} />
          <DutyList circleId={circleId} duties={list} today={today} />
          <p className="px-(--gutter) pt-3 text-sm text-ink-2">
            Пропущенный приём сначала увидит тот, кто дежурит в это время. Если дежурного нет —
            организатор.
          </p>
          {canAdd && <div className="px-(--gutter) pt-6 md:hidden">{addDuty(true)}</div>}
        </>
      )}
    </>
  )
}
