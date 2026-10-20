import { defineConfig } from 'orval'

/**
 * Клиент, типы и MSW-моки к API генерируются из OpenAPI — руками их не пишем.
 * Путь к спецификации согласуется в первом спринте (docs/sprints/sprint-1.md).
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
      httpClient: 'axios',
      clean: true,
      mock: {
        generators: [{ type: 'msw', useExamples: true }],
      },
      override: {
        mutator: {
          path: './src/api/http-client.ts',
          name: 'httpClient',
        },
        query: {
          useQuery: true,
          useMutation: true,
        },
      },
    },
  },
})
