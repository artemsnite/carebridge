import { z } from 'zod'

/* Правила совпадают с LoginRequest / RegisterRequest из openapi.json: сервер проверит то же самое,
   а здесь мы просто не отправляем заведомо неверное и говорим об этом сразу. Тон — спокойный, без «!». */

const email = z
  .string()
  .trim()
  .min(1, 'Впишите электронную почту')
  .max(255, 'Адрес не длиннее 255 символов')
  .pipe(z.email('В адресе ошибка — проверьте его'))

export const loginSchema = z.object({
  email,
  password: z.string().min(1, 'Впишите пароль'),
})

export type LoginValues = z.infer<typeof loginSchema>

const newPassword = z
  .string()
  .min(8, 'Пароль не короче 8 символов')
  .max(128, 'Пароль не длиннее 128 символов')

export const forgotPasswordSchema = z.object({ email })

export type ForgotPasswordValues = z.infer<typeof forgotPasswordSchema>

export const resetPasswordSchema = z.object({ password: newPassword })

export type ResetPasswordValues = z.infer<typeof resetPasswordSchema>

export const registerSchema = z.object({
  name: z.string().trim().min(1, 'Впишите, как вас зовут').max(100, 'Имя не длиннее 100 символов'),
  email,
  password: newPassword,
  acceptedTerms: z.boolean().refine((accepted) => accepted, 'Без согласия аккаунт создать нельзя'),
})

export type RegisterValues = z.infer<typeof registerSchema>
