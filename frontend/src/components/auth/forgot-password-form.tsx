import { zodResolver } from '@hookform/resolvers/zod'
import { Link } from '@tanstack/react-router'
import { useId } from 'react'
import { useForm } from 'react-hook-form'
import { useForgotPassword } from '@/api/generated'
import { Button } from '@/components/core'
import {
  NotebookField,
  NotebookFormError,
  NotebookText,
  NotebookTitle,
  notebookSubmit,
  onLine,
} from './notebook'
import { type ForgotPasswordValues, forgotPasswordSchema } from './schemas'
import { applyServerErrors } from './server-errors'

/**
 * «Забыли пароль?» (AUTH-03). Сервер отвечает одинаково на любую почту, поэтому и мы не говорим,
 * есть ли такой аккаунт, — только «если есть, письмо уже в пути».
 */
export function ForgotPasswordForm() {
  const id = useId()
  const forgot = useForgotPassword()

  const {
    register,
    handleSubmit,
    setError,
    getValues,
    formState: { errors },
  } = useForm<ForgotPasswordValues>({
    resolver: zodResolver(forgotPasswordSchema),
    defaultValues: { email: '' },
  })

  const onSubmit = handleSubmit((values) =>
    forgot.mutate(
      { data: values },
      { onError: (error) => applyServerErrors(error, setError, ['email']) },
    ),
  )

  if (forgot.isSuccess) {
    return (
      <div className="w-full max-w-sm">
        <NotebookTitle>Проверьте почту</NotebookTitle>
        <NotebookText>
          Если аккаунт с адресом <b className="font-semibold text-ink">{getValues('email')}</b>{' '}
          есть, мы отправили на него ссылку для нового пароля. Ссылка действует 1 час.
        </NotebookText>
        <NotebookText>Письма нет несколько минут — загляните в «Спам».</NotebookText>
        <div className="h-6 md:h-10" aria-hidden="true" />
        <p className={onLine}>
          <Link to="/login" className="font-semibold">
            Вернуться ко входу
          </Link>
        </p>
      </div>
    )
  }

  return (
    <form onSubmit={onSubmit} noValidate className="w-full max-w-sm">
      <NotebookTitle>Новый пароль</NotebookTitle>
      <NotebookText>Пришлём ссылку, по которой можно задать новый пароль.</NotebookText>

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

      <NotebookFormError>{errors.root?.server?.message}</NotebookFormError>

      <div className="rounded-sm bg-sheet">
        <Button type="submit" block className={notebookSubmit} loading={forgot.isPending}>
          Прислать ссылку
        </Button>
      </div>

      <div className="h-6 md:h-10" aria-hidden="true" />
      <p className={onLine}>
        <Link to="/login" className="font-semibold">
          Вспомнили пароль? Войти
        </Link>
      </p>
    </form>
  )
}
