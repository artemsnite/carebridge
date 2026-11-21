import { useInfiniteQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import {
  getGetUnreadNotificationCountQueryKey,
  getListNotificationsQueryKey,
  listNotifications,
  markNotificationsRead,
  useGetUnreadNotificationCount,
} from '@/api/generated'
import type { MarkNotificationsReadRequest, Notification } from '@/api/generated/model'

/** Колокольчик опрашивает счётчик раз в 30 с, список целиком при этом не грузится (ADR-005) */
export const UNREAD_POLL_MS = 30_000

const PAGE_SIZE = 30

export function useUnreadCount() {
  return useGetUnreadNotificationCount({
    query: { refetchInterval: UNREAD_POLL_MS, staleTime: 0 },
  }).data?.count
}

/**
 * Центр уведомлений постранично (курсор `nextCursor`). Первая страница приносит и счётчик
 * непрочитанных — кладём его в кеш колокольчика, чтобы цифры на колокольчике и в центре совпадали.
 */
export function useNotificationPages() {
  const queryClient = useQueryClient()
  return useInfiniteQuery({
    queryKey: [...getListNotificationsQueryKey(), 'pages'],
    initialPageParam: undefined as string | undefined,
    queryFn: async ({ pageParam, signal }) => {
      const page = await listNotifications({ limit: PAGE_SIZE, cursor: pageParam }, signal)
      if (!pageParam) {
        queryClient.setQueryData(getGetUnreadNotificationCountQueryKey(), {
          count: page.unreadCount,
        })
      }
      return page
    },
    getNextPageParam: (page) => page.nextCursor,
    refetchInterval: UNREAD_POLL_MS,
  })
}

/**
 * «Прочитано»: сразу в кеше (и счётчик, и строка), потом — на сервер и перечитать.
 * Открытие уведомления тоже отмечает его прочитанным.
 */
export function useMarkRead() {
  const queryClient = useQueryClient()
  const listKey = getListNotificationsQueryKey()
  const countKey = getGetUnreadNotificationCountQueryKey()

  return useMutation({
    mutationFn: (request: MarkNotificationsReadRequest) => markNotificationsRead(request),
    onMutate: (request) => {
      const readAt = new Date().toISOString()
      const isTarget = (item: Notification) =>
        !item.readAt && (request.all || request.ids?.includes(item.id))
      let changed = 0
      queryClient.setQueriesData<{ pages: { items: Notification[] }[] }>(
        { queryKey: listKey },
        (data) =>
          data?.pages
            ? {
                ...data,
                pages: data.pages.map((page) => ({
                  ...page,
                  items: page.items.map((item) => {
                    if (!isTarget(item)) return item
                    changed++
                    return { ...item, readAt }
                  }),
                })),
              }
            : data,
      )
      queryClient.setQueryData<{ count: number }>(countKey, (data) =>
        data ? { count: request.all ? 0 : Math.max(0, data.count - changed) } : data,
      )
    },
    onSettled: () => {
      queryClient.invalidateQueries({ queryKey: listKey })
      queryClient.invalidateQueries({ queryKey: countKey })
    },
  })
}
