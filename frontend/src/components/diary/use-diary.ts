import { useInfiniteQuery, useQueryClient } from '@tanstack/react-query'
import { getListDiaryEntriesQueryKey, listDiaryEntries } from '@/api/generated'
import type { Circle, DiaryEntry } from '@/api/generated/model'

/** Дневник и «Самочувствие» на «Сегодня» опрашивают первую страницу раз в 30 с (ADR-005) */
export const DIARY_POLL_MS = 30_000

const PAGE_SIZE = 30

/** Дневник постранично (курсор `nextCursor`), сначала новые */
export function useDiaryPages(circleId: string) {
  return useInfiniteQuery({
    queryKey: [...getListDiaryEntriesQueryKey(circleId), 'pages'],
    initialPageParam: undefined as string | undefined,
    queryFn: ({ pageParam, signal }) =>
      listDiaryEntries(circleId, { limit: PAGE_SIZE, cursor: pageParam }, signal),
    getNextPageParam: (page) => page.nextCursor,
    refetchInterval: DIARY_POLL_MS,
  })
}

/** После записи или правки — перечитать дневник везде, где он показан */
export function useRefreshDiary(circleId: string) {
  const queryClient = useQueryClient()
  return () => queryClient.invalidateQueries({ queryKey: getListDiaryEntriesQueryKey(circleId) })
}

/** Кто может что в дневнике — как в описании операций спеки (LOG-01) */
export function diaryRights(circle: Circle, meId: string) {
  return {
    /** Писать в дневник: все, кроме подопечного — у него «Как я себя чувствую» */
    write: circle.role !== 'RECIPIENT',
    /** Править — только автор, и только обычные записи */
    edit: (entry: DiaryEntry) => entry.kind === 'NOTE' && entry.author.id === meId,
    /** Удалить — автор или владелец */
    remove: (entry: DiaryEntry) =>
      entry.kind === 'NOTE' && (entry.author.id === meId || circle.role === 'OWNER'),
  }
}
