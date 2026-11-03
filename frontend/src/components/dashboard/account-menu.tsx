import { Link } from '@tanstack/react-router'
import { useCallback, useRef, useState } from 'react'
import { useMe } from '@/api/me'
import { useSignOut } from '@/api/session'
import { Monogram } from '@/components/core'
import { Logout03Icon } from '@/components/icons/bulk/logout-03'
import { UserCircleIcon } from '@/components/icons/bulk/user-circle'
import { useDismiss } from '@/lib/use-dismiss'

/**
 * Кто вошёл — на телефоне, где нет нижней строки боковой панели: монограмма открывает меню
 * с именем, почтой, «Профиль» и «Выйти». Меню устроено как у переключателя круга.
 */
export function AccountMenu() {
  const me = useMe()
  const signOut = useSignOut()
  const [open, setOpen] = useState(false)
  const close = useCallback(() => setOpen(false), [])
  const ref = useRef<HTMLDivElement>(null)
  useDismiss(ref, open, close)

  return (
    <div ref={ref} className="relative flex-none">
      <button
        type="button"
        aria-haspopup="menu"
        aria-expanded={open}
        aria-label={`Аккаунт: ${me.name}`}
        onClick={() => setOpen(!open)}
        className="grid size-(--touch-min) place-items-center rounded-sm hover:bg-band aria-expanded:bg-band focus-visible:outline-offset-1"
      >
        <Monogram name={me.name} src={me.photoUrl} size="sm" />
      </button>

      {open && (
        <div
          role="menu"
          className="absolute top-[calc(100%+4px)] right-0 z-30 w-70 max-w-[calc(100vw-24px)] rounded-sm border-[1.5px] border-ink bg-sheet py-1.5"
        >
          <div className="flex flex-col gap-0.5 px-3.5 py-2 text-sm text-ink-2">
            <b className="truncate text-base font-semibold text-ink">{me.name}</b>
            <span className="truncate">{me.email}</span>
          </div>
          <div className="my-1.5 h-px bg-rule" />
          <Link
            to="/profile"
            role="menuitem"
            onClick={close}
            className="flex min-h-13 w-full items-center gap-2 py-2 pr-3.5 pl-2.5 text-left text-ink no-underline hover:bg-band focus-visible:outline-offset-1"
          >
            <span className="grid w-6 flex-none place-items-center text-primary">
              <UserCircleIcon size={20} className="cb-icon" />
            </span>
            <b className="text-base font-semibold">Профиль</b>
          </Link>
          <button
            type="button"
            role="menuitem"
            disabled={signOut.isPending}
            onClick={() => signOut.mutate()}
            className="flex min-h-13 w-full items-center gap-2 py-2 pr-3.5 pl-2.5 text-left text-ink hover:bg-band focus-visible:outline-offset-1"
          >
            <span className="grid w-6 flex-none place-items-center text-primary">
              <Logout03Icon size={20} className="cb-icon" />
            </span>
            <b className="text-base font-semibold">Выйти</b>
          </button>
        </div>
      )}
    </div>
  )
}
