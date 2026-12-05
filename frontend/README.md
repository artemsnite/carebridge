# CareBridge — фронтенд

SPA: Vite + React + TypeScript, TanStack Router и Query, Tailwind v4 и shadcn/ui, клиент к API
генерируется orval. Подробнее — в [../docs/architecture.md](../docs/architecture.md).

## Что уже есть

Вход и регистрация, подтверждение почты и сброс пароля, профиль с привязкой Telegram, круг:
«Без круга», создание и настройки (подопечный, медкарточка, контакты, участники и роли,
приглашения, согласие), страница приглашения, SOS с экраном тревоги, «Лекарства»: список назначений,
препарат с фото упаковки и расписанием (каждый день, по дням недели, курсом, «по необходимости»).
Мастер первого круга (ONB-01): подопечный → лекарства → приглашение родных, любой шаг можно
пропустить, в конце — «Сегодня» нового круга (`/circles/<круг>/setup`).
«Сегодня»: сводка дня, «День по часам» с приёмами, отметка «Мама приняла» / «Пропустить» в одно
нажатие, цепочка эскалации, счётчик ждущих приёмов у «Лекарств»; интервал эскалации — в настройках.
Колокольчик со счётчиком непрочитанных и центр уведомлений: переход к приёму или тревоге.
Web Push (NOTIF-02): в профиле «Уведомления в браузере» — включить и выключить на этом устройстве;
service worker `public/push-sw.js` (область `/push/`, рядом с MSW) показывает уведомление и по
нажатию открывает приём или тревогу. На моках подписка работает, а сами push не приходят — нет
закрытого ключа. iPhone — P1 (ADR-014).
Режим подопечного `/elder/<круг>`: часы, кто сейчас рядом и кто придёт («В 15:00 придёт Олег»),
четыре действия — «Я выпила таблетки», «Как я себя чувствую» (три лица → дневник), «Позвонить <имя>»,
«Нужна помощь» с удержанием 3 с; подопечный попадает туда сам вместо «Сегодня». Начальный JS экрана —
не больше 150 КБ gzip: `pnpm build && pnpm size` (PERF-03, ADR-019).
«Календарь»: неделя и месяц, события (визит, приём у врача, врач на дом, обследование) с повторением
«по дням недели» или «каждые N дней», дежурства — кто и в какие часы с подопечным.
«Дневник»: записи по дням — самочувствие 1–5, заметка, показатели (давление, пульс, температура,
сахар, вес, сатурация) с проверкой допустимых диапазонов; на «Сегодня» — блок «Самочувствие».
«Дела»: покупки, оплата, ремонт, документы, медицина; исполнителя назначают сразу или дело берут
«Возьму» (если опередили — «Уже взял Олег»), «Выполнена» с фото чека, «Не смогу». «Лента круга» —
приёмы, дневник, визиты, дела и тревоги по времени. На «Сегодня» — кто дежурит и кто придёт, блок
«Дела» и последние записи ленты.
Раскладка — от 360 px (нижние вкладки) до компьютера (боковая панель).

`pnpm dev` без бэкенда отвечает моками MSW. Проверить состояние экрана (404, ошибку) можно из
консоли браузера: `__msw.worker.use(__msw.http.get('/api/v1/…', () => __msw.HttpResponse.json({}, { status: 404 })))`.

## Дизайн

