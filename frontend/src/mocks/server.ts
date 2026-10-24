import { setupServer } from 'msw/node'
import { handlers } from './handlers'

/** Тот же набор моков для тестов: подключается в src/test/setup.ts. */
export const server = setupServer(...handlers)
