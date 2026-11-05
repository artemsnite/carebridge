import { createFileRoute } from '@tanstack/react-router'
import { CircleForm } from '@/components/circles/circle-form'

export const Route = createFileRoute('/circles/new/')({
  staticData: { subScreen: true },
  component: NewCirclePage,
})

/** Новый круг: о ком заботитесь и кого позвать (US-03, CIRCLE-01) */
function NewCirclePage() {
  return <CircleForm />
}
