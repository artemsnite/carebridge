import { useNavigate } from '@tanstack/react-router'
import { useEffect, useRef, useState } from 'react'
import type { Circle } from '@/api/generated/model'
import { IconButton } from '@/components/core'
import { ArrowDown01SharpIcon } from '@/components/icons/bulk/arrow-down-01-sharp'
import { Edit01Icon } from '@/components/icons/bulk/edit-01'
import { PlusSignIcon } from '@/components/icons/bulk/plus-sign'
import { Tick02Icon } from '@/components/icons/bulk/tick-02'
import { cn } from '@/lib/utils'

const item =
  'flex min-h-13 w-full items-center gap-2 py-2 pr-3.5 pl-2.5 text-left text-ink hover:bg-band focus-visible:outline-offset-1'

/**
 * Переключатель круга вверху боковой панели: текущий круг, меню с остальными и «Создать новый круг»,
 * карандаш — настройки круга. Без кругов показывает «Круга пока нет».
 */
export function CircleSwitcher({ current, circles }: { current?: Circle; circles: Circle[] }) {
  const navigate = useNavigate()
  const [open, setOpen] = useState(false)
  const ref = useRef<HTMLDivElement>(null)

  useEffect(() => {
    if (!open) return
    const onPointer = (event: MouseEvent) => {
      if (!ref.current?.contains(event.target as Node)) setOpen(false)
    }
    const onKey = (event: KeyboardEvent) => {
      if (event.key === 'Escape') setOpen(false)
    }
    document.addEventListener('mousedown', onPointer)
    document.addEventListener('keydown', onKey)
    return () => {
      document.removeEventListener('mousedown', onPointer)
      document.removeEventListener('keydown', onKey)
    }
  }, [open])

  const go = (action: () => void) => () => {
    setOpen(false)
    action()
  }

  return (
    <div ref={ref} className="relative mr-2 ml-3 flex items-center gap-0.5">
      <button
        type="button"
        aria-haspopup="menu"
        aria-expanded={open}
        onClick={() => setOpen(!open)}
        className="flex min-w-0 flex-1 items-center gap-1.5 rounded-sm border-[1.5px] border-transparent py-2 pr-1.5 pl-3 text-left text-ink-2 hover:border-rule-strong hover:bg-band hover:text-ink aria-expanded:border-rule-strong aria-expanded:bg-band aria-expanded:text-ink focus-visible:outline-offset-1"
      >
        <span className="flex min-w-0 flex-1 flex-col gap-0.5 text-sm leading-[1.35] text-ink-2">
          {current ? (
            <>
              <span className="cb-eyebrow">{current.name}</span>
              <b className="text-base font-semibold text-ink">{current.careRecipientName}</b>
            </>
          ) : (
            <>
              <span className="cb-eyebrow">Круг</span>
              <b className="text-base font-semibold text-ink">Круга пока нет</b>
            </>
          )}
        </span>
        <ArrowDown01SharpIcon
          size={22}
          className={cn('cb-icon transition-transform duration-(--dur-fast)', open && 'rotate-180')}
        />
      </button>

      {current && (
        <IconButton
          icon={Edit01Icon}
          label="Настройки круга"
          onClick={go(() =>
            navigate({ to: '/circles/$circleId/settings', params: { circleId: current.id } }),
          )}
        />
      )}

      {open && (
        <div
          role="menu"
          className="absolute top-[calc(100%+4px)] left-0 z-30 w-75 rounded-sm border-[1.5px] border-ink bg-sheet py-1.5"
        >
          {circles.map((circle) => (
            <button
              key={circle.id}
              type="button"
              role="menuitemradio"
              aria-checked={circle.id === current?.id}
              className={item}
              onClick={go(() =>
                navigate({ to: '/circles/$circleId/today', params: { circleId: circle.id } }),
              )}
            >
              <span className="grid w-6 flex-none place-items-center text-primary">
                {circle.id === current?.id && <Tick02Icon size={20} className="cb-icon" />}
              </span>
              <span className="flex min-w-0 flex-col gap-0.5 text-sm text-ink-2">
                <b className="text-base font-semibold text-ink">{circle.name}</b>
                <span className="truncate">{circle.careRecipientName}</span>
              </span>
            </button>
          ))}
          {circles.length > 0 && <div className="my-1.5 h-px bg-rule" />}
          <button
            type="button"
            role="menuitem"
            className={item}
            onClick={go(() => navigate({ to: '/circles/new' }))}
          >
            <span className="grid w-6 flex-none place-items-center text-primary">
              <PlusSignIcon size={20} className="cb-icon" />
            </span>
            <b className="text-base font-semibold">Создать новый круг</b>
          </button>
        </div>
      )}
    </div>
  )
}
