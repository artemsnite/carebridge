import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from '@tanstack/react-router'
import { useId, useState } from 'react'
import { useForm } from 'react-hook-form'
import {
  createCircle,
  createInvitation,
  getGetCircleQueryKey,
  getGetMedicalCardQueryKey,
  getListCircleMembersQueryKey,
  getListCirclesQueryKey,
  getListInvitationsQueryKey,
  removeCircleMember,
  revokeInvitation,
  updateCircle,
  updateCircleMemberRole,
  updateMedicalCard,
  useListCircleMembers,
  useListInvitations,
} from '@/api/generated'
import type {
  BloodType,
  Circle,
  CircleMember,
  InvitableRole,
  MedicalCard,
  UpdateCircleRequest,
} from '@/api/generated/model'
import { useMe } from '@/api/me'
import { applyServerErrors } from '@/components/auth/server-errors'
import { Button } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { LoadError, SkeletonList, StaleNotice } from '@/components/feedback'
import { NotebookField, NotebookForm } from '@/components/forms'
import { SectionRule } from '@/components/navigation'
import { rememberLastCircle } from '@/lib/last-circle'
import { BLOOD_TYPE_LABELS } from './care-labels'
import { CareRecipientPhoto } from './care-recipient-photo'
import { ConsentSection } from './consent-section'
import { ContactsSection } from './contacts-section'
import { DangerZone } from './danger-zone'
import { EscalationSetting } from './escalation-setting'
import { InviteForm } from './invite-form'
import { type DraftInvite, MemberList, rememberInvitation } from './member-list'
import {
  type CareRecipientInput,
  type CareRecipientValues,
  careRecipientSchema,
  MEDICAL_FIELDS,
} from './schemas'

/** Правки участников, которые уйдут на сервер по «Сохранить» */
interface Draft {
  roles: Record<string, InvitableRole>
  removed: string[]
  revoked: string[]
  invites: DraftInvite[]
}

const EMPTY_DRAFT: Draft = { roles: {}, removed: [], revoked: [], invites: [] }

/** Значения формы из круга и медкарточки: всё — строки, как в полях ввода */
function toInput(circle?: Circle, card?: MedicalCard): CareRecipientInput {
  return {
    careRecipientName: circle?.careRecipientName ?? '',
    name: circle?.name ?? '',
    careRecipientBirthDate: circle?.careRecipientBirthDate ?? '',
    careRecipientAddress: circle?.careRecipientAddress ?? '',
    careRecipientPhone: circle?.careRecipientPhone ?? '',
    diagnoses: card?.diagnoses.join(', ') ?? '',
    allergies: card?.allergies.join(', ') ?? '',
    bloodType: card?.bloodType ?? '',
    omsPolicyNumber: card?.omsPolicyNumber ?? '',
    medicalNotes: card?.notes ?? '',
  }
}

/** Профиль подопечного для PATCH /circles/{id}: пустое необязательное поле — `null`, то есть стереть */
function toCircleUpdate(values: CareRecipientValues): UpdateCircleRequest {
  return {
    name: values.name,
    careRecipientName: values.careRecipientName,
    careRecipientBirthDate: values.careRecipientBirthDate || null,
    careRecipientAddress: values.careRecipientAddress || null,
    careRecipientPhone: values.careRecipientPhone || null,
  }
}

/**
 * Создание круга (`circle` не передан) и его настройки (CIRCLE-01–03, PROFILE-01–02).
 * Всё на экране копится и уходит одной кнопкой: подопечный, медкарточка, роли, исключения, приглашения.
 * Подопечного и медкарточку меняют владелец и родственник, участников — только владелец;
 * остальные видят то же самое без правки (CIRCLE-05). Фото и контакты сохраняются сразу.
 */
