import { useMutation } from '@tanstack/react-query'
import { useState } from 'react'
import {
  markIntake,
  useListCircleContacts,
  useListCircleMembers,
  useListDiaryEntries,
  useListDutyShifts,
  useListEvents,
} from '@/api/generated'
import type { Circle, ContactKind, DiaryEntry, Intake } from '@/api/generated/model'
import { useMe } from '@/api/me'
import { readProblem } from '@/api/problem'
import { presenceLines } from '@/components/calendar/presence'
import { Mark, Stamp } from '@/components/core'
import { Alert02Icon } from '@/components/icons/bulk/alert-02'
import { CallIcon } from '@/components/icons/bulk/call'
import { HappyIcon } from '@/components/icons/bulk/happy'
import { Medicine02Icon } from '@/components/icons/bulk/medicine-02'
import { Tick02Icon } from '@/components/icons/bulk/tick-02'
import {
  formatTime,
  PARTS,
  partOfDay,
  useDayIntakes,
  useStoreIntake,
} from '@/components/meds/intakes'
import { joinWords, todayIn } from '@/components/meds/labels'
import { useNow } from '@/components/sos/use-sos'
import { dative, firstName, pastTense } from '@/lib/names'
import { ElderAction } from './elder-action'
import { ElderSos } from './elder-sos'
import { ElderWellbeing } from './elder-wellbeing'

/** Оценка из дневника обратно словом: 4–5 — хорошо, 3 — так себе, ниже — плохо */
export function moodWord(wellbeing: number) {
  if (wellbeing >= 4) return 'хорошо'
  if (wellbeing === 3) return 'так себе'
  return 'плохо'
}

/** Сколько после отметки показываем «Таблетки выпиты», прежде чем перейти к следующему приёму */
const DONE_SHOWN_MS = 2 * 60 * 60_000

/** Контакт из профиля — по тому, кто это: «Позвонить врачу» понятнее, чем фамилия */
const CALL_CONTACT: Record<ContactKind, string> = {
  DOCTOR: 'Позвонить врачу',
  CLINIC: 'Позвонить в поликлинику',
  CAREGIVER: 'Позвонить сиделке',
  NEIGHBOR: 'Позвонить соседям',
  EMERGENCY: 'Позвонить',
  OTHER: 'Позвонить',
}

/**
 * Отметить приём можно не раньше чем за 2 часа (контракт: иначе `409`). В этом окне кнопка
 * «Я выпила таблетки» уже есть — мама могла выпить таблетку с обедом чуть раньше.
 */
export const EARLY_MARK_MS = 2 * 60 * 60_000

type Pills =
  | { kind: 'due'; intakes: Intake[] }
  | { kind: 'soon'; intakes: Intake[] }
  | { kind: 'done'; intakes: Intake[]; at: string }
  | { kind: 'next'; intakes: Intake[] }
  | { kind: 'none' }

/**
 * Что сейчас с таблетками: время пришло → синяя «Я выпила таблетки», «сейчас»; до приёма меньше
 * 2 часов → та же кнопка, можно отметить заранее; только что отмечены → «Таблетки выпиты»;
 * дальше по расписанию → только строка «Дневные таблетки — в 13:00»; ничего — «нет».
 */
export function pillsNow(intakes: Intake[], now: number): Pills {
  const due = intakes.filter((intake) => intake.status === 'DUE')
  if (due.length > 0) return { kind: 'due', intakes: due }

  const next = intakes.find((intake) => intake.status === 'SCHEDULED')
  const atNext = next
    ? intakes.filter(
        (intake) => intake.status === 'SCHEDULED' && intake.scheduledAt === next.scheduledAt,
      )
    : []
  if (next && new Date(next.scheduledAt).getTime() - now <= EARLY_MARK_MS) {
    return { kind: 'soon', intakes: atNext }
  }

  const marked = intakes
    .filter((intake) => intake.status === 'TAKEN' && intake.markedAt)
    .sort((a, b) => (a.markedAt ?? '').localeCompare(b.markedAt ?? ''))
  const last = marked.at(-1)
  if (last?.markedAt && (!next || now - new Date(last.markedAt).getTime() < DONE_SHOWN_MS)) {
    const part = partOfDay(last.localTime)
    return {
      kind: 'done',
      intakes: marked.filter((intake) => partOfDay(intake.localTime) === part),
      at: last.markedAt,
    }
  }
  if (next) return { kind: 'next', intakes: atNext }
  return { kind: 'none' }
}

