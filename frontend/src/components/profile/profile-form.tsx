import { zodResolver } from '@hookform/resolvers/zod'
import { useId } from 'react'
import { useForm } from 'react-hook-form'
import { z } from 'zod'
import { useMe, useUpdateProfile } from '@/api/me'
import { applyServerErrors } from '@/components/auth/server-errors'
import { Button, Stamp } from '@/components/core'
import { NotebookField, NotebookForm } from '@/components/forms'
import { SectionRule } from '@/components/navigation'
import { timeZoneOptions } from './time-zones'

/* Правила совпадают с UpdateProfileRequest из openapi.json. Ошибки в тетрадной форме стоят справа
   от подписи и обрезаются, поэтому короткие и со строчной. */
const profileSchema = z.object({
  name: z.string().trim().min(1, 'впишите имя').max(100, 'не длиннее 100 символов'),
  // пустое поле — «не указан»; иначе цифры, можно с «+», как в паттерне спеки
  phone: z
    .string()
    .trim()
    .transform((value) => value.replace(/[\s()-]/g, ''))
    .refine((value) => value === '' || /^\+?[0-9]{10,15}$/.test(value), 'проверьте номер'),
  address: z.string().trim().max(300, 'не длиннее 300 символов'),
  timeZone: z.string().min(1),
})

type ProfileInput = z.input<typeof profileSchema>
type ProfileValues = z.output<typeof profileSchema>

/** Свои данные (AUTH-05): имя, телефон, адрес, часовой пояс. Почта меняется только через поддержку. */
export function ProfileForm() {
  const me = useMe()
  const formId = useId()
  const update = useUpdateProfile()

  const {
    register,
    handleSubmit,
    reset,
    setError,
    formState: { errors, isDirty },
  } = useForm<ProfileInput, unknown, ProfileValues>({
    resolver: zodResolver(profileSchema),
    defaultValues: {
      name: me.name,
      phone: me.phone ?? '',
      address: me.address ?? '',
      timeZone: me.timeZone,
    },
  })

  const onSubmit = handleSubmit((values) => {
    // PATCH /me: пустые поля не шлём — в API нет способа стереть телефон или адрес
    const data = {
      name: values.name,
      timeZone: values.timeZone,
      ...(values.phone && { phone: values.phone }),
      ...(values.address && { address: values.address }),
    }
    update.mutate(
      { data },
      {
        onSuccess: (profile) =>
          reset({
            name: profile.name,
            phone: profile.phone ?? '',
            address: profile.address ?? '',
            timeZone: profile.timeZone,
          }),
        onError: (error) =>
          applyServerErrors(error, setError, ['name', 'phone', 'address', 'timeZone']),
      },
    )
  })

  return (
    <>
      <SectionRule label="О вас" />
      <NotebookForm as="form" id={formId} onSubmit={onSubmit} noValidate>
        <NotebookField
          label="Имя и фамилия"
          autoComplete="name"
          error={errors.name?.message}
          {...register('name')}
        />
        <NotebookField
          label="Телефон"
          hint="видят участники кругов"
          type="tel"
          autoComplete="tel"
          placeholder="+7"
          error={errors.phone?.message}
          {...register('phone')}
        />
        <NotebookField
          label="Адрес"
          hint="кто ближе — при тревоге"
          autoComplete="street-address"
          placeholder="Город, улица, дом"
          wide
          error={errors.address?.message}
          {...register('address')}
        />
        <NotebookField id={`${formId}-tz`} label="Часовой пояс" hint="время напоминаний">
          <select id={`${formId}-tz`} className="cb-nb__input" {...register('timeZone')}>
            {timeZoneOptions(me.timeZone).map((zone) => (
              <option key={zone.value} value={zone.value}>
                {zone.label}
              </option>
            ))}
          </select>
        </NotebookField>
      </NotebookForm>

      <SectionRule label="Почта" />
      <div className="flex flex-wrap items-center gap-3 px-(--gutter) py-4 text-base">
        <span className="font-semibold [overflow-wrap:anywhere]">{me.email}</span>
        {me.emailVerified ? (
          <Stamp>Подтверждена</Stamp>
        ) : (
          <Stamp tone="missed">Не подтверждена</Stamp>
        )}
      </div>

      <div className="sticky bottom-0 z-2 mt-auto flex flex-wrap items-center gap-3 border-t border-rule-strong bg-sheet px-(--gutter) py-3.5">
        <Button type="submit" form={formId} loading={update.isPending} disabled={!isDirty}>
          Сохранить
        </Button>
        {isDirty && (
          <Button variant="quiet" onClick={() => reset()}>
            Отменить правки
          </Button>
        )}
        {update.isSuccess && !isDirty && (
          <span role="status" className="text-sm text-ink-2">
            Сохранено
          </span>
        )}
        {errors.root?.server && (
          <p role="alert" className="text-sm font-semibold text-clay">
            {errors.root.server.message}
          </p>
        )}
      </div>
    </>
  )
}
