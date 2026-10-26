import { createFileRoute } from '@tanstack/react-router'
import { ensureCsrfCookie } from '@/api/session'
import { AuthLayout } from '@/components/auth/auth-layout'
import { RegisterForm } from '@/components/auth/register-form'

export const Route = createFileRoute('/register/')({
  beforeLoad: ({ context }) => ensureCsrfCookie(context.queryClient),
  component: RouteComponent,
})

function RouteComponent() {
  return (
    <AuthLayout>
      <RegisterForm />
    </AuthLayout>
  )
}
