-- 0012: fix the race on a user's first streak row.
--
-- update_streak_from_set() (0001 baseline) looked for the user's streaks row
-- and inserted one when it was missing. Two sets saved at the same moment by
-- a brand-new user (two phones, or a retry while the first request was still
-- running) could both see no row, and the second insert then failed on
-- streaks_user_id_key, rolling back that whole workout save.
--
-- Now the row is created with "on conflict do nothing" first and then locked,
-- so concurrent first sets queue on the same row. Everything after the lock
-- is unchanged: a fresh row has last_logged_date null and takes the existing
-- "first logged day" branch, which sets the streak to 1.

create or replace function public.update_streak_from_set() returns trigger
  language plpgsql security definer
  set search_path to 'public'
  as $$
declare
  s record;
  v_user_id uuid;
  v_date date;
  days_since int;
begin
  select w.user_id, w.date into v_user_id, v_date
  from workouts w where w.id = new.workout_id;

  if v_user_id is null or v_date is null then
    return new;
  end if;

  -- Make sure the row exists before locking it. Two first-ever sets saved at
  -- the same moment used to both miss the row and both insert, and the loser
  -- hit streaks_user_id_key and failed the whole save. With on conflict the
  -- loser inserts nothing, then waits on the row lock below and sees the
  -- winner's result.
  insert into streaks (user_id, current_streak, longest_streak, last_logged_date, warning_used)
  values (v_user_id, 0, 0, null, false)
  on conflict (user_id) do nothing;

  select * into s from streaks where user_id = v_user_id for update;

  -- A new row has no date yet, so it takes the "first logged day" branch.
  if s.last_logged_date is null then
    update streaks
    set current_streak = 1, longest_streak = greatest(longest_streak, 1),
        last_logged_date = v_date, warning_used = false
    where user_id = v_user_id;
    return new;
  end if;

  days_since := v_date - s.last_logged_date;

  if days_since <= 0 then
    return new;
  elsif days_since = 1 then
    update streaks
    set current_streak = s.current_streak + 1,
        longest_streak = greatest(s.longest_streak, s.current_streak + 1),
        last_logged_date = v_date, warning_used = false
    where user_id = v_user_id;
  elsif days_since = 2 and not s.warning_used then
    update streaks
    set current_streak = s.current_streak + 1,
        longest_streak = greatest(s.longest_streak, s.current_streak + 1),
        last_logged_date = v_date, warning_used = true
    where user_id = v_user_id;
  else
    update streaks
    set current_streak = 1,
        longest_streak = greatest(s.longest_streak, 1),
        last_logged_date = v_date, warning_used = false
    where user_id = v_user_id;
  end if;

  return new;
end;
$$;
