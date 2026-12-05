import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from '@tanstack/react-router'
import { useId, useState } from 'react'
import { Controller, useForm } from 'react-hook-form'
import {
  createEvent,
  deleteEvent,
  getGetEventQueryKey,
  updateEvent,
  useListCircleMembers,
} from '@/api/generated'
import type { Circle, Event } from '@/api/generated/model'
import { useMe } from '@/api/me'
import { readProblem } from '@/api/problem'
import { applyServerErrors } from '@/components/auth/server-errors'
import { Button } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { Dialog } from '@/components/feedback'
import { Input, NotebookField, NotebookForm } from '@/components/forms'
import { Delete02Icon } from '@/components/icons/bulk/delete-02'
import { SectionRule } from '@/components/navigation'
import { lowerFirst } from '@/lib/names'
import { describeRecurrence, KIND_LABELS } from './labels'
import {
  type EventValues,
  emptyEvent,
  eventSchema,
  fromEvent,
  type RepeatKind,
  toEventRequest,
} from './schemas'
import { calendarRights, useRefreshCalendar } from './use-calendar'
import { WeekdayChoice } from './weekday-choice'

const REPEATS: { value: RepeatKind; label: string }[] = [
  { value: 'none', label: 'Один раз' },
  { value: 'weekly', label: 'По дням недели' },
  { value: 'everyN', label: 'Каждые N дней' },
]

/** Что вписать в название — подсказка под видом события */
const TITLE_HINTS: Record<
  EventValues['kind'],
  { hint: string; placeholder: string; note: string }
> = {
  VISIT: { hint: 'кто придёт', placeholder: 'Олег', note: 'Привезёт продукты' },
  DOCTOR_APPOINTMENT: {
    hint: 'к какому врачу',
    placeholder: 'Приём у кардиолога',
    note: 'Взять выписку и последние анализы',
  },
  DOCTOR_HOME_VISIT: {
    hint: 'какой врач',
    placeholder: 'Терапевт на дом',
    note: 'Подготовить список лекарств',
  },
  EXAMINATION: { hint: 'что за обследование', placeholder: 'Анализ крови', note: 'Натощак' },
}

/**
 * Событие календаря (CAL-01, CAL-02): визит, приём у врача, врач на дом, обследование; время в
 * поясе подопечного, кто участвует, повторение «по дням недели» или «каждые N дней».
 * Участникам придут напоминания за сутки и за 2 часа (CAL-06). Без права правки — то же только
 * для чтения: семья меняет любое событие, сиделка — своё, подопечный только смотрит.
 */
