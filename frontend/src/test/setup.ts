import '@testing-library/jest-dom/vitest'
import { server } from '@/mocks/server'

// Моки API те же, что в браузере; тест может подменить ответ через server.use(…)
beforeAll(() => server.listen({ onUnhandledFrame: 'error' }))
afterEach(() => server.resetHandlers())
afterAll(() => server.close())
