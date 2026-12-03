import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { useNavigate } from '@tanstack/react-router'
import { useId, useState } from 'react'
import { Controller, useForm } from 'react-hook-form'
import { createDuty, deleteDuty, updateDuty, useListCircleMembers } from '@/api/generated'
import type { Circle, Duty } from '@/api/generated/model'
import { useMe } from '@/api/me'
import { readProblem } from '@/api/problem'
import { applyServerErrors } from '@/components/auth/server-errors'
import { Button } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { Dialog } from '@/components/feedback'
import { Input, NotebookField, NotebookForm } from '@/components/forms'
import { Delete02Icon } from '@/components/icons/bulk/delete-02'
import { SectionRule } from '@/components/navigation'
import { dative, firstName } from '@/lib/names'
import { type DutyValues, dutySchema, emptyDuty, fromDuty, toDutyRequest } from './schemas'
import { calendarRights, useRefreshCalendar } from './use-calendar'
import { WeekdayChoice } from './weekday-choice'

/**
 * Дежурство (CAL-03): кто и в какие часы с подопечным — по дням недели или один день.
 * Эскалация пропущенного приёма уходит дежурному на это время (MED-06), «Сегодня» пишет «С ней
 * Нина до 18:00». Семья назначает дежурства всем, сиделка — только себе; подопечный смотрит.
 */
export function DutyForm({ circle, duty, date }: { circle: Circle; duty?: Duty; date: string }) {
  const navigate = useNavigate()
  const formId = useId()
  const me = useMe()
  const refresh = useRefreshCalendar(circle.id)
  const rights = calendarRights(circle, me.id)
  const isNew = duty === undefined
  const canEdit = isNew ? rights.addDuties : rights.editDuty(duty.member.id)
  const members = (useListCircleMembers(circle.id).data ?? []).filter(
    (member) => member.role !== 'RECIPIENT' && (rights.dutyForOthers || member.userId === me.id),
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
  } = useForm<DutyValues>({
    resolver: zodResolver(dutySchema),
    mode: 'onTouched',
    defaultValues: duty ? fromDuty(duty) : emptyDuty(date, rights.dutyForOthers ? '' : me.id),
  })
  const weekly = watch('weekly')
  const memberId = watch('memberId')
  const memberName = members.find((member) => member.userId === memberId)?.name

  const back = () =>
    navigate({
      to: '/circles/$circleId/calendar',
      params: { circleId: circle.id },
      search: { view: 'duties' },
    })

  const save = useMutation({
    mutationFn: (values: DutyValues) => {
      const body = toDutyRequest(values)
      return duty ? updateDuty(circle.id, duty.id, body) : createDuty(circle.id, body)
    },
    onSuccess: (saved) => {
      refresh()
      if (isNew) back()
      else reset(fromDuty(saved))
    },
  })

  const remove = useMutation({
    mutationFn: () => deleteDuty(circle.id, duty?.id ?? ''),
    onSuccess: () => {
      refresh()
      back()
    },
  })

  const onSubmit = handleSubmit((values) =>
    save.mutate(values, {
      onError: (error) =>
        applyServerErrors(error, setError, [
          'memberId',
          'startDate',
          'endDate',
          'startTime',
          'endTime',
          'note',
        ]),
    }),
  )

  return (
    <div className="flex flex-1 flex-col">
      <PageHeader
        eyebrow={isNew ? 'Новое дежурство' : 'Дежурство'}
        title={memberName ? `Дежурит ${memberName}` : 'Кто дежурит'}
        onBack={back}
      />

      <NotebookForm as="form" id={formId} onSubmit={onSubmit} noValidate>
        <NotebookField
          id={`${formId}-member`}
          label="Кто дежурит"
          hint={rights.dutyForOthers ? undefined : 'сиделка — только себе'}
          error={errors.memberId?.message}
        >
          <select
            id={`${formId}-member`}
            className="cb-nb__input"
            disabled={!canEdit || !rights.dutyForOthers}
            {...register('memberId')}
          >
            {rights.dutyForOthers && <option value="">Выберите участника</option>}
            {members.map((member) => (
              <option key={member.userId} value={member.userId}>
                {member.userId === me.id ? `${member.name} (вы)` : member.name}
              </option>
            ))}
          </select>
        </NotebookField>
        <NotebookField
          label="Заметка"
          hint="увидят все в круге"
          placeholder="Ключи у соседки"
          autoComplete="off"
          readOnly={!canEdit}
          error={errors.note?.message}
          {...register('note')}
        />
      </NotebookForm>

      <SectionRule label="Когда" />
      <div className="flex flex-col gap-5 px-(--gutter) pt-2 pb-6">
        <fieldset className="flex flex-col gap-2.5" disabled={!canEdit}>
          <legend className="cb-field__label mb-2.5">Как часто</legend>
          <Controller
            control={control}
            name="weekly"
            render={({ field }) => (
              <div className="cb-choice" role="radiogroup">
                <label className="cb-choice__item">
                  <input
                    type="radio"
                    name={field.name}
                    checked={field.value}
                    onChange={() => field.onChange(true)}
                  />
                  По дням недели
                </label>
                <label className="cb-choice__item">
                  <input
                    type="radio"
                    name={field.name}
                    checked={!field.value}
                    onChange={() => field.onChange(false)}
                  />
                  Один день
                </label>
              </div>
            )}
          />
          {weekly && (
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
        </fieldset>

        <fieldset className="flex flex-col gap-2.5" disabled={!canEdit}>
          <legend className="sr-only">Даты и часы</legend>
          <p className="text-sm text-ink-2">По часам подопечного: {circle.timeZone}</p>
          <div className="flex flex-wrap gap-3">
            <Input
              type="date"
              label={weekly ? 'С какого дня' : 'День'}
              className="w-48"
              error={errors.startDate?.message}
              {...register('startDate')}
            />
            {weekly && (
              <Input
                type="date"
                label="По какой день"
                hint="пусто — без конца"
                className="w-48"
                error={errors.endDate?.message}
                {...register('endDate')}
              />
            )}
          </div>
          <div className="flex flex-wrap gap-3">
            <Input
              type="time"
              label="С"
              className="w-36"
              error={errors.startTime?.message}
              {...register('startTime')}
            />
            <Input
              type="time"
              label="До"
              className="w-36"
              error={errors.endTime?.message}
              {...register('endTime')}
            />
          </div>
          <p className="text-sm text-ink-2">
            {memberName
              ? `Если в эти часы приём не отметят, напишем ${dative(firstName(memberName))}, а не организатору.`
              : 'Если в эти часы приём не отметят, напишем дежурному, а не организатору.'}
          </p>
        </fieldset>

        {!isNew && canEdit && (
          <div className="flex flex-col items-start gap-1 border-t border-rule pt-4">
            <Button variant="danger" icon={Delete02Icon} onClick={() => setConfirmDelete(true)}>
              Удалить дежурство
            </Button>
          </div>
        )}
        {!canEdit && (
          <p className="text-sm text-ink-2">
            {circle.role === 'RECIPIENT'
              ? 'Дежурства назначает семья.'
              : 'Дежурства других участников назначают организатор и родственники.'}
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
            {isNew ? 'Добавить дежурство' : 'Сохранить'}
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
        title="Удалить дежурство?"
        text="Эскалация в эти часы снова пойдёт организатору."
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
