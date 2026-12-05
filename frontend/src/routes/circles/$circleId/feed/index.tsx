import { createFileRoute } from '@tanstack/react-router'
import { useMe } from '@/api/me'
import { useCurrentCircle } from '@/components/circles/use-current-circle'
import { Button } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { FeedList, useFeedPages } from '@/components/feed/feed-list'
import { EmptyState, LoadError, SkeletonList, StaleNotice } from '@/components/feedback'

export const Route = createFileRoute('/circles/$circleId/feed/')({
  staticData: { subScreen: true },
  component: FeedPage,
})

/** Лента круга целиком (FEED-01): что происходило, по дням, сначала новое */
function FeedPage() {
  const circle = useCurrentCircle()
  const me = useMe()
  const pages = useFeedPages(circle.id)
  const items = pages.data?.pages.flatMap((page) => page.items) ?? []

  return (
    <>
      <PageHeader eyebrow={circle.name} title="Лента круга" onBack={() => history.back()} />
      <StaleNotice query={pages} />
      {pages.isPending && <SkeletonList />}
      {pages.isError && !pages.data && (
        <LoadError onRetry={() => pages.refetch()} retrying={pages.isFetching} />
      )}
      {pages.isSuccess && items.length === 0 && (
        <div className="pt-5">
          <EmptyState
            title="В ленте пока пусто"
            text="Здесь по порядку появятся отметки приёма, записи дневника, визиты, дела и тревоги."
          />
        </div>
      )}
      <FeedList circleId={circle.id} items={items} timeZone={me.timeZone} />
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
