# CareBridge — Telegram-бот

Бот работает на Python 3.12, aiogram 3 и aiohttp. Принимает сообщения от бэкенда через `POST /internal/messages` и отправляет их в Telegram.

## Запуск

```bash
cd bot
cp .env.example .env
uv sync
uv run python main.py
```

В `.env` нужны `BOT_TOKEN` и `INTERNAL_API_TOKEN`. Это `bot/.env` — только для запуска без Docker.

В Docker (`docker compose up --build bot` из корня проекта) бот берёт `BOT_TOKEN`, `INTERNAL_API_TOKEN` и `PROXY_*` из корневого `.env`, а на сервере — из переменных Coolify. `bot/.env` в образ не попадает.

## Отправка сообщений

Эндпоинт требует заголовок `X-Internal-Token` со значением `INTERNAL_API_TOKEN`.

```json
{"chatId": 123456, "text": "Маме пора принять Метформин"}
```

Тексты напоминаний, эскалаций и SOS формирует бэкенд. Бот отправляет их без изменений. Формат `template` / `parameters` не используется.

Ответы эндпоинта: `202` — Telegram API принял сообщение, `400` — неверные данные, `401` — неверный токен, `502` — ошибка отправки.

## Тесты

```bash
cd bot
uv run python -m unittest discover
```

Тесты используют `AsyncMock` и не обращаются к Telegram API.
