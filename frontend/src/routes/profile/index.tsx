import { createFileRoute, useRouter } from '@tanstack/react-router'
import { useMe } from '@/api/me'
import { PageHeader } from '@/components/dashboard/page-header'
import { SectionRule } from '@/components/navigation'
import { ProfileForm } from '@/components/profile/profile-form'
import { ProfilePhoto } from '@/components/profile/profile-photo'
import { PushSetting } from '@/components/profile/push-setting'
import { TelegramLink } from '@/components/profile/telegram-link'

export const Route = createFileRoute('/profile/')({
  component: ProfilePage,
})

/** Свой профиль (AUTH-05): фото, данные, почта и привязка Telegram */
function ProfilePage() {
  const me = useMe()
  const router = useRouter()

  return (
    <div className="flex flex-1 flex-col">
      <PageHeader eyebrow="Аккаунт" title="Профиль" onBack={() => router.history.back()} />
      <ProfilePhoto me={me} />
      <SectionRule label="Уведомления в браузере" />
      <PushSetting />
      <SectionRule label="Telegram" />
      <TelegramLink />
      <ProfileForm />
    </div>
  )
}