Экраны делаются по [дизайн-системе CareBridge в Claude Design](https://claude.ai/design/p/751f9d44-408b-4625-a530-49e58e03e8bc). Правила — в [../docs/process.md](../docs/process.md), раздел «Дизайн».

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
pnpm size         # после pnpm build: вес экрана подопечного ≤ 150 КБ gzip (PERF-03)
pnpm test:e2e     # Playwright на моках (сначала pnpm exec playwright install)
E2E_BASE_URL=http://localhost:8080 pnpm test:e2e   # e2e/stack против docker compose
PERF_RUNS=100 E2E_BASE_URL=http://localhost:8080 pnpm test:e2e --project perf   # PERF-05, см. docs/perf-05.md
pnpm api          # генерация клиента и моков из OpenAPI
pnpm icons <Bulk> # генерация иконок из экспорта Hugeicons, см. «Иконки»
```

`VITE_API_PROXY` меняет адрес бэкенда для `pnpm dev`.

## Клиент к API

Типы, хуки и MSW-моки генерируются из `../docs/openapi.json` командой `pnpm api` в
`src/api/generated/` — руками этот код не правим. Пока спецификации нет, команда упадёт; путь к
ней фиксируется во втором спринте (см. `orval.config.ts` и `docs/sprints/sprint-2.md`).
Транспорт настроен в одном месте — `src/api/http-client.ts` (cookie-сессия, `withCredentials`).

## Иконки

Набор — [Hugeicons](https://hugeicons.com) Pro, стиль Bulk: двухтоновые, сетка 24×24. Каждая иконка —
отдельный компонент в `src/components/icons/bulk/<имя>.ts`, сгенерированный из SVG; руками эти
файлы не правим.

### Как подключить

Иконку импортируют из её собственного файла. Общего `index.ts` нет намеренно: в dev Vite грузил бы
все ~3 700 модулей, а так в сборку попадают только используемые иконки.

```tsx
import { Home01Icon } from '@/components/icons/bulk/home-01'

<Home01Icon />                                  // 24px, цвет — currentColor
<Home01Icon size={20} className="text-pencil" /> // цвет и размер как у текста рядом
<Home01Icon solid />                            // второй слой без прозрачности
<Home01Icon secondaryOpacity={0.6} />           // своя прозрачность второго слоя
<Home01Icon aria-label="Главная" />             // без подписи иконка скрыта от скринридеров
```

- **Имя файла** — имя иконки в Hugeicons в kebab-case: `calendar-03`, `arrow-down-01-sharp`.
  **Компонент** — то же в PascalCase с `Icon` на конце: `Calendar03Icon`, `ArrowDown01SharpIcon`.
- Если одно имя есть в разных категориях Hugeicons, к нему добавлена категория:
  `angle-mathematics`, `angle-smiley-emojis`.
- Найти иконку: `ls src/components/icons/bulk | grep calendar`.
- Прозрачность второго слоя можно задать целой ветке интерфейса: `[--icon-secondary-opacity:0.6]`.

В компоненты дизайн-системы иконку передают как компонент, а не строкой:

```tsx
import { CloudIcon } from '@/components/icons/bulk/cloud'
import { PencilIcon } from '@/components/icons/bulk/pencil'
import { PlusSignIcon } from '@/components/icons/bulk/plus-sign'

<Button icon={PlusSignIcon}>Пригласить</Button>
<IconButton icon={PencilIcon} label="Настройки круга" />
<Stamp icon={CloudIcon}>Сохранено</Stamp>
```

Тип такой иконки — `BulkIcon` из `@/lib/create-bulk-icon`.

### Как обновить набор

Распакуйте экспорт Hugeicons «Bulk» (папка с категориями и SVG внутри) и запустите:

```bash
pnpm icons ~/Downloads/Bulk
```

Скрипт `scripts/generate-bulk-icons.mjs` целиком пересоздаёт `src/components/icons/bulk/`: цвета
заменяет на `currentColor` (второй слой сохраняет прозрачность), белые подложки убирает,
`clipPath` во весь viewBox разворачивает. Компоненты строит `createBulkIcon` из
`src/lib/create-bulk-icon.tsx`. Biome эту папку не проверяет — код в ней сгенерирован.

## Структура

```
src/
  main.tsx              точка входа: QueryClient + роутер
  routes/               файловый роутинг TanStack Router
  routeTree.gen.ts      генерируется плагином, править не нужно
  api/http-client.ts    транспорт на fetch и мутатор для orval (ADR-019)
  components/ui/        компоненты shadcn/ui (pnpm dlx shadcn@latest add ...)
  components/icons/bulk/ иконки Hugeicons, генерируются pnpm icons
  lib/utils.ts          cn() для классов
  lib/create-bulk-icon.tsx фабрика компонентов-иконок
  styles/globals.css    Tailwind и токены темы
scripts/
  generate-bulk-icons.mjs генерация иконок из SVG
e2e/                    тесты Playwright
```
