-- Tests for 0012: update_streak_from_set() creates the streaks row with
-- "insert ... on conflict do nothing" before locking it, so two first-ever
-- sets saved at once no longer collide on streaks_user_id_key.
--
-- A single test session can't run two transactions at once, so this pins the
-- two states the fix relies on: a user with no row gets one with streak 1, and
-- a user whose row was just created by another session (still empty, no date)
-- also ends at streak 1 instead of failing. The real two-session race was
-- checked by hand with two psql sessions when 0012 was written.
begin;
set local client_min_messages = warning;

insert into auth.users (id, email) values
  ('cccccccc-0000-0000-0000-0000000057c3', 'race-c@test.dev'),
  ('dddddddd-0000-0000-0000-0000000057d4', 'race-d@test.dev');
insert into public.users (id, name, email) values
  ('cccccccc-0000-0000-0000-0000000057c3', 'C', 'race-c@test.dev'),
  ('dddddddd-0000-0000-0000-0000000057d4', 'D', 'race-d@test.dev')
on conflict (id) do update set name = excluded.name, email = excluded.email;
insert into public.exercises (id, name) values
  ('e0000000-0000-0000-0000-0000000057e9', 'Bench');

create function pg_temp.log_on(p_user uuid, p_date date) returns void
  language plpgsql as $$
declare v_workout uuid;
begin
  insert into public.workouts (user_id, date)
    values (p_user, p_date) returning id into v_workout;
  insert into public.workout_sets (workout_id, exercise_id, set_number, weight, reps)
    values (v_workout, 'e0000000-0000-0000-0000-0000000057e9', 1, 40, 8);
end $$;

create function pg_temp.expect(p_user uuid, p_what text, p_current int, p_longest int, p_last date)
  returns void language plpgsql as $$
declare s record; n int;
begin
  select count(*) into n from public.streaks where user_id = p_user;
  if n <> 1 then
    raise exception '% : expected exactly one streak row, found %', p_what, n;
  end if;
  select * into s from public.streaks where user_id = p_user;
  if s.current_streak <> p_current or s.longest_streak <> p_longest
     or s.last_logged_date is distinct from p_last then
    raise exception '% : expected (%, %, %) got (%, %, %)', p_what,
      p_current, p_longest, p_last, s.current_streak, s.longest_streak, s.last_logged_date;
  end if;
end $$;

-- No row yet: the first set creates it with streak 1.
select pg_temp.log_on('cccccccc-0000-0000-0000-0000000057c3', date '2026-04-01');
select pg_temp.expect('cccccccc-0000-0000-0000-0000000057c3', 'first set, no row before', 1, 1, date '2026-04-01');

-- A second workout the same day (the second request of the race) keeps one row and streak 1.
select pg_temp.log_on('cccccccc-0000-0000-0000-0000000057c3', date '2026-04-01');
select pg_temp.expect('cccccccc-0000-0000-0000-0000000057c3', 'second first-day save', 1, 1, date '2026-04-01');

-- The next day still counts as usual.
select pg_temp.log_on('cccccccc-0000-0000-0000-0000000057c3', date '2026-04-02');
select pg_temp.expect('cccccccc-0000-0000-0000-0000000057c3', 'day after', 2, 2, date '2026-04-02');

-- The row exists but is empty, as the other session's "on conflict" insert
-- leaves it: the set must not fail and must start the streak.
insert into public.streaks (user_id, current_streak, longest_streak, last_logged_date, warning_used)
  values ('dddddddd-0000-0000-0000-0000000057d4', 0, 0, null, false);
select pg_temp.log_on('dddddddd-0000-0000-0000-0000000057d4', date '2026-04-05');
select pg_temp.expect('dddddddd-0000-0000-0000-0000000057d4', 'row made by another session', 1, 1, date '2026-04-05');

select 'streak_first_insert: all tests passed';
rollback;
