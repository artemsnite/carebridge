import { zodResolver } from '@hookform/resolvers/zod'
import { useQueryClient } from '@tanstack/react-query'
import { format } from 'date-fns'
import { ru } from 'date-fns/locale'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { z } from 'zod'
import {
  getGetCircleQueryKey,
  getGetConsentQueryKey,
  getListCirclesQueryKey,
  useGetConsent,
  useRecordConsent,
  useRevokeConsent,
} from '@/api/generated'
import type { Consent, ConsentGrantedBy, ConsentMethod } from '@/api/generated/model'
import { readProblem } from '@/api/problem'
import { applyServerErrors } from '@/components/auth/server-errors'
import { Button, Stamp } from '@/components/core'
import { Dialog, LoadError, Notice, SkeletonList } from '@/components/feedback'
import { Input, Select } from '@/components/forms'
import { SectionRule } from '@/components/navigation'

const GRANTED_BY: Record<ConsentGrantedBy, string> = {
  CARE_RECIPIENT: 'сам подопечный',
  LEGAL_REPRESENTATIVE: 'законный представитель',
}

const METHODS: Record<ConsentMethod, string> = {
  SIGNED_PAPER: 'подписано на бумаге',
  IN_APP: 'подтверждено в приложении',
}

const consentSchema = z.object({
  grantedBy: z.enum(['CARE_RECIPIENT', 'LEGAL_REPRESENTATIVE']),
  method: z.enum(['SIGNED_PAPER', 'IN_APP']),
  grantedAt: z.string().min(1, 'Укажите дату'),
  note: z.string().trim().max(500, 'Не длиннее 500 символов'),
})

type ConsentValues = z.infer<typeof consentSchema>

/**
 * Согласие подопечного на обработку данных о здоровье (CIRCLE-08, LEGAL-01): кто дал, каким
 * способом, когда. Фиксирует и отзывает владелец круга; остальные видят, есть ли согласие.
 * Пока согласия нет, сервер отвечает `404` — это не ошибка, а «не зафиксировано».
 */
export function ConsentSection({ circleId, canManage }: { circleId: string; canManage: boolean }) {
  const queryClient = useQueryClient()
  const consent = useGetConsent(circleId, {
    query: { retry: (count, error) => readProblem(error).status !== 404 && count < 1 },
  })
  const [editing, setEditing] = useState(false)
  const [revoking, setRevoking] = useState(false)

  // согласие меняет `consentRecorded` у круга — от него зависят предупреждения на других экранах
  const refresh = () => {
    queryClient.invalidateQueries({ queryKey: getGetConsentQueryKey(circleId) })
    queryClient.invalidateQueries({ queryKey: getGetCircleQueryKey(circleId) })
    queryClient.invalidateQueries({ queryKey: getListCirclesQueryKey() })
  }
  const revoke = useRevokeConsent({
    mutation: {
      onSuccess: () => {
        setRevoking(false)
        queryClient.removeQueries({ queryKey: getGetConsentQueryKey(circleId) })
        refresh()
      },
    },
  })

  const missing = consent.isError && readProblem(consent.error).status === 404
  const current = consent.data

  return (
    <>
      <SectionRule label="Согласие на данные о здоровье" />
      {consent.isPending && <SkeletonList rows={1} />}
      {consent.isError && !missing && (
        <LoadError onRetry={() => consent.refetch()} retrying={consent.isFetching} />
      )}

      {editing ? (
        <ConsentForm
          circleId={circleId}
          current={current}
          onDone={() => {
            setEditing(false)
            refresh()
          }}
        />
      ) : current ? (
        <div className="flex flex-wrap items-start justify-between gap-3 px-(--gutter) py-4">
          <div className="flex flex-col items-start gap-1.5 text-base">
            <Stamp>Согласие есть</Stamp>
            <p>
              Дал {GRANTED_BY[current.grantedBy]}, {METHODS[current.method]},{' '}
              {format(new Date(current.grantedAt), 'd MMMM yyyy', { locale: ru })}.
            </p>
            {current.note && <p className="text-ink-2 italic">{current.note}</p>}
            <p className="text-sm text-ink-2">Внесла запись: {current.recordedBy.name}</p>
          </div>
          {canManage && (
            <div className="flex flex-wrap gap-2.5">
              <Button variant="secondary" size="sm" onClick={() => setEditing(true)}>
                Изменить
              </Button>
              <Button variant="danger" size="sm" onClick={() => setRevoking(true)}>
                Отозвать
              </Button>
            </div>
          )}
        </div>
      ) : (
        missing && (
          <Notice
            tone="attention"
            label="Согласие не зафиксировано"
            text={
              canManage
                ? 'Данные о здоровье — особая категория по 152-ФЗ. Запишите, кто и как дал согласие на их обработку.'
                : 'Данные о здоровье — особая категория по 152-ФЗ. Согласие фиксирует организатор круга.'
            }
            action={
              canManage && (
                <Button variant="quiet" size="sm" onClick={() => setEditing(true)}>
                  Зафиксировать
                </Button>
              )
            }
          />
        )
      )}

      <Dialog
        open={revoking}
        onClose={() => setRevoking(false)}
        title="Отозвать согласие?"
        text="Запись останется в истории с датой отзыва, а круг снова будет считаться кругом без согласия."
        actions={
          <>
            <Button
              variant="danger"
              block
              loading={revoke.isPending}
              onClick={() => revoke.mutate({ circleId })}
            >
              Отозвать согласие
            </Button>
            <Button variant="secondary" block onClick={() => setRevoking(false)}>
              Не сейчас
            </Button>
            {revoke.isError && (
              <p role="alert" className="text-sm font-semibold text-clay">
                {readProblem(revoke.error).message}
              </p>
            )}
          </>
        }
      />
    </>
  )
}

