#!/usr/bin/env sh
# Бэкап базы CareBridge (REL-06): дамп в формате pg_dump custom (-Fc) — сжатый, восстанавливается
# pg_restore целиком или по таблицам. Запускать из корня репозитория рядом с docker-compose.yml.
#
#   scripts/db-backup.sh [каталог]        # по умолчанию ./backups
#
# Хранит 14 последних дампов (REL-06: хранение 14 дней при ежедневном запуске).
set -eu

DIR="${1:-./backups}"
KEEP="${KEEP:-14}"
mkdir -p "$DIR"
FILE="$DIR/carebridge-$(date -u +%Y%m%d-%H%M%S).dump"

# переменные берутся внутри контейнера — пароль не попадает в командную строку хоста
docker compose exec -T postgres sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' > "$FILE.part"
mv "$FILE.part" "$FILE"
echo "Бэкап: $FILE ($(du -h "$FILE" | cut -f1))"

# старые дампы — прочь, остаются $KEEP последних
# shellcheck disable=SC2012 # имена файлов задаём сами
ls -1t "$DIR"/carebridge-*.dump 2>/dev/null | tail -n +"$((KEEP + 1))" | while read -r old; do
  rm -- "$old"
done