function adjective(intakes: Intake[]) {
  const part = partOfDay(intakes[0]?.localTime ?? '12:00')
  return PARTS.find((item) => item.key === part)?.adjective ?? 'Дневные'
}

/** «Дневные: Метформин, 1 таблетка» — что именно выпить; заранее — «Дневные, в 13:00: …» */
function whatToTake(intakes: Intake[], at?: string) {
  const names = intakes.map((intake) =>
    intakes.length === 1 && intake.amount
      ? `${intake.medicationName}, ${intake.amount}`
      : intake.medicationName,
  )
  return `${adjective(intakes)}${at ? `, в ${at}` : ''}: ${joinWords(names)}`
}

function greeting(hour: number) {
  if (hour >= 5 && hour < 12) return 'Доброе утро'
  if (hour >= 12 && hour < 17) return 'Добрый день'
  if (hour >= 17 && hour < 23) return 'Добрый вечер'
  return 'Доброй ночи'
}

/**
 * Экран подопечного (SENIOR-01, SENIOR-02): без меню и вложенных экранов. Слева часы, дата и
 * состояние словами — таблетки, кто сейчас рядом и кто придёт («В 15:00 придёт Олег»); справа —
 * четыре действия: «Я выпила таблетки» (с 2 часов до приёма), «Как я себя чувствую» (три лица →
 * дневник), «Позвонить <имя>» и «Нужна помощь». Экраны поверх закрываются одним нажатием.
 * Неактивная карточка выглядит иначе, чем кнопка.
 */
