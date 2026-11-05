import { createFileRoute } from '@tanstack/react-router'
import { ensureCsrfCookie } from '@/api/session'
import { AuthLayout } from '@/components/auth/auth-layout'
import { ResetPasswordForm } from '@/components/auth/reset-password-form'

/** Ссылка из письма: `/reset-password?token=<токен>` (AUTH-03) */
export const Route = createFileRoute('/reset-password/')({
  validateSearch: (search): { token: string } => ({
    token: typeof search.token === 'string' ? search.token : '',
  }),
  beforeLoad: ({ context }) => ensureCsrfCookie(context.queryClient),
  component: ResetPasswordPage,
})

function ResetPasswordPage() {
  const { token } = Route.useSearch()
  return (
    <AuthLayout>
      <ResetPasswordForm token={token} />
    </AuthLayout>
  )
}
