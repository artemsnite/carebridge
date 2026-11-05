import { zodResolver } from '@hookform/resolvers/zod'
import { Link } from '@tanstack/react-router'
import { useId, useState } from 'react'
import { useForm } from 'react-hook-form'
import { useResetPassword } from '@/api/generated'
import { readProblem } from '@/api/problem'
import { Button } from '@/components/core'
import {
  NotebookField,
  NotebookFormError,
  NotebookText,
  NotebookTitle,
  notebookSubmit,
  onLine,
  ShowPasswordToggle,
} from './notebook'
import { type ResetPasswordValues, resetPasswordSchema } from './schemas'
import { applyServerErrors } from './server-errors'

/**
 * Новый пароль по ссылке из письма (AUTH-03). Ссылка одноразовая и живёт 1 час; после смены пароля
 * сервер закрывает все сессии, поэтому дальше — обычный вход.
 */
export function ResetPasswordForm({ token }: { token: string }) {
  const id = useId()
  const reset = useResetPassword()
  const [showPassword, setShowPassword] = useState(false)

  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<ResetPasswordValues>({
    resolver: zodResolver(resetPasswordSchema),
    defaultValues: { password: '' },
  })

  const onSubmit = handleSubmit((values) =>
    reset.mutate(
      { data: { token, password: values.password } },
      { onError: (error) => applyServerErrors(error, setError, ['password']) },
    ),
  )

  // 404 — ссылки нет, 409 — уже использована или просрочена: форма тут не поможет
  const status = reset.isError ? readProblem(reset.error).status : undefined
  if (!token || status === 404 || status === 409) {
    return (
      <div className="w-full max-w-sm">
        <NotebookTitle>Ссылка не подошла</NotebookTitle>
        <NotebookText>
          Ссылка для нового пароля действует 1 час и только один раз. Запросите новую — письмо
          придёт через минуту.
        </NotebookText>
        <div className="h-6 md:h-10" aria-hidden="true" />
        <p className={onLine}>
          <Link to="/forgot-password" className="font-semibold">
            Запросить новую ссылку
          </Link>
        </p>
      </div>
    )
  }

  if (reset.isSuccess) {
    return (
      <div className="w-full max-w-sm">
        <NotebookTitle>Пароль изменён</NotebookTitle>
        <NotebookText>
          Войдите с новым паролем. На других устройствах мы вышли из аккаунта — там тоже нужно будет
          войти заново.
        </NotebookText>
        <div className="h-6 md:h-10" aria-hidden="true" />
        <p className={onLine}>
          <Link to="/login" className="font-semibold">
            Войти
          </Link>
        </p>
      </div>
    )
  }

  return (
    <form onSubmit={onSubmit} noValidate className="w-full max-w-sm">
      <NotebookTitle>Новый пароль</NotebookTitle>

      <NotebookField
        id={`${id}-password`}
        label="Новый пароль"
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

      <NotebookFormError>{errors.root?.server?.message}</NotebookFormError>

      <div className="rounded-sm bg-sheet">
        <Button type="submit" block className={notebookSubmit} loading={reset.isPending}>
          Сохранить пароль
        </Button>
      </div>
    </form>
  )
}
