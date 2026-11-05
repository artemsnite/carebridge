import { zodResolver } from '@hookform/resolvers/zod'
import { Link, useNavigate } from '@tanstack/react-router'
import { useId, useState } from 'react'
import { useForm } from 'react-hook-form'
import { useSignIn } from '@/api/auth'
import { Button } from '@/components/core'
import { cn } from '@/lib/utils'
import {
  NotebookField,
  NotebookFormError,
  NotebookTitle,
  notebookSubmit,
  onLine,
  ShowPasswordToggle,
} from './notebook'
import { type LoginValues, loginSchema } from './schemas'
import { applyServerErrors } from './server-errors'

/** `redirect` — куда вернуть после входа, например на страницу приглашения */
export function LoginForm({ redirect }: { redirect?: string }) {
  const id = useId()
  const navigate = useNavigate()
  const signIn = useSignIn()
  const [showPassword, setShowPassword] = useState(false)

  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<LoginValues>({
    resolver: zodResolver(loginSchema),
    defaultValues: { email: '', password: '' },
  })

  const onSubmit = handleSubmit((values) => {
    signIn.mutate(
      { data: values },
      {
        onSuccess: () => navigate({ to: redirect ?? '/' }),
        onError: (error) => applyServerErrors(error, setError, ['email', 'password']),
      },
    )
  })

  return (
    <form onSubmit={onSubmit} noValidate className="w-full max-w-sm">
      <NotebookTitle>Вход</NotebookTitle>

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
        labelAside={
          <Link to="/forgot-password" className="text-sm font-semibold md:text-base">
            Забыли пароль?
          </Link>
        }
        type={showPassword ? 'text' : 'password'}
        autoComplete="current-password"
        placeholder="Ваш пароль"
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

      <NotebookFormError>{errors.root?.server?.message}</NotebookFormError>

      {/* Подложка из бумаги: пока идёт отправка, кнопка полупрозрачна, и без подложки сквозь неё видна линовка */}
      <div className="rounded-sm bg-sheet">
        <Button type="submit" block className={notebookSubmit} loading={signIn.isPending}>
          Войти
        </Button>
      </div>

      <p className="mt-4 text-sm text-ink-2 md:mt-0 md:translate-y-2 md:leading-10">
        Входя, вы соглашаетесь с{' '}
        <a href="/terms" className="decoration-1">
          условиями
        </a>{' '}
        и{' '}
        <a href="/privacy" className="decoration-1">
          обработкой персональных данных
        </a>
        .
      </p>

      <div className="h-6 md:h-10" aria-hidden="true" />

      <p className={cn('text-ink-2', onLine)}>
        Ещё нет тетради?{' '}
        <Link to="/register" search={{ redirect }} className="font-semibold">
          Создать для близкого
        </Link>
      </p>
    </form>
  )
}
