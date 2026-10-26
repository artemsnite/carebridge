import { createFileRoute } from '@tanstack/react-router'
import { ensureCsrfCookie } from '@/api/session'
import { AuthLayout } from '@/components/auth/auth-layout'
import { LoginForm } from '@/components/auth/login-form'

export const Route = createFileRoute('/login/')({
  beforeLoad: ({ context }) => ensureCsrfCookie(context.queryClient),
  component: RouteComponent,
})

function RouteComponent() {
  return (
    <AuthLayout>
      <LoginForm />
    </AuthLayout>
  )
}
