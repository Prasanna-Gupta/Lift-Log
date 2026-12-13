-- Mirrors Supabase's default privileges on the public schema (pg_dump --no-privileges drops them).
-- Run AFTER the baseline + migrations.
grant select, insert, update, delete on all tables in schema public to authenticated;
grant execute on all functions in schema public to authenticated;
