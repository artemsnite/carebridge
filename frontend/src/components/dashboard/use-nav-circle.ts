import { useParams } from '@tanstack/react-router'
import { useListCircles } from '@/api/generated'
import { readLastCircle } from '@/lib/last-circle'

/**
 * Круг для навигации (боковая панель, панель вкладок, переключатель).
 * Берётся из адреса; на `/circles/new` — последний открытый, чтобы разделы оставались под рукой.
 */
export function useNavCircle() {
  const params = useParams({ strict: false })
  const list = useListCircles().data
  const circles = list ?? []

  const lastCircle = readLastCircle()
  const fallback = circles.find((circle) => circle.id === lastCircle) ?? circles[0]
  // круг из списка: он уже загружен для переключателя, отдельный GET /circles/{id} не нужен
  const fromUrl = circles.find((circle) => circle.id === params.circleId)
  // Чужого круга из адреса в списке нет — разделы ведут в свой круг, а не снова в «Круг не найден».
  // Пока список грузится, верим адресу.
  const circleId = list ? (fromUrl ?? fallback)?.id : (params.circleId ?? fallback?.id)
  const current = list ? (fromUrl ?? fallback) : undefined

  return { circles, circleId, current }
}
