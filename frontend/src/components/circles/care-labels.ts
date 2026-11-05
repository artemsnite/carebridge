import type { BloodType, ContactKind } from '@/api/generated/model'

/** Группа крови так, как её пишут в карточке: 0(I) Rh+ */
export const BLOOD_TYPE_LABELS: Record<BloodType, string> = {
  O_POSITIVE: '0(I) Rh+',
  O_NEGATIVE: '0(I) Rh−',
  A_POSITIVE: 'A(II) Rh+',
  A_NEGATIVE: 'A(II) Rh−',
  B_POSITIVE: 'B(III) Rh+',
  B_NEGATIVE: 'B(III) Rh−',
  AB_POSITIVE: 'AB(IV) Rh+',
  AB_NEGATIVE: 'AB(IV) Rh−',
}

export const CONTACT_KIND_LABELS: Record<ContactKind, string> = {
  DOCTOR: 'Лечащий врач',
  CLINIC: 'Поликлиника',
  CAREGIVER: 'Сиделка',
  NEIGHBOR: 'Соседи',
  EMERGENCY: 'Экстренный контакт',
  OTHER: 'Другое',
}
