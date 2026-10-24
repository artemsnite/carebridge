import type { ComponentProps } from 'react'
import { cn } from '@/lib/utils'

/** Жёлтый маркер под чернилами — «ждёт внимания». Никогда не опасность и не цвет текста сам по себе. */
export function Mark({ className, ...props }: ComponentProps<'mark'>) {
  return <mark className={cn('cb-mark', className)} {...props} />
}
