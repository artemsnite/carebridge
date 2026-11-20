import { useQueryClient } from '@tanstack/react-query'
import { getListIntakesQueryKey, useListIntakes } from '@/api/generated'
import type { Circle, CircleMember, EscalationStep, Intake, UserRef } from '@/api/generated/model'
import type { DoseRowProps, DoseStatus, EscalationTrailItem } from '@/components/record/dose-row'
import { dative, firstName, lowerFirst, pastTense } from '@/lib/names'
import { describeDose, joinWords } from './labels'

/** «Сегодня» и «Лекарства» опрашивают приёмы раз в 30 с (ADR-005, описание listIntakes) */
export const INTAKES_POLL_MS = 30_000

/**
 * Приёмы круга за сегодня в поясе подопечного. Один ключ на всё приложение: экран «Сегодня»,
 * «Лекарства» и счётчик у вкладки читают один и тот же кеш и один опрос.
 */
export function useDayIntakes(circleId: string | undefined) {
  return useListIntakes(circleId ?? '', undefined, {
    query: { enabled: Boolean(circleId), refetchInterval: INTAKES_POLL_MS },
  })
}

/** Сколько приёмов ждёт отметки — для счётчика у «Лекарств» (MED-04) */
export function useWaitingCount(circleId: string | undefined) {
  const intakes = useDayIntakes(circleId).data ?? []
  return intakes.filter((intake) => intake.status === 'DUE').length
}

/** Обновить приём в кеше сразу после отметки, не дожидаясь опроса */
export function useStoreIntake(circleId: string) {
  const queryClient = useQueryClient()
  return (intake: Intake) => {
    const key = getListIntakesQueryKey(circleId)
    queryClient.setQueryData<Intake[]>(key, (list) =>
      list?.some((item) => item.id === intake.id)
        ? list.map((item) => (item.id === intake.id ? intake : item))
        : [...(list ?? []), intake],
    )
    queryClient.invalidateQueries({ queryKey: key })
  }
}

export type PartOfDay = 'утро' | 'день' | 'вечер' | 'ночь'

/** Часть дня по часам подопечного: так семья и говорит — «утренние», «дневные» */
export function partOfDay(localTime: string): PartOfDay {
  const hour = Number(localTime.slice(0, 2))
  if (hour >= 5 && hour < 12) return 'утро'
  if (hour >= 12 && hour < 17) return 'день'
  if (hour >= 17 && hour < 23) return 'вечер'
  return 'ночь'
}

export const PARTS: { key: PartOfDay; label: string; adjective: string }[] = [
  { key: 'утро', label: 'Утро', adjective: 'Утренние' },
  { key: 'день', label: 'День', adjective: 'Дневные' },
  { key: 'вечер', label: 'Вечер', adjective: 'Вечерние' },
  { key: 'ночь', label: 'Ночь', adjective: 'Ночные' },
]

/** «13:05» в поясе того, кто смотрит (MED-03): родственник в другом городе видит своё время */
export function formatTime(iso: string, timeZone: string) {
  return new Intl.DateTimeFormat('ru-RU', {
    timeZone,
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  }).format(new Date(iso))
}

/** Всё, что нужно, чтобы назвать людей в строке: кто смотрит, участники, как зовут подопечного */
export interface People {
  circle: Circle
  members: CircleMember[]
  meId: string
  /** Пояс того, кто смотрит */
  timeZone: string
}

/** Кто отметил — коротко, как в печати: «мама», «вы», «Нина» */
export function whoMarked(ref: UserRef | undefined, people: People) {
  if (!ref) return undefined
  if (ref.id === people.meId) return 'вы'
  const member = people.members.find((item) => item.userId === ref.id)
  if (member?.role === 'RECIPIENT') return lowerFirst(people.circle.name)
  return firstName(ref.name)
}

/** Кому — в дательном: «маме», «вам», «Олегу», «вам и Олегу»; больше трёх — «всему кругу» */
export function toWhom(recipients: UserRef[], people: People) {
  if (recipients.length > 3) return 'всему кругу'
  // порядок как в речи: «маме и вам», «вам и Олегу»
  const rank = (ref: UserRef) => {
    if (people.members.find((item) => item.userId === ref.id)?.role === 'RECIPIENT') return 0
    return ref.id === people.meId ? 1 : 2
  }
  const names = [...recipients]
    .sort((a, b) => rank(a) - rank(b))
    .map((ref) => {
      if (ref.id === people.meId) return 'вам'
      if (rank(ref) === 0) return dative(lowerFirst(people.circle.name))
      return dative(firstName(ref.name))
    })
  return joinWords(names)
}

/**
 * Цепочка эскалации словами (MED-06): «13:00 напомнили маме · 13:30 написали вам ·
 * далее: напишем Олегу». Показываем сделанное и один следующий шаг. Звонков в P0 нет —
 * «напишем», а не «позвоним» (решение спринта 4).
 */
export function describeEscalation(steps: EscalationStep[], people: People): EscalationTrailItem[] {
  const sorted = [...steps].sort((a, b) => a.wave - b.wave)
  const next = sorted.find((step) => !step.done)
  return sorted
    .filter((step) => step.done || step === next)
    .filter((step) => step.recipients.length > 0)
    .map((step) => {
      const whom = toWhom(step.recipients, people)
      const verb =
        step.wave === 0
          ? step.done
            ? 'напомнили'
            : 'напомним'
          : step.done
            ? 'написали'
            : 'напишем'
      return {
        time: formatTime(step.at, people.timeZone),
        label: `${verb} ${whom}`,
        done: step.done,
      }
    })
}

const STATUS: Record<Intake['status'], DoseStatus> = {
  SCHEDULED: 'later',
  DUE: 'late',
  TAKEN: 'taken',
  SKIPPED: 'skipped',
}

/** Подпись кнопки отметки за подопечного: «Мама приняла», «Папа принял» */
export function confirmLabel(circle: Circle) {
  if (circle.role === 'RECIPIENT') return 'Я приняла'
  return `${circle.name} ${pastTense(circle.name, 'принял', 'приняла')}`
}

/** Приём → строка DoseRow: время в поясе смотрящего, а если он другой — и время подопечного */
export function toDoseRow(intake: Intake, people: People): DoseRowProps {
  const time = formatTime(intake.scheduledAt, people.timeZone)
  const otherZone = people.timeZone !== people.circle.timeZone && time !== intake.localTime
  return {
    id: `intake-${intake.id}`,
    time,
    // в другом поясе под своим временем — время подопечного: «у них 13:00»
    when: otherZone ? `у них ${intake.localTime}` : partOfDay(intake.localTime),
    name: intake.medicationName,
    meta: describeDose(intake),
    note: intake.note,
    status: STATUS[intake.status],
    takenBy: whoMarked(intake.markedBy, people),
    takenAt: intake.markedAt ? formatTime(intake.markedAt, people.timeZone) : undefined,
    escalation: describeEscalation(intake.escalation, people),
    confirmLabel: confirmLabel(people.circle),
  }
}
