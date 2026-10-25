import { z } from 'zod'

/* Правила совпадают с CreateCircleRequest / UpdateCircleRequest из openapi.json.
   Ошибки в тетрадной форме стоят справа от подписи и обрезаются, поэтому короткие и со строчной. */

export const circleSchema = z.object({
  careRecipientName: z
    .string()
    .trim()
    .min(1, 'впишите имя и отчество')
    .max(100, 'не длиннее 100 символов'),
  /** «Как вы называете» — это `name` круга: «Мама», «Бабушка Зоя» */
  name: z.string().trim().min(1, 'впишите, как называете').max(100, 'не длиннее 100 символов'),
})

export type CircleValues = z.infer<typeof circleSchema>

export const inviteEmailSchema = z
  .string()
  .trim()
  .min(1, 'Впишите почту')
  .max(255, 'Адрес не длиннее 255 символов')
  .pipe(z.email('В адресе ошибка — проверьте его'))
