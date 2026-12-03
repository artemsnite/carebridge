import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { useNavigate } from '@tanstack/react-router'
import { useId, useState } from 'react'
import { Controller, useForm } from 'react-hook-form'
import { createDiaryEntry, deleteDiaryEntry, updateDiaryEntry } from '@/api/generated'
import type { Circle, DiaryEntry } from '@/api/generated/model'
import { useMe } from '@/api/me'
import { readProblem } from '@/api/problem'
import { applyServerErrors } from '@/components/auth/server-errors'
import { Button } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { Dialog } from '@/components/feedback'
import { Input } from '@/components/forms'
import { Delete02Icon } from '@/components/icons/bulk/delete-02'
import { SectionRule } from '@/components/navigation'
import { lowerFirst } from '@/lib/names'
import { PRESSURE, VITAL_FIELDS, WELLBEING_WORDS } from './labels'
import { type DiaryValues, diarySchema, emptyDiary, fromEntry, toDiaryRequest } from './schemas'
import { diaryRights, useRefreshDiary } from './use-diary'

/** Поля формы, на которые сервер может вернуть ошибку `400` */
const SERVER_FIELDS = [
  'text',
  'wellbeing',
  'vitals.systolic',
  'vitals.diastolic',
  ...VITAL_FIELDS.map((field) => `vitals.${field.key}` as const),
] as const

/**
 * «Запись в дневник» (LOG-01, LOG-02): самочувствие 1–5, заметка и показатели — давление, пульс,
 * температура, сахар, вес, сатурация. Всё необязательно, но хоть что-то нужно. Значения вне
 * допустимых диапазонов форма не отправляет; сервер проверяет их ещё раз и ответит ошибкой у поля.
 * Автор и время — от сервера. `entry` передан — правка своей записи.
 */
