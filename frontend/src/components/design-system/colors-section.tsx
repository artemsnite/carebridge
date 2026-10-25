import { Button, Mark, Stamp } from '@/components/core'
import { DsCard, DsSection } from './ds-section'

interface Swatch {
  token: string
  role?: string
}

const PAPER_INK: Swatch[] = [
  { token: 'paper-0', role: 'лист' },
  { token: 'paper-100', role: 'страница' },
  { token: 'paper-200', role: 'полоса' },
  { token: 'paper-300', role: 'подложка' },
  { token: 'ink-500', role: 'text-3 · карандаш' },
  { token: 'ink-700', role: 'text-2' },
  { token: 'ink-900', role: 'text-1 · чернила' },
]

const BLUE: Swatch[] = [
  { token: 'blue-50', role: 'подложка' },
  { token: 'blue-100' },
  { token: 'blue-300', role: 'primary · ночь' },
  { token: 'blue-500', role: 'фокус' },
  { token: 'blue-600', role: 'primary' },
  { token: 'blue-700' },
  { token: 'blue-800' },
]

const SIGNAL = ['100', '300', '500', '600', '700', '800', '900'].map((step) => `signal-${step}`)

function SwatchRow({ swatches }: { swatches: Swatch[] }) {
  return (
    <div className="grid grid-cols-4 gap-2.5 sm:grid-cols-7">
      {swatches.map(({ token, role }) => (
        <div key={token} className="flex flex-col gap-1">
          <div className="h-16 border border-rule" style={{ background: `var(--${token})` }} />
          <div className="text-[0.8125rem] font-semibold text-ink-2">{token}</div>
          {role && <div className="cb-num text-xs text-ink-2">{role}</div>}
        </div>
      ))}
    </div>
  )
}

/** Тот же фрагмент страницы — днём и ночью. Ночная версия вложена в .dark. */
function NotebookSample() {
  return (
    <div className="border border-rule bg-page px-4.5 py-4 text-ink">
      <div className="cb-eyebrow">Мамин круг</div>
      <div className="mt-1 mb-3 font-serif text-2xl font-semibold">Четверг, 23 октября</div>
      {[
        { time: '13:00', drug: 'Метформин', status: <Mark>Ждём отметку</Mark> },
        { time: '08:00', drug: 'Эналаприл', status: <Stamp>Принято</Stamp> },
      ].map(({ time, drug, status }) => (
        <div key={time} className="grid grid-cols-[58px_1fr] border-t border-rule">
          <span className="cb-num border-r-[1.5px] border-margin py-2 font-serif font-semibold">
            {time}
          </span>
          <span className="flex flex-col items-start gap-1 py-2 pl-3 text-sm leading-relaxed">
            <b>{drug}</b>
            {status}
          </span>
        </div>
      ))}
      <Button block className="mt-3">
        Мама приняла
      </Button>
    </div>
  )
}

