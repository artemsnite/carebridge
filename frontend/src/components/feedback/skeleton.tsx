import type { CSSProperties } from 'react'
import { cn } from '@/lib/utils'

/** Карандашная линия на месте текста, который ещё грузится. */
export function Skeleton({
  width = '100%',
  height = 12,
  className,
  style,
}: {
  width?: number | string
  height?: number
  className?: string
  style?: CSSProperties
}) {
  return (
    <span className={cn('cb-skel', className)} style={{ width, height, ...style }} aria-hidden />
  )
}

/** Строка-заготовка той же формы, что строка записи: время на поле, две линии текста. */
export function SkeletonRow({ lines = 2 }: { lines?: number }) {
  return (
    <div className="cb-row" aria-hidden>
      <div className="cb-row__gutter">
        <Skeleton width={44} height={16} />
      </div>
      <div className="cb-row__body flex flex-col gap-2.5 pt-4">
        <Skeleton width="62%" height={14} />
        {Array.from({ length: lines - 1 }, (_, i) => (
          // biome-ignore lint/suspicious/noArrayIndexKey: строки-заготовки одинаковые и не меняются местами
          <Skeleton key={i} width={i % 2 ? '35%' : '48%'} height={10} />
        ))}
      </div>
    </div>
  )
}

/** Список строк-заготовок: экран при первой загрузке. Скринридеру — «Загружаем». */
export function SkeletonList({ rows = 3, className }: { rows?: number; className?: string }) {
  return (
    <div className={cn('cb-list', className)} role="status" aria-busy="true" aria-label="Загружаем">
      {Array.from({ length: rows }, (_, i) => (
        // biome-ignore lint/suspicious/noArrayIndexKey: строки-заготовки одинаковые и не меняются местами
        <SkeletonRow key={i} />
      ))}
    </div>
  )
}
