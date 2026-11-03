import { useCurrentCircle } from '@/components/circles/use-current-circle'
import { EmptyState } from '@/components/feedback'
import { PageHeader } from './page-header'

/** Раздел, который ещё не сделан: шапка и пустая страница с честным «появится позже». */
export function BlankPage({ title }: { title: string }) {
  const circle = useCurrentCircle()
  return (
    <>
      <PageHeader eyebrow={circle.name} title={title} />
      <EmptyState
        title="Страница пока пустая"
        text="Этот раздел тетради появится в одном из следующих обновлений."
      />
    </>
  )
}
