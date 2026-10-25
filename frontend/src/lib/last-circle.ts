/**
 * Последний открытый круг — только подсказка, куда вести с `/`. Источник правды — адрес
 * `/circles/$circleId/…`: ссылки из уведомлений открывают нужный круг, вкладки не мешают друг другу.
 *
 * Хранится в браузере, а не на сервере: в API такого поля нет, и для подсказки оно не нужно.
 * localStorage бывает недоступен (приватный режим), поэтому все обращения — в try/catch.
 */
const KEY = 'carebridge:last-circle'

export function readLastCircle(): string | null {
  try {
    return localStorage.getItem(KEY)
  } catch {
    return null
  }
}

export function rememberLastCircle(circleId: string) {
  try {
    localStorage.setItem(KEY, circleId)
  } catch {
    // без подсказки `/` просто откроет первый круг
  }
}

export function forgetLastCircle() {
  try {
    localStorage.removeItem(KEY)
  } catch {
    // нечего забывать
  }
}
