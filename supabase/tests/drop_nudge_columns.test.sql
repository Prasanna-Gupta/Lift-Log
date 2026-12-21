-- The old nudge settings are gone from users; notification_prefs holds them.
do $$
begin
  if exists (
    select 1 from information_schema.columns
    where table_schema = 'public' and table_name = 'users'
      and column_name in ('nudge_enabled', 'nudge_cutoff_time')
  ) then
    raise exception 'users still has a nudge_* column';
  end if;

  if not exists (
    select 1 from information_schema.columns
    where table_schema = 'public' and table_name = 'notification_prefs'
      and column_name = 'workout_reminder_time'
  ) then
    raise exception 'notification_prefs.workout_reminder_time is missing';
  end if;
  raise notice 'drop_nudge_columns: all tests passed';
end $$;
