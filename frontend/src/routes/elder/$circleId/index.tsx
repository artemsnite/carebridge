import { createFileRoute, Link, useRouter } from '@tanstack/react-router'
import { getGetCircleQueryOptions, useGetCircleSuspense } from '@/api/generated'
import { readProblem } from '@/api/problem'
import { requireSession } from '@/api/session'
import { buttonVariants } from '@/components/core'
import { ElderScreen } from '@/components/elder/elder-screen'
import { EmptyState, LoadError } from '@/components/feedback'
import { rememberLastCircle } from '@/lib/last-circle'

/**
 * Режим подопечного (SENIOR-01) — отдельный адрес без боковой панели, вкладок и меню.
 * Подопечный (роль `RECIPIENT`) попадает сюда сам с «Сегодня»; семья может открыть этот адрес
 * на планшете мамы, чтобы проверить, как он выглядит.
 */
export const Route = createFileRoute('/elder/$circleId/')({
  beforeLoad: ({ context }) => requireSession(context.queryClient),
  loader: async ({ context, params }) => {
    await context.queryClient.ensureQueryData(getGetCircleQueryOptions(params.circleId))
    rememberLastCircle(params.circleId)
  },
  component: ElderPage,
  errorComponent: ElderError,
})

function ElderPage() {
  const { circleId } = Route.useParams()
  const circle = useGetCircleSuspense(circleId).data
  return <ElderScreen circle={circle} />
}

function ElderError({ error }: { error: unknown }) {
  const router = useRouter()
  return (
    <div className="cb-elder flex min-h-dvh flex-col justify-center gap-6 bg-page py-10">
      {readProblem(error).status === 404 ? (
        <EmptyState
          title="Круг не найден"
          text="Попросите семью прислать новое приглашение."
          action={
            <Link to="/" className={buttonVariants({ variant: 'secondary', size: 'lg' })}>
              На главную
            </Link>
          }
        />
      ) : (
        <LoadError onRetry={() => router.invalidate()} />
      )}
    </div>
  )
}