export function EventForm({
  circle,
  event,
  date,
}: {
  circle: Circle
  event?: Event
  /** День нового события — с какого дня открыли форму */
  date: string
}) {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const formId = useId()
  const me = useMe()
  const refresh = useRefreshCalendar(circle.id)
  const rights = calendarRights(circle, me.id)
  const isNew = event === undefined
  const canEdit = isNew ? rights.addEvents : rights.editEvent(event.createdBy.id)
  const members = (useListCircleMembers(circle.id).data ?? []).filter(
    (member) => member.role !== 'RECIPIENT',
  )
  const [confirmDelete, setConfirmDelete] = useState(false)

  const {
    register,
    control,
    handleSubmit,
    watch,
    setError,
    reset,
    formState: { errors, isDirty },
  } = useForm<EventValues>({
    resolver: zodResolver(eventSchema),
    mode: 'onTouched',
    defaultValues: event ? fromEvent(event) : emptyEvent(date, me.id),
  })
  const kind = watch('kind')
  const repeat = watch('repeat')
  const title = watch('title').trim()

  const back = () =>
    navigate({
      to: '/circles/$circleId/calendar',
      params: { circleId: circle.id },
      search: { date: watch('date') || date },
    })

  const save = useMutation({
    mutationFn: (values: EventValues) => {
      const body = toEventRequest(values)
      return event ? updateEvent(circle.id, event.id, body) : createEvent(circle.id, body)
    },
    onSuccess: (saved) => {
      queryClient.setQueryData(getGetEventQueryKey(circle.id, saved.id), saved)
      refresh()
      if (isNew) back()
      else reset(fromEvent(saved))
    },
  })

  const remove = useMutation({
    mutationFn: () => deleteEvent(circle.id, event?.id ?? ''),
    onSuccess: () => {
      refresh()
      back()
    },
  })

  const onSubmit = handleSubmit((values) =>
    save.mutate(values, {
      onError: (error) =>
        applyServerErrors(error, setError, [
          'title',
          'date',
          'startTime',
          'endTime',
          'location',
          'note',
        ]),
    }),
  )

  return (
    <div className="flex flex-1 flex-col">
      <PageHeader
        eyebrow={isNew ? 'Новое событие' : KIND_LABELS[event.kind]}
        title={title || (isNew ? 'Добавить событие' : event.title)}
        onBack={back}
      />

      <SectionRule label="Что" />
      <fieldset className="flex flex-col gap-2.5 px-(--gutter) pt-2 pb-4" disabled={!canEdit}>
        <legend className="sr-only">Что за событие</legend>
        <div className="cb-choice" role="radiogroup" aria-label="Что за событие">
          {Object.entries(KIND_LABELS).map(([value, label]) => (
            <label key={value} className="cb-choice__item">
              <input type="radio" value={value} {...register('kind')} />
              {label}
            </label>
          ))}
        </div>
      </fieldset>
      <NotebookForm as="form" id={formId} onSubmit={onSubmit} noValidate>
        <NotebookField
          label="Название"
          hint={TITLE_HINTS[kind].hint}
          placeholder={TITLE_HINTS[kind].placeholder}
          autoComplete="off"
          readOnly={!canEdit}
          error={errors.title?.message}
          {...register('title')}
        />
        <NotebookField
          label="Где"
          hint={kind === 'VISIT' || kind === 'DOCTOR_HOME_VISIT' ? 'можно не писать' : undefined}
          placeholder={kind === 'VISIT' ? 'Дома' : 'Поликлиника № 12, каб. 305'}
          autoComplete="off"
          readOnly={!canEdit}
          error={errors.location?.message}
          {...register('location')}
        />
        <NotebookField
          label="Заметка"
          hint="увидят все в круге"
          placeholder={TITLE_HINTS[kind].note}
          autoComplete="off"
          wide
          readOnly={!canEdit}
          error={errors.note?.message}
          {...register('note')}
        />
      </NotebookForm>

      <SectionRule label="Когда" />
      <div className="flex flex-col gap-5 px-(--gutter) pt-2 pb-6">
        <fieldset className="flex flex-col gap-2.5" disabled={!canEdit}>
          <legend className="sr-only">Дата и время</legend>
          <p className="text-sm text-ink-2">По часам подопечного: {circle.timeZone}</p>
          <div className="flex flex-wrap gap-3">
            <Input
              type="date"
              label={repeat === 'none' ? 'День' : 'С какого дня'}
              className="w-48"
              error={errors.date?.message}
              {...register('date')}
            />
            <Input
              type="time"
              label="Начало"
              className="w-36"
              error={errors.startTime?.message}
              {...register('startTime')}
            />
            <Input
              type="time"
              label="Конец"
              hint="можно не указывать"
              className="w-36"
              error={errors.endTime?.message}
              {...register('endTime')}
            />
          </div>
        </fieldset>

        <fieldset className="flex flex-col gap-2.5" disabled={!canEdit}>
          <legend className="cb-field__label mb-2.5">Повторять</legend>
          <div className="cb-choice" role="radiogroup">
            {REPEATS.map((option) => (
              <label key={option.value} className="cb-choice__item">
                <input type="radio" value={option.value} {...register('repeat')} />
                {option.label}
              </label>
            ))}
          </div>
          {repeat === 'weekly' && (
            <>
              <Controller
                control={control}
                name="daysOfWeek"
                render={({ field }) => (
                  <WeekdayChoice
                    value={field.value}
                    onChange={field.onChange}
                    disabled={!canEdit}
                  />
                )}
              />
              {errors.daysOfWeek && (
                <p role="alert" className="text-sm font-semibold text-clay">
                  Выберите хотя бы один день
                </p>
              )}
            </>
          )}
          {repeat === 'everyN' && (
            <Input
              type="number"
              label="Через сколько дней"
              hint="2 — через день"
              min={1}
              max={30}
              className="w-48"
              error={errors.intervalDays?.message}
              {...register('intervalDays', { valueAsNumber: true })}
            />
          )}
          {repeat !== 'none' && (
            <Input
              type="date"
              label="До какого дня"
              hint="пусто — без конца"
              className="w-48"
              error={errors.until?.message}
              {...register('until')}
            />
          )}
          {!isNew && event.recurrence && (
            <p className="text-sm text-ink-2">
              Сейчас: {lowerFirst(describeRecurrence(event.recurrence) ?? '')}. Правка меняет всю
              серию, прошедшие дни остаются как были.
            </p>
          )}
        </fieldset>
      </div>

      <SectionRule label="Кто участвует" />
      <div className="flex flex-col gap-2.5 px-(--gutter) pt-2 pb-6">
        <Controller
          control={control}
          name="participantIds"
          render={({ field }) => (
            <fieldset className="cb-choice" disabled={!canEdit}>
              <legend className="sr-only">Кто участвует</legend>
              {members.map((member) => (
                <label key={member.userId} className="cb-choice__item">
                  <input
                    type="checkbox"
                    checked={field.value.includes(member.userId)}
                    onChange={(change) =>
                      field.onChange(
                        change.target.checked
                          ? [...field.value, member.userId]
                          : field.value.filter((id) => id !== member.userId),
                      )
                    }
                  />
                  {member.userId === me.id ? 'Вы' : member.name}
                </label>
              ))}
            </fieldset>
          )}
        />
        <p className="text-sm text-ink-2">
          Участникам напомним за сутки и за 2 часа — в приложении и в Telegram.
        </p>

        {!isNew && canEdit && (
          <div className="mt-4 flex flex-col items-start gap-1 border-t border-rule pt-4">
            <Button variant="danger" icon={Delete02Icon} onClick={() => setConfirmDelete(true)}>
              Удалить событие
            </Button>
            {event.recurrence && (
              <p className="text-sm text-ink-2">Удалятся все повторения этого события.</p>
            )}
          </div>
        )}
        {!canEdit && (
          <p className="text-sm text-ink-2">
            {circle.role === 'RECIPIENT'
              ? 'События добавляет семья.'
              : 'Менять это событие может семья или тот, кто его добавил.'}
          </p>
        )}
      </div>

      {canEdit && (
        <div className="sticky bottom-0 z-2 mt-auto flex flex-wrap items-center gap-3 border-t border-rule-strong bg-sheet px-(--gutter) py-3.5">
          <Button
            type="submit"
            form={formId}
            loading={save.isPending}
            disabled={!isNew && !isDirty}
          >
            {isNew ? 'Добавить событие' : 'Сохранить'}
          </Button>
          <Button variant="quiet" onClick={back}>
            Отмена
          </Button>
          {(errors.root?.server || save.isError) && (
            <p role="alert" className="text-sm font-semibold text-clay">
              {errors.root?.server?.message ?? readProblem(save.error).message}
            </p>
          )}
        </div>
      )}

      <Dialog
        open={confirmDelete}
        onClose={() => setConfirmDelete(false)}
        title={`Удалить «${event?.title ?? 'событие'}»?`}
        text={
          event?.recurrence
            ? 'Пропадут все повторения и напоминания о них.'
            : 'Напоминаний о нём больше не будет.'
        }
        actions={
          <>
            <Button
              variant="danger"
              block
              loading={remove.isPending}
              onClick={() => remove.mutate()}
            >
              Да, удалить
            </Button>
            <Button variant="secondary" block onClick={() => setConfirmDelete(false)}>
              Нет, оставить
            </Button>
            {remove.isError && (
              <p role="alert" className="text-sm font-semibold text-clay">
                {readProblem(remove.error).message}
              </p>
            )}
          </>
        }
      />
    </div>
  )
}
