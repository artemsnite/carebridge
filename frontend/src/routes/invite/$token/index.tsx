import { createFileRoute } from '@tanstack/react-router'
import { ensureCsrfCookie } from '@/api/session'
import { AuthLayout } from '@/components/auth/auth-layout'
import { Invitation } from '@/components/circles/invitation'

/**
 * Приглашение в круг по ссылке из письма или по коду с экрана «Без круга» (CIRCLE-02).
 * Открывается и без входа: Борис видит, куда его зовут, ещё до регистрации.
 */
export const Route = createFileRoute('/invite/$token/')({
  beforeLoad: ({ context }) => ensureCsrfCookie(context.queryClient),
  component: InvitePage,
})

function InvitePage() {
  const { token } = Route.useParams()
  return (
    <AuthLayout>
      <Invitation token={token} />
    </AuthLayout>
  )
}
