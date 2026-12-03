import { HttpResponse, http } from 'msw'
import type { FeedItem } from '@/api/generated/model'
import { occurrencesFor } from './calendar'
import { circleFor, membersFor } from './circles'
import { diaryFor } from './diary'
import { intakesFor } from './intakes'
import { tasksFor } from './tasks'
import { addDays, localDate } from './time'

/**
 * Лента круга для dev-моков (FEED-01) — как на сервере, одним списком из того, что уже есть:
 * отметки приёма, записи дневника, наступившие визиты, задачи и тревога. Ничего не хранит —
 * собирается при каждом запросе, поэтому новая запись в дневнике сразу видна в ленте.
 */
function feedFor(circleId: string): FeedItem[] {
  const circle = circleFor(circleId)
  const now = new Date().toISOString()
  const first = (name: string) => name.split(' ')[0] ?? name
  const items: FeedItem[] = []

  for (const intake of intakesFor(circleId)) {
    if (intake.status !== 'TAKEN' && intake.status !== 'SKIPPED') continue
    const by = intake.markedBy
    const self =
      by && membersFor(circleId).find((member) => member.userId === by.id)?.role === 'RECIPIENT'
    items.push({
      id: `INTAKE:${intake.id}`,
      type: 'INTAKE',
      occurredAt: intake.markedAt ?? intake.scheduledAt,
      actor: by,
      title:
        intake.status === 'TAKEN'
          ? `${self ? circle.name : first(by?.name ?? '')} — принято: ${intake.medicationName}`
          : `Пропущено: ${intake.medicationName}`,
      body: `Приём в ${intake.localTime}${self || !by ? '' : `, отметил(а) ${by.name}`}`,
      intakeId: intake.id,
    })
  }

  for (const entry of diaryFor(circleId)) {
    const parts = [
      entry.wellbeing !== undefined && `самочувствие ${entry.wellbeing} из 5`,
      entry.vitals?.systolic && `давление ${entry.vitals.systolic}/${entry.vitals.diastolic}`,
      entry.vitals?.pulse && `пульс ${entry.vitals.pulse}`,
    ].filter(Boolean)
    items.push({
      id: `DIARY:${entry.id}`,
      type: entry.kind === 'SOS_RESOLVED' ? 'SOS' : 'DIARY',
      occurredAt: entry.createdAt,
      actor: entry.author,
      title:
        entry.kind === 'WELLBEING'
          ? `${circle.name}: самочувствие ${entry.wellbeing === 5 ? 'хорошее' : entry.wellbeing === 3 ? 'так себе' : 'плохое'}`
          : entry.kind === 'SOS_RESOLVED'
            ? `${first(entry.author.name)} закрыл тревогу`
            : `${first(entry.author.name)}: запись в дневник`,
      body: entry.kind === 'NOTE' ? parts.join(' · ') || entry.text : entry.text,
      entryId: entry.id,
      alertId: entry.alertId,
    })
  }

  const today = localDate(circle.timeZone)
  for (const visit of occurrencesFor(circleId, addDays(today, -3), today)) {
    if (visit.kind !== 'VISIT' || visit.startsAt > now) continue
    const names = visit.participants.map((person) => first(person.name)).join(' и ')
    items.push({
      id: `VISIT:${visit.eventId}:${visit.date}`,
      type: 'VISIT',
      occurredAt: visit.startsAt,
      actor: visit.participants[0],
      title: `${names || visit.title} — визит`,
      body: [
        visit.localEnd ? `${visit.localStart}–${visit.localEnd}` : visit.localStart,
        visit.note,
      ]
        .filter(Boolean)
        .join(' · '),
      eventId: visit.eventId,
    })
  }

  for (const task of tasksFor(circleId)) {
    items.push({
      id: `TASK:${task.id}:created`,
      type: 'TASK',
      occurredAt: task.createdAt,
      actor: task.createdBy,
      title: `${first(task.createdBy.name)} добавил(а) дело «${task.title}»`,
      body:
        task.assignee && task.assignedBy?.id !== task.assignee.id
          ? `Исполнитель — ${task.assignee.name}`
          : undefined,
      taskId: task.id,
    })
    if (task.takenAt && task.assignee && task.assignedBy?.id === task.assignee.id)
      items.push({
        id: `TASK:${task.id}:taken`,
        type: 'TASK',
        occurredAt: task.takenAt,
        actor: task.assignee,
        title: `${first(task.assignee.name)} взял(а) «${task.title}»`,
        taskId: task.id,
      })
    if (task.completedAt && task.assignee)
      items.push({
        id: `TASK:${task.id}:done`,
        type: 'TASK',
        occurredAt: task.completedAt,
        actor: task.assignee,
        title: `${first(task.assignee.name)} выполнил(а) «${task.title}»`,
        taskId: task.id,
      })
  }

  return items
    .filter((item) => item.occurredAt <= now)
    .sort((a, b) => b.occurredAt.localeCompare(a.occurredAt))
}

export const feedHandlers = [
  http.get('/api/v1/circles/:circleId/feed', ({ params, request }) => {
    const url = new URL(request.url)
    const limit = Number(url.searchParams.get('limit') ?? 30)
    const start = Number(url.searchParams.get('cursor') ?? 0)
    const all = feedFor(String(params.circleId))
    const next = start + limit < all.length ? String(start + limit) : undefined
    return HttpResponse.json({ items: all.slice(start, start + limit), nextCursor: next })
  }),
]
