import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { createRouter, RouterProvider } from '@tanstack/react-router'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { routeTree } from './routeTree.gen'
import './styles/globals.css'

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      retry: 1,
      refetchOnWindowFocus: false,
    },
  },
})

const router = createRouter({ routeTree, context: { queryClient } })

declare module '@tanstack/react-router' {
  interface Register {
    router: typeof router
  }
}

/**
 * В dev, пока нет бэкенда, API отвечают моки orval через MSW. Выключаются VITE_API_MOCKS=off.
 * Ждём запуска воркера до первого рендера, иначе первые запросы уйдут мимо моков в прокси.
 */
async function enableMocks() {
  if (!import.meta.env.DEV || import.meta.env.VITE_API_MOCKS === 'off') {
    return
  }
  const mocks = await import('./mocks/browser')
  await mocks.worker.start({ onUnhandledFrame: 'bypass' })
  // Для ручных проверок состояний из консоли:
  // __msw.worker.use(__msw.http.get('/api/v1/circles/:id', () => __msw.HttpResponse.json({}, { status: 404 })))
  Object.assign(window, { __msw: mocks })
}

const rootElement = document.getElementById('root')
if (!rootElement) {
  throw new Error('Не найден элемент #root')
}

await enableMocks()

createRoot(rootElement).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <RouterProvider router={router} />
    </QueryClientProvider>
  </StrictMode>,
)
