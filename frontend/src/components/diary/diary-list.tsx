import { Link } from '@tanstack/react-router'
import { format, isToday, isYesterday } from 'date-fns'
import { ru } from 'date-fns/locale'
import type { Circle, DiaryEntry } from '@/api/generated/model'
import { formatTime } from '@/components/meds/intakes'
import { SectionRule } from '@/components/navigation'
import { pastTense } from '@/lib/names'
import { describeVitals, entryTitle, WELLBEING_WORDS } from './labels'

/** «Сегодня», «Вчера», «1 декабря» — раздел дневника по дню */
export function dayLabel(iso: string) {
  const date = new Date(iso)
  if (isToday(date)) return 'Сегодня'
  if (isYesterday(date)) return 'Вчера'
  return format(date, 'd MMMM', { locale: ru })
}

/** «самочувствие 4 из 5 · хорошо» */
export function describeWellbeing(score: number | undefined) {
  if (score === undefined) return undefined
  return `самочувствие ${score} из 5 · ${WELLBEING_WORDS[score]}`
}

/**
 * Записи дневника строками тетради, по дням (LOG-01, LOG-02): время на поле, кто написал — на
 * линии, под ним самочувствие и показатели, заметка — курсивом, как от руки. Свою запись можно
 * открыть и поправить.
 */
export function DiaryList({
  circle,
  entries,
  timeZone,
  canEdit,
}: {
  circle: Circle
  entries: DiaryEntry[]
  /** Пояс того, кто смотрит */
  timeZone: string
  canEdit: (entry: DiaryEntry) => boolean
}) {
  const days = new Map<string, DiaryEntry[]>()
  for (const entry of entries) {
    const day = dayLabel(entry.createdAt)
    days.set(day, [...(days.get(day) ?? []), entry])
  }

  return (
    <>
      {[...days].map(([day, items]) => (
        <section key={day} aria-label={day}>
          <SectionRule label={day} />
          <div className="cb-list">
            {items.map((entry) => {
              const body = (
                <>
                  <span className="cb-row__gutter">
                    <span className="cb-row__time block">
                      {formatTime(entry.createdAt, timeZone)}
                    </span>
                    {entry.kind === 'WELLBEING' && (
                      <span className="cb-row__when block">
                        {pastTense(circle.name, 'сам', 'сама')}
                      </span>
                    )}
                  </span>
                  <span className="cb-row__body block">
                    <span className="cb-row__title block">{entryTitle(entry, circle.name)}</span>
                    <EntryMeta entry={entry} />
                    {entry.text && <span className="cb-note block">{entry.text}</span>}
                  </span>
                </>
              )
              return canEdit(entry) ? (
                <Link
                  key={entry.id}
                  id={`entry-${entry.id}`}
                  to="/circles/$circleId/diary/$entryId"
                  params={{ circleId: circle.id, entryId: entry.id }}
                  className="cb-row"
                >
                  {body}
                </Link>
              ) : (
                <div key={entry.id} id={`entry-${entry.id}`} className="cb-row">
                  {body}
                </div>
              )
            })}
          </div>
        </section>
      ))}
    </>
  )
}

function EntryMeta({ entry }: { entry: DiaryEntry }) {
  const lines =
    entry.kind === 'SOS_RESOLVED'
      ? [`закрыл ${entry.author.name}`]
      : entry.kind === 'WELLBEING'
        ? ['«Как я себя чувствую» с планшета']
        : [describeWellbeing(entry.wellbeing), describeVitals(entry.vitals)]
  const text = lines.filter(Boolean)
  if (text.length === 0) return null
  return (
    <>
      {text.map((line) => (
        <span key={line} className="cb-row__meta block">
          {line}
        </span>
      ))}
    </>
  )
}
