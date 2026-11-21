import { Link } from '@tanstack/react-router'
import type { Medication } from '@/api/generated/model'
import { SectionRule } from '@/components/navigation'
import { describeDose, describeSchedule, FORM_LABELS } from './labels'

/**
 * «Все назначения» (MED-01, MED-02): по расписанию — время на поле слева, препарат на линии;
 * «по необходимости» — отдельным разделом. Вся строка ведёт на страницу препарата: правке там
 * доступна только семье, остальные видят то же без кнопок.
 */
export function MedicationList({
  circleId,
  medications,
}: {
  circleId: string
  medications: Medication[]
}) {
  // по расписанию — по первому времени приёма, как день идёт; сервер отдаёт по алфавиту
  const scheduled = medications
    .filter((medication) => !medication.schedule.asNeeded)
    .sort((a, b) => firstTime(a).localeCompare(firstTime(b)))
  const asNeeded = medications.filter((medication) => medication.schedule.asNeeded)

  return (
    <>
      {scheduled.length > 0 && (
        <section aria-label="По расписанию">
          <SectionRule label={`По расписанию · ${scheduled.length}`} />
          <div className="cb-list">
            {scheduled.map((medication) => (
              <MedicationRow key={medication.id} circleId={circleId} medication={medication} />
            ))}
          </div>
        </section>
      )}
      {asNeeded.length > 0 && (
        <section aria-label="По необходимости">
          <SectionRule label={`По необходимости · ${asNeeded.length}`} />
          <div className="cb-list">
            {asNeeded.map((medication) => (
              <MedicationRow key={medication.id} circleId={circleId} medication={medication} />
            ))}
          </div>
        </section>
      )}
    </>
  )
}

const firstTime = (medication: Medication) => [...(medication.schedule.times ?? [])].sort()[0] ?? ''

function MedicationRow({ circleId, medication }: { circleId: string; medication: Medication }) {
  const times = medication.schedule.asNeeded ? [] : (medication.schedule.times ?? [])

  return (
    <Link
      to="/circles/$circleId/meds/$medicationId"
      params={{ circleId, medicationId: medication.id }}
      className="cb-row"
    >
      <div className="cb-row__gutter">
        {times.length > 0 ? (
          times.map((time) => (
            <div key={time} className="cb-row__time">
              {time}
            </div>
          ))
        ) : (
          <div className="cb-row__when">когда нужно</div>
        )}
      </div>
      <div className="cb-row__body flex items-start gap-3">
        <div className="min-w-0 flex-1">
          <div className="cb-row__title">{medication.name}</div>
          <div className="cb-row__meta">{describeDose(medication)}</div>
          <div className="cb-row__meta">
            {FORM_LABELS[medication.form]} · {describeSchedule(medication.schedule)}
          </div>
          {medication.note && <p className="cb-note">{medication.note}</p>}
        </div>
        {medication.photoUrl && (
          <img
            src={medication.photoUrl}
            alt={`Упаковка: ${medication.name}`}
            className="aspect-video w-24 flex-none rounded-xs border border-rule object-cover md:w-32"
          />
        )}
      </div>
    </Link>
  )
}
