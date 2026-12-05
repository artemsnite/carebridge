import '@testing-library/jest-dom/vitest'
import { server } from '@/mocks/server'

// Моки API те же, что в браузере; тест может подменить ответ через server.use(…)
beforeAll(() => server.listen({ onUnhandledFrame: 'error' }))
afterEach(() => server.resetHandlers())
afterAll(() => server.close())

// Конфликт классов Tailwind (`cn`) — ошибка: в сборке tailwind-merge его уже не снимет
const warn = console.warn
console.warn = (...args: unknown[]) => {
  if (typeof args[0] === 'string' && args[0].startsWith('cn:')) throw new Error(args[0])
  warn(...args)
}
