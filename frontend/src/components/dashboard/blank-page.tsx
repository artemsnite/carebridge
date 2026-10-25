import { useCurrentCircle } from '@/components/circles/use-current-circle'
import { PageHeader } from './page-header'

/** Заготовка раздела, который ещё не сделан: только шапка, страница пустая. */
export function BlankPage({ title }: { title: string }) {
  const circle = useCurrentCircle()
  return <PageHeader eyebrow={circle.name} title={title} />
}
