import { createFileRoute, Link } from '@tanstack/react-router'
import { useListMedications } from '@/api/generated'
import { useMe } from '@/api/me'
import { useCurrentCircle } from '@/components/circles/use-current-circle'
import { buttonVariants } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { EmptyState, LoadError, SkeletonList, StaleNotice } from '@/components/feedback'
import { PlusSignIcon } from '@/components/icons/bulk/plus-sign'
import { MedicationList } from '@/components/meds/medication-list'
import { dative, lowerFirst } from '@/lib/names'

export const Route = createFileRoute('/circles/$circleId/meds/')({
  component: MedsPage,
})

/**
 * «Лекарства» (MED-01–03): все назначения подопечного и «Добавить лекарство».
 * Добавляют и меняют препараты владелец и родственник; сиделке и подопечному кнопок правки нет.
 */
function MedsPage() {
  const circle = useCurrentCircle()
  const me = useMe()
  const medications = useListMedications(circle.id)
  const canEdit = circle.role === 'OWNER' || circle.role === 'RELATIVE'
  const list = medications.data ?? []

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
        eyebrow={circle.name}
        title="Лекарства"
        actions={
          canEdit && list.length > 0 ? <div className="max-md:hidden">{add()}</div> : undefined
        }
      />
      {me.timeZone !== circle.timeZone && (
        <p className="px-(--gutter) pb-2 text-sm text-ink-2">
          Время в расписании — по часам подопечного ({circle.timeZone}).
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
      {list.length > 0 && (
        <>
          <MedicationList circleId={circle.id} medications={list} />
          {canEdit && <div className="px-(--gutter) pt-6 pb-7 md:hidden">{add(true)}</div>}
        </>
      )}
    </>
  )
}
