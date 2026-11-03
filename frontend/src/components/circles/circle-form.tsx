import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from '@tanstack/react-router'
import { useId, useState } from 'react'
import { useForm } from 'react-hook-form'
import {
  createCircle,
  createInvitation,
  getGetCircleQueryKey,
  getListCircleMembersQueryKey,
  getListCirclesQueryKey,
  getListInvitationsQueryKey,
  removeCircleMember,
  revokeInvitation,
  updateCircle,
  updateCircleMemberRole,
  useListCircleMembers,
  useListInvitations,
} from '@/api/generated'
import type { Circle, CircleMember, InvitableRole } from '@/api/generated/model'
import { useMe } from '@/api/me'
import { applyServerErrors } from '@/components/auth/server-errors'
import { Button } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { LoadError, SkeletonList, StaleNotice } from '@/components/feedback'
import { NotebookField, NotebookForm } from '@/components/forms'
import { SectionRule } from '@/components/navigation'
import { rememberLastCircle } from '@/lib/last-circle'
import { DangerZone } from './danger-zone'
import { InviteForm } from './invite-form'
import { MemberList } from './member-list'
import { type CircleValues, circleSchema } from './schemas'

/** Правки участников, которые уйдут на сервер по «Сохранить» */
interface Draft {
  roles: Record<string, InvitableRole>
  removed: string[]
  revoked: string[]
  invites: string[]
}

const EMPTY_DRAFT: Draft = { roles: {}, removed: [], revoked: [], invites: [] }

/** Пока в приглашении нет выбора роли (как в макете), зовём родственником — роль меняется потом */
const INVITE_ROLE: InvitableRole = 'RELATIVE'

/**
 * Создание круга (`circle` не передан) и его настройки (CIRCLE-01, CIRCLE-02, CIRCLE-03).
 * Всё на экране копится и уходит одной кнопкой: данные подопечного, роли, исключения, приглашения.
 * Менять круг и участников может только владелец — остальные видят то же самое без правки.
 */
