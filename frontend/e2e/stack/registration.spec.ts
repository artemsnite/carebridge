import { expect, test } from '@playwright/test'
import { createCircle, register, uniqueEmail } from './helpers'

test('регистрация открывает экран «Без круга»', async ({ page }) => {
  await register(page, 'Анна Петрова', uniqueEmail('anna'))

  await expect(page.getByRole('heading', { name: 'Здравствуйте, Анна' })).toBeVisible()
  await expect(page.getByRole('button', { name: 'Создать круг' })).toBeVisible()
})

test('после регистрации можно создать круг', async ({ page }) => {
  await register(page, 'Анна Петрова', uniqueEmail('anna'))
  await createCircle(page, 'Галина Ивановна', 'Мама')
  await expect(page.getByRole('button', { name: /Нужна помощь/ })).toBeVisible()
})
