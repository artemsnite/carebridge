import type { CircleRole, InvitableRole } from '@/api/generated/model'

/** Названия ролей для людей. Владельца в интерфейсе зовём «Организатор» — как в дизайн-системе. */
export const ROLE_LABELS: Record<CircleRole, string> = {
  OWNER: 'Организатор',
  RELATIVE: 'Родственник',
  CAREGIVER: 'Сиделка',
  RECIPIENT: 'Подопечный',
}

/** Роли, которые владелец может выдать: владелец в круге один (CIRCLE-03) */
export const INVITABLE_ROLES: InvitableRole[] = ['RELATIVE', 'CAREGIVER', 'RECIPIENT']
