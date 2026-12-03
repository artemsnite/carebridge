import { expect, test } from '@playwright/test'
import { inviteAndJoin, skipUnlessApi, startOwner, uniqueEmail } from './helpers'

/**
 * Сценарий демо спринта 5, шаг 6 (TASK-01–03, CIRCLE-05): Анна добавляет дело и сразу назначает
 * сиделку Нину, второе оставляет открытым. Нина видит своё дело «У вас», выполняет его и берёт
 * открытое «Возьму». У сиделки нет кнопок, на которые у неё нет прав.
 *
 * На стеке зелёный после API дел (#112): до этого тест пропускается (skipUnlessApi).
 */
test('дела с исполнителем и права сиделки', async ({ browser }) => {
  test.setTimeout(150_000)

  const anna = await (await browser.newContext()).newPage()
  const nina = await (await browser.newContext()).newPage()
  const circleId = await startOwner(anna, 'Анна Петрова', uniqueEmail('anna-tasks'))
  await skipUnlessApi(anna, `/api/v1/circles/${circleId}/tasks`, '#112')
  await inviteAndJoin(anna, nina, circleId, {
    name: 'Нина Сергеевна',
    email: uniqueEmail('nina'),
    role: 'CAREGIVER',
  })
  await expect(nina).toHaveURL(new RegExp(`/circles/${circleId}/today`))

  // Анна: дело с исполнителем и открытое дело
  await anna.goto(`/circles/${circleId}/tasks/new`)
  await anna.getByLabel('Что сделать').fill('Купить продукты')
  await anna.getByLabel('Кто делает').selectOption({ label: 'Нина Сергеевна' })
  await anna.getByRole('button', { name: 'Добавить дело' }).click()
  await expect(anna.getByText('У Нины')).toBeVisible()

  await anna.goto(`/circles/${circleId}/tasks/new`)
  await anna.getByLabel('Что сделать').fill('Оплатить ЖКХ')
  await anna.getByLabel('Категория').selectOption('PAYMENT')
  await anna.getByRole('button', { name: 'Добавить дело' }).click()
  await expect(anna.getByRole('region', { name: /Ждут исполнителя/ })).toContainText('Оплатить ЖКХ')

  // Нина: своё дело — «Выполнена», открытое — «Возьму»
  await nina.goto(`/circles/${circleId}/tasks`)
  const mine = nina.locator('.cb-row', { hasText: 'Купить продукты' })
  await expect(mine).toContainText('У вас')
  await mine.getByRole('button', { name: 'Выполнена' }).click()
  await nina.getByRole('dialog').getByRole('button', { name: 'Выполнена' }).click()
  await expect(nina.getByRole('region', { name: /Сделано/ })).toContainText('Купить продукты')

  await nina
    .locator('.cb-row', { hasText: 'Оплатить ЖКХ' })
    .getByRole('button', { name: 'Возьму' })
    .click()
  await expect(nina.locator('.cb-row', { hasText: 'Оплатить ЖКХ' })).toContainText('У вас')

  // Анна видит, что дело взяли (опрос раз в 30 с)
  await anna.goto(`/circles/${circleId}/tasks`)
  await expect(anna.locator('.cb-row', { hasText: 'Оплатить ЖКХ' })).toContainText('У Нины')

  // Права сиделки (CIRCLE-05): лекарства и круг меняет семья
  await nina.goto(`/circles/${circleId}/meds`)
  await expect(nina.getByRole('heading', { name: 'Лекарства' })).toBeVisible()
  await expect(nina.getByRole('link', { name: 'Добавить лекарство' })).toHaveCount(0)
  await nina.goto(`/circles/${circleId}/settings`)
  await expect(nina.getByRole('heading', { name: 'Настройки круга' })).toBeVisible()
  await expect(nina.getByRole('button', { name: 'Сохранить' })).toHaveCount(0)
  await expect(nina.getByLabel('Почта нового участника')).toHaveCount(0)
})
