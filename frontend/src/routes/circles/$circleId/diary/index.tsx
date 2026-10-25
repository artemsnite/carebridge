import { createFileRoute } from '@tanstack/react-router'
import { BlankPage } from '@/components/dashboard/blank-page'

export const Route = createFileRoute('/circles/$circleId/diary/')({
  component: DiaryPage,
})

/** Раздел появится в следующих спринтах */
function DiaryPage() {
  return <BlankPage title="Дневник" />
}
