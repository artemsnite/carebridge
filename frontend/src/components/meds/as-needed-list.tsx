import { useRef } from 'react'
import { useRecordAsNeededIntake } from '@/api/generated'
import type { Circle, Intake, Medication } from '@/api/generated/model'
import { readProblem } from '@/api/problem'
import { Button, Stamp } from '@/components/core'
import { SectionRule } from '@/components/navigation'
import type { People } from './intakes'
import { formatTime, useStoreIntake, whoMarked } from './intakes'
import { describeDose } from './labels'

/**
 * Препараты «по необходимости» (MED-02): напоминаний нет, приём записывают, когда он был.
 * Запись сразу считается «Принято» тем, кто её сделал. Ключ идемпотентности — один на нажатие:
 * повтор того же запроса не запишет второй приём.
 */
export function AsNeededList({
  circle,
  medications,
  intakes,
  people,
}: {
  circle: Circle
  medications: Medication[]
  intakes: Intake[]
  people: People
}) {
  const store = useStoreIntake(circle.id)
  const keys = useRef(new Map<string, string>())
  const record = useRecordAsNeededIntake({
    mutation: {
      onSuccess: (intake, variables) => {
        keys.current.delete(variables.data.medicationId)
        store(intake)
      },
    },
  })

  if (medications.length === 0) return null

  const recordFor = (medication: Medication) => {
    // повтор после ошибки сети — с тем же ключом, новая запись — с новым
    const key = keys.current.get(medication.id) ?? crypto.randomUUID()
    keys.current.set(medication.id, key)
    record.mutate({
      circleId: circle.id,
      data: { medicationId: medication.id },
      headers: { 'Idempotency-Key': key },
    })
  }

  return (
    <section aria-label="По необходимости">
      <SectionRule label="По необходимости" />
      <div className="cb-list">
        {medications.map((medication) => {
          const taken = intakes.filter((intake) => intake.medicationId === medication.id)
          const busy = record.isPending && record.variables?.data.medicationId === medication.id
          const failed = record.isError && record.variables?.data.medicationId === medication.id
          return (
            <div key={medication.id} className="cb-row">
              <div className="cb-row__gutter">
                <div className="cb-row__when">когда нужно</div>
              </div>
              <div className="cb-row__body">
                <div className="cb-row__title">{medication.name}</div>
                <div className="cb-row__meta">{describeDose(medication)}</div>
                {medication.note && <p className="cb-note">{medication.note}</p>}
                {taken.length > 0 && (
                  <div className="cb-row__status">
                    {taken.map((intake) => (
                      <Stamp
                        key={intake.id}
                        meta={[
                          formatTime(intake.markedAt ?? intake.scheduledAt, people.timeZone),
                          whoMarked(intake.markedBy, people),
                        ]
                          .filter(Boolean)
                          .join(' · ')}
                      >
                        Принято
                      </Stamp>
                    ))}
                  </div>
                )}
                <div className="cb-row__actions">
                  <Button variant="secondary" loading={busy} onClick={() => recordFor(medication)}>
                    Записать приём
                  </Button>
                </div>
                {failed && (
                  <p role="alert" className="mt-2 text-sm font-semibold text-clay">
                    {readProblem(record.error).message}
                  </p>
                )}
              </div>
            </div>
          )
        })}
      </div>
    </section>
  )
}
