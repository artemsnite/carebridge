# CareBridge — фронтенд

SPA: Vite + React + TypeScript, TanStack Router и Query, Tailwind v4 и shadcn/ui, клиент к API
генерируется orval. Подробнее — в [../docs/architecture.md](../docs/architecture.md).

## Что уже есть

Только каркас: сборка, роутинг, QueryClient, токены темы, настройка orval, линтер Biome,
Vitest и Playwright с одним дымовым тестом каждый. Экранов пока нет.

## Требования

Node ≥ 22.19 (в `.nvmrc` — 24) и pnpm 10. Если используешь nvm: `nvm use`.

## Команды

```bash
pnpm install
pnpm dev          # http://localhost:5173, /api проксируется на localhost:8080
pnpm build        # сборка в dist/ (сначала vite, потом проверка типов)
pnpm lint         # Biome: линтер + формат
pnpm format       # то же с исправлением
pnpm test         # Vitest
pnpm test:e2e     # Playwright (сначала pnpm exec playwright install)
pnpm api          # генерация клиента и моков из OpenAPI
```

`VITE_API_PROXY` меняет адрес бэкенда для `pnpm dev`.

## Клиент к API

Типы, хуки и MSW-моки генерируются из `../docs/openapi.json` командой `pnpm api` в
`src/api/generated/` — руками этот код не правим. Пока спецификации нет, команда упадёт; путь к
ней фиксируется в первом спринте (см. `orval.config.ts` и `docs/sprints/sprint-1.md`).
Транспорт настроен в одном месте — `src/api/http-client.ts` (cookie-сессия, `withCredentials`).

## Структура

```
src/
  main.tsx              точка входа: QueryClient + роутер
  routes/               файловый роутинг TanStack Router
  routeTree.gen.ts      генерируется плагином, править не нужно
  api/http-client.ts    axios-инстанс и мутатор для orval
  components/ui/        компоненты shadcn/ui (pnpm dlx shadcn@latest add ...)
  lib/utils.ts          cn() для классов
  styles/globals.css    Tailwind и токены темы
e2e/                    тесты Playwright
```
