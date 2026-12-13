#!/usr/bin/env bash
# Dump the LIVE Supabase public schema into a versioned baseline migration (schema only, no row data).
# Usage (from the repo root):
#   DATABASE_URL='postgresql://postgres.<ref>:<db-password>@<pooler-host>:5432/postgres' bash scripts/dump_schema.sh
# Get the URL from Supabase dashboard > Connect > Session pooler. Never commit it.
set -euo pipefail
: "${DATABASE_URL:?Set DATABASE_URL (Supabase dashboard > Connect > Session pooler)}"
command -v pg_dump >/dev/null || { echo "pg_dump not found. On Arch: sudo pacman -S postgresql"; exit 1; }
[ -d supabase ] || { echo "Run from the repo root (the folder containing supabase/)."; exit 1; }

OUT=supabase/migrations/0001_baseline.sql
mkdir -p supabase/migrations
pg_dump "$DATABASE_URL" --schema-only --schema=public --no-owner --no-privileges -f "$OUT"

if grep -qiE "eyJ[A-Za-z0-9_-]{20,}|service_role_key|postgres://|postgresql://" "$OUT"; then
  echo "WARNING: $OUT contains secret-looking text. Review it before committing."
fi
echo "Wrote $OUT ($(wc -l < "$OUT") lines)"
printf 'Tables:    %s\n' "$(grep -c '^CREATE TABLE' "$OUT" || true)"
printf 'Policies:  %s\n' "$(grep -c '^CREATE POLICY' "$OUT" || true)"
printf 'Functions: %s\n' "$(grep -c '^CREATE FUNCTION' "$OUT" || true)"
printf 'Triggers:  %s\n' "$(grep -c '^CREATE TRIGGER' "$OUT" || true)"
