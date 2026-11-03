import { type FormEvent, useId, useState } from 'react'
import type { InvitableRole } from '@/api/generated/model'
import { Button } from '@/components/core'
import { Input } from '@/components/forms'
import { PlusSignIcon } from '@/components/icons/bulk/plus-sign'
import { INVITABLE_ROLES, ROLE_LABELS } from './roles'
import { inviteEmailSchema } from './schemas'

/**
 * Строка «Пригласить» под списком участников. Приглашение не уходит сразу — копится до «Сохранить»
 * (или «Создать круг»), как и остальные правки на экране.
 *
 * В макете «Почта или телефон», но API приглашает только по почте (CreateInvitationRequest.email).
 * Роль выбирается сразу (в макете её нет, но без неё сиделку пришлось бы звать родственником и
 * понижать — а до понижения она видела бы больше, чем ей положено).
 */
export function InviteForm({
  taken,
  onInvite,
}: {
  /** Почты, которые уже в круге или приглашены */
  taken: string[]
  onInvite: (email: string, role: InvitableRole) => void
}) {
  const id = useId()
  const [value, setValue] = useState('')
  const [role, setRole] = useState<InvitableRole>('RELATIVE')
  const [error, setError] = useState<string>()

  const submit = (event: FormEvent) => {
    event.preventDefault()
    const parsed = inviteEmailSchema.safeParse(value)
    if (!parsed.success) {
      setError(parsed.error.issues[0]?.message)
      return
    }
    const email = parsed.data.toLowerCase()
    if (taken.includes(email)) {
      setError('Этот человек уже в круге или приглашён')
      return
    }
    onInvite(email, role)
    setValue('')
    setError(undefined)
  }

  return (
    <form
      onSubmit={submit}
      noValidate
      className="flex max-w-[800px] flex-wrap items-start gap-2.5 px-(--gutter) pt-4 pb-2"
    >
      <Input
        aria-label="Почта нового участника"
        type="email"
        inputMode="email"
        autoComplete="off"
        placeholder="Почта"
        value={value}
        error={error}
        onChange={(event) => {
          setValue(event.target.value)
          setError(undefined)
        }}
        className="min-w-45 flex-1"
      />
      <div className="cb-field w-auto">
        <div className="cb-field__control">
          <select
            id={`${id}-role`}
            aria-label="Роль нового участника"
            className="cb-field__input"
            value={role}
            onChange={(event) => setRole(event.target.value as InvitableRole)}
          >
            {INVITABLE_ROLES.map((value) => (
              <option key={value} value={value}>
                {ROLE_LABELS[value]}
              </option>
            ))}
          </select>
        </div>
      </div>
      <Button
        type="submit"
        variant="secondary"
        icon={PlusSignIcon}
        disabled={!value.trim()}
        className="min-h-13"
      >
        Пригласить
      </Button>
    </form>
  )
}
