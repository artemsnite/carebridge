import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from '@tanstack/react-router'
import { useEffect, useId, useState } from 'react'
import { Controller, useFieldArray, useForm } from 'react-hook-form'
import {
  createMedication,
  deleteMedication,
  getGetMedicationQueryKey,
  getListIntakesQueryKey,
  getListMedicationsQueryKey,
  updateMedication,
  uploadMedicationPhoto,
  useDeleteMedicationPhoto,
  useUploadMedicationPhoto,
} from '@/api/generated'
import type { Circle, Medication } from '@/api/generated/model'
import { readProblem } from '@/api/problem'
import { applyServerErrors } from '@/components/auth/server-errors'
import { Button, IconButton } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { Dialog } from '@/components/feedback'
import { Input, NotebookField, NotebookForm } from '@/components/forms'
import { Delete02Icon } from '@/components/icons/bulk/delete-02'
import { PlusSignIcon } from '@/components/icons/bulk/plus-sign'
import { SectionRule } from '@/components/navigation'
import { lowerFirst } from '@/lib/names'
import { cn } from '@/lib/utils'
import { FORM_LABELS, MEAL_LABELS, todayIn, WEEKDAYS } from './labels'
import { PackagePhoto } from './package-photo'
import {
  emptyMedication,
  fromMedication,
  type MedicationValues,
  medicationSchema,
  type ScheduleKind,
  toMedicationRequest,
} from './schemas'

const KINDS: { value: ScheduleKind; label: string }[] = [
  { value: 'daily', label: 'Каждый день' },
  { value: 'weekdays', label: 'По дням недели' },
  { value: 'asNeeded', label: 'По необходимости' },
]

/**
 * Препарат и его расписание (MED-01–03): название, форма, дозировка, указания, фото упаковки;
 * время приёма, дни недели, курс с датами или «по необходимости». Время — в поясе подопечного.
 * `medication` не передан — новый препарат. Без права правки (сиделка, подопечный) — то же
 * самое только для чтения: ни «Сохранить», ни удаления, ни загрузки фото.
 */
