import { zodResolver } from '@hookform/resolvers/zod'
import { Link, useNavigate } from '@tanstack/react-router'
import { useId, useState } from 'react'
import { useForm } from 'react-hook-form'
import { useSignUp } from '@/api/auth'
import { Button } from '@/components/core'
import { cn } from '@/lib/utils'
import {
  NotebookError,
  NotebookField,
  NotebookFormError,
  NotebookTitle,
  notebookSubmit,
  onLine,
  onLines,
  ShowPasswordToggle,
} from './notebook'
import { type RegisterValues, registerSchema } from './schemas'
import { applyServerErrors } from './server-errors'

/** `redirect` — куда вернуть после входа, например на страницу приглашения */
export function RegisterForm({ redirect }: { redirect?: string }) {
  const id = useId()
  const navigate = useNavigate()
  const signUp = useSignUp()
  const [showPassword, setShowPassword] = useState(false)

  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<RegisterValues>({
    resolver: zodResolver(registerSchema),
    defaultValues: { name: '', email: '', password: '', acceptedTerms: false },
  })
  const termsError = errors.acceptedTerms?.message

  const onSubmit = handleSubmit((values) => {
    // Часовой пояс берём из браузера: без него сервер поставит Europe/Moscow (AUTH-05)
    const timeZone = Intl.DateTimeFormat().resolvedOptions().timeZone

    signUp.mutate(
      { data: { ...values, timeZone } },
      {
        onSuccess: () => navigate({ to: redirect ?? '/' }),
        onError: (error) =>
          applyServerErrors(error, setError, ['name', 'email', 'password', 'acceptedTerms'], {
            409: 'email',
          }),
      },
    )
  })

  return (
    <form onSubmit={onSubmit} noValidate className="w-full max-w-sm">
      <NotebookTitle>Регистрация</NotebookTitle>

      <NotebookField
        id={`${id}-name`}
        label="Как вас зовут"
        autoComplete="name"
        placeholder="Анна Петрова"
        error={errors.name?.message}
        {...register('name')}
      />

      <NotebookField
        id={`${id}-email`}
        label="Электронная почта"
        type="email"
        inputMode="email"
        autoComplete="email"
        placeholder="name@mail.ru"
        error={errors.email?.message}
        {...register('email')}
      />

      <NotebookField
        id={`${id}-password`}
        label="Пароль"
        type={showPassword ? 'text' : 'password'}
        autoComplete="new-password"
        placeholder="Не короче 8 символов"
        error={errors.password?.message}
        trailing={
          <ShowPasswordToggle
            controls={`${id}-password`}
            shown={showPassword}
            onToggle={() => setShowPassword((shown) => !shown)}
          />
        }
        {...register('password')}
      />

      {/* Согласие (LEGAL-03) — явной галочкой, как клетка в тетради */}
      <label
        htmlFor={`${id}-terms`}
        className={cn('group mb-4 flex cursor-pointer gap-3 text-sm text-ink-2 md:mb-0', onLines)}
      >
        <input
          id={`${id}-terms`}
          type="checkbox"
          className="peer sr-only"
          aria-invalid={termsError ? true : undefined}
          aria-describedby={termsError ? `${id}-terms-error` : undefined}
          {...register('acceptedTerms')}
        />
        <span
          aria-hidden="true"
          className={cn(
            'mt-0.5 grid size-[22px] md:mt-[9px] flex-none place-items-center rounded-xs border-2 border-(--control-border-strong) bg-sheet transition-colors duration-(--dur-fast)',
            'group-has-checked:border-primary group-has-checked:bg-primary',
            'peer-focus-visible:outline-3 peer-focus-visible:outline-offset-2 peer-focus-visible:outline-ring',
            termsError && 'border-clay',
          )}
        >
          <span className="mb-0.5 h-2.5 w-1.5 rotate-45 border-r-2 border-b-2 border-(--on-action) opacity-0 group-has-checked:opacity-100" />
        </span>
        <span>
          Принимаю{' '}
          <a href="/terms" className="decoration-1">
            условия
          </a>{' '}
          и даю согласие на{' '}
          <a href="/privacy" className="decoration-1">
            обработку персональных данных
          </a>
        </span>
      </label>
      {termsError && <NotebookError id={`${id}-terms-error`}>{termsError}</NotebookError>}

      <NotebookFormError>{errors.root?.server?.message}</NotebookFormError>

      {/* Подложка из бумаги: пока идёт отправка, кнопка полупрозрачна, и без подложки сквозь неё видна линовка */}
      <div className="rounded-sm bg-sheet">
        <Button type="submit" block className={notebookSubmit} loading={signUp.isPending}>
          Создать аккаунт
        </Button>
      </div>

      <div className="h-6 md:h-10" aria-hidden="true" />

      <p className={cn('text-ink-2', onLine)}>
        Уже есть тетрадь?{' '}
        <Link to="/login" search={{ redirect }} className="font-semibold">
          Войти
        </Link>
      </p>
    </form>
  )
}