export function CircleForm({
  circle,
  medicalCard,
}: {
  circle?: Circle
  medicalCard?: MedicalCard
}) {
  const me = useMe()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const formId = useId()
  const [draft, setDraft] = useState<Draft>(EMPTY_DRAFT)

  const isNew = circle === undefined
  const circleId = circle?.id ?? ''
  const canManage = isNew || circle.role === 'OWNER'
  const canEditProfile = isNew || circle.role === 'OWNER' || circle.role === 'RELATIVE'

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
    getValues,
    setError,
    formState: { errors, isDirty, isValid, dirtyFields },
  } = useForm<CareRecipientInput, unknown, CareRecipientValues>({
    resolver: zodResolver(careRecipientSchema),
    mode: 'onChange',
    defaultValues: toInput(circle, medicalCard),
  })
  const calledAs = watch('name').trim()

  const draftChanged =
    Object.keys(draft.roles).length > 0 ||
    draft.removed.length > 0 ||
    draft.revoked.length > 0 ||
    draft.invites.length > 0

  const create = async (values: CareRecipientValues) => {
    // Часовой пояс подопечного по умолчанию — как у браузера создателя (MED-03)
    const timeZone = Intl.DateTimeFormat().resolvedOptions().timeZone
    let created = await createCircle({
      name: values.name,
      careRecipientName: values.careRecipientName,
      timeZone,
    })
    // Дата рождения, адрес и телефон создаются не в POST /circles, а следующим PATCH
    if (values.careRecipientBirthDate || values.careRecipientAddress || values.careRecipientPhone) {
      created = await updateCircle(created.id, toCircleUpdate(values))
    }
    queryClient.setQueryData(getGetCircleQueryKey(created.id), created)
    rememberLastCircle(created.id)
    await queryClient.invalidateQueries({ queryKey: getListCirclesQueryKey() })

    try {
      for (const invite of draft.invites) {
        rememberInvitation(await createInvitation(created.id, invite))
      }
    } catch {
      // Круг уже есть — открываем его настройки: там видно, какие приглашения не ушли
      navigate({ to: '/circles/$circleId/settings', params: { circleId: created.id } })
      return
    }
    navigate({ to: '/circles/$circleId/today', params: { circleId: created.id } })
  }

  const update = async (values: CareRecipientValues) => {
    // Что не успело сохраниться, остаётся в черновике — повторное «Сохранить» дошлёт только это
    const left: Draft = {
      roles: { ...draft.roles },
      removed: [...draft.removed],
      revoked: [...draft.revoked],
      invites: [...draft.invites],
    }
    try {
      const dirty = Object.keys(dirtyFields)
      const medicalDirty = dirty.some((field) =>
        (MEDICAL_FIELDS as readonly string[]).includes(field),
      )
      const circleDirty = dirty.some(
        (field) => !(MEDICAL_FIELDS as readonly string[]).includes(field),
      )
      if (circleDirty) {
        const updated = await updateCircle(circleId, toCircleUpdate(values))
        queryClient.setQueryData(getGetCircleQueryKey(circleId), updated)
      }
      if (medicalDirty) {
        // медкарточка сохраняется целиком: чего нет в запросе — сотрётся
        const card = await updateMedicalCard(circleId, {
          diagnoses: values.diagnoses,
          allergies: values.allergies,
          ...(values.bloodType && { bloodType: values.bloodType as BloodType }),
          ...(values.omsPolicyNumber && { omsPolicyNumber: values.omsPolicyNumber }),
          ...(values.medicalNotes && { notes: values.medicalNotes }),
        })
        queryClient.setQueryData(getGetMedicalCardQueryKey(circleId), card)
      }
      if (isDirty) reset(getValues())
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
      for (const invite of draft.invites) {
        rememberInvitation(await createInvitation(circleId, invite))
        left.invites = left.invites.filter((value) => value.email !== invite.email)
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
      onError: (error) =>
        applyServerErrors(error, setError, [
          'careRecipientName',
          'name',
          'careRecipientBirthDate',
          'careRecipientAddress',
          'careRecipientPhone',
          'diagnoses',
          'allergies',
          'bloodType',
          'omsPolicyNumber',
        ]),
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
    ...draft.invites.map((invite) => invite.email),
  ].map((email) => email.toLowerCase())

  return (
    <div className="flex flex-1 flex-col">
      <PageHeader
        eyebrow={isNew ? 'Новый круг' : circle.name}
        title={isNew ? 'О ком вы заботитесь' : 'Настройки круга'}
        onBack={cancel}
      />

      <SectionRule label="Подопечный" />
      {!isNew && <CareRecipientPhoto circle={circle} readOnly={!canEditProfile} />}
      <NotebookForm as="form" id={formId} onSubmit={onSubmit} noValidate>
        <NotebookField
          label="Имя и отчество"
          placeholder="Галина Ивановна"
          autoComplete="off"
          readOnly={!canEditProfile}
          error={errors.careRecipientName?.message}
          {...register('careRecipientName')}
        />
        <NotebookField
          label="Как вы называете"
          hint={`«${calledAs || 'Мама'} приняла»`}
          placeholder="Мама"
          autoComplete="off"
          readOnly={!canEditProfile}
          error={errors.name?.message}
          {...register('name')}
        />
        <NotebookField
          label="Дата рождения"
          type="date"
          readOnly={!canEditProfile}
          error={errors.careRecipientBirthDate?.message}
          {...register('careRecipientBirthDate')}
        />
        <NotebookField
          label="Телефон"
          hint="для кнопки «Позвонить»"
          type="tel"
          placeholder="+7"
          readOnly={!canEditProfile}
          error={errors.careRecipientPhone?.message}
          {...register('careRecipientPhone')}
        />
        <NotebookField
          label="Адрес"
          hint="видно при тревоге"
          autoComplete="off"
          placeholder="Улица, дом, квартира"
          wide
          readOnly={!canEditProfile}
          error={errors.careRecipientAddress?.message}
          {...register('careRecipientAddress')}
        />
      </NotebookForm>

      {!isNew && (
        <>
          <SectionRule label="Медкарточка" />
          <NotebookForm>
            <NotebookField
              form={formId}
              label="Диагнозы"
              hint="через запятую"
              placeholder="Гипертония, диабет 2 типа"
              wide
              readOnly={!canEditProfile}
              error={errors.diagnoses?.message}
              {...register('diagnoses')}
            />
            <NotebookField
              form={formId}
              label="Аллергии"
              hint="через запятую"
              placeholder="Пенициллин"
              wide
              readOnly={!canEditProfile}
              error={errors.allergies?.message}
              {...register('allergies')}
            />
            <NotebookField id={`${formId}-blood`} label="Группа крови">
              {canEditProfile ? (
                <select
                  id={`${formId}-blood`}
                  form={formId}
                  className="cb-nb__input"
                  {...register('bloodType')}
                >
                  <option value="">Не указана</option>
                  {Object.entries(BLOOD_TYPE_LABELS).map(([value, label]) => (
                    <option key={value} value={value}>
                      {label}
                    </option>
                  ))}
                </select>
              ) : (
                <input
                  id={`${formId}-blood`}
                  className="cb-nb__input"
                  readOnly
                  value={
                    medicalCard?.bloodType ? BLOOD_TYPE_LABELS[medicalCard.bloodType] : 'Не указана'
                  }
                />
              )}
            </NotebookField>
            <NotebookField
              form={formId}
              label="Полис ОМС"
              inputMode="numeric"
              placeholder="16 цифр"
              readOnly={!canEditProfile}
              error={errors.omsPolicyNumber?.message}
              {...register('omsPolicyNumber')}
            />
            <NotebookField
              form={formId}
              label="Заметки"
              placeholder="Слуховой аппарат на левом ухе"
              wide
              readOnly={!canEditProfile}
              error={errors.medicalNotes?.message}
              {...register('medicalNotes')}
            />
          </NotebookForm>
          {!circle.consentRecorded && (
            <p className="px-(--gutter) pt-2 text-sm text-ink-2">
              Это данные о здоровье. Пока согласие подопечного не зафиксировано в разделе
              «Согласие», храните здесь только то, без чего нельзя обойтись.
            </p>
          )}
          <ContactsSection circleId={circleId} canEdit={canEditProfile} />
          <EscalationSetting circle={circle} />
        </>
      )}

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
            invites: current.invites.filter((value) => value.email !== email),
          }))
        }
      />
      {canManage && (
        <>
          <InviteForm
            taken={taken}
            onInvite={(email, role) =>
              setDraft((current) => ({
                ...current,
                invites: [...current.invites, { email, role }],
              }))
            }
          />
          <p className="px-(--gutter) pb-7 text-sm text-ink-2">
            {isNew
              ? 'Можно позже — вести тетрадь можно и одному.'
              : 'Новый участник увидит всю тетрадь, включая прошлые записи.'}
          </p>
        </>
      )}

      {!isNew && <ConsentSection circleId={circleId} canManage={canManage} />}

      {!isNew && <DangerZone circle={circle} meId={me.id} />}

      {canEditProfile && (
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
