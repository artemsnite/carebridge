import { Stamp } from '@/components/core'
import { Logo } from '@/components/logo'
import { DsCard, DsSection } from './ds-section'

const VOICE = [
  ['Дневные — ждём отметку с 13:00, напомнили маме и вам.', 'ПРОПУЩЕН ПРИЁМ! Срочно проверьте!'],
  ['Нет связи. Отметки сохранятся и уйдут позже.', 'Ошибка сети. Повторите попытку'],
  ['146/90 — выше порога, заданного семьёй', 'Давление опасно высокое — примите таблетку'],
  ['Возьму', 'Назначить исполнителя'],
  ['Мама нажала SOS в 13:34', 'Обнаружена экстренная ситуация'],
] as const

export function BrandSection() {
  return (
    <DsSection title="Бренд">
      <DsCard
        name="Словесный знак"
        note="Логотипа нет. Имя набрано Literata 600 — это заглушка, а не знак."
      >
        <div className="grid gap-3.5 sm:grid-cols-3">
          <div className="cb-paper-grid grid h-36 place-items-center border border-rule">
            <Logo className="text-[2rem]" />
          </div>
          <div className="grid h-36 place-items-center border border-rule bg-(--blue-600)">
            <Logo className="text-[2rem] text-(--paper-0)" />
          </div>
          <div className="dark grid h-36 place-items-center border border-rule bg-page">
            <Logo className="text-[2rem]" />
          </div>
        </div>
      </DsCard>

      <DsCard
        name="Печать"
        note="Фирменный элемент. Подтверждённый факт получает печать: двойная рамка, фиолетовый, жирный текст с заглавной. Ставится один раз (320 мс). Только для того, что уже случилось: никогда не наклонена и не «состарена». То, что ждёт, отмечают маркером, а не печатью."
      >
        <div className="flex flex-wrap items-center gap-3.5">
          <Stamp size="lg" meta="13:05">
            Принято
          </Stamp>
          <Stamp meta="08:12 · мама">Принято</Stamp>
          <Stamp meta="Олег">Сделано</Stamp>
          <Stamp tone="neutral">Пропущено</Stamp>
          <Stamp tone="missed">Не отмечено</Stamp>
        </div>
      </DsCard>

      <DsCard
        name="Голос — спокойно, по фактам, записано"
        note="Пишем как записку на холодильнике: что случилось, что уже сделано, что дальше."
      >
        <div className="grid grid-cols-2 gap-x-5 text-[0.9375rem] leading-snug">
          <div className="border-b-[1.5px] border-rule-strong pb-2 font-semibold text-ink-2">
            Так
          </div>
          <div className="border-b-[1.5px] border-rule-strong pb-2 font-semibold text-ink-2">
            Не так
          </div>
          {VOICE.map(([good, bad]) => (
            <div key={good} className="contents">
              <div className="border-b border-rule py-2.5 font-serif text-ink">{good}</div>
              <div className="border-b border-rule py-2.5 text-pencil line-through decoration-clay decoration-[1.5px]">
                {bad}
              </div>
            </div>
          ))}
        </div>
      </DsCard>
    </DsSection>
  )
}
