import { expect, test } from '@playwright/test'
import { createCircle, linkFromMail, register, uniqueEmail } from './helpers'

/** «ЧЧ:ММ» по Москве через `minutes` минут */
function moscowTime(minutes: number) {
  return new Intl.DateTimeFormat('en-GB', {
    timeZone: 'Europe/Moscow',
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  }).format(new Date(Date.now() + minutes * 60_000))
}

/**
 * Сценарий демо спринта 4: Анна добавляет Метформин на ближайшие минуты, планировщик делает
 * приём «Ждём отметку» и присылает уведомление, Анна отмечает приём за маму (MED-04, MED-05).
 * Telegram здесь не участвует: бот в e2e не запущен и у тестовых участников его нет.
 */
test('приём лекарства: добавить → напоминание → отметка за подопечного', async ({ browser }) => {
  test.setTimeout(6 * 60_000)

  const anna = await (await browser.newContext({ timezoneId: 'Europe/Moscow' })).newPage()
  const email = uniqueEmail('anna-meds')
  await register(anna, 'Анна Петрова', email)
  await anna.goto(await linkFromMail(email, '/verify-email'))
  await expect(anna.getByRole('heading', { name: 'Почта подтверждена' })).toBeVisible()
  await anna.goto('/circles')
  const circleId = await createCircle(anna, 'Галина Ивановна', 'Мама')

  // для демо интервал эскалации — 1 минута; это та же настройка круга
  await anna.goto(`/circles/${circleId}/settings`)
  await anna.getByLabel('Через сколько напоминать семье').selectOption('1')
  await expect(anna.getByText(/через 1 мин напишем организатору/)).toBeVisible()

  // время считаем прямо перед формой: приём раньше создания препарата не напоминает,
  // а «через 2 минуты» с округлением вниз даёт запас 1–2 минуты
  const time = moscowTime(2)
  test.skip(time < moscowTime(0), 'около полуночи приём уйдёт на завтра')

  // добавить препарат через интерфейс
  await anna.goto(`/circles/${circleId}/meds/new`)
  await anna.getByLabel('Название').fill('Метформин')
  await anna.getByLabel('Дозировка').fill('500 мг')
  await anna.getByLabel('Сколько за раз').fill('1 таблетка')
  await anna.getByLabel('Еда').selectOption('WITH_MEAL')
  await anna.getByLabel('Время приёма 1').fill(time)
  await anna.getByRole('button', { name: 'Добавить лекарство' }).click()
  await anna.getByRole('tab', { name: 'Все назначения' }).click()
  await expect(anna.getByText('Метформин')).toBeVisible()

  // напоминание: приём ждёт отметку, в колокольчике — уведомление
  await anna.goto(`/circles/${circleId}/today`)
  // exact: та же фраза есть в сводке дня — «ждём отметку с 13:00»
  await expect(anna.getByText('Ждём отметку', { exact: true })).toBeVisible({
    timeout: 4 * 60_000,
  })
  // колокольчик на телефоне («Уведомления, непрочитанных: 1») или пункт в боковой панели
  await expect(anna.getByRole('link', { name: /Уведомления.*непрочитанных/ }).first()).toBeVisible({
    timeout: 2 * 60_000,
  })

  // отметка за подопечного — одно нажатие, сервер пишет, кто отметил
  await anna.getByRole('button', { name: 'Мама приняла' }).click()
  await expect(anna.getByText(/· вы$/)).toBeVisible()
  await anna.reload()
  await expect(anna.getByText('Принято', { exact: true })).toBeVisible()
  await expect(anna.getByText('Ждём отметку')).toHaveCount(0)
})
