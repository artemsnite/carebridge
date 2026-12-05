import { createFileRoute, useNavigate } from '@tanstack/react-router'
import { useCurrentCircle } from '@/components/circles/use-current-circle'
import { InviteStep, MedsStep } from '@/components/onboarding/setup-steps'
import { oneOfParam } from '@/lib/search'

const STEPS = ['meds', 'invite'] as const

export const Route = createFileRoute('/circles/$circleId/setup/')({
  staticData: { subScreen: true },
  validateSearch: (search: Record<string, unknown>): { step?: (typeof STEPS)[number] } => ({
    step: oneOfParam(search.step, STEPS),
  }),
  component: SetupPage,
})

/**
 * Мастер первого круга (ONB-01), шаги 2 и 3: шаг 1 — подопечный — это форма нового круга, после
 * неё круг уже создан. Дальше — лекарства, потом приглашение родных; любой шаг можно пропустить,
 * в конце — «Сегодня» нового круга. Всё сохраняется сразу: закрыть мастер можно в любой момент.
 */
function SetupPage() {
  const circle = useCurrentCircle()
  const step = Route.useSearch().step ?? 'meds'
  const navigate = useNavigate()
  const toToday = () =>
    navigate({ to: '/circles/$circleId/today', params: { circleId: circle.id }, replace: true })

  return step === 'meds' ? (
    <MedsStep
      circle={circle}
      onNext={() =>
        navigate({
          to: '/circles/$circleId/setup',
          params: { circleId: circle.id },
          search: { step: 'invite' },
        })
      }
    />
  ) : (
    <InviteStep circle={circle} onNext={toToday} />
  )
}
