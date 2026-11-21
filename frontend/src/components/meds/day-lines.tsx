import type { ReactNode } from 'react'
import type { Intake } from '@/api/generated/model'
import { Mark } from '@/components/core'
import { formatTime, PARTS, type People, partOfDay, toWhom } from './intakes'
import { joinWords } from './labels'

/**
 * Сводка о лекарствах для «Сегодня» словами, по разделу Voice дизайн-системы:
 * «Утренние лекарства приняты в 08:12. Дневные — ждём отметку с 13:00, напомнили маме и вам.
 * Следующий приём — в 20:00: Метформин, Аторвастатин.»
 */
export function intakeSummary(
  intakes: Intake[],
  people: People,
  hasMedications: boolean,
): ReactNode[] {
  if (!hasMedications) {
    return ['Лекарств в тетради пока нет. Добавьте их в разделе «Лекарства» — напомним вовремя.']
  }
  if (intakes.length === 0) return ['Сегодня приёмов по расписанию нет.']

  const parts: ReactNode[] = []
  for (const part of PARTS) {
    const inPart = intakes.filter((intake) => partOfDay(intake.localTime) === part.key)
    if (inPart.length === 0 || inPart.every((intake) => intake.status === 'SCHEDULED')) continue

    const due = inPart.filter((intake) => intake.status === 'DUE')
    if (due.length > 0) {
      const since = formatTime(due[0]?.scheduledAt ?? '', people.timeZone)
      const reminded = due
        .flatMap((intake) => intake.escalation.filter((step) => step.done))
        .flatMap((step) => step.recipients)
        .filter((ref, index, all) => all.findIndex((other) => other.id === ref.id) === index)
      parts.push(
        <span key={part.key}>
          {part.adjective} — <Mark>ждём отметку с {since}</Mark>
          {reminded.length > 0 && `, напомнили ${toWhom(reminded, people)}`}.{' '}
        </span>,
      )
      continue
    }

    const taken = inPart.filter((intake) => intake.status === 'TAKEN')
    const skipped = inPart.filter((intake) => intake.status === 'SKIPPED')
    const lastMark = taken
      .map((intake) => intake.markedAt ?? intake.scheduledAt)
      .sort()
      .at(-1)
    parts.push(
      <span key={part.key}>
        {taken.length > 0 && lastMark
          ? `${part.adjective} лекарства приняты в ${formatTime(lastMark, people.timeZone)}.`
          : `${part.adjective} лекарства пропущены.`}
        {taken.length > 0 && skipped.length > 0 && ` Пропущено: ${skipped.length}.`}{' '}
      </span>,
    )
  }

  const next = intakes.find((intake) => intake.status === 'SCHEDULED')
  const nextLine = next
    ? `Следующий приём — в ${formatTime(next.scheduledAt, people.timeZone)}: ${joinWords(
        intakes
          .filter((intake) => intake.scheduledAt === next.scheduledAt)
          .map((intake) => intake.medicationName),
      )}.`
    : 'Больше приёмов сегодня нет.'

  return parts.length > 0 ? [parts, nextLine] : [nextLine]
}
