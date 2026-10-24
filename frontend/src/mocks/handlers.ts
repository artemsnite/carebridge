import type { RequestHandler } from 'msw'
import * as generated from '@/api/generated/index.msw'

/**
 * Все MSW-хендлеры из сгенерированных моков.
 *
 * Список не нужно поддерживать руками: orval складывает в `index.msw.ts` по одной
 * функции `get<Тег>Mock()` на каждый тег спеки, а мы собираем их все разом.
 * Появился новый тег в `openapi.json` — он подхватится после `pnpm api`.
 */
export const handlers: RequestHandler[] = Object.values(generated).flatMap((getMock) => getMock())
