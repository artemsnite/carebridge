import { createFileRoute } from '@tanstack/react-router'
import { ensureCsrfCookie } from '@/api/session'
import { AuthLayout } from '@/components/auth/auth-layout'
import { LoginForm } from '@/components/auth/login-form'
import { validateRedirectSearch } from '@/lib/redirect'

export const Route = createFileRoute('/login/')({
  validateSearch: validateRedirectSearch,
  beforeLoad: ({ context }) => ensureCsrfCookie(context.queryClient),
  component: RouteComponent,
})

function RouteComponent() {
  return (
    <AuthLayout>
      <LoginForm redirect={Route.useSearch().redirect} />
    </AuthLayout>
  )
}
