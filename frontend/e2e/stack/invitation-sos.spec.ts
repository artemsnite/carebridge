import { expect, test } from '@playwright/test'
import { createCircle, linkFromMail, register, uniqueEmail } from './helpers'

/**
 * Сценарий демо спринта 3: Анна приглашает Бориса, Борис вступает и поднимает SOS,
 * Анна видит тревогу ≤ 3 с, отвечает «Я еду» и закрывает тревогу с комментарием.
 * Два браузера — два контекста с разными сессиями.
 */
test('приглашение и тревога между двумя участниками', async ({ browser }) => {
  test.setTimeout(120_000)

  const anna = await (await browser.newContext()).newPage()
  const boris = await (await browser.newContext()).newPage()
  const annaEmail = uniqueEmail('anna')
  const borisEmail = uniqueEmail('boris')

  // Анна: регистрация, подтверждение почты, круг, приглашение Бориса
  await register(anna, 'Анна Петрова', annaEmail)
  await anna.goto(await linkFromMail(annaEmail, '/verify-email'))
  await expect(anna.getByRole('heading', { name: 'Почта подтверждена' })).toBeVisible()
  await anna.goto('/circles')
  const circleId = await createCircle(anna, 'Галина Ивановна', 'Мама')
  await anna.goto(`/circles/${circleId}/settings`)
  await anna.getByLabel('Почта нового участника').fill(borisEmail)
  await anna.getByRole('button', { name: 'Пригласить' }).click()
  await anna.getByRole('button', { name: 'Сохранить' }).click()

  // Борис: ссылка из письма → регистрация → подтверждение → вступление
  const invite = await linkFromMail(borisEmail, '/invite/')
  await boris.goto(invite)
  await expect(boris.getByText(/приглашает вас в круг «Мама»/)).toBeVisible()
  await boris.getByRole('link', { name: 'Создать аккаунт и вступить' }).click()
  await register(boris, 'Борис', borisEmail, invite)
  await boris.goto(await linkFromMail(borisEmail, '/verify-email'))
  // дождаться подтверждения: иначе переход по приглашению обрывает запрос и почта остаётся неподтверждённой
  await expect(boris.getByRole('heading', { name: 'Почта подтверждена' })).toBeVisible()
  await boris.goto(invite)
  await boris.getByRole('button', { name: 'Вступить в круг' }).click()
  await expect(boris).toHaveURL(new RegExp(`/circles/${circleId}/today`))

  // Анна держит открытым «Сегодня» — тревога должна прийти опросом
  await anna.goto(`/circles/${circleId}/today`)

  // Борис: удержание 3 секунды
  const hold = boris.getByRole('button', { name: /Нужна помощь/ })
  await hold.hover()
  await boris.mouse.down()
  await boris.waitForTimeout(3200)
  await boris.mouse.up()
  await expect(boris.getByText('Тревога отправлена')).toBeVisible()

  // Анна: тревога на весь экран не позже чем через 3 с (PERF-05)
  const alarm = anna.getByRole('alertdialog')
  await expect(alarm).toBeVisible({ timeout: 3000 })
  await alarm.getByRole('button', { name: 'Я еду' }).click()

  // Борис видит ответ Анны на полосе тревоги
  await expect(boris.getByText(/Анна Петрова едет/)).toBeVisible({ timeout: 5000 })

  // Анна закрывает тревогу с комментарием
  await alarm.getByRole('button', { name: 'Помощь больше не нужна' }).click()
  await anna.getByLabel('Что случилось').fill('Давление, приехала, всё хорошо')
  await anna.getByRole('button', { name: 'Да, всё в порядке' }).click()
  await expect(alarm).toBeHidden()
  await expect(boris.getByRole('button', { name: /SOS.*Открыть/ })).toBeHidden({ timeout: 5000 })
})