export function DiaryForm({ circle, entry }: { circle: Circle; entry?: DiaryEntry }) {
  const navigate = useNavigate()
  const formId = useId()
  const me = useMe()
  const refresh = useRefreshDiary(circle.id)
  const rights = diaryRights(circle, me.id)
  const isNew = entry === undefined
  const [confirmDelete, setConfirmDelete] = useState(false)

  const {
    register,
    control,
    handleSubmit,
    setError,
    formState: { errors, isDirty },
  } = useForm<DiaryValues>({
    resolver: zodResolver(diarySchema),
    mode: 'onTouched',
    defaultValues: entry ? fromEntry(entry) : emptyDiary(),
  })

  const back = () => navigate({ to: '/circles/$circleId/diary', params: { circleId: circle.id } })

  const save = useMutation({
    mutationFn: (values: DiaryValues) => {
      const body = toDiaryRequest(values)
      return entry ? updateDiaryEntry(circle.id, entry.id, body) : createDiaryEntry(circle.id, body)
    },
    onSuccess: () => {
      refresh()
      back()
    },
  })

  const remove = useMutation({
    mutationFn: () => deleteDiaryEntry(circle.id, entry?.id ?? ''),
    onSuccess: () => {
      refresh()
      back()
    },
  })

  const onSubmit = handleSubmit((values) =>
    save.mutate(values, {
      onError: (error) => applyServerErrors(error, setError, SERVER_FIELDS),
    }),
  )

  return (
    <form id={formId} onSubmit={onSubmit} noValidate className="flex flex-1 flex-col">
      <PageHeader
        eyebrow={isNew ? circle.name : 'Дневник'}
        title={isNew ? 'Запись в дневник' : 'Править запись'}
        onBack={back}
      />

      <SectionRule label="Самочувствие" />
      <div className="flex flex-col gap-2.5 px-(--gutter) pt-2 pb-5">
        <Controller
          control={control}
          name="wellbeing"
          render={({ field }) => (
            <fieldset className="cb-choice">
              <legend className="sr-only">
                Как {lowerFirst(circle.name)} себя чувствует, от 1 до 5
              </legend>
              {[1, 2, 3, 4, 5].map((score) => (
                <label key={score} className="cb-choice__item flex-col gap-0 py-1.5 leading-tight">
                  <input
                    type="radio"
                    name={field.name}
                    checked={field.value === score}
                    onChange={() => field.onChange(score)}
                    onClick={() => field.value === score && field.onChange(null)}
                  />
                  <span className="font-serif text-lg">{score}</span>
                  <span className="text-xs font-medium">{WELLBEING_WORDS[score]}</span>
                </label>
              ))}
            </fieldset>
          )}
        />
        <p className="text-sm text-ink-2">
          1 — очень плохо, 5 — отлично. Нажмите ещё раз, чтобы снять оценку.
        </p>
      </div>

      <SectionRule label="Заметка" />
      <div className="px-(--gutter) pt-2 pb-5">
        <div className={errors.text ? 'cb-field cb-field--error' : 'cb-field'}>
          <label className="cb-field__label" htmlFor={`${formId}-text`}>
            Что было
          </label>
          <div className="cb-field__control">
            <textarea
              id={`${formId}-text`}
              rows={4}
              className="cb-field__input min-h-28 resize-y py-3"
              placeholder="Погуляли полчаса, поела хорошо"
              aria-invalid={errors.text ? true : undefined}
              {...register('text')}
            />
          </div>
          {errors.text ? (
            <div role="alert" className="cb-field__error">
              {errors.text.message}
            </div>
          ) : (
            <div className="cb-field__hint">Видят все в круге</div>
          )}
        </div>
      </div>

      <SectionRule label="Показатели" />
      <div className="flex flex-col gap-4 px-(--gutter) pt-2 pb-6">
        <fieldset className="flex flex-col gap-1.5">
          <legend className="cb-field__label mb-1.5">Давление</legend>
          <div className="flex flex-wrap items-start gap-2">
            <Input
              aria-label="Верхнее давление"
              inputMode="numeric"
              size="lg"
              placeholder="120"
              className="w-32"
              error={errors.vitals?.systolic?.message}
              hint={`${PRESSURE.systolic.min}–${PRESSURE.systolic.max}`}
              {...register('vitals.systolic')}
            />
            <span className="pt-4 font-serif text-2xl text-ink-2" aria-hidden="true">
              /
            </span>
            <Input
              aria-label="Нижнее давление"
              inputMode="numeric"
              size="lg"
              placeholder="80"
              unit="мм рт. ст."
              className="w-48"
              error={errors.vitals?.diastolic?.message}
              hint={`${PRESSURE.diastolic.min}–${PRESSURE.diastolic.max}`}
              {...register('vitals.diastolic')}
            />
          </div>
        </fieldset>
        <div className="grid grid-cols-[repeat(auto-fill,minmax(10rem,1fr))] gap-3">
          {VITAL_FIELDS.map((field) => (
            <Input
              key={field.key}
              label={field.label}
              inputMode={field.step < 1 ? 'decimal' : 'numeric'}
              unit={field.unit}
              error={errors.vitals?.[field.key]?.message}
              {...register(`vitals.${field.key}`)}
            />
          ))}
        </div>
        <p className="text-sm text-ink-2">
          Впишите только то, что измеряли. Если значение необычное — напишите об этом в заметке.
        </p>

        {!isNew && entry && rights.remove(entry) && (
          <div className="flex flex-col items-start gap-1 border-t border-rule pt-4">
            <Button variant="danger" icon={Delete02Icon} onClick={() => setConfirmDelete(true)}>
              Удалить запись
            </Button>
          </div>
        )}
      </div>

      <div className="sticky bottom-0 z-2 mt-auto flex flex-wrap items-center gap-3 border-t border-rule-strong bg-sheet px-(--gutter) py-3.5">
        <Button type="submit" loading={save.isPending} disabled={!isNew && !isDirty}>
          {isNew ? 'Записать' : 'Сохранить'}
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

      <Dialog
        open={confirmDelete}
        onClose={() => setConfirmDelete(false)}
        title="Удалить запись?"
        text="Её больше не увидит никто в круге."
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
    </form>
  )
}
