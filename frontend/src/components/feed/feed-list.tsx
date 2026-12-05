import { useInfiniteQuery } from '@tanstack/react-query'
import { Link } from '@tanstack/react-router'
import { format, isToday, isYesterday } from 'date-fns'
import { ru } from 'date-fns/locale'
import { getListFeedQueryKey, listFeed } from '@/api/generated'
import type { FeedItem, FeedItemType } from '@/api/generated/model'
import { formatTime } from '@/components/meds/intakes'
import { SectionRule } from '@/components/navigation'

/** Лента опрашивает первую страницу раз в 30 с (FEED-01, ADR-005) */
export const FEED_POLL_MS = 30_000

/** Лента постранично, сначала новые; `limit` — сколько за раз */
export function useFeedPages(circleId: string, limit = 30) {
  return useInfiniteQuery({
    queryKey: [...getListFeedQueryKey(circleId), 'pages', limit],
    initialPageParam: undefined as string | undefined,
    queryFn: ({ pageParam, signal }) => listFeed(circleId, { limit, cursor: pageParam }, signal),
    getNextPageParam: (page) => page.nextCursor,
    refetchInterval: FEED_POLL_MS,
  })
}

/** Подпись под временем — что это за запись */
const TYPE_NOTES: Record<FeedItemType, string> = {
  INTAKE: 'лекарства',
  DIARY: 'дневник',
  VISIT: 'визит',
  TASK: 'дела',
  SOS: 'тревога',
}

function dayLabel(iso: string) {
  const date = new Date(iso)
  if (isToday(date)) return 'Сегодня'
  if (isYesterday(date)) return 'Вчера'
  return format(date, 'd MMMM', { locale: ru })
}

/**
 * Лента круга (FEED-01): приёмы, записи дневника, визиты, дела и тревоги одним списком по
 * времени, по дням. Запись ведёт туда, где её можно открыть: в дневник, к делу, в календарь.
 */
export function FeedList({
  circleId,
  items,
  timeZone,
  byDay = true,
}: {
  circleId: string
  items: FeedItem[]
  /** Пояс того, кто смотрит */
  timeZone: string
  /** Делить на дни — в разделе; на «Сегодня» список короткий и без подзаголовков */
  byDay?: boolean
}) {
  const groups = new Map<string, FeedItem[]>()
  for (const item of items) {
    const day = byDay ? dayLabel(item.occurredAt) : ''
    groups.set(day, [...(groups.get(day) ?? []), item])
  }

  return (
    <>
      {[...groups].map(([day, list]) => (
        <section key={day || 'all'} aria-label={day || undefined}>
          {day && <SectionRule label={day} />}
          <ul className="cb-list m-0 list-none p-0">
            {list.map((item) => (
              <li key={item.id}>
                <FeedRow circleId={circleId} item={item} timeZone={timeZone} />
              </li>
            ))}
          </ul>
        </section>
      ))}
    </>
  )
}

function FeedRow({
  circleId,
  item,
  timeZone,
}: {
  circleId: string
  item: FeedItem
  timeZone: string
}) {
  const body = (
    <>
      <span className="cb-row__gutter">
        <span className="cb-row__time block">{formatTime(item.occurredAt, timeZone)}</span>
        <span className="cb-row__when block">{TYPE_NOTES[item.type]}</span>
      </span>
      <span className="cb-row__body block">
        <span className="cb-row__title block">{item.title}</span>
        {item.body && <span className="cb-row__meta block">{item.body}</span>}
      </span>
    </>
  )
  const params = { circleId }
  if (item.taskId)
    return (
      <Link
        to="/circles/$circleId/tasks/$taskId"
        params={{ ...params, taskId: item.taskId }}
        className="cb-row"
      >
        {body}
      </Link>
    )
  if (item.eventId)
    return (
      <Link
        to="/circles/$circleId/calendar/$eventId"
        params={{ ...params, eventId: item.eventId }}
        className="cb-row"
      >
        {body}
      </Link>
    )
  if (item.type === 'DIARY' || (item.type === 'SOS' && item.entryId))
    return (
      <Link to="/circles/$circleId/diary" params={params} className="cb-row">
        {body}
      </Link>
    )
  if (item.intakeId)
    return (
      <Link to="/circles/$circleId/meds" params={params} className="cb-row">
        {body}
      </Link>
    )
  return <div className="cb-row">{body}</div>
}
