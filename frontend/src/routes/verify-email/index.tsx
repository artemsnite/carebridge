import { createFileRoute } from '@tanstack/react-router'
import { ensureCsrfCookie } from '@/api/session'
import { AuthLayout } from '@/components/auth/auth-layout'
import { VerifyEmail } from '@/components/auth/verify-email'

/** Ссылка из письма: `/verify-email?token=<токен>` (AUTH-01) */
export const Route = createFileRoute('/verify-email/')({
  validateSearch: (search): { token: string } => ({
    token: typeof search.token === 'string' ? search.token : '',
  }),
  beforeLoad: ({ context }) => ensureCsrfCookie(context.queryClient),
  component: VerifyEmailPage,
})

function VerifyEmailPage() {
  const { token } = Route.useSearch()
  return (
    <AuthLayout>
      <VerifyEmail token={token} />
    </AuthLayout>
  )
}
