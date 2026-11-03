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

/** Телефон: пустой — «не указан»; иначе цифры, можно с «+» (паттерн из спеки). Пробелы и скобки убираем */
const phone = z
  .string()
  .trim()
  .transform((value) => value.replace(/[\s()-]/g, ''))
  .refine((value) => value === '' || /^\+?[0-9]{10,15}$/.test(value), 'проверьте номер')

/** Список «через запятую» в одной строке тетради: «Гипертония, диабет 2 типа» */
const commaList = z
  .string()
  .transform((value) =>
    value
      .split(/[,;\n]/)
      .map((item) => item.trim())
      .filter(Boolean),
  )
  .refine((items) => items.length <= 50, 'не больше 50 пунктов')
  .refine((items) => items.every((item) => item.length <= 200), 'пункт не длиннее 200 символов')

/** Подопечный (PROFILE-01) и медкарточка (PROFILE-02) — одна форма, одна кнопка «Сохранить» */
export const careRecipientSchema = circleSchema.extend({
  careRecipientBirthDate: z.string(),
  careRecipientAddress: z.string().trim().max(300, 'не длиннее 300 символов'),
  careRecipientPhone: phone,
  diagnoses: commaList,
  allergies: commaList,
  bloodType: z.string(),
  omsPolicyNumber: z
    .string()
    .trim()
    .refine((value) => value === '' || /^[0-9]{16}$/.test(value), '16 цифр'),
  medicalNotes: z.string().trim().max(2000, 'не длиннее 2000 символов'),
})

export type CareRecipientInput = z.input<typeof careRecipientSchema>
export type CareRecipientValues = z.output<typeof careRecipientSchema>

/** Поля медкарточки — по ним понятно, нужен ли PUT /medical-card */
export const MEDICAL_FIELDS = [
  'diagnoses',
  'allergies',
  'bloodType',
  'omsPolicyNumber',
  'medicalNotes',
] as const

export type CircleValues = z.infer<typeof circleSchema>

export const contactSchema = z.object({
  kind: z.enum(['DOCTOR', 'CLINIC', 'CAREGIVER', 'NEIGHBOR', 'EMERGENCY', 'OTHER']),
  name: z.string().trim().min(1, 'Впишите, кто это').max(150, 'Не длиннее 150 символов'),
  phone: z
    .string()
    .trim()
    .transform((value) => value.replace(/[\s()-]/g, ''))
    .refine((value) => value === '' || /^\+?[0-9]{10,15}$/.test(value), 'Проверьте номер'),
  address: z.string().trim().max(300, 'Не длиннее 300 символов'),
  note: z.string().trim().max(500, 'Не длиннее 500 символов'),
})

export type ContactInput = z.input<typeof contactSchema>
export type ContactValues = z.output<typeof contactSchema>

export const inviteEmailSchema = z
  .string()
  .trim()
  .min(1, 'Впишите почту')
  .max(255, 'Адрес не длиннее 255 символов')
  .pipe(z.email('В адресе ошибка — проверьте его'))
