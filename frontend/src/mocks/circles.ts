import { HttpResponse, http } from 'msw'
import { getGetCircleResponseMock } from '@/api/generated/circles/circles.msw'
import type { Circle } from '@/api/generated/model'

/**
 * Круг из адреса — с тем же id, что в адресе, и один и тот же на каждый запрос.
 * Сгенерированный мок отдавал случайный id: экраны строили ссылки и запросы от `circle.id`
 * и уходили в чужой круг («Лекарство не найдено» сразу после перехода к препарату).
 */
const circles = new Map<string, Circle>()

export function circleFor(circleId: string) {
  let circle = circles.get(circleId)
  if (!circle) {
    circle = { ...getGetCircleResponseMock({ id: circleId }), careRecipientPhotoUrl: undefined }
    circles.set(circleId, circle)
  }
  return circle
}

export const circleHandlers = [
  http.get('/api/v1/circles/:circleId', ({ params }) =>
    HttpResponse.json(circleFor(String(params.circleId))),
  ),
]
