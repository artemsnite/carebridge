import { format } from 'date-fns'
import { ru } from 'date-fns/locale'
import type { CircleMember, InvitableRole, Invitation } from '@/api/generated/model'
import { Button, IconButton, Monogram } from '@/components/core'
import { Cancel01Icon } from '@/components/icons/bulk/cancel-01'
import { Clock01Icon } from '@/components/icons/bulk/clock-01'
import { INVITABLE_ROLES, ROLE_LABELS } from './roles'

const row = 'flex min-h-16 items-center gap-3.5 border-b border-rule px-(--gutter) py-2'
// почта без пробелов на телефоне иначе вылезает на роль — разрешаем перенос в любом месте
const who =
  'flex min-w-0 flex-1 flex-col gap-0.5 text-sm leading-[1.35] text-ink-2 [overflow-wrap:anywhere]'
const whoName = 'text-base font-semibold text-ink'

export interface MemberListProps {
  members: CircleMember[]
  /** Уже отправленные приглашения */
  invitations: Invitation[]
  /** Почты, которые пригласим при сохранении */
  draftInvites: string[]
  meId: string
  /** Владелец меняет роли, исключает и отзывает приглашения; остальные только смотрят */
  canManage: boolean
  /** Новые роли до сохранения: userId → роль */
  roles: Record<string, InvitableRole>
  /** Подпись у ещё не отправленного приглашения */
  draftNote: string
  onRoleChange: (userId: string, role: InvitableRole) => void
  onRemove: (userId: string) => void
  onRevoke: (invitationId: string) => void
  onDropDraft: (email: string) => void
}

/** Участники круга строками: монограмма, имя и контакт, роль, «убрать»; ниже — ожидающие приглашения. */
export function MemberList({
  members,
  invitations,
  draftInvites,
  meId,
  canManage,
  roles,
  draftNote,
  onRoleChange,
  onRemove,
  onRevoke,
  onDropDraft,
}: MemberListProps) {
  return (
    <div className="flex flex-col">
      {members.map((member) => {
        const isMe = member.userId === meId
        const editable = canManage && !isMe && member.role !== 'OWNER'
        const role = roles[member.userId] ?? member.role

        return (
          <div key={member.userId} className={row}>
            <Monogram name={member.name} size="sm" />
            {/* На телефоне роль — под контактом, иначе имени и почте остаётся меньше 100 px */}
            <div className="flex min-w-0 flex-1 flex-col items-start gap-2 md:flex-row md:items-center md:gap-3.5">
              <div className={who}>
                <b className={whoName}>
                  {member.name}
                  {isMe && ' (вы)'}
                </b>
                <span>
                  {member.email}
                  {member.phone && ` · ${member.phone}`}
                </span>
              </div>
              {editable ? (
                <select
                  aria-label={`Роль: ${member.name}`}
                  value={role}
                  onChange={(event) =>
                    onRoleChange(member.userId, event.target.value as InvitableRole)
                  }
                  className="min-h-11 flex-none cursor-pointer rounded-sm border-[1.5px] border-(--control-border) bg-sheet px-2.5 text-sm text-ink focus-visible:outline-offset-1"
                >
                  {INVITABLE_ROLES.map((value) => (
                    <option key={value} value={value}>
                      {ROLE_LABELS[value]}
                    </option>
                  ))}
                </select>
              ) : (
                <span className="flex-none text-sm text-ink-2 md:px-3">{ROLE_LABELS[role]}</span>
              )}
            </div>
            {editable ? (
              <IconButton
                icon={Cancel01Icon}
                label={`Убрать из круга: ${member.name}`}
                onClick={() => onRemove(member.userId)}
              />
            ) : (
              // пустое место под «убрать», чтобы роли стояли одной колонкой
              canManage && <span className="w-12 flex-none max-md:hidden" />
            )}
          </div>
        )
      })}

      {invitations.map((invitation) => (
        <PendingRow
          key={invitation.id}
          // Ссылка без адресата — её владелец переслал сам
          title={invitation.email ?? 'Ссылка-приглашение'}
          note={`Приглашение отправлено ${format(new Date(invitation.createdAt), 'd MMMM', { locale: ru })}`}
          onRevoke={canManage ? () => onRevoke(invitation.id) : undefined}
        />
      ))}

      {draftInvites.map((email) => (
        <PendingRow
          key={email}
          title={email}
          note={draftNote}
          onRevoke={() => onDropDraft(email)}
        />
      ))}
    </div>
  )
}

function PendingRow({
  title,
  note,
  onRevoke,
}: {
  title: string
  note: string
  onRevoke?: () => void
}) {
  return (
    <div className={row}>
      <span className="grid size-8 flex-none place-items-center rounded-full border-[1.5px] border-dashed border-pencil text-ink-2">
        <Clock01Icon size={18} className="cb-icon" />
      </span>
      <div className={who}>
        <b className={whoName}>{title}</b>
        <span>{note}</span>
      </div>
      {onRevoke && (
        <Button variant="quiet" size="sm" onClick={onRevoke}>
          Отозвать
        </Button>
      )}
    </div>
  )
}
