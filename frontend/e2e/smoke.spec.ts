import { expect, test } from '@playwright/test'

// Вход открывается без сессии и без API, поэтому годится как дымовой тест в любом окружении.
// Главная `/` только перенаправляет: в круг или, без сессии, сюда же.
test('страница входа открывается', async ({ page }) => {
  await page.goto('/login')
  await expect(page.getByRole('heading', { name: 'Вход' })).toBeVisible()
})
