#!/usr/bin/env bash
# Teste les migrations sur un Postgres + PostGIS local jetable (hors pg_cron).
# Usage : backend/tests/run.sh   (nécessite postgresql + postgis installés)
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
DIR="$(mktemp -d)"; PORT=54329
BIN="$(dirname "$(command -v pg_ctl 2>/dev/null || ls /usr/lib/postgresql/*/bin/pg_ctl | tail -1)")"
"$BIN/initdb" -D "$DIR" -U postgres -A trust >/dev/null
"$BIN/pg_ctl" -D "$DIR" -o "-p $PORT -k $DIR" -l "$DIR/log" start >/dev/null
trap '"$BIN/pg_ctl" -D "$DIR" stop >/dev/null; rm -rf "$DIR"' EXIT
PSQL=(psql -h "$DIR" -p "$PORT" -U postgres -v ON_ERROR_STOP=1 -q)
"${PSQL[@]}" -f "$HERE/supabase_stubs.sql"
"${PSQL[@]}" -f "$HERE/../supabase/migrations/20261210000000_init.sql"
"${PSQL[@]}" -f "$HERE/../supabase/migrations/20261210000300_live_state_mine.sql"
"${PSQL[@]}" -f "$HERE/../supabase/migrations/20261210000400_power_watch.sql"
"${PSQL[@]}" -f "$HERE/../supabase/referentiel/quartiers.sql"
"${PSQL[@]}" -f "$HERE/quartiers_test.sql"
"${PSQL[@]}" -f "$HERE/smoke_test.sql"
"${PSQL[@]}" -f "$HERE/live_state_mine_test.sql"
"${PSQL[@]}" -f "$HERE/power_watch_test.sql"
