import { HttpResponse, http } from 'msw'
import type { RespondToSosAlertRequest, SosAlert } from '@/api/generated/model'
import {
  getCreateSosAlertResponseMock,
  getListSosAlertsResponseMock,
} from '@/api/generated/sos/sos.msw'

/**
 * Тревоги с памятью для dev-моков. Сгенерированный orval-мок на каждый опрос отдаёт новые
 * случайные id — экран считал это новой тревогой и разворачивался каждые 2 секунды.
 * Здесь у каждого круга одна тревога, пока её не закроют или не отменят.
 */
const alerts = new Map<string, SosAlert[]>()

function listFor(circleId: string) {
  let list = alerts.get(circleId)
  if (!list) {
    const [first] = getListSosAlertsResponseMock()
    list = first ? [{ ...first, circleId, createdAt: new Date().toISOString() }] : []
    alerts.set(circleId, list)
  }
  return list
}

function update(circleId: string, alertId: string, change: (alert: SosAlert) => SosAlert) {
  const list = listFor(circleId)
  const alert = list.find((item) => item.id === alertId)
  if (!alert)
    return HttpResponse.json({ title: 'Тревога не найдена', status: 404 }, { status: 404 })
  const next = change(alert)
  alerts.set(
    circleId,
    next.status === 'ACTIVE'
      ? list.map((item) => (item.id === alertId ? next : item))
      : list.filter((item) => item !== alert),
  )
  return HttpResponse.json(next)
}

export const sosHandlers = [
  http.get('/api/v1/circles/:circleId/sos', ({ params }) =>
    HttpResponse.json(listFor(String(params.circleId))),
  ),
  http.post('/api/v1/circles/:circleId/sos', ({ params }) => {
    const circleId = String(params.circleId)
    const alert: SosAlert = {
      ...getCreateSosAlertResponseMock(),
      circleId,
      status: 'ACTIVE',
      createdAt: new Date().toISOString(),
      responses: [],
    }
    alerts.set(circleId, [alert, ...listFor(circleId)])
    return HttpResponse.json(alert, { status: 201 })
  }),
  http.post('/api/v1/circles/:circleId/sos/:alertId/cancel', ({ params }) =>
    update(String(params.circleId), String(params.alertId), (alert) => ({
      ...alert,
      status: 'CANCELLED',
      cancelledAt: new Date().toISOString(),
    })),
  ),
  http.post('/api/v1/circles/:circleId/sos/:alertId/resolve', ({ params }) =>
    update(String(params.circleId), String(params.alertId), (alert) => ({
      ...alert,
      status: 'RESOLVED',
      resolvedAt: new Date().toISOString(),
    })),
  ),
  http.post('/api/v1/circles/:circleId/sos/:alertId/responses', async ({ params, request }) => {
    const body = (await request.json()) as RespondToSosAlertRequest
    return update(String(params.circleId), String(params.alertId), (alert) => ({
      ...alert,
      responses: [
        ...alert.responses,
        {
          user: { id: 'me', name: 'Вы' },
          kind: body.kind,
          etaMinutes: body.etaMinutes,
          respondedAt: new Date().toISOString(),
        },
      ],
    }))
  }),
]
