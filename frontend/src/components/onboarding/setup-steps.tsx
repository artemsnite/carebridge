import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import {
  createInvitation,
  getListInvitationsQueryKey,
  revokeInvitation,
  useListInvitations,
  useListMedications,
} from '@/api/generated'
import type { Circle, CircleMember, InvitableRole } from '@/api/generated/model'
import { useMe } from '@/api/me'
import { readProblem } from '@/api/problem'
import { InviteForm } from '@/components/circles/invite-form'
import { MemberList, rememberInvitation } from '@/components/circles/member-list'
import { Button } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { PlusSignIcon } from '@/components/icons/bulk/plus-sign'
import { describeDose, describeSchedule } from '@/components/meds/labels'
import { MedicationForm } from '@/components/meds/medication-form'
import { SectionRule } from '@/components/navigation'
import { dative, lowerFirst } from '@/lib/names'

/*
 * Шаги 2 и 3 мастера первого круга (ONB-01). Всё сохраняется сразу: закрыть мастер можно на
 * любом шаге, а «Пропустить» есть, пока на шаге ничего не добавлено.
 */

/** Кнопки шага внизу, как у форм: главное действие и «Пропустить» */
function StepFooter({
  next,
  onNext,
  canSkip,
}: {
  next: string
  onNext: () => void
  canSkip: boolean
}) {
  return (
    <div className="sticky bottom-0 z-2 mt-auto flex flex-wrap items-center gap-3 border-t border-rule-strong bg-sheet px-(--gutter) py-3.5">
      <Button onClick={onNext}>{next}</Button>
      {canSkip && (
        <Button variant="quiet" onClick={onNext}>
          Пропустить
        </Button>
      )}
    </div>
  )
}

export function MedsStep({ circle, onNext }: { circle: Circle; onNext: () => void }) {
  const medications = useListMedications(circle.id).data ?? []
  const [adding, setAdding] = useState(false)
  const calledAs = lowerFirst(circle.name)

  if (adding) {
    return (
      <MedicationForm
        circle={circle}
        eyebrow="Шаг 2 из 3 · Лекарства"
        onDone={() => setAdding(false)}
      />
    )
  }

  return (
    <div className="flex flex-1 flex-col">
      <PageHeader eyebrow="Шаг 2 из 3" title={`Какие лекарства пьёт ${calledAs}`} />
      <p className="m-0 max-w-[36em] px-(--gutter) pb-5 text-base text-ink-2">
        По расписанию придут напоминания, а если приём пропущен — предупредим семью. Можно добавить
        одно главное сейчас, остальные — потом в «Лекарствах».
      </p>
      {medications.length > 0 && (
        <>
          <SectionRule label={`Добавлено · ${medications.length}`} />
          <ul className="cb-list m-0 list-none p-0">
            {medications.map((medication) => (
              <li key={medication.id} className="cb-row">
                <span className="cb-row__body block">
                  <span className="cb-row__title block">{medication.name}</span>
                  <span className="cb-row__meta block">
                    {[describeDose(medication), describeSchedule(medication.schedule)]
                      .filter(Boolean)
                      .join(' · ')}
                  </span>
                </span>
              </li>
            ))}
          </ul>
        </>
      )}
      <div className="px-(--gutter) pt-5 pb-7">
        <Button
          variant={medications.length > 0 ? 'secondary' : 'primary'}
          icon={PlusSignIcon}
          onClick={() => setAdding(true)}
        >
          {medications.length > 0 ? 'Ещё лекарство' : 'Добавить лекарство'}
        </Button>
      </div>
      <StepFooter next="Дальше: родные" onNext={onNext} canSkip={medications.length === 0} />
    </div>
  )
}

export function InviteStep({ circle, onNext }: { circle: Circle; onNext: () => void }) {
  const me = useMe()
  const queryClient = useQueryClient()
  const invitations = useListInvitations(circle.id, { status: 'PENDING' }).data ?? []
  const refresh = () =>
    queryClient.invalidateQueries({ queryKey: getListInvitationsQueryKey(circle.id) })

  // в мастере приглашение уходит сразу — сохранять больше нечего
  const invite = useMutation({
    mutationFn: (value: { email: string; role: InvitableRole }) =>
      createInvitation(circle.id, value),
    onSuccess: (invitation) => {
      rememberInvitation(invitation)
      refresh()
    },
  })
  const revoke = useMutation({
    mutationFn: (invitationId: string) => revokeInvitation(circle.id, invitationId),
    onSuccess: refresh,
  })

  const self: CircleMember = {
    userId: me.id,
    name: me.name,
    email: me.email,
    phone: me.phone,
    role: 'OWNER',
    joinedAt: me.createdAt,
  }
  const taken = [me.email, ...invitations.flatMap((item) => (item.email ? [item.email] : []))].map(
    (email) => email.toLowerCase(),
  )
  const problem = invite.error ?? revoke.error

  return (
    <div className="flex flex-1 flex-col">
      <PageHeader eyebrow="Шаг 3 из 3" title="Кого позвать в круг" />
      <p className="m-0 max-w-[36em] px-(--gutter) pb-5 text-base text-ink-2">
        Родные и сиделка увидят то же, что и вы, и получат тревогу, если{' '}
        {lowerFirst(dative(circle.name))} понадобится помощь. Придёт письмо со ссылкой — её же можно
        отправить в мессенджере.
      </p>
      <SectionRule label={`Участники · ${1 + invitations.length}`} />
      <MemberList
        members={[self]}
        invitations={invitations}
        draftInvites={[]}
        meId={me.id}
        canManage
        roles={{}}
        draftNote=""
        onRoleChange={() => {}}
        onRemove={() => {}}
        onRevoke={(invitationId) => revoke.mutate(invitationId)}
        onDropDraft={() => {}}
      />
      <InviteForm taken={taken} onInvite={(email, role) => invite.mutate({ email, role })} />
      {problem && (
        <p role="alert" className="px-(--gutter) text-sm font-semibold text-clay">
          {readProblem(problem).message}
        </p>
      )}
      <p className="px-(--gutter) pb-7 text-sm text-ink-2">
        Можно позже — в настройках круга. Вести тетрадь можно и одному.
      </p>
      <StepFooter next="Готово — к «Сегодня»" onNext={onNext} canSkip={invitations.length === 0} />
    </div>
  )
}
