import { writeFileSync } from 'node:fs'
import { expect, type Page, test } from '@playwright/test'
import { inviteAndJoin, startOwner, uniqueEmail } from '../stack/helpers'

/**
 * Замер PERF-05: доставка тревоги онлайн-участнику, p95 ≤ 3 с при опросе (ADR-005).
 * Борис поднимает тревогу запросом `POST /sos` из своей вкладки, Анна держит открытым «Сегодня»;
 * время — от отправки запроса до появления экрана тревоги у Анны. После каждого замера Анна
 * закрывает тревогу. Запуск: `PERF_RUNS=100 E2E_BASE_URL=… pnpm test:e2e --project perf`.
 */
const RUNS = Number(process.env.PERF_RUNS ?? 100)

/** Запрос из вкладки с её cookie и CSRF, как это делает приложение */
async function api(page: Page, method: string, path: string, body?: unknown, headers = {}) {
  return page.evaluate(
    async ({ method, path, body, headers }) => {
      const csrf = document.cookie.match(/XSRF-TOKEN=([^;]+)/)?.[1]
      const response = await fetch(`/api/v1${path}`, {
        method,
        headers: {
          'Content-Type': 'application/json',
          ...(csrf && { 'X-XSRF-TOKEN': decodeURIComponent(csrf) }),
          ...headers,
        },
        body: body === undefined ? undefined : JSON.stringify(body),
      })
      if (!response.ok) throw new Error(`${method} ${path}: ${response.status}`)
      return response.status === 204 ? undefined : response.json()
    },
    { method, path, body, headers },
  )
}

function percentile(sorted: number[], p: number) {
  return sorted[Math.min(sorted.length - 1, Math.ceil((p / 100) * sorted.length) - 1)]
}

test('PERF-05: тревога у второго участника, p95 ≤ 3 с', async ({ browser }) => {
  test.setTimeout(RUNS * 15_000 + 120_000)

  const anna = await (await browser.newContext()).newPage()
  const boris = await (await browser.newContext()).newPage()
  const circleId = await startOwner(anna, 'Анна Петрова', uniqueEmail('anna-perf'))
  await inviteAndJoin(anna, boris, circleId, {
    name: 'Борис',
    email: uniqueEmail('boris-perf'),
    role: 'RELATIVE',
  })
  await anna.goto(`/circles/${circleId}/today`)
  await expect(anna.getByRole('heading', { level: 1 })).toBeVisible()

  const alarm = anna.getByRole('alertdialog')
  const times: number[] = []
  for (let run = 0; run < RUNS; run++) {
    const started = Date.now()
    const alert = (await api(
      boris,
      'POST',
      `/circles/${circleId}/sos`,
      {},
      {
        'Idempotency-Key': crypto.randomUUID(),
      },
    )) as { id: string }
    await expect(alarm).toBeVisible({ timeout: 10_000 })
    times.push(Date.now() - started)

    await api(anna, 'POST', `/circles/${circleId}/sos/${alert.id}/resolve`, {
      comment: `замер ${run + 1}`,
    })
    await expect(alarm).toBeHidden({ timeout: 10_000 })
    // разносим запуски по фазе опроса (2 с), иначе все попадут в один и тот же момент цикла
    await anna.waitForTimeout(Math.random() * 2000)
  }

  const sorted = [...times].sort((a, b) => a - b)
  const report = {
    runs: RUNS,
    p50: percentile(sorted, 50),
    p95: percentile(sorted, 95),
    max: sorted.at(-1),
    min: sorted[0],
    measuredAt: new Date().toISOString(),
    baseURL: test.info().project.use.baseURL,
  }
  console.log(`PERF-05 ${JSON.stringify(report)}`)
  writeFileSync(
    test.info().outputPath('perf-05.json'),
    JSON.stringify({ ...report, times }, null, 2),
  )
  expect(report.p95).toBeLessThanOrEqual(3000)
})
