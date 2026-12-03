/** Даты и время в поясе подопечного для dev-моков — так же, как их считает сервер */

const DAY = 86_400_000

/** «ГГГГ-ММ-ДД» в поясе `timeZone` */
export function localDate(timeZone: string, now = new Date()) {
  return new Intl.DateTimeFormat('en-CA', {
    timeZone,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(now)
}

/** «ГГГГ-ММ-ДД» + n дней */
export function addDays(date: string, days: number) {
  return new Date(Date.parse(`${date}T12:00:00Z`) + days * DAY).toISOString().slice(0, 10)
}

/** Сколько дней от `from` до `to` */
export function daysBetween(from: string, to: string) {
  return Math.round((Date.parse(`${to}T12:00:00Z`) - Date.parse(`${from}T12:00:00Z`)) / DAY)
}

/** 1 — понедельник … 7 — воскресенье, как в спеке */
export function weekday(date: string) {
  return ((new Date(`${date}T12:00:00Z`).getUTCDay() + 6) % 7) + 1
}

/** Смещение пояса от UTC в минутах в этот момент */
function offsetMinutes(timeZone: string, at: Date) {
  const parts = Object.fromEntries(
    new Intl.DateTimeFormat('en-GB', {
      timeZone,
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      hourCycle: 'h23',
    })
      .formatToParts(at)
      .map((part) => [part.type, part.value]),
  )
  const asUtc = Date.UTC(
    Number(parts.year),
    Number(parts.month) - 1,
    Number(parts.day),
    Number(parts.hour),
    Number(parts.minute),
  )
  return Math.round((asUtc - at.getTime()) / 60_000)
}

/** День и «ЧЧ:ММ» в поясе подопечного → момент в UTC (ISO) */
export function zonedInstant(date: string, time: string, timeZone: string) {
  const naive = new Date(`${date}T${time}:00Z`)
  return new Date(naive.getTime() - offsetMinutes(timeZone, naive) * 60_000).toISOString()
}

/** «ЧЧ:ММ» в поясе подопечного для момента */
export function localTime(iso: string, timeZone: string) {
  return new Intl.DateTimeFormat('en-GB', {
    timeZone,
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  }).format(new Date(iso))
}
