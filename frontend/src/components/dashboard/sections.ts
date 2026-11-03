import { Calendar03Icon } from '@/components/icons/bulk/calendar-03'
import { CheckListIcon } from '@/components/icons/bulk/check-list'
import { Home01Icon } from '@/components/icons/bulk/home-01'
import { Medicine02Icon } from '@/components/icons/bulk/medicine-02'
import { NoteEditIcon } from '@/components/icons/bulk/note-edit'

/** Разделы круга — одни и те же в боковой панели (компьютер) и в нижней панели вкладок (телефон). */
export const SECTIONS = [
  { to: '/circles/$circleId/today', label: 'Сегодня', icon: Home01Icon },
  { to: '/circles/$circleId/meds', label: 'Лекарства', icon: Medicine02Icon },
  { to: '/circles/$circleId/calendar', label: 'Календарь', icon: Calendar03Icon },
  { to: '/circles/$circleId/diary', label: 'Дневник', icon: NoteEditIcon },
  { to: '/circles/$circleId/tasks', label: 'Дела', icon: CheckListIcon },
] as const