export function MedicationForm({
  circle,
  medication,
  onDone,
  eyebrow,
}: {
  circle: Circle
  medication?: Medication
  /** Куда после «Добавить» и «Отмена»; по умолчанию — к «Лекарствам». Мастер круга (ONB-01) остаётся на своём шаге */
  onDone?: () => void
  eyebrow?: string
}) {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const formId = useId()
  const isNew = medication === undefined
  const canEdit = circle.role === 'OWNER' || circle.role === 'RELATIVE'
  const calledAs = lowerFirst(circle.name)
  const [confirmDelete, setConfirmDelete] = useState(false)
  // Фото к новому препарату: загрузим сразу после создания — у файла ещё нет препарата
  const [pendingPhoto, setPendingPhoto] = useState<{ file: File; url: string }>()
  useEffect(() => () => pendingPhoto && URL.revokeObjectURL(pendingPhoto.url), [pendingPhoto])

  const {
    register,
    control,
    handleSubmit,
    watch,
    setError,
    reset,
    formState: { errors, isDirty },
  } = useForm<MedicationValues>({
    resolver: zodResolver(medicationSchema),
    mode: 'onTouched',
    defaultValues: medication
      ? fromMedication(medication)
      : emptyMedication(todayIn(circle.timeZone)),
  })
  const times = useFieldArray({ control, name: 'times' })
  const kind = watch('kind')
  const course = watch('course')
  const name = watch('name').trim()

  const back = () =>
    onDone ? onDone() : navigate({ to: '/circles/$circleId/meds', params: { circleId: circle.id } })
  // сервер сразу пересоздаёт приёмы по новому расписанию — «Сегодня» и счётчик тоже перечитываем
  const refreshList = () => {
    queryClient.invalidateQueries({ queryKey: getListMedicationsQueryKey(circle.id) })
    queryClient.invalidateQueries({ queryKey: getListIntakesQueryKey(circle.id) })
  }

  const save = useMutation({
    mutationFn: async (values: MedicationValues) => {
      const body = toMedicationRequest(values)
      if (medication) return updateMedication(circle.id, medication.id, body)
      const created = await createMedication(circle.id, body)
      if (!pendingPhoto) return created
      try {
        return await uploadMedicationPhoto(circle.id, created.id, { file: pendingPhoto.file })
      } catch {
        // Препарат уже есть — фото можно загрузить ещё раз на его странице
        return created
      }
    },
    onSuccess: (saved) => {
      queryClient.setQueryData(getGetMedicationQueryKey(circle.id, saved.id), saved)
      refreshList()
      if (isNew) {
        back()
      } else {
        reset(fromMedication(saved))
      }
    },
  })

  const remove = useMutation({
    mutationFn: () => deleteMedication(circle.id, medication?.id ?? ''),
    onSuccess: () => {
      refreshList()
      back()
    },
  })

  const onSubmit = handleSubmit((values) =>
    save.mutate(values, {
      onError: (error) =>
        applyServerErrors(error, setError, ['name', 'form', 'dosage', 'amount', 'note']),
    }),
  )

  return (
    <div className="flex flex-1 flex-col">
      <PageHeader
        eyebrow={eyebrow ?? (isNew ? 'Новое лекарство' : 'Лекарства')}
        title={isNew ? name || 'Добавить лекарство' : medication.name}
        onBack={back}
      />

      <SectionRule label="Препарат" />
      {medication ? (
        <MedicationPhoto circle={circle} medication={medication} readOnly={!canEdit} />
      ) : (
        <PackagePhoto
          name={name || 'лекарство'}
          photoUrl={pendingPhoto?.url}
          hint={`Фото упаковки видят все в круге — так ${calledAs} и сиделка её узнают.`}
          onUpload={(file) => setPendingPhoto({ file, url: URL.createObjectURL(file) })}
          onRemove={() => setPendingPhoto(undefined)}
        />
      )}
      <NotebookForm as="form" id={formId} onSubmit={onSubmit} noValidate>
        <NotebookField
          label="Название"
          placeholder="Метформин"
          autoComplete="off"
          readOnly={!canEdit}
          error={errors.name?.message}
          {...register('name')}
        />
        <NotebookField id={`${formId}-form`} label="Форма">
          <select
            id={`${formId}-form`}
            className="cb-nb__input"
            disabled={!canEdit}
            {...register('form')}
          >
            {Object.entries(FORM_LABELS).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
        </NotebookField>
        <NotebookField
          label="Дозировка"
          hint="как на упаковке"
          placeholder="500 мг"
          autoComplete="off"
          readOnly={!canEdit}
          error={errors.dosage?.message}
          {...register('dosage')}
        />
        <NotebookField
          label="Сколько за раз"
          placeholder="1 таблетка"
          autoComplete="off"
          readOnly={!canEdit}
          error={errors.amount?.message}
          {...register('amount')}
        />
        <NotebookField id={`${formId}-meal`} label="Еда">
          <select
            id={`${formId}-meal`}
            className="cb-nb__input"
            disabled={!canEdit}
            {...register('mealRelation')}
          >
            {Object.entries(MEAL_LABELS).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
        </NotebookField>
        <NotebookField
          label="Указания"
          hint="увидят при приёме"
          placeholder="Запивать водой, не чаем"
          autoComplete="off"
          wide
          readOnly={!canEdit}
          error={errors.note?.message}
          {...register('note')}
        />
      </NotebookForm>

      <SectionRule label="Расписание" />
      <div className="flex flex-col gap-5 px-(--gutter) pt-2 pb-6">
        <fieldset className="flex flex-col gap-2.5" disabled={!canEdit}>
          <legend className="cb-field__label mb-2.5">Как принимать</legend>
          <div className="cb-choice" role="radiogroup">
            {KINDS.map((option) => (
              <label key={option.value} className="cb-choice__item">
                <input type="radio" value={option.value} {...register('kind')} />
                {option.label}
              </label>
            ))}
          </div>
          {kind === 'asNeeded' && (
            <p className="text-sm text-ink-2">
              Напоминаний не будет. Приём записывают на экране «Лекарства», когда он был.
            </p>
          )}
        </fieldset>

        {kind === 'weekdays' && (
          <fieldset className="flex flex-col gap-2.5" disabled={!canEdit}>
            <legend className="cb-field__label mb-2.5">Дни недели</legend>
            <Controller
              control={control}
              name="daysOfWeek"
              render={({ field }) => (
                <div className="cb-choice">
                  {WEEKDAYS.map((day) => (
                    <label key={day.value} className="cb-choice__item" title={day.name}>
                      <input
                        type="checkbox"
                        aria-label={day.name}
                        checked={field.value.includes(day.value)}
                        onChange={(event) =>
                          field.onChange(
                            event.target.checked
                              ? [...field.value, day.value]
                              : field.value.filter((value) => value !== day.value),
                          )
                        }
                      />
                      {day.short}
                    </label>
                  ))}
                </div>
              )}
            />
            {errors.daysOfWeek && (
              <p role="alert" className="text-sm font-semibold text-clay">
                Выберите хотя бы один день
              </p>
            )}
          </fieldset>
        )}

        {kind !== 'asNeeded' && (
          <fieldset className="flex flex-col gap-2.5" disabled={!canEdit}>
            <legend className="cb-field__label mb-2.5">Время приёма</legend>
            <p className="-mt-1 text-sm text-ink-2">По часам подопечного: {circle.timeZone}</p>
            <div className="flex flex-wrap gap-3">
              {times.fields.map((field, index) => (
                <div key={field.id} className="flex items-end gap-1">
                  <Input
                    type="time"
                    aria-label={`Время приёма ${index + 1}`}
                    className="w-36"
                    error={errors.times?.[index]?.value?.message}
                    {...register(`times.${index}.value`)}
                  />
                  {canEdit && times.fields.length > 1 && (
                    <IconButton
                      icon={Delete02Icon}
                      label={`Убрать время ${index + 1}`}
                      className={cn(errors.times?.[index] && 'mb-7')}
                      onClick={() => times.remove(index)}
                    />
                  )}
                </div>
              ))}
            </div>
            {canEdit && times.fields.length < 12 && (
              <div>
                <Button
                  variant="quiet"
                  size="sm"
                  icon={PlusSignIcon}
                  onClick={() => times.append({ value: '' }, { shouldFocus: true })}
                >
                  Добавить время
                </Button>
              </div>
            )}
            {errors.times?.root?.message || errors.times?.message ? (
              <p role="alert" className="text-sm font-semibold text-clay">
                Добавьте хотя бы одно время приёма
              </p>
            ) : null}
          </fieldset>
        )}

        <fieldset className="flex flex-col gap-2.5" disabled={!canEdit}>
          <legend className="cb-field__label mb-2.5">Сколько принимать</legend>
          <Controller
            control={control}
            name="course"
            render={({ field }) => (
              <div className="cb-choice" role="radiogroup">
                <label className="cb-choice__item">
                  <input
                    type="radio"
                    name={field.name}
                    checked={!field.value}
                    onChange={() => field.onChange(false)}
                  />
                  Постоянно
                </label>
                <label className="cb-choice__item">
                  <input
                    type="radio"
                    name={field.name}
                    checked={field.value}
                    onChange={() => field.onChange(true)}
                  />
                  Курсом до даты
                </label>
              </div>
            )}
          />
          <div className="flex flex-wrap gap-3">
            <Input
              type="date"
              label="Начало"
              className="w-48"
              error={errors.startDate?.message}
              {...register('startDate')}
            />
            {course && (
              <Input
                type="date"
                label="Последний день"
                className="w-48"
                error={errors.endDate?.message}
                {...register('endDate')}
              />
            )}
          </div>
        </fieldset>

        {!isNew && canEdit && (
          <div className="flex flex-col items-start gap-1 border-t border-rule pt-4">
            <Button variant="danger" icon={Delete02Icon} onClick={() => setConfirmDelete(true)}>
              Отменить препарат
            </Button>
            <p className="text-sm text-ink-2">
              Пропадёт из расписания и напоминаний. Прошлые отметки останутся в истории.
            </p>
          </div>
        )}
        {!canEdit && (
          <p className="text-sm text-ink-2">
            Лекарства и расписание меняют организатор и родственники.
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
            {isNew ? 'Добавить лекарство' : 'Сохранить'}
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
        title={`Отменить ${medication?.name ?? 'препарат'}?`}
        text="Напоминаний больше не будет. Прошлые отметки останутся в истории."
        actions={
          <>
            <Button
              variant="danger"
              block
              loading={remove.isPending}
              onClick={() => remove.mutate()}
            >
              Да, отменить препарат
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

/** Фото упаковки у сохранённого препарата: загружается сразу, без «Сохранить» — как фото подопечного */
function MedicationPhoto({
  circle,
  medication,
  readOnly,
}: {
  circle: Circle
  medication: Medication
  readOnly: boolean
}) {
  const queryClient = useQueryClient()
  const key = getGetMedicationQueryKey(circle.id, medication.id)
  const refresh = () =>
    queryClient.invalidateQueries({ queryKey: getListMedicationsQueryKey(circle.id) })
  const upload = useUploadMedicationPhoto({
    mutation: {
      onSuccess: (updated) => {
        queryClient.setQueryData(key, updated)
        refresh()
      },
    },
  })
  const remove = useDeleteMedicationPhoto({
    mutation: {
      onSuccess: () => {
        queryClient.setQueryData<Medication>(key, (current) =>
          current ? { ...current, photoUrl: undefined } : current,
        )
        refresh()
      },
    },
  })
  const failed = upload.error ?? remove.error

  return (
    <PackagePhoto
      name={medication.name}
      photoUrl={medication.photoUrl}
      hint={`Фото упаковки видят все в круге — так ${lowerFirst(circle.name)} и сиделка её узнают.`}
      readOnly={readOnly}
      uploading={upload.isPending}
      removing={remove.isPending}
      error={failed ? readProblem(failed).message : undefined}
      onUpload={(file) =>
        upload.mutate({ circleId: circle.id, medicationId: medication.id, data: { file } })
      }
      onRemove={() => remove.mutate({ circleId: circle.id, medicationId: medication.id })}
    />
  )
}
