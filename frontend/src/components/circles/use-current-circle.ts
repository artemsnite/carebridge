import { useParams } from '@tanstack/react-router'
import { useGetCircleSuspense } from '@/api/generated'
import type { Circle } from '@/api/generated/model'

/**
 * Круг из адреса `/circles/$circleId/…`. Работает на любом экране внутри круга: данные уже в кеше,
 * потому что их загрузил loader роута `$circleId`.
 */
export function useCurrentCircle(): Circle {
  const { circleId } = useParams({ from: '/circles/$circleId' })
  return useGetCircleSuspense(circleId).data
}
