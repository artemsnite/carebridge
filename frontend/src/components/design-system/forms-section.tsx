import { NotebookField, NotebookForm } from '@/components/forms'
import { DsCard, DsSection } from './ds-section'

const RULES = [
  [
    'Ровно две линейки на поле',
    'Подпись на одной линейке, значение — на следующей. Подсказка и ошибка стоят справа от подписи, никогда не под полем, поэтому ритм не ломается.',
  ],
  [
    'Когда использовать',
    'Данные, которые вводят один раз и читают часто: подопечный, аккаунт, круг, вход. Показания, диалоги и строки — с обычным полем в рамке.',
  ],
  [
    'Не больше двух колонок',
    'Поля 240–380px; длинные значения (адрес, заметки) — с wide. На телефоне одна колонка.',
  ],
  [
    'Вне листа',
    'Кнопки, галочки и разделители разделов живут над или под линованным листом, а не на его линейках.',
  ],
] as const

export function FormsSection() {
  return (
    <DsSection title="Формы">
      <DsCard
        name="Тетрадная форма"
        note="NotebookForm + NotebookField — поля вписаны в линованный лист с розовым полем: подсказка, ошибка, wide."
      >
        {/* Лист во всю ширину страницы: отменяем боковой отступ раздела */}
        <NotebookForm className="-mx-(--gutter) border-t border-rule-strong">
          <NotebookField label="Имя и отчество" defaultValue="Галина Ивановна" />
          <NotebookField label="Как вы называете" hint="«Мама приняла»" defaultValue="Мама" />
          <NotebookField
            label="Адрес"
            hint="видно при тревоге"
            defaultValue="ул. Лесная, 12, кв. 45"
            wide
          />
          <NotebookField
            label="Телефон"
            type="tel"
            defaultValue="+7 495 123-45-6"
            error="не хватает цифры"
          />
        </NotebookForm>
      </DsCard>

      <DsCard
        name="Тетрадная форма — устройство"
        note="Шаг линейки 40px, розовое поле, линейка подписи + линейка значения, подсказка рядом с подписью, одна пустая линейка внизу."
      >
        <div className="grid gap-x-8 gap-y-3 text-sm leading-normal sm:grid-cols-2">
          {RULES.map(([title, text]) => (
            <div key={title}>
              <b className="mb-0.5 block">{title}</b>
              <p className="text-ink-2">{text}</p>
            </div>
          ))}
        </div>
      </DsCard>
    </DsSection>
  )
}