function ConsentForm({
  circleId,
  current,
  onDone,
}: {
  circleId: string
  current?: Consent
  onDone: () => void
}) {
  const record = useRecordConsent()
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<ConsentValues>({
    resolver: zodResolver(consentSchema),
    defaultValues: {
      grantedBy: current?.grantedBy ?? 'CARE_RECIPIENT',
      method: current?.method ?? 'SIGNED_PAPER',
      grantedAt: (current ? new Date(current.grantedAt) : new Date()).toISOString().slice(0, 10),
      note: current?.note ?? '',
    },
  })

  const onSubmit = handleSubmit((values) =>
    record.mutate(
      {
        circleId,
        data: {
          grantedBy: values.grantedBy,
          method: values.method,
          // дата подписи без времени — полночь по UTC
          grantedAt: `${values.grantedAt}T00:00:00Z`,
          ...(values.note && { note: values.note }),
        },
      },
      {
        onSuccess: onDone,
        onError: (error) =>
          applyServerErrors(error, setError, ['grantedBy', 'method', 'grantedAt', 'note']),
      },
    ),
  )

  return (
    <form
      onSubmit={onSubmit}
      noValidate
      aria-label="Согласие подопечного"
      className="grid max-w-[800px] grid-cols-1 gap-x-6 gap-y-4 bg-band px-(--gutter) py-5 md:grid-cols-2"
    >
      <Select label="Кто дал согласие" options={GRANTED_BY} {...register('grantedBy')} />
      <Select label="Как" options={METHODS} {...register('method')} />
      <Input
        label="Когда"
        type="date"
        error={errors.grantedAt?.message}
        {...register('grantedAt')}
      />
      <Input
        label="Чем подтверждается"
        placeholder="Бумажное согласие хранится у Анны"
        error={errors.note?.message}
        {...register('note')}
      />
      <div className="flex flex-wrap items-center gap-3 md:col-span-2">
        <Button type="submit" loading={record.isPending}>
          Сохранить согласие
        </Button>
        <Button variant="quiet" onClick={onDone}>
          Отмена
        </Button>
        {errors.root?.server && (
          <p role="alert" className="text-sm font-semibold text-clay">
            {errors.root.server.message}
          </p>
        )}
      </div>
    </form>
  )
}
