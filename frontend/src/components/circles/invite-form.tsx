import { type FormEvent, useState } from 'react'
import { Button } from '@/components/core'
import { Input } from '@/components/forms'
import { PlusSignIcon } from '@/components/icons/bulk/plus-sign'
import { inviteEmailSchema } from './schemas'

/**
 * Строка «Пригласить» под списком участников. Приглашение не уходит сразу — копится до «Сохранить»
 * (или «Создать круг»), как и остальные правки на экране.
 *
 * В макете «Почта или телефон», но API приглашает только по почте (CreateInvitationRequest.email).
 */
export function InviteForm({
  taken,
  onInvite,
}: {
  /** Почты, которые уже в круге или приглашены */
  taken: string[]
  onInvite: (email: string) => void
}) {
  const [value, setValue] = useState('')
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
    onInvite(email)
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
