import { createFileRoute, Link } from '@tanstack/react-router'
import { useMe } from '@/api/me'
import { useCurrentCircle } from '@/components/circles/use-current-circle'
import { buttonVariants } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { DiaryForm } from '@/components/diary/diary-form'
import { diaryRights } from '@/components/diary/use-diary'
import { EmptyState } from '@/components/feedback'

export const Route = createFileRoute('/circles/$circleId/diary/new/')({
  staticData: { subScreen: true },
  component: NewEntryPage,
})

/** «Запись в дневник» (LOG-01, LOG-02). Подопечный пишет самочувствие со своего экрана. */
function NewEntryPage() {
  const circle = useCurrentCircle()
  const me = useMe()
  if (diaryRights(circle, me.id).write) return <DiaryForm circle={circle} />

  return (
    <>
      <PageHeader eyebrow={circle.name} title="Запись в дневник" />
      <EmptyState
        title="Дневник ведёт семья"
        text="Рассказать о самочувствии можно кнопкой «Как я себя чувствую» на главном экране."
        action={
          <Link
            to="/elder/$circleId"
            params={{ circleId: circle.id }}
            className={buttonVariants({ variant: 'secondary' })}
          >
            На главный экран
          </Link>
        }
      />
    </>
  )
}
