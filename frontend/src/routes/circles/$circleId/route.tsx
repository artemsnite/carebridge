import { createFileRoute, Link, useRouter } from '@tanstack/react-router'
import { getGetCircleQueryOptions } from '@/api/generated'
import { readProblem } from '@/api/problem'
import { buttonVariants } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { EmptyState, LoadError, Skeleton, SkeletonList } from '@/components/feedback'
import { rememberLastCircle } from '@/lib/last-circle'

/**
 * Всё внутри круга. Круг грузится до экранов раздела: дальше `useCurrentCircle()` берёт его из кеша.
 * Чужой или несуществующий круг сервер отдаёт `404` (SEC-03) — показываем «Круг не найден».
 */
export const Route = createFileRoute('/circles/$circleId')({
  loader: async ({ context, params }) => {
    await context.queryClient.ensureQueryData(getGetCircleQueryOptions(params.circleId))
    rememberLastCircle(params.circleId)
  },
  pendingComponent: CirclePending,
  errorComponent: CircleError,
})

function CirclePending() {
  return (
    <>
      <div className="flex flex-col gap-2.5 px-(--gutter) pt-4 pb-6 md:pt-9">
        <Skeleton width={120} height={12} />
        <Skeleton width="45%" height={28} />
      </div>
      <SkeletonList />
    </>
  )
}

function CircleError({ error }: { error: unknown }) {
  const router = useRouter()

  if (readProblem(error).status === 404) {
    return (
      <>
        <PageHeader eyebrow="Круг" title="Круг не найден" />
        <EmptyState
          title="Такого круга у вас нет"
          text="Возможно, ссылка устарела или вас исключили из круга. Если это ошибка — попросите организатора пригласить вас снова."
          action={
            <Link to="/circles" className={buttonVariants({ variant: 'secondary' })}>
              К моим кругам
            </Link>
          }
        />
      </>
    )
  }

  return (
    <div className="pt-8">
      <LoadError onRetry={() => router.invalidate()} />
    </div>
  )
}
