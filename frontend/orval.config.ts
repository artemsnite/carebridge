import { defineConfig } from 'orval'

/**
 * Клиент, типы и MSW-моки к API генерируются из OpenAPI — руками их не пишем.
 * Путь к спецификации согласуется во втором спринте (docs/sprints/sprint-2.md).
 */
export default defineConfig({
  carebridge: {
    input: {
      target: '../docs/openapi.json',
    },
    output: {
      mode: 'tags-split',
      target: './src/api/generated/carebridge.ts',
      schemas: './src/api/generated/model',
      client: 'react-query',
      // форма вызовов как у axios ({ url, method, params, data }); сам транспорт — fetch
      // в мутаторе src/api/http-client.ts (ADR-019), axios в зависимостях нет
      httpClient: 'axios',
      clean: true,
      // заголовки из спецификации (Idempotency-Key у SOS) становятся параметрами функций
      headers: true,
      mock: {
        // baseUrl как у транспорта (src/api/http-client.ts): без него хендлеры вида */circles/:id
        // перехватывают в браузере и исходники Vite — /src/api/generated/circles/circles.ts
        generators: [{ type: 'msw', useExamples: true, baseUrl: '/api/v1' }],
        // index.msw.ts со всеми get<Тег>Mock() — его собирает src/mocks/handlers.ts
        indexMockFiles: true,
      },
      override: {
        mutator: {
          path: './src/api/http-client.ts',
          name: 'httpClient',
        },
        // GET → useQuery (+ Suspense-вариант для useMe), остальные методы → useMutation.
        // Глобальные useQuery/useMutation: true здесь не ставим: они меняют местами
        // хуки (POST /auth/login превращался в query, GET /me — в мутацию).
        query: {
          useSuspenseQuery: true,
        },
      },
    },
  },
})
