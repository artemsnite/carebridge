/**
 * Единственное место, где настраивается транспорт к API — `fetch` без библиотек (ADR-019):
 * axios добавлял 18 КБ gzip к каждому экрану, а экран подопечного должен уложиться в 150 КБ
 * (PERF-03). Сессия живёт в httpOnly-cookie, токенов в JS нет; CSRF — как у Spring Security:
 * cookie `XSRF-TOKEN` уходит обратно в заголовке `X-XSRF-TOKEN` (ADR-015).
 */

const BASE_URL = '/api/v1'

/** То, что передаёт сгенерированный orval клиент (см. orval.config.ts) */
export interface RequestConfig {
  url: string
  method: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'
  params?: Record<string, unknown>
  data?: unknown
  headers?: Record<string, string>
  signal?: AbortSignal
}

/** Ответ сервера с ошибкой (не 2xx) или его отсутствие — `response` пуст, если сети не было */
export class HttpError<T = unknown> extends Error {
  constructor(
    readonly response?: { status: number; data: T },
    options?: ErrorOptions,
  ) {
    super(response ? `HTTP ${response.status}` : 'Нет ответа от сервера', options)
    this.name = 'HttpError'
  }
}

export function isHttpError<T = unknown>(error: unknown): error is HttpError<T> {
  return error instanceof HttpError
}

function readCookie(name: string) {
  const prefix = `${name}=`
  const found = document.cookie.split('; ').find((item) => item.startsWith(prefix))
  return found ? decodeURIComponent(found.slice(prefix.length)) : undefined
}

function buildUrl(path: string, params?: Record<string, unknown>) {
  // от origin страницы: в тестах (jsdom + fetch из Node) относительный адрес не разбирается
  const url = new URL(`${BASE_URL}${path}`, window.location.origin)
  for (const [key, value] of Object.entries(params ?? {})) {
    if (value === undefined || value === null) continue
    for (const item of Array.isArray(value) ? value : [value]) {
      url.searchParams.append(key, String(item))
    }
  }
  return url
}

async function readBody(response: Response) {
  const text = await response.text()
  if (!text) return undefined
  return response.headers.get('Content-Type')?.includes('json') ? JSON.parse(text) : text
}

/** Мутатор для сгенерированного orval клиента */
export const httpClient = async <T>(config: RequestConfig): Promise<T> => {
  const headers = new Headers(config.headers)
  let body: BodyInit | undefined
  if (config.data instanceof FormData) {
    // границу multipart браузер ставит сам — заголовок из спецификации её бы потерял
    headers.delete('Content-Type')
    body = config.data
  } else if (config.data !== undefined) {
    headers.set('Content-Type', 'application/json')
    body = JSON.stringify(config.data)
  }
  const csrf = readCookie('XSRF-TOKEN')
  if (csrf) headers.set('X-XSRF-TOKEN', csrf)

  let response: Response
  try {
    response = await fetch(buildUrl(config.url, config.params), {
      method: config.method,
      headers,
      body,
      credentials: 'same-origin',
      signal: config.signal,
    })
  } catch (error) {
    // отмену запроса (react-query, уход со страницы) пробрасываем как есть
    if (config.signal?.aborted) throw error
    throw new HttpError(undefined, { cause: error })
  }

  const data = await readBody(response).catch(() => undefined)
  if (!response.ok) throw new HttpError({ status: response.status, data })
  return data as T
}
