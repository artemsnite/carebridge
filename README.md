# CareBridge

Веб-приложение для семьи, которая вместе заботится о пожилом человеке: лекарства с напоминаниями и эскалацией, визиты и дежурства, журнал самочувствия, тревожная кнопка SOS, бытовые задачи и лента событий круга в одном месте.

Учебный командный проект МФТИ (два семестра, три человека).

## Стек

- **Фронтенд:** Vite, React, TypeScript, TanStack Router и Query, orval, shadcn/ui, Tailwind
- **Бэкенд:** Java, Spring Boot, Spring Security, Flyway, springdoc-openapi
- **Telegram-бот:** Python, aiogram
- **Данные и инфраструктура:** PostgreSQL, MinIO, nginx, Docker Compose, GitHub Actions (Redis — с P1)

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

После запуска приложение доступно на `http://localhost:8080` (порт уточнить в `docker-compose.yml`).

> Статус: `docker-compose.yml` и `.env.example` появятся во втором спринте — до этого команда может не работать.

## Документация

Начни с [docs/project.md](docs/project.md), затем [docs/architecture.md](docs/architecture.md). Полный индекс — в [docs/README.md](docs/README.md).

- [Требования (ФТ и НФТ)](docs/requirements.md)
- [Пользовательские сценарии](docs/user-stories.md)
- [Процесс разработки](docs/process.md)
- [Принятые решения](docs/decisions.md)
- [Ближайший спринт](docs/sprints/sprint-3.md)

## Как вносить изменения

Работаем через GitHub Projects (Бэклог → В работе → Ревью → Готово). Одна задача — одна ветка и один PR; перед слиянием должен пройти CI и ревью. Подробнее — в [docs/process.md](docs/process.md).

## Команда

- Артём — лид, фронтенд, архитектура, развёртывание
- Лиза — бэкенд: люди и данные
- Маша — бэкенд: события и доставка
