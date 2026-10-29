# CareBridge — Telegram-бот

Бот уведомлений на Python 3.12 и [aiogram](https://docs.aiogram.dev/) 3. Работает через long polling,
отдельного порта не открывает. Подробнее об устройстве системы — в [../docs/architecture.md](../docs/architecture.md).

## Команды

Зависимости ставит [uv](https://docs.astral.sh/uv/), версия Python берётся из `.python-version`.

```bash
cp .env.example .env              # затем вписать токен бота
uv sync                           # установка зависимостей
uv run python bot.py              # запуск
docker compose up --build bot     # запуск в контейнере (из корня репозитория)
```

## Настройки

Параметры читаются из переменных окружения или из файла `.env`:

| Переменная | Описание |
|---|---|
| `BOT_TOKEN` | токен бота от [@BotFather](https://t.me/BotFather); без него бот не запустится |

## Структура

```
main.py            точка входа: диспетчер, обработчики, запуск polling
pyproject.toml    зависимости (aiogram, python-dotenv)
uv.lock           зафиксированные версии
Dockerfile        образ на python:3.12-slim, зависимости через uv
.env.example      пример настроек
```
