import { setupWorker } from 'msw/browser'
import { handlers } from './handlers'

/** Те же моки, что в тестах, но в браузере: dev-сервер работает без бэкенда (VITE_API_MOCKS). */
export const worker = setupWorker(...handlers)
