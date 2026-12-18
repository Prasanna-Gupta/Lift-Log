-- Tests for the streak state machine: update_streak_from_set(), fired by
-- trg_streak_on_set after each row inserted into workout_sets.
--
-- Streaks are the app's core mechanic, and the rules are not obvious from the
-- outside: a day counts once however many sets it holds, one missed day may
-- be forgiven, and that forgiveness is earned back by logging two days in a
-- row. Nothing pinned that down before, so any edit to the function could
-- change what a user's streak means without failing a single check.
--
-- These exercise the trigger directly rather than going through
-- save_workout_with_sets: RLS on that path is already covered by
-- security.test.sql, and inserting as the owner keeps the two concerns apart.
begin;
set local client_min_messages = warning;

insert into auth.users (id, email) values
  ('aaaaaaaa-0000-0000-0000-0000000057a1', 'streak-a@test.dev'),
  ('bbbbbbbb-0000-0000-0000-0000000057b2', 'streak-b@test.dev');
insert into public.users (id, name, email) values
  ('aaaaaaaa-0000-0000-0000-0000000057a1', 'A', 'streak-a@test.dev'),
  ('bbbbbbbb-0000-0000-0000-0000000057b2', 'B', 'streak-b@test.dev')
on conflict (id) do update set
  name = excluded.name,
  email = excluded.email;
insert into public.exercises (id, name) values
  ('e0000000-0000-0000-0000-0000000057e1', 'Squat');

-- Logs one set against a workout on the given date, which is what the app
-- does and what the trigger reacts to.
create function pg_temp.log_on(p_user uuid, p_date date) returns void
  language plpgsql as $$
declare v_workout uuid;
begin
  insert into public.workouts (user_id, date)
    values (p_user, p_date) returning id into v_workout;
  insert into public.workout_sets (workout_id, exercise_id, set_number, weight, reps)
    values (v_workout, 'e0000000-0000-0000-0000-0000000057e1', 1, 60, 5);
end $$;

create function pg_temp.check_streak(
  p_user uuid, p_what text,
  p_current int, p_longest int, p_last date, p_warning boolean
) returns void language plpgsql as $$
declare s record;
begin
  select * into s from public.streaks where user_id = p_user;
  if not found then
    raise exception '% : no streak row at all', p_what;
  end if;
  if s.current_streak is distinct from p_current
     or s.longest_streak is distinct from p_longest
     or s.last_logged_date is distinct from p_last
     or s.warning_used is distinct from p_warning then
    raise exception '% : expected (current=%, longest=%, last=%, warning=%) but got (current=%, longest=%, last=%, warning=%)',
      p_what, p_current, p_longest, p_last, p_warning,
      s.current_streak, s.longest_streak, s.last_logged_date, s.warning_used;
  end if;
end $$;

-- ---------------------------------------------------------------------------
-- A user's first ever set starts the streak, and no row exists before it
-- ---------------------------------------------------------------------------
do $$
begin
  if exists (select 1 from public.streaks
              where user_id = 'aaaaaaaa-0000-0000-0000-0000000057a1') then
    raise exception 'a streak row existed before the first set was logged';
  end if;
end $$;

select pg_temp.log_on('aaaaaaaa-0000-0000-0000-0000000057a1', date '2026-03-01');
select pg_temp.check_streak('aaaaaaaa-0000-0000-0000-0000000057a1',
  'first set ever', 1, 1, date '2026-03-01', false);

-- ---------------------------------------------------------------------------
-- A day counts once, however many sets or workouts it holds
-- ---------------------------------------------------------------------------
select pg_temp.log_on('aaaaaaaa-0000-0000-0000-0000000057a1', date '2026-03-01');
select pg_temp.log_on('aaaaaaaa-0000-0000-0000-0000000057a1', date '2026-03-01');
select pg_temp.check_streak('aaaaaaaa-0000-0000-0000-0000000057a1',
  'three workouts on one day', 1, 1, date '2026-03-01', false);

-- ---------------------------------------------------------------------------
-- Consecutive days increment
-- ---------------------------------------------------------------------------
select pg_temp.log_on('aaaaaaaa-0000-0000-0000-0000000057a1', date '2026-03-02');
select pg_temp.check_streak('aaaaaaaa-0000-0000-0000-0000000057a1',
  'second consecutive day', 2, 2, date '2026-03-02', false);

select pg_temp.log_on('aaaaaaaa-0000-0000-0000-0000000057a1', date '2026-03-03');
select pg_temp.check_streak('aaaaaaaa-0000-0000-0000-0000000057a1',
  'third consecutive day', 3, 3, date '2026-03-03', false);

-- A second workout on a day already counted must leave the streak alone. This
-- needs a streak above 1 to be meaningful: at 1, a wrongly-applied reset also
-- produces 1 and the bug hides.
select pg_temp.log_on('aaaaaaaa-0000-0000-0000-0000000057a1', date '2026-03-03');
select pg_temp.check_streak('aaaaaaaa-0000-0000-0000-0000000057a1',
  'second workout on an already-counted day', 3, 3, date '2026-03-03', false);

-- ---------------------------------------------------------------------------
-- One missed day is forgiven, and spends the grace
-- ---------------------------------------------------------------------------
select pg_temp.log_on('aaaaaaaa-0000-0000-0000-0000000057a1', date '2026-03-05');
select pg_temp.check_streak('aaaaaaaa-0000-0000-0000-0000000057a1',
  'one day missed, grace available', 4, 4, date '2026-03-05', true);

