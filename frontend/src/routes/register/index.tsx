import { createFileRoute } from '@tanstack/react-router'
import { ensureCsrfCookie } from '@/api/session'
import { AuthLayout } from '@/components/auth/auth-layout'
import { RegisterForm } from '@/components/auth/register-form'
import { validateRedirectSearch } from '@/lib/redirect'

export const Route = createFileRoute('/register/')({
  validateSearch: validateRedirectSearch,
  beforeLoad: ({ context }) => ensureCsrfCookie(context.queryClient),
  component: RouteComponent,
})

function RouteComponent() {
  return (
    <AuthLayout>
      <RegisterForm redirect={Route.useSearch().redirect} />
    </AuthLayout>
  )
}