export function ElderScreen({ circle }: { circle: Circle }) {
  const me = useMe()
  const now = useNow(15_000)
  const intakes = useDayIntakes(circle.id)
  const members = useListCircleMembers(circle.id).data ?? []
  const contacts = useListCircleContacts(circle.id).data ?? []
  const store = useStoreIntake(circle.id)
  const [sos, setSos] = useState(false)
  const [fresh, setFresh] = useState(false)
  const [asking, setAsking] = useState(false)
  const [told, setTold] = useState<DiaryEntry>()

  // Кто рядом и кто придёт сегодня — из календаря (CAL-01, CAL-03)
  const today = todayIn(circle.timeZone)
  const events = useListEvents(circle.id, { from: today, to: today }).data
  const shifts = useListDutyShifts(circle.id, { from: today, to: today }).data
  // Последняя оценка самочувствия за сегодня — из дневника
  const diary = useListDiaryEntries(circle.id, { limit: 10 }).data
  const lastMood =
    told ??
    diary?.items.find(
      (entry) =>
        entry.kind === 'WELLBEING' &&
        entry.wellbeing !== undefined &&
        todayIn(circle.timeZone, new Date(entry.createdAt)) === today,
    )

  const pills = pillsNow(intakes.data ?? [], now)
  const timeZone = circle.timeZone
  const clock = formatTime(new Date(now).toISOString(), timeZone)
  const hour = Number(clock.slice(0, 2))
  const date = new Intl.DateTimeFormat('ru-RU', {
    timeZone,
    weekday: 'long',
    day: 'numeric',
    month: 'long',
  }).format(now)
  const took = pastTense(circle.careRecipientName, 'Я выпил таблетки', 'Я выпила таблетки')

  // Отметка самой подопечной: все ждущие приёмы этой части дня — одним нажатием
  const markAll = useMutation({
    mutationFn: (due: Intake[]) =>
      Promise.all(due.map((intake) => markIntake(circle.id, intake.id, { status: 'TAKEN' }))),
    onSuccess: (marked) => {
      setFresh(true)
      for (const intake of marked) store(intake)
    },
  })

  const nextAt = (list: Intake[]) => formatTime(list[0]?.scheduledAt ?? '', timeZone)
  const markProblem = markAll.isError ? readProblem(markAll.error) : undefined
  const markError =
    markProblem?.status === 409
      ? `Ещё рано — отметьте ближе к ${markAll.variables ? nextAt(markAll.variables) : 'времени приёма'}.`
      : markProblem && `${markProblem.message} Попробуйте ещё раз.`

  // Кому звонить: организатору, а если это вы сами или у него нет телефона — первому контакту
  const family = members.filter((member) => member.userId !== me.id && member.role !== 'RECIPIENT')
  const owner = family.find((member) => member.role === 'OWNER' && member.phone)
  const contact = contacts.find((item) => item.phone)
  const anyone = family.find((member) => member.phone)
  const person = owner ?? (contact ? undefined : anyone)
  const callTo = person
    ? {
        label: `Позвонить ${dative(firstName(person.name))}`,
        sub: person.name,
        phone: person.phone,
      }
    : contact
      ? { label: CALL_CONTACT[contact.kind], sub: contact.name, phone: contact.phone }
      : undefined

  return (
    <div className="cb-elder cb-elder-screen">
      <section className="cb-elder-status" aria-label="Сейчас">
        <time className="cb-elder-clock" dateTime={new Date(now).toISOString()}>
          {clock}
        </time>
        <div className="cb-elder-date">{date.charAt(0).toUpperCase() + date.slice(1)}</div>
        <div className="cb-elder-lines" aria-live="polite">
          <p>
            {greeting(hour)}, {circle.careRecipientName}.
          </p>
          {intakes.data && (
            <p>
              {pills.kind === 'due' && (
                <>
                  {adjective(pills.intakes)} таблетки — <Mark>сейчас</Mark>.
                </>
              )}
              {pills.kind === 'done' && `${adjective(pills.intakes)} таблетки выпиты.`}
              {(pills.kind === 'next' || pills.kind === 'soon') &&
                `${adjective(pills.intakes)} таблетки — в ${nextAt(pills.intakes)}.`}
              {pills.kind === 'none' && 'Сегодня таблеток по расписанию нет.'}
            </p>
          )}
          {events &&
            shifts &&
            presenceLines({
              shifts,
              events,
              now: new Date(now),
              calledAs: circle.careRecipientName,
              meId: me.id,
              toRecipient: true,
            }).map((line) => <p key={line}>{line}</p>)}
          {/* до приёма меньше 2 часов: подсказываем, что отметить можно уже сейчас */}
          {pills.kind === 'soon' && (
            <p className="text-(length:--elder-text-base) text-ink-2">
              Уже выпили? Нажмите «{took}» — можно и раньше.
            </p>
          )}
        </div>
      </section>

      <section className="cb-elder-actions" aria-label="Действия">
        {(pills.kind === 'due' || pills.kind === 'soon') && (
          <ElderAction
            tone={pills.kind === 'due' ? 'primary' : 'default'}
            icon={Medicine02Icon}
            label={took}
            sub={whatToTake(
              pills.intakes,
              pills.kind === 'soon' ? nextAt(pills.intakes) : undefined,
            )}
            aria-busy={markAll.isPending || undefined}
            onClick={() => !markAll.isPending && markAll.mutate(pills.intakes)}
          />
        )}
        {pills.kind === 'done' && (
          <ElderAction
            tone="done"
            icon={Tick02Icon}
            label="Таблетки выпиты"
            sub={
              <Stamp size="lg" fresh={fresh} meta={formatTime(pills.at, timeZone)}>
                Принято
              </Stamp>
            }
            aria-disabled="true"
          />
        )}
        {markError && (
          <p role="alert" className="text-(length:--elder-text-sm) font-semibold text-clay">
            {markError}
          </p>
        )}

        <ElderAction
          tone={lastMood ? 'done' : 'default'}
          icon={HappyIcon}
          label="Как я себя чувствую"
          sub={
            lastMood?.wellbeing !== undefined
              ? `Сегодня: ${moodWord(lastMood.wellbeing)}, в ${formatTime(lastMood.createdAt, timeZone)}`
              : 'Хорошо, так себе или плохо'
          }
          onClick={() => setAsking(true)}
        />
        {told?.wellbeing !== undefined && told.wellbeing <= 2 && (
          <p role="status" className="text-(length:--elder-text-sm) font-semibold">
            Семья увидит, что вам нехорошо. Если нужна помощь сейчас — нажмите «Нужна помощь».
          </p>
        )}

        {callTo ? (
          <ElderAction
            icon={CallIcon}
            label={callTo.label}
            sub={callTo.sub}
            href={`tel:${callTo.phone}`}
          />
        ) : (
          <ElderAction
            icon={CallIcon}
            label="Позвонить"
            sub="Телефон семьи не указан"
            aria-disabled="true"
          />
        )}

        <ElderAction
          tone="sos"
          icon={Alert02Icon}
          label="Нужна помощь"
          sub="Нажмите, потом держите"
          onClick={() => setSos(true)}
        />
      </section>

      {asking && (
        <ElderWellbeing
          circleId={circle.id}
          onDone={(entry) => {
            setTold(entry)
            setAsking(false)
          }}
          onClose={() => setAsking(false)}
        />
      )}

      {sos && (
        <ElderSos
          circleId={circle.id}
          family={family.map((member) => firstName(member.name))}
          onClose={() => setSos(false)}
        />
      )}
    </div>
  )
}