-- ---------------------------------------------------------------------------
-- A second missed day with the grace already spent resets the streak,
-- but never the record
-- ---------------------------------------------------------------------------
select pg_temp.log_on('aaaaaaaa-0000-0000-0000-0000000057a1', date '2026-03-07');
select pg_temp.check_streak('aaaaaaaa-0000-0000-0000-0000000057a1',
  'one day missed, grace already spent', 1, 4, date '2026-03-07', false);

-- ---------------------------------------------------------------------------
-- Logging a consecutive day earns the grace back
-- ---------------------------------------------------------------------------
select pg_temp.log_on('bbbbbbbb-0000-0000-0000-0000000057b2', date '2026-03-01');
select pg_temp.log_on('bbbbbbbb-0000-0000-0000-0000000057b2', date '2026-03-03');
select pg_temp.check_streak('bbbbbbbb-0000-0000-0000-0000000057b2',
  'grace spent', 2, 2, date '2026-03-03', true);

select pg_temp.log_on('bbbbbbbb-0000-0000-0000-0000000057b2', date '2026-03-04');
select pg_temp.check_streak('bbbbbbbb-0000-0000-0000-0000000057b2',
  'consecutive day restores the grace', 3, 3, date '2026-03-04', false);

-- ...and once restored it can be spent again.
select pg_temp.log_on('bbbbbbbb-0000-0000-0000-0000000057b2', date '2026-03-06');
select pg_temp.check_streak('bbbbbbbb-0000-0000-0000-0000000057b2',
  'grace spent a second time', 4, 4, date '2026-03-06', true);

-- ---------------------------------------------------------------------------
-- Two missed days are not forgiven, even with the grace untouched. This is the
-- boundary of the grace window: one day is forgiven, two is not.
-- ---------------------------------------------------------------------------
insert into auth.users (id, email) values
  ('cccccccc-0000-0000-0000-0000000057c3', 'streak-c@test.dev');
insert into public.users (id, name, email) values
  ('cccccccc-0000-0000-0000-0000000057c3', 'C', 'streak-c@test.dev')
on conflict (id) do update set name = excluded.name, email = excluded.email;

select pg_temp.log_on('cccccccc-0000-0000-0000-0000000057c3', date '2026-05-01');
select pg_temp.log_on('cccccccc-0000-0000-0000-0000000057c3', date '2026-05-02');
select pg_temp.check_streak('cccccccc-0000-0000-0000-0000000057c3',
  'two days logged, grace untouched', 2, 2, date '2026-05-02', false);

select pg_temp.log_on('cccccccc-0000-0000-0000-0000000057c3', date '2026-05-05');
select pg_temp.check_streak('cccccccc-0000-0000-0000-0000000057c3',
  'two days missed with the grace untouched', 1, 2, date '2026-05-05', false);

-- ---------------------------------------------------------------------------
-- A long gap resets to 1 regardless of the grace
-- ---------------------------------------------------------------------------
select pg_temp.log_on('bbbbbbbb-0000-0000-0000-0000000057b2', date '2026-04-20');
select pg_temp.check_streak('bbbbbbbb-0000-0000-0000-0000000057b2',
  'six-week gap', 1, 4, date '2026-04-20', false);

-- ---------------------------------------------------------------------------
-- Backfilling an older day leaves the streak untouched. The function returns
-- early on a non-positive gap, so a late entry can neither extend a streak
-- nor move last_logged_date backwards.
-- ---------------------------------------------------------------------------
select pg_temp.log_on('bbbbbbbb-0000-0000-0000-0000000057b2', date '2026-04-19');
select pg_temp.check_streak('bbbbbbbb-0000-0000-0000-0000000057b2',
  'backfilled an earlier day', 1, 4, date '2026-04-20', false);

-- ---------------------------------------------------------------------------
-- One user's logging never touches another's streak
-- ---------------------------------------------------------------------------
select pg_temp.check_streak('aaaaaaaa-0000-0000-0000-0000000057a1',
  'user A is unaffected by users B and C', 1, 4, date '2026-03-07', false);

-- ---------------------------------------------------------------------------
-- Rebuilding after a reset must not pull the record down with it. User A sits
-- at current=1 with longest=4, so the next consecutive day increments to 2
-- while the record stays 4 — the only shape that can catch a missing
-- greatest() on the increment path.
-- ---------------------------------------------------------------------------
select pg_temp.log_on('aaaaaaaa-0000-0000-0000-0000000057a1', date '2026-03-08');
select pg_temp.check_streak('aaaaaaaa-0000-0000-0000-0000000057a1',
  'rebuilding below the record', 2, 4, date '2026-03-08', false);

-- The function's "parent workout has no user or date" guard is unreachable:
-- workout_sets.workout_id is a foreign key and workouts.user_id / .date are
-- both NOT NULL, so there is no way to construct the case from SQL. Left
-- untested deliberately rather than with a test that asserts nothing.

-- ---------------------------------------------------------------------------
-- longest_streak is a high-water mark: it never decreases
-- ---------------------------------------------------------------------------
do $$
declare s record;
begin
  for s in select user_id, current_streak, longest_streak from public.streaks loop
    if s.longest_streak < s.current_streak then
      raise exception 'user % has longest_streak % below current_streak %',
        s.user_id, s.longest_streak, s.current_streak;
    end if;
  end loop;
end $$;

select 'streaks: all tests passed';
rollback;
