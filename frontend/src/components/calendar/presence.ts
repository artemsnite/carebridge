import type { DutyShift, EventOccurrence } from '@/api/generated/model'
import { pastTense } from '@/lib/names'
import { eventTitle, KIND_NOTES } from './kinds'

/**
 * Сводка «кто сейчас рядом» (CAL-03) для шапки «Сегодня»: «Сейчас с ней Нина Сергеевна — до 18:00.
 * В 15:00 придёт Олег.» Дежурный — из дежурств на сегодня, визиты и врачи — из календаря.
 * `calledAs` — как называют подопечного («Мама», «Папа»): по нему «с ней» или «с ним».
 * `toRecipient` — для экрана самого подопечного (SENIOR-02): «Сейчас с вами …», без служебных строк.
 */
export function presenceLines({
  shifts,
  events,
  now,
  calledAs,
  meId,
  toRecipient = false,
}: {
  shifts: DutyShift[]
  events: EventOccurrence[]
  now: Date
  calledAs: string
  meId: string
  toRecipient?: boolean
}): string[] {
  const at = now.toISOString()
  const withHer = toRecipient ? 'с вами' : pastTense(calledAs, 'с ним', 'с ней')
  const lines: string[] = []

  const current = shifts.find((shift) => shift.startsAt <= at && at < shift.endsAt)
  const next = shifts.find((shift) => shift.startsAt > at)
  if (current) {
    lines.push(
      current.member.id === meId
        ? `Сейчас дежурите вы — до ${current.localEnd}.`
        : `Сейчас ${withHer} ${current.member.name} — до ${current.localEnd}.`,
    )
  } else if (next) {
    lines.push(
      next.member.id === meId
        ? `Сегодня вы дежурите с ${next.localStart} до ${next.localEnd}.`
        : toRecipient
          ? `С ${next.localStart} ${withHer} будет ${next.member.name}.`
          : `Сегодня дежурит ${next.member.name}, с ${next.localStart} до ${next.localEnd}.`,
    )
  } else if (shifts.length === 0 && !toRecipient) {
    lines.push('Сегодня дежурных нет — неотмеченный приём увидит организатор.')
  }

  const upcoming = events.filter((event) => event.startsAt > at)
  if (upcoming.length > 0) {
    const text = upcoming
      .slice(0, 2)
      .map((event) => {
        const title = eventTitle(event)
        return title.startsWith('Прид')
          ? `в ${event.localStart} ${title.charAt(0).toLowerCase()}${title.slice(1)}`
          : `в ${event.localStart} — ${KIND_NOTES[event.kind]}: ${event.title}`
      })
      .join(', ')
    lines.push(`${text.charAt(0).toUpperCase()}${text.slice(1)}.`)
  }
  return lines
}
