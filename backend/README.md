# CareBridge — бэкенд

Spring Boot 3.5 на Java 21. Один процесс: REST API, планировщик напоминаний, рассылка уведомлений
(SSE — с P1). Подробнее — в [../docs/architecture.md](../docs/architecture.md).

## Что уже есть

Только каркас: точка входа, настройки Spring Security (Argon2id, cookie-сессия), подключение к
Postgres, Flyway, springdoc, Actuator, тест на подъём контекста через Testcontainers.
Эндпоинтов, сущностей и миграций пока нет — они появляются по задачам спринта.

## Команды

Maven отдельно ставить не нужно, он скачивается обёрткой `./mvnw` при первом запуске.

```bash
./mvnw spring-boot:run            # запуск (нужен Postgres на localhost:5432)
./mvnw test                       # тесты (нужен запущенный Docker — Testcontainers)
./mvnw -DskipTests package        # сборка jar в target/
```

## Настройки

Все параметры читаются из переменных окружения, значения по умолчанию — для локального запуска
(см. `src/main/resources/application.yml`):

| Переменная | По умолчанию |
|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/carebridge` |
| `DB_USER`, `DB_PASSWORD` | `carebridge` |
| `SERVER_PORT` | `8080` |
| `COOKIE_SECURE` | `false` (в продакшене — `true`) |
| `LOG_LEVEL` | `INFO` |

## Структура

```
src/main/java/ru/mipt/carebridge/
  CareBridgeApplication.java   точка входа, @EnableScheduling
  config/SecurityConfig.java   правила доступа и PasswordEncoder
src/main/resources/
  application.yml              настройки
  db/migration/                миграции Flyway (V1__init.sql и далее)
src/test/java/                 тесты
```

Полезные адреса после запуска: `/actuator/health`, `/swagger-ui.html`, `/v3/api-docs`.