export function CircleForm({ circle }: { circle?: Circle }) {
  const me = useMe()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const formId = useId()
  const [draft, setDraft] = useState<Draft>(EMPTY_DRAFT)

  const isNew = circle === undefined
  const circleId = circle?.id ?? ''
  const canManage = isNew || circle.role === 'OWNER'

  const membersQuery = useListCircleMembers(circleId, { query: { enabled: !isNew } })
  // Приглашения отдаются только владельцу: в них токен, который даёт право войти в круг
  const invitationsQuery = useListInvitations(
    circleId,
    { status: 'PENDING' },
    { query: { enabled: !isNew && canManage } },
  )

  const self: CircleMember = {
    userId: me.id,
    name: me.name,
    email: me.email,
    phone: me.phone,
    role: 'OWNER',
    joinedAt: me.createdAt,
  }
  const members = (isNew ? [self] : (membersQuery.data ?? [])).filter(
    (member) => !draft.removed.includes(member.userId),
  )
  const invitations = (invitationsQuery.data ?? []).filter(
    (invitation) => !draft.revoked.includes(invitation.id),
  )

  const {
    register,
    handleSubmit,
    watch,
    reset,
    setError,
    formState: { errors, isDirty, isValid },
  } = useForm<CircleValues>({
    resolver: zodResolver(circleSchema),
    mode: 'onChange',
    defaultValues: {
      careRecipientName: circle?.careRecipientName ?? '',
      name: circle?.name ?? '',
    },
  })
  const calledAs = watch('name').trim()

  const draftChanged =
    Object.keys(draft.roles).length > 0 ||
    draft.removed.length > 0 ||
    draft.revoked.length > 0 ||
    draft.invites.length > 0

  const create = async (values: CircleValues) => {
    // Часовой пояс подопечного по умолчанию — как у браузера создателя (MED-03)
    const timeZone = Intl.DateTimeFormat().resolvedOptions().timeZone
    const created = await createCircle({ ...values, timeZone })
    queryClient.setQueryData(getGetCircleQueryKey(created.id), created)
    rememberLastCircle(created.id)
    await queryClient.invalidateQueries({ queryKey: getListCirclesQueryKey() })

    try {
      for (const email of draft.invites) {
        await createInvitation(created.id, { role: INVITE_ROLE, email })
      }
    } catch {
      // Круг уже есть — открываем его настройки: там видно, какие приглашения не ушли
      navigate({ to: '/circles/$circleId/settings', params: { circleId: created.id } })
      return
    }
    navigate({ to: '/circles/$circleId/today', params: { circleId: created.id } })
  }

  const update = async (values: CircleValues) => {
    // Что не успело сохраниться, остаётся в черновике — повторное «Сохранить» дошлёт только это
    const left: Draft = {
      roles: { ...draft.roles },
      removed: [...draft.removed],
      revoked: [...draft.revoked],
      invites: [...draft.invites],
    }
    try {
      if (isDirty) {
        const updated = await updateCircle(circleId, values)
        queryClient.setQueryData(getGetCircleQueryKey(circleId), updated)
        reset(values)
      }
      for (const [userId, role] of Object.entries(draft.roles)) {
        if (!draft.removed.includes(userId))
          await updateCircleMemberRole(circleId, userId, { role })
        delete left.roles[userId]
      }
      for (const userId of draft.removed) {
        await removeCircleMember(circleId, userId)
        left.removed = left.removed.filter((id) => id !== userId)
      }
      for (const invitationId of draft.revoked) {
        await revokeInvitation(circleId, invitationId)
        left.revoked = left.revoked.filter((id) => id !== invitationId)
      }
      for (const email of draft.invites) {
        await createInvitation(circleId, { role: INVITE_ROLE, email })
        left.invites = left.invites.filter((value) => value !== email)
      }
    } finally {
      setDraft(left)
      queryClient.invalidateQueries({ queryKey: getListCirclesQueryKey() })
      queryClient.invalidateQueries({ queryKey: getListCircleMembersQueryKey(circleId) })
      queryClient.invalidateQueries({ queryKey: getListInvitationsQueryKey(circleId) })
    }
  }

  const save = useMutation({ mutationFn: isNew ? create : update })

  const onSubmit = handleSubmit((values) =>
    save.mutate(values, {
      onError: (error) => applyServerErrors(error, setError, ['careRecipientName', 'name']),
    }),
  )

  const cancel = () => {
    if (isNew) {
      navigate({ to: '/circles' })
      return
    }
    reset()
    setDraft(EMPTY_DRAFT)
    navigate({ to: '/circles/$circleId/today', params: { circleId } })
  }

  const taken = [
    ...members.map((member) => member.email),
    ...invitations.flatMap((invitation) => (invitation.email ? [invitation.email] : [])),
    ...draft.invites,
  ].map((email) => email.toLowerCase())

  return (
    <div className="flex flex-1 flex-col">
      <PageHeader
        eyebrow={isNew ? 'Новый круг' : circle.name}
        title={isNew ? 'О ком вы заботитесь' : 'Настройки круга'}
        onBack={cancel}
      />

      <SectionRule label="Подопечный" />
      <NotebookForm as="form" id={formId} onSubmit={onSubmit} noValidate>
        <NotebookField
          label="Имя и отчество"
          placeholder="Галина Ивановна"
          autoComplete="off"
          disabled={!canManage}
          error={errors.careRecipientName?.message}
          {...register('careRecipientName')}
        />
        <NotebookField
          label="Как вы называете"
          hint={`«${calledAs || 'Мама'} приняла»`}
          placeholder="Мама"
          autoComplete="off"
          disabled={!canManage}
          error={errors.name?.message}
          {...register('name')}
        />
        {/* Адреса и телефона подопечного в API пока нет (CreateCircleRequest / UpdateCircleRequest) */}
        <NotebookField
          label="Адрес"
          hint="видно при тревоге"
          placeholder="Улица, дом, квартира"
          disabled
        />
        <NotebookField
          label="Телефон"
          hint="для кнопки «Позвонить»"
          type="tel"
          placeholder="+7"
          disabled
        />
      </NotebookForm>

      <SectionRule
        label={`Участники · ${members.length + invitations.length + draft.invites.length}`}
      />
      <StaleNotice query={membersQuery} />
      {!isNew && membersQuery.isPending && <SkeletonList rows={2} />}
      {!isNew && membersQuery.isError && membersQuery.data === undefined && (
        <LoadError onRetry={() => membersQuery.refetch()} retrying={membersQuery.isFetching} />
      )}
      <MemberList
        members={members}
        invitations={invitations}
        draftInvites={draft.invites}
        meId={me.id}
        canManage={canManage}
        roles={draft.roles}
        draftNote={isNew ? 'Пригласим, когда создадите круг' : 'Приглашение уйдёт после сохранения'}
        onRoleChange={(userId, role) =>
          setDraft((current) => ({ ...current, roles: { ...current.roles, [userId]: role } }))
        }
        onRemove={(userId) =>
          setDraft((current) => ({ ...current, removed: [...current.removed, userId] }))
        }
        onRevoke={(invitationId) =>
          setDraft((current) => ({ ...current, revoked: [...current.revoked, invitationId] }))
        }
        onDropDraft={(email) =>
          setDraft((current) => ({
            ...current,
            invites: current.invites.filter((value) => value !== email),
          }))
        }
      />
      {canManage && (
        <>
          <InviteForm
            taken={taken}
            onInvite={(email) =>
              setDraft((current) => ({ ...current, invites: [...current.invites, email] }))
            }
          />
          <p className="px-(--gutter) pb-7 text-sm text-ink-2">
            {isNew
              ? 'Можно позже — вести тетрадь можно и одному.'
              : 'Новый участник увидит всю тетрадь, включая прошлые записи.'}
          </p>
        </>
      )}

      {!isNew && <DangerZone circle={circle} meId={me.id} />}

      {canManage && (
        <div className="sticky bottom-0 z-2 mt-auto flex flex-wrap items-center gap-3 border-t border-rule-strong bg-sheet px-(--gutter) py-3.5">
          <Button
            type="submit"
            form={formId}
            loading={save.isPending}
            disabled={!isValid || (!isNew && !isDirty && !draftChanged)}
          >
            {isNew ? 'Создать круг' : 'Сохранить'}
          </Button>
          {/* Без кругов «Отмена» возвращает на экран «Без круга» */}
          <Button variant="quiet" onClick={cancel}>
            Отмена
          </Button>
          {errors.root?.server && (
            <p role="alert" className="text-sm font-semibold text-clay">
              {errors.root.server.message}
            </p>
          )}
        </div>
      )}
    </div>
  )
}
