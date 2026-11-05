import type { QueryClient } from '@tanstack/react-query'
import { createRootRouteWithContext, Link, Outlet, useRouter } from '@tanstack/react-router'
import { buttonVariants } from '@/components/core'
import { EmptyState, LoadError } from '@/components/feedback'
import { Logo } from '@/components/logo'

export interface RouterContext {
  queryClient: QueryClient
}

export const Route = createRootRouteWithContext<RouterContext>()({
  component: RootLayout,
  notFoundComponent: NotFoundPage,
  errorComponent: RootError,
})

function RootLayout() {
  return (
    <div className="min-h-dvh bg-background text-foreground">
      <Outlet />
    </div>
  )
}

function NotFoundPage() {
  return (
    <div className="flex flex-col gap-8 py-8 [--gutter:20px] md:[--gutter:32px]">
      <Logo className="px-(--gutter)" />
      <EmptyState
        title="Такой страницы нет"
        text="Возможно, ссылка устарела. Тетрадь вашего круга — на главной."
        action={
          <Link to="/" className={buttonVariants({ variant: 'secondary' })}>
            На главную
          </Link>
        }
      />
    </div>
  )
}

/** Ошибка, которую не поймал ни один экран: сервер не ответил при загрузке страницы. */
function RootError() {
  const router = useRouter()
  return (
    <div className="flex flex-col gap-8 py-8 [--gutter:20px] md:[--gutter:32px]">
      <Logo className="px-(--gutter)" />
      <LoadError onRetry={() => router.invalidate()} />
    </div>
  )
}
