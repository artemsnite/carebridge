import { useListCircles } from '@/api/generated'
import { useMe } from '@/api/me'
import { Button } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { EmptyState, LoadError, SkeletonList, StaleNotice } from '@/components/feedback'
import { NotificationList } from './notification-list'
import { useMarkRead, useNotificationPages, useUnreadCount } from './use-notifications'

/**
 * Центр уведомлений (NOTIF-01): напоминания и эскалации по приёмам, тревоги и новости кругов,
 * сначала новые. Счётчик в шапке — тот же, что на колокольчике.
 */
export function NotificationCenter({ onBack }: { onBack?: () => void }) {
  const me = useMe()
  const pages = useNotificationPages()
  const unread = useUnreadCount() ?? 0
  const markRead = useMarkRead()
  const circles = useListCircles().data ?? []
  const circleNames = new Map(circles.map((circle) => [circle.id, circle.name]))
  const items = pages.data?.pages.flatMap((page) => page.items) ?? []

  return (
    <>
      <PageHeader
        eyebrow={unread > 0 ? `Непрочитанных: ${unread}` : 'Все прочитаны'}
        title="Уведомления"
        onBack={onBack}
        actions={
          unread > 0 ? (
            <Button
              variant="quiet"
              size="sm"
              loading={markRead.isPending && markRead.variables?.all}
              onClick={() => markRead.mutate({ all: true })}
            >
              Прочитать все
            </Button>
          ) : undefined
        }
      />
      <StaleNotice query={pages} />
      {pages.isPending && <SkeletonList />}
      {pages.isError && pages.data === undefined && (
        <LoadError onRetry={() => pages.refetch()} retrying={pages.isFetching} />
      )}
      {pages.isSuccess && items.length === 0 && (
        <EmptyState
          title="Уведомлений пока нет"
          text="Здесь появятся напоминания о лекарствах, тревоги и новости кругов. Их же пришлём в Telegram, если он привязан в профиле."
        />
      )}
      {items.length > 0 && (
        <NotificationList
          notifications={items}
          circleNames={circleNames}
          timeZone={me.timeZone}
          onOpen={(notification) => {
            if (!notification.readAt) markRead.mutate({ ids: [notification.id] })
          }}
        />
      )}
      {pages.hasNextPage && (
        <div className="px-(--gutter) py-5">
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
