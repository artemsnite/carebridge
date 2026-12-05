import { createFileRoute, Link } from '@tanstack/react-router'
import { useMe } from '@/api/me'
import { useCurrentCircle } from '@/components/circles/use-current-circle'
import { buttonVariants } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { DiaryForm } from '@/components/diary/diary-form'
import { diaryRights, useDiaryPages } from '@/components/diary/use-diary'
import { EmptyState, LoadError, SkeletonList } from '@/components/feedback'

export const Route = createFileRoute('/circles/$circleId/diary/$entryId/')({
  staticData: { subScreen: true },
  component: EntryPage,
})

/**
 * Правка своей записи. Отдельного `GET` записи в спеке нет: запись берём из уже загруженных страниц
 * дневника — к правке приходят из списка.
 */
function EntryPage() {
  const circle = useCurrentCircle()
  const me = useMe()
  const { entryId } = Route.useParams()
  const pages = useDiaryPages(circle.id)
  const entry = pages.data?.pages.flatMap((page) => page.items).find((item) => item.id === entryId)

  if (pages.isPending) return <SkeletonList />
  if (pages.isError && !pages.data)
    return (
      <div className="pt-8">
        <LoadError onRetry={() => pages.refetch()} retrying={pages.isFetching} />
      </div>
    )
  if (!entry || !diaryRights(circle, me.id).edit(entry))
    return (
      <>
        <PageHeader eyebrow="Дневник" title="Запись не найдена" />
        <EmptyState
          title={entry ? 'Эту запись править нельзя' : 'Такой записи нет'}
          text={
            entry
              ? 'Менять запись может только тот, кто её написал.'
              : 'Возможно, её уже удалили. Все записи — в дневнике.'
          }
          action={
            <Link
              to="/circles/$circleId/diary"
              params={{ circleId: circle.id }}
              className={buttonVariants({ variant: 'secondary' })}
            >
              К дневнику
            </Link>
          }
        />
      </>
    )
  return <DiaryForm key={entry.id} circle={circle} entry={entry} />
}
