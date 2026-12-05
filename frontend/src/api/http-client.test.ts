import { HttpResponse, http } from 'msw'
import { server } from '@/mocks/server'
import { HttpError, httpClient } from './http-client'
import { readProblem } from './problem'

describe('httpClient на fetch', () => {
  afterEach(() => {
    // biome-ignore lint/suspicious/noDocumentCookie: тест читает cookie так же, как браузер
    document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT'
  })

  it('CSRF из cookie, JSON и параметры без пустых', async () => {
    // biome-ignore lint/suspicious/noDocumentCookie: cookie ставит сервер, здесь — тест
    document.cookie = 'XSRF-TOKEN=abc%3D1'
    const seen: { url?: URL; csrf?: string | null; body?: unknown } = {}
    server.use(
      http.post('*/api/v1/probe', async ({ request }) => {
        seen.url = new URL(request.url)
        seen.csrf = request.headers.get('X-XSRF-TOKEN')
        seen.body = await request.json()
        return HttpResponse.json({ ok: true })
      }),
    )
    const result = await httpClient<{ ok: boolean }>({
      url: '/probe',
      method: 'POST',
      params: { from: '2026-12-01', cursor: undefined, limit: 5 },
      data: { mood: 'GOOD' },
    })
    expect(result).toEqual({ ok: true })
    expect(seen.csrf).toBe('abc=1')
    expect(seen.url?.search).toBe('?from=2026-12-01&limit=5')
    expect(seen.body).toEqual({ mood: 'GOOD' })
  })

  it('FormData уходит с границей multipart, а не с заголовком из спецификации', async () => {
    const seen: { type?: string | null } = {}
    server.use(
      http.put('*/api/v1/photo', ({ request }) => {
        seen.type = request.headers.get('Content-Type')
        return new HttpResponse(null, { status: 204 })
      }),
    )
    const form = new FormData()
    form.append('file', new Blob(['x'], { type: 'image/jpeg' }), 'a.jpg')
    const result = await httpClient({
      url: '/photo',
      method: 'PUT',
      headers: { 'Content-Type': 'multipart/form-data' },
      data: form,
    })
    expect(result).toBeUndefined()
    expect(seen.type).toMatch(/^multipart\/form-data; boundary=/)
  })

  it('ошибка с телом RFC 7807 читается readProblem', async () => {
    server.use(
      http.post('*/api/v1/probe', () =>
        HttpResponse.json({ title: 'Уже взял Олег', status: 409 }, { status: 409 }),
      ),
    )
    const error = await httpClient({ url: '/probe', method: 'POST' }).catch((e: unknown) => e)
    expect(error).toBeInstanceOf(HttpError)
    expect(readProblem(error)).toMatchObject({ status: 409, message: 'Уже взял Олег' })
  })

  it('нет сети — своя фраза', async () => {
    server.use(http.get('*/api/v1/probe', () => HttpResponse.error()))
    const error = await httpClient({ url: '/probe', method: 'GET' }).catch((e: unknown) => e)
    expect(readProblem(error).message).toMatch(/Нет связи/)
  })
})
