import { expect, type Page } from '@playwright/test'

/** Уникальная почта на каждый прогон: база в CI общая для всех тестов */
export function uniqueEmail(name: string) {
  return `${name}-${Date.now()}-${Math.floor(Math.random() * 1e6)}@example.com`
}

export const PASSWORD = 'e2e-password-123'

/** Регистрация через интерфейс; после неё приложение открывает экран «Без круга» */
export async function register(page: Page, name: string, email: string, redirect?: string) {
  await page.goto(redirect ? `/register?redirect=${encodeURIComponent(redirect)}` : '/register')
  await page.getByLabel('Как вас зовут').fill(name)
  await page.getByLabel('Электронная почта').fill(email)
  await page.getByLabel('Пароль', { exact: true }).fill(PASSWORD)
  await page.getByText('Принимаю').click()
  await page.getByRole('button', { name: 'Создать аккаунт' }).click()
}

/** Создать круг с экрана «Без круга», шаги мастера пропустить (ONB-01); возвращает id круга */
export async function createCircle(page: Page, recipient: string, calledAs: string) {
  await page.getByRole('button', { name: 'Создать круг' }).click()
  await page.getByLabel('Имя и отчество').fill(recipient)
  await page.getByLabel('Как вы называете').fill(calledAs)
  await page.getByRole('button', { name: 'Дальше: лекарства' }).click()
  await page.getByRole('button', { name: 'Пропустить' }).click()
  await page.getByRole('button', { name: 'Пропустить' }).click()
  await expect(page).toHaveURL(/\/circles\/[0-9a-f-]+\/today/)
  return page.url().match(/circles\/([0-9a-f-]+)/)?.[1] ?? ''
}

/**
 * Последнее письмо на адрес из Mailpit (почтовая заглушка в compose, AUTH-01).
 * Возвращает первую ссылку из письма, которая ведёт в приложение.
 */
export async function linkFromMail(email: string, path: string) {
  const mailpit = process.env.MAILPIT_URL ?? 'http://localhost:8025'
  for (let attempt = 0; attempt < 20; attempt++) {
    const search = await fetch(
      `${mailpit}/api/v1/search?query=${encodeURIComponent(`to:${email}`)}`,
    )
    const { messages } = (await search.json()) as { messages: { ID: string }[] }
    if (messages.length > 0) {
      const message = await fetch(`${mailpit}/api/v1/message/${messages[0].ID}`)
      const { Text } = (await message.json()) as { Text: string }
      const link = Text.match(new RegExp(`https?://\\S*${path}\\S*`))?.[0]
      if (link) return new URL(link).pathname + new URL(link).search
    }
    await new Promise((resolve) => setTimeout(resolve, 500))
  }
  throw new Error(`Письмо на ${email} со ссылкой ${path} не пришло`)
}
