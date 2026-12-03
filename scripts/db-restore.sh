#!/usr/bin/env sh
# Восстановление базы CareBridge из дампа db-backup.sh (REL-06, RTO ≤ 4 ч).
# ВНИМАНИЕ: текущие данные базы заменяются данными из дампа.
#
#   scripts/db-restore.sh backups/carebridge-20261203-020000.dump
#
# Порядок: остановить backend и бота (чтобы никто не писал), восстановить, запустить обратно.
set -eu

FILE="${1:?укажите файл дампа}"
[ -f "$FILE" ] || { echo "Нет файла $FILE" >&2; exit 1; }

# останавливаем только то из backend и бота, что запущено, и запускаем это же обратно — даже если
# восстановление упало (тогда база остаётся прежней: --single-transaction)
WRITERS=$(docker compose ps --services --status running | grep -E '^(backend|bot)$' || true)
if [ -n "$WRITERS" ]; then
  # shellcheck disable=SC2086 # список сервисов — по словам
  docker compose stop $WRITERS
  trap 'docker compose start $WRITERS' EXIT
fi

# схема public пересоздаётся целиком — исчезают и таблицы, которых в дампе нет (например, после
# неудачной миграции), — и всё это одной транзакцией: при ошибке база остаётся прежней
docker compose exec -T postgres sh -c '
  { echo "DROP SCHEMA public CASCADE; CREATE SCHEMA public;"; pg_restore --no-owner -f -; } |
    PGOPTIONS="-c client_min_messages=warning" \
    psql -q -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v ON_ERROR_STOP=1 --single-transaction >/dev/null
' < "$FILE"
echo "Восстановлено из $FILE"
