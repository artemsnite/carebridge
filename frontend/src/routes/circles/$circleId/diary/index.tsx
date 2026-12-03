import { createFileRoute, Link } from '@tanstack/react-router'
import { useMe } from '@/api/me'
import { useCurrentCircle } from '@/components/circles/use-current-circle'
import { Button, buttonVariants } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { DiaryList } from '@/components/diary/diary-list'
import { diaryRights, useDiaryPages } from '@/components/diary/use-diary'
import { EmptyState, LoadError, SkeletonList, StaleNotice } from '@/components/feedback'
import { PlusSignIcon } from '@/components/icons/bulk/plus-sign'
import { lowerFirst } from '@/lib/names'

export const Route = createFileRoute('/circles/$circleId/diary/')({
  component: DiaryPage,
})

/**
 * «Дневник» (LOG-01, LOG-02): записи круга по дням — самочувствие, показатели, заметки, закрытые
 * тревоги и «Как я себя чувствую» самой подопечной. Писать могут все, кроме подопечного;
 * править — только свою запись.
 */
function DiaryPage() {
  const circle = useCurrentCircle()
  const me = useMe()
  const rights = diaryRights(circle, me.id)
  const pages = useDiaryPages(circle.id)
  const entries = pages.data?.pages.flatMap((page) => page.items) ?? []

  const add = (block = false) => (
    <Link
      to="/circles/$circleId/diary/new"
      params={{ circleId: circle.id }}
      className={buttonVariants({ variant: block ? 'secondary' : 'primary', block })}
    >
      <PlusSignIcon size={20} className="cb-icon" />
      <span>Запись в дневник</span>
    </Link>
  )

  return (
    <>
      <PageHeader
        eyebrow={circle.name}
        title="Дневник"
        actions={
          rights.write && entries.length > 0 ? (
            <div className="max-md:hidden">{add()}</div>
          ) : undefined
        }
      />
      <StaleNotice query={pages} />
      {pages.isPending && <SkeletonList />}
      {pages.isError && !pages.data && (
        <LoadError onRetry={() => pages.refetch()} retrying={pages.isFetching} />
      )}
      {pages.isSuccess && entries.length === 0 && (
        <div className="pt-5">
          <EmptyState
            title="Дневник пока пустой"
            text={`Записывайте, как прошёл день, самочувствие и давление — так все в круге знают, как ${lowerFirst(circle.name)}, даже если не были рядом.`}
            action={rights.write ? add() : undefined}
          />
        </div>
      )}
      {entries.length > 0 && (
        <>
          {rights.write && <div className="px-(--gutter) pb-4 md:hidden">{add(true)}</div>}
          <DiaryList
            circle={circle}
            entries={entries}
            timeZone={me.timeZone}
            canEdit={rights.edit}
          />
        </>
      )}
      {pages.hasNextPage && (
        <div className="px-(--gutter) pt-4">
          <Button
            variant="secondary"
            loading={pages.isFetchingNextPage}
            onClick={() => pages.fetchNextPage()}
          >
            Показать ещё
          </Button>
        </div>
      )}
      <div className="h-7" />
    </>
  )
}
