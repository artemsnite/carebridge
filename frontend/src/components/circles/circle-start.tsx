import { type FormEvent, useState } from 'react'
import { Button } from '@/components/core'
import { PageHeader } from '@/components/dashboard/page-header'
import { Input } from '@/components/forms'
import { PlusSignIcon } from '@/components/icons/bulk/plus-sign'
import { Logo } from '@/components/logo'
import { cn } from '@/lib/utils'

/**
 * Что вставили в поле «Код из приглашения»: сам код или всю ссылку из письма.
 * Из ссылки `…/invite/<код>` берём последнюю часть — так человеку не нужно ничего вырезать.
 */
export function parseInviteCode(value: string): string {
  const trimmed = value.trim()
  const match = trimmed.match(/\/invite\/([^/?#\s]+)/)
  return match ? decodeURIComponent(match[1]) : trimmed
}

const option = 'm-0 flex flex-col gap-2.5 px-(--gutter) pt-7 pb-8'
const optionTitle = 'm-0 font-serif text-2xl leading-[1.15] font-semibold tracking-[-0.01em]'
const optionText = 'm-0 max-w-[30em] text-base leading-[1.45] text-ink-2'
const optionActions = 'mt-auto flex flex-wrap gap-2.5 pt-2.5'

/**
 * Первый вход без круга (CIRCLE-01): два пути — начать тетрадь самому или войти по приглашению.
 * Сразу форму создания не показываем: человек мог прийти по приглашению и создал бы лишний круг.
 */
export function CircleStart({
  name,
  onCreate,
  onJoin,
}: {
  /** Имя пользователя из профиля — здороваемся по первому слову */
  name: string
  onCreate: () => void
  onJoin: (code: string) => void
}) {
  const [code, setCode] = useState('')
  const parsed = parseInviteCode(code)
  const firstName = name.trim().split(/\s+/)[0] || name

  const join = (event: FormEvent) => {
    event.preventDefault()
    if (parsed) onJoin(parsed)
  }

  return (
    <div className="flex flex-col">
      {/* На компьютере знак уже есть в боковой панели */}
      <Logo className="px-(--gutter) pt-5.5 md:hidden" size="text-[22px]" />
      <PageHeader eyebrow="Аккаунт создан" title={`Здравствуйте, ${firstName}`} />

      <p className="m-0 max-w-[36em] px-(--gutter) pb-7 font-serif text-(length:--type-lead-size) leading-(--type-lead-leading) text-pretty text-ink">
        Тетрадь ведётся вокруг одного человека — того, о ком вы заботитесь. Вы, семья и сиделка
        видите одно и то же: таблетки, визиты, самочувствие.
      </p>

      <div className="grid border-t border-rule-strong max-md:*:border-b max-md:*:border-rule md:grid-cols-2 md:border-b md:border-rule">
        <section className={option}>
          <h2 className={optionTitle}>Начать тетрадь для близкого</h2>
          <p className={optionText}>
            Укажете, о ком заботитесь, и пригласите семью. Лекарства добавите следом.
          </p>
          <div className={optionActions}>
            <Button icon={PlusSignIcon} onClick={onCreate}>
              Создать круг
            </Button>
          </div>
        </section>

        <form className={cn(option, 'md:border-l md:border-rule')} onSubmit={join}>
          <h2 className={optionTitle}>Вас пригласили</h2>
          <p className={optionText}>
            Откройте ссылку из письма или СМС — или вставьте код из приглашения.
          </p>
          <div className={optionActions}>
            <Input
              aria-label="Код из приглашения"
              placeholder="Например, KRG-4817"
              autoComplete="off"
              value={code}
              onChange={(event) => setCode(event.target.value)}
              className="w-auto min-w-45 flex-1"
            />
            <Button type="submit" variant="secondary" disabled={!parsed}>
              Присоединиться
            </Button>
          </div>
        </form>
      </div>
    </div>
  )
}
