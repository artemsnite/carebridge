import { defineConfig, devices } from '@playwright/test'

/**
 * Два набора e2e:
 * - `mocks` — против `pnpm dev` с моками MSW, ничего кроме фронта не нужно (e2e/*.spec.ts);
 * - `stack` — против настоящего стека из docker compose (e2e/stack/*.spec.ts): регистрация,
 *   приём лекарства, SOS, дела, приглашение, режим подопечного (MAINT-04). Запускается, когда
 *   задан E2E_BASE_URL, — см. .github/workflows/e2e.yml;
 * - `perf` — замер PERF-05 (e2e/perf), только по запросу: `--project perf` с PERF_RUNS.
 */
const stack = process.env.E2E_BASE_URL

export default defineConfig({
  testDir: './e2e',
  fullyParallel: !stack,
  forbidOnly: !!process.env.CI,
  retries: process.env.CI ? 1 : 0,
  reporter: process.env.CI ? [['github'], ['html', { open: 'never' }]] : 'list',
  use: {
    baseURL: stack ?? 'http://localhost:5173',
    trace: 'on-first-retry',
  },
  projects: stack
    ? [
        { name: 'stack', testMatch: 'stack/**/*.spec.ts', use: { ...devices['Desktop Chrome'] } },
        ...(process.env.PERF_RUNS
          ? [
              {
                name: 'perf',
                testMatch: 'perf/**/*.spec.ts',
                use: { ...devices['Desktop Chrome'] },
              },
            ]
          : []),
      ]
    : [
        {
          name: 'mocks',
          testIgnore: ['stack/**', 'perf/**'],
          use: { ...devices['Desktop Chrome'] },
        },
      ],
  webServer: stack
    ? undefined
    : {
        command: 'pnpm dev',
        url: 'http://localhost:5173',
        reuseExistingServer: !process.env.CI,
      },
})