export function ColorsSection() {
  return (
    <DsSection title="Цвета">
      <DsCard
        name="Бумага и чернила"
        note="Кремовая бумага, сине-чёрные чернила. text-3 — карандашный серый, и он всё ещё проходит AA."
      >
        <SwatchRow swatches={PAPER_INK} />
      </DsCard>

      <DsCard
        name="Синяя ручка — действие"
        note="Единственный цвет действия: кнопки, ссылки, фокус. Как синяя ручка в тетради."
      >
        <SwatchRow swatches={BLUE} />
      </DsCard>

      <DsCard name="Линовка" note="Серо-голубые линии тетради, розовая линия поля, клетка.">
        <div className="grid grid-cols-3 gap-3.5 sm:grid-cols-5">
          {[
            {
              label: 'rule',
              style: { background: 'linear-gradient(var(--rule) 0 0) 0 50% / 100% 1px no-repeat' },
            },
            {
              label: 'rule-strong',
              style: {
                background: 'linear-gradient(var(--rule-strong) 0 0) 0 50% / 100% 1px no-repeat',
              },
            },
            {
              label: 'rule-margin',
              style: {
                background: 'linear-gradient(var(--rule-margin) 0 0) 50% 0 / 1.5px 100% no-repeat',
              },
            },
          ].map(({ label, style }) => (
            <div key={label}>
              <div className="mb-1.5 h-20 border border-rule bg-sheet" style={style} />
              <div className="text-[0.8125rem] font-semibold text-ink-2">{label}</div>
            </div>
          ))}
          <div>
            <div className="cb-paper-grid mb-1.5 h-20 border border-rule" />
            <div className="text-[0.8125rem] font-semibold text-ink-2">grid · клетка</div>
          </div>
          <div>
            <div className="cb-paper-lined mb-1.5 h-20 border border-rule bg-sheet" />
            <div className="text-[0.8125rem] font-semibold text-ink-2">lined</div>
          </div>
        </div>
      </DsCard>

      <DsCard
        name="Статусы — печать, маркер, глина"
        note="Сделано — фиолетовая печать · ждёт — жёлтый маркер · пропущено — глина. Никаких светофоров."
      >
        <div className="grid gap-4 sm:grid-cols-3">
          {[
            {
              sample: <Stamp meta="08:12 · мама">Принято</Stamp>,
              name: 'Фиолетовая печать · сделано',
              text: 'Что-то случилось и записано. Печать.',
            },
            {
              sample: (
                <span className="text-base">
                  <Mark>Ждём отметку</Mark>
                </span>
              ),
              name: 'Жёлтый маркер · ждёт',
              text: 'Ждём кого-то. Никогда не опасность.',
            },
            {
              sample: <Stamp tone="missed">Не отмечено</Stamp>,
              name: 'Глина · пропущено / ошибка',
              text: 'Время вышло без отметки; удаляющие действия.',
            },
          ].map(({ sample, name, text }) => (
            <div
              key={name}
              className="flex min-h-36 flex-col items-start gap-2 border border-rule bg-sheet p-4"
            >
              {sample}
              <div className="mt-auto text-sm font-bold">{name}</div>
              <div className="text-[0.8125rem] text-ink-2">{text}</div>
            </div>
          ))}
        </div>
      </DsCard>

      <DsCard
        name="Сигнальный красный — только SOS"
        note="Единственный насыщенный цвет. Экран тревоги, полоса тревоги, кнопка SOS. Больше ничего и никогда."
      >
        <div className="grid gap-5 sm:grid-cols-[220px_150px_1fr]">
          <div className="flex h-40 flex-col justify-end bg-sos px-4.5 py-4 text-(--sos-fg)">
            <div className="cb-num font-serif text-[3.5rem] leading-none font-semibold">2:16</div>
            <div className="mt-1.5 font-serif text-lg">Мама нажала SOS</div>
          </div>
          <div className="flex flex-col gap-1.5">
            {SIGNAL.map((token) => (
              <div key={token} className="flex items-center gap-2">
                <span className="h-4.5 w-5.5" style={{ background: `var(--${token})` }} />
                <span className="text-[0.8125rem] font-semibold text-ink-2">{token}</span>
              </div>
            ))}
          </div>
          <div className="text-[0.8125rem] leading-normal text-ink-2">
            <b className="text-ink">Где</b>
            <br />
            Экран тревоги, полоса тревоги, кнопка удержания SOS, «Нужна помощь» в режиме для
            пожилых.
            <br />
            <br />
            <b className="text-ink">Где никогда</b>
            <br />
            Ошибки, пропущенные приёмы, удаление, счётчики, графики, украшения.
          </div>
        </div>
      </DsCard>

      <DsCard
        name="Дневная и ночная тетрадь"
        note="Семантические токены переключаются под .dark: глубокая синяя страница, кремовые буквы. Красный SOS не меняется."
      >
        <div className="grid gap-4 sm:grid-cols-2">
          <NotebookSample />
          <div className="dark">
            <NotebookSample />
          </div>
        </div>
      </DsCard>
    </DsSection>
  )
}
