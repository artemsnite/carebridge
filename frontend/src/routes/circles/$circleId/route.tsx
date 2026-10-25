import { createFileRoute, notFound } from '@tanstack/react-router'
import { isAxiosError } from 'axios'
import { getGetCircleQueryOptions } from '@/api/generated'
import { rememberLastCircle } from '@/lib/last-circle'

/**
 * Всё внутри круга. Круг загружается один раз здесь — экраны берут его через `useCurrentCircle()`.
 * Чужой или несуществующий круг сервер отдаёт как 404 — показываем «не найдено».
 */
export const Route = createFileRoute('/circles/$circleId')({
  loader: async ({ context, params }) => {
    try {
      await context.queryClient.ensureQueryData(getGetCircleQueryOptions(params.circleId))
    } catch (error) {
      if (isAxiosError(error) && error.response?.status === 404) {
        throw notFound()
      }
      throw error
    }
    rememberLastCircle(params.circleId)
  },
})
