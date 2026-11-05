import { createFileRoute, Link } from '@tanstack/react-router'
import { AuthLayout } from '@/components/auth/auth-layout'

/**
 * Приглашение в круг по ссылке из письма или по коду с экрана «Без круга».
 * Пока заготовка: превью круга, вход или регистрация и вступление — задача CIRCLE-02 (#31).
 */
export const Route = createFileRoute('/invite/$token/')({
  component: InvitePage,
})

function InvitePage() {
  return (
    <AuthLayout>
      <div className="flex max-w-[375px] flex-col gap-4">
        <h1 className="font-serif text-4xl font-semibold tracking-tight text-ink">Приглашение</h1>
        <p className="text-base text-ink-2">
          Вступить в круг по приглашению пока нельзя — эта страница появится совсем скоро.
        </p>
        <Link
          to="/circles"
          className="font-semibold text-(--text-link) underline decoration-2 underline-offset-4"
        >
          Вернуться
        </Link>
      </div>
    </AuthLayout>
  )
}
