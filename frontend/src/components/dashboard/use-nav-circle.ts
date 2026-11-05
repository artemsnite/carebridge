import { useParams } from '@tanstack/react-router'
import { useListCircles } from '@/api/generated'
import { readLastCircle } from '@/lib/last-circle'

/**
 * Круг для навигации (боковая панель, панель вкладок, переключатель).
 * Берётся из адреса; на `/circles/new` — последний открытый, чтобы разделы оставались под рукой.
 */
export function useNavCircle() {
  const params = useParams({ strict: false })
  const circles = useListCircles().data ?? []

  const lastCircle = readLastCircle()
  const fallback = circles.find((circle) => circle.id === lastCircle) ?? circles[0]
  const circleId = params.circleId ?? fallback?.id
  // круг из списка: он уже загружен для переключателя, отдельный GET /circles/{id} не нужен
  const current = circles.find((circle) => circle.id === circleId)

  return { circles, circleId, current }
}
