# CareBridge — Telegram-бот

Бот работает на Python 3.12, aiogram 3 и aiohttp. Получает сообщения от бэкенда через `POST /internal/messages` и отправляет их в Telegram.

## Запуск

```bash
cd bot
cp .env.example .env
uv sync
uv run python main.py
```

В `.env` нужны `BOT_TOKEN` и `INTERNAL_API_TOKEN`. Из корня проекта можно запустить `docker compose up --build bot`.

## Отправка сообщений

Эндпоинт требует заголовок `X-Internal-Token` со значением `INTERNAL_API_TOKEN`.

Старый формат запросов остаётся доступен:

```json
{"chatId": 123456, "text": "Маме пора принять Метформин"}
```

Для новых сообщений можно передать шаблон:

```json
{
  "chatId": 123456,
  "template": "INTAKE_REMINDER",
  "parameters": {"medicationName": "Метформин", "personDative": "Маме"}
}
```

| Шаблон | Обязательные параметры | Дополнительные параметры |
|---|---|---|
| `INTAKE_REMINDER` | `medicationName` | `personDative` |
| `INTAKE_ESCALATION_OWNER` | `medicationName` | `personName`, `personGender`, `nextRecipientDative` |
| `INTAKE_ESCALATION_CIRCLE` | `medicationName` | `personName`, `personGender` |
| `SOS_ALERT` | `personName`, `address` | — |
| `SOS_REPEAT` | `personName`, `address` | — |

`personDative` и `nextRecipientDative` передаются уже в нужном падеже. Для `personGender` доступны `female`, `male`, `neutral` (по умолчанию). Бот не изменяет имена и не отправляет сообщения о телефонных звонках.

Ответы эндпоинта: `202` — Telegram API принял сообщение, `400` — неверные данные, `401` — неверный токен, `502` — ошибка отправки.

## Тесты

```bash
cd bot
uv run python -m unittest discover -v
```

В тестах Telegram заменён на `AsyncMock`. Тексты сверены с правилами Voice, перенесёнными в `frontend/src/components/design-system/brand-section.tsx`, и сценарием `docs/sprints/sprint-4.md`. Оригинал Claude Design требует отдельной проверки. Для использования новых шаблонов бэкенду потребуется передавать `template` и `parameters`; существующий вызов с `text` продолжает работать.
