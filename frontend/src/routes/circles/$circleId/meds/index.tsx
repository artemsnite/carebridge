import { createFileRoute, Link, useNavigate } from '@tanstack/react-router'
import { format } from 'date-fns'
import { ru } from 'date-fns/locale'
import { useListMedications } from '@/api/generated'
import type { Circle, Medication } from '@/api/generated/model'
import { useMe } from '@/api/me'
import { useCurrentCircle } from '@/components/circles/use-current-circle'
import { buttonVariants, Mark } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { EmptyState, LoadError, SkeletonList, StaleNotice } from '@/components/feedback'
import { Tabs } from '@/components/forms'
import { PlusSignIcon } from '@/components/icons/bulk/plus-sign'
import { AsNeededList } from '@/components/meds/as-needed-list'
import { DoseList, usePeople } from '@/components/meds/dose-list'
import { PARTS, partOfDay, useDayIntakes } from '@/components/meds/intakes'
import { MedicationList } from '@/components/meds/medication-list'
import { SectionRule } from '@/components/navigation'
import { dative, lowerFirst } from '@/lib/names'
import { oneOfParam } from '@/lib/search'

const searchSchema = (search: Record<string, unknown>): { view?: 'today' | 'list' } => ({
  view: oneOfParam(search.view, ['today', 'list'] as const),
})

export const Route = createFileRoute('/circles/$circleId/meds/')({
  validateSearch: searchSchema,
  component: MedsPage,
})

/**
 * «Лекарства» (MED-01–05): «Сегодня» — лист приёмов по частям дня с отметкой в одно нажатие
 * и записью «по необходимости»; «Все назначения» — препараты и «Добавить лекарство».
 * Добавляют и меняют препараты владелец и родственник; сиделке и подопечному кнопок правки нет,
 * а отметить приём может любой участник.
 */
function MedsPage() {
  const circle = useCurrentCircle()
  const me = useMe()
  const navigate = useNavigate({ from: Route.fullPath })
  const view = Route.useSearch().view ?? 'today'
  const medications = useListMedications(circle.id)
  const intakes = useDayIntakes(circle.id)
  const canEdit = circle.role === 'OWNER' || circle.role === 'RELATIVE'
  const list = medications.data ?? []
  const waiting = (intakes.data ?? []).filter((intake) => intake.status === 'DUE').length
  const today = format(new Date(), 'EEEE, d MMMM', { locale: ru })

  const add = (block = false) => (
    <Link
      to="/circles/$circleId/meds/new"
      params={{ circleId: circle.id }}
      className={buttonVariants({ variant: block ? 'secondary' : 'primary', block })}
    >
      <PlusSignIcon size={20} className="cb-icon" />
      <span>Добавить лекарство</span>
    </Link>
  )

  return (
    <>
      <PageHeader
        eyebrow={today.charAt(0).toUpperCase() + today.slice(1)}
        title="Лекарства"
        actions={
          canEdit && list.length > 0 ? <div className="max-md:hidden">{add()}</div> : undefined
        }
      />
      <Tabs
        label="Период"
        value={view}
        onChange={(next) => navigate({ search: { view: next === 'today' ? undefined : next } })}
        options={[
          { value: 'today', label: 'Сегодня', count: waiting },
          { value: 'list', label: 'Все назначения' },
        ]}
      />
      {me.timeZone !== circle.timeZone && (
        <p className="px-(--gutter) pt-3 text-sm text-ink-2">
          {view === 'today'
            ? `Время приёмов — по вашим часам; у подопечного пояс ${circle.timeZone}.`
            : `Время в расписании — по часам подопечного (${circle.timeZone}).`}
        </p>
      )}

      <StaleNotice query={medications} />
      {medications.isPending && <SkeletonList />}
      {medications.isError && medications.data === undefined && (
        <LoadError onRetry={() => medications.refetch()} retrying={medications.isFetching} />
      )}
      {medications.isSuccess && list.length === 0 && (
        <div className="pt-5">
          <EmptyState
            title="Страница пока пустая"
            text={
              canEdit
                ? `Добавьте первое лекарство — мы напомним ${dative(lowerFirst(circle.name))} вовремя и сообщим вам, если приём не отмечен.`
                : 'Лекарства добавляет семья. Как только они появятся, здесь будет расписание.'
            }
            action={canEdit ? add() : undefined}
          />
        </div>
      )}
      {list.length > 0 &&
        (view === 'today' ? (
          <TodaySheet circle={circle} medications={list} />
        ) : (
          <MedicationList circleId={circle.id} medications={list} />
        ))}
      {list.length > 0 && canEdit && (
        <div className="px-(--gutter) pt-6 pb-7 md:hidden">{add(true)}</div>
      )}
      <div className="h-7" />
    </>
  )
}

/** Лист приёмов на сегодня: «Отмечено 2 из 5 · 1 ждёт», затем утро, день, вечер */
function TodaySheet({ circle, medications }: { circle: Circle; medications: Medication[] }) {
  const people = usePeople(circle)
  const intakes = useDayIntakes(circle.id)
  const all = intakes.data ?? []
  const asNeededIds = medications
    .filter((medication) => medication.schedule.asNeeded)
    .map((medication) => medication.id)
  const scheduled = all.filter((intake) => !asNeededIds.includes(intake.medicationId))
  const marked = scheduled.filter(
    (intake) => intake.status === 'TAKEN' || intake.status === 'SKIPPED',
  ).length
  const waiting = scheduled.filter((intake) => intake.status === 'DUE').length

  return (
    <>
      <StaleNotice query={intakes} />
      {intakes.isPending && <SkeletonList />}
      {intakes.isError && intakes.data === undefined && (
        <LoadError onRetry={() => intakes.refetch()} retrying={intakes.isFetching} />
      )}
      {intakes.isSuccess && (
        <p className="cb-tally">
          {scheduled.length > 0 ? (
            <>
              Отмечено{' '}
              <b>
                {marked} из {scheduled.length}
              </b>
              {waiting > 0 && (
                <>
                  {' '}
                  · <Mark>{waiting} ждёт</Mark>
                </>
              )}
            </>
          ) : (
            'Сегодня приёмов по расписанию нет'
          )}
        </p>
      )}
      <div className="md:grid md:grid-cols-[repeat(auto-fit,minmax(360px,1fr))] md:items-start">
        {PARTS.map((part) => {
          const inPart = scheduled.filter((intake) => partOfDay(intake.localTime) === part.key)
          if (inPart.length === 0) return null
          return (
            <section
              key={part.key}
              aria-label={part.label}
              className="md:[&+&]:border-l md:[&+&]:border-rule"
            >
              <SectionRule label={part.label} />
              <DoseList circle={circle} intakes={inPart} />
            </section>
          )
        })}
      </div>
      <AsNeededList
        circle={circle}
        medications={medications.filter((medication) => medication.schedule.asNeeded)}
        intakes={all.filter((intake) => asNeededIds.includes(intake.medicationId))}
        people={people}
      />
    </>
  )
}
