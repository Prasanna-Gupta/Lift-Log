#!/usr/bin/env bash
# Build a scratch database from the migrations and run the SQL tests.
# Usage:  TEST_DATABASE_URL=postgresql://user@host:5432/scratch_db bash scripts/test_db.sh
# The target database must be EMPTY and disposable (never point this at your real Supabase project).
set -euo pipefail
: "${TEST_DATABASE_URL:?Set TEST_DATABASE_URL to an empty scratch database}"
case "$TEST_DATABASE_URL" in *supabase.co*|*supabase.com*) echo "Refusing to run against Supabase."; exit 1;; esac
psql_() { psql "$TEST_DATABASE_URL" -v ON_ERROR_STOP=1 -q "$@"; }
psql_ -f supabase/tests/00_supabase_shims.sql
for f in supabase/migrations/*.sql; do echo "apply $f"; psql_ -f "$f"; done
psql_ -f supabase/tests/01_default_grants.sql
for t in supabase/tests/*.test.sql; do echo "run   $t"; psql "$TEST_DATABASE_URL" -v ON_ERROR_STOP=1 -q -f "$t"; done
