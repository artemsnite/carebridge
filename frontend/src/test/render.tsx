import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import {
  createMemoryHistory,
  createRootRoute,
  createRoute,
  createRouter,
  RouterProvider,
} from '@tanstack/react-router'
import { render } from '@testing-library/react'
import type { ReactNode } from 'react'

/**
 * Рендер компонента со всем, что нужно экранам: QueryClient (без повторов, чтобы ошибки
 * приходили сразу) и роутер в памяти — для Link и useNavigate. Остальные адреса — пустые страницы.
 */
export async function renderWithProviders(ui: ReactNode, { path = '/' } = {}) {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  })
  const rootRoute = createRootRoute()
  const page = createRoute({ getParentRoute: () => rootRoute, path, component: () => ui })
  const anyPage = createRoute({ getParentRoute: () => rootRoute, path: '$', component: () => null })
  const router = createRouter({
    routeTree: rootRoute.addChildren([page, anyPage]),
    history: createMemoryHistory({ initialEntries: [path] }),
    context: { queryClient },
  })

  render(
    <QueryClientProvider client={queryClient}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  )
  await router.load()
  // элементы ищем через screen из @testing-library/react
  return { router, queryClient }
}
