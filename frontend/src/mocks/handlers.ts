import type { RequestHandler } from 'msw'
import * as generated from '@/api/generated/index.msw'
import { calendarHandlers } from './calendar'
import { circleHandlers } from './circles'
import { diaryHandlers } from './diary'
import { feedHandlers } from './feed'
import { intakeHandlers } from './intakes'
import { medsHandlers } from './meds'
import { notificationHandlers } from './notifications'
import { pushHandlers } from './push'
import { sosHandlers } from './sos'
import { taskHandlers } from './tasks'

/**
 * Все MSW-хендлеры из сгенерированных моков.
 *
 * Список не нужно поддерживать руками: orval складывает в `index.msw.ts` по одной
 * функции `get<Тег>Mock()` на каждый тег спеки, а мы собираем их все разом.
 * Появился новый тег в `openapi.json` — он подхватится после `pnpm api`.
 *
 * Ручные хендлеры идут первыми: MSW берёт первый подходящий. Они нужны там, где случайный
 * ответ ломает поведение экрана (круг из адреса — `circles.ts`, тревоги — `sos.ts`,
 * препараты — `meds.ts`, приёмы — `intakes.ts`,
 * уведомления — `notifications.ts`, календарь и дежурства — `calendar.ts`, дневник — `diary.ts`, дела — `tasks.ts`, лента — `feed.ts`).
 */
export const handlers: RequestHandler[] = [
  ...circleHandlers,
  ...sosHandlers,
  ...medsHandlers,
  ...intakeHandlers,
  ...notificationHandlers,
  ...calendarHandlers,
  ...diaryHandlers,
  ...taskHandlers,
  ...feedHandlers,
  ...pushHandlers,
  ...Object.values(generated).flatMap((getMock) => getMock()),
]
