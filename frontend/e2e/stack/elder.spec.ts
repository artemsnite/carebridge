import { expect, test } from '@playwright/test'
import { inviteAndJoin, skipUnlessApi, startOwner, uniqueEmail } from './helpers'

/**
 * Сценарий подопечного (SENIOR-01/02): мама вступает по приглашению и попадает в свой режим —
 * без меню, крупные действия. «Как я себя чувствую» → «Хорошо» уходит в дневник, и Анна видит
 * это в «Самочувствии» на «Сегодня».
 *
 * На стеке зелёный после API дневника (#111), событий и дежурств (#107, #108): до этого тест
 * пропускается (skipUnlessApi).
 */
test('режим подопечного: самочувствие доходит до семьи', async ({ browser }) => {
  test.setTimeout(150_000)

  const anna = await (await browser.newContext()).newPage()
  const galina = await (await browser.newContext()).newPage()
  const circleId = await startOwner(anna, 'Анна Петрова', uniqueEmail('anna-elder'))
  await skipUnlessApi(anna, `/api/v1/circles/${circleId}/diary`, '#111')
  await inviteAndJoin(anna, galina, circleId, {
    name: 'Галина Ивановна',
    email: uniqueEmail('galina'),
    role: 'RECIPIENT',
  })

  // подопечный попадает в свой режим сам; меню и разделов нет
  await expect(galina).toHaveURL(new RegExp(`/elder/${circleId}`))
  await expect(galina.getByRole('navigation', { name: 'Разделы' })).toHaveCount(0)
  await expect(galina.getByRole('button', { name: /Нужна помощь/ })).toBeVisible()

  await galina.getByRole('button', { name: /Как я себя чувствую/ }).click()
  await galina.getByRole('button', { name: 'Хорошо', exact: true }).click()
  await expect(galina.getByText(/Сегодня: хорошо/)).toBeVisible()

  await anna.goto(`/circles/${circleId}/today`)
  await expect(anna.getByRole('region', { name: 'Самочувствие' })).toContainText('5 из 5')
})
