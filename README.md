# CareBridge

Веб-приложение для семьи, которая вместе заботится о пожилом человеке: лекарства с напоминаниями и эскалацией, визиты и дежурства, журнал самочувствия, тревожная кнопка SOS, бытовые задачи и лента событий круга в одном месте.

Учебный командный проект МФТИ (два семестра, три человека).

## Стек

- **Фронтенд:** Vite, React, TypeScript, TanStack Router и Query, orval, shadcn/ui, Tailwind
- **Бэкенд:** Java, Spring Boot, Spring Security, Flyway, springdoc-openapi
- **Telegram-бот:** Python, aiogram
- **Данные и инфраструктура:** PostgreSQL, Garage (S3), Mailpit (почта на демо), nginx, Docker Compose, GitHub Actions (Redis — с P1)

## Структура репозитория

```
frontend/   SPA на React
backend/    Spring Boot
bot/        Telegram-бот на Python (aiogram)
docs/       документация проекта
```

## Быстрый старт

Требуется Docker (Docker Desktop или Docker Engine с Compose).

```bash
cp .env.example .env     # значения для локальной разработки
docker compose up --build
```

После запуска:

| Что | Адрес |
|---|---|
| Приложение (nginx + SPA, `/api` — бэкенд) | `http://localhost:8080` |
| Mailpit — все письма приложения: подтверждение почты, сброс пароля, приглашения | `http://localhost:8025` |
| PostgreSQL (для отладки) | `localhost:5433` |

Порты меняются в `.env` (`WEB_PORT`, `POSTGRES_PORT`); на хост их пробрасывает `docker-compose.override.yml`, на сервере он не применяется.

Mailpit — почтовая заглушка: письма никуда не уходят, а складываются в его веб-интерфейс. Настоящий SMTP-провайдер подключается переменными окружения бэкенда, когда понадобится (ADR-008). Контейнер Mailpit появляется вместе с подтверждением почты (AUTH-01).

### Telegram-бот

Боту нужен токен от [@BotFather](https://t.me/BotFather) в переменной `BOT_TOKEN` (в корневом `.env`). Для разработки заведите своего тестового бота — общий токен в репозиторий не кладём. Без токена остальной стек работает как обычно, просто уведомления в Telegram не уходят. Подробнее — в [bot/README.md](bot/README.md).

### Фронтенд без бэкенда

Для работы над интерфейсом стек не обязателен: `pnpm dev` во `frontend/` поднимает SPA с моками API — см. [frontend/README.md](frontend/README.md).

## Документация

Начни с [docs/project.md](docs/project.md), затем [docs/architecture.md](docs/architecture.md). Полный индекс — в [docs/README.md](docs/README.md).

- [Требования (ФТ и НФТ)](docs/requirements.md)
- [Пользовательские сценарии](docs/user-stories.md)
- [Процесс разработки](docs/process.md)
- [Принятые решения](docs/decisions.md)
- [Текущий спринт](docs/sprints/sprint-3.md)

## Как вносить изменения

Работаем через GitHub Projects (Бэклог → В работе → Ревью → Готово). Одна задача — одна ветка и один PR; перед слиянием должен пройти CI и ревью. Подробнее — в [docs/process.md](docs/process.md).

## Команда

- Артём — лид, фронтенд, архитектура, развёртывание
- Лиза — бэкенд: люди и данные
- Маша — бэкенд: события и доставка
