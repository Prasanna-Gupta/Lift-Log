-- Tests for 0014: saving a workout again keeps pr_notified for records already
-- announced. A set alerts when the backend's record check would alert on it:
-- pr_notified = false and heavier than every other set of that exercise.
\set ON_ERROR_STOP on
begin;

insert into auth.users (id, email) values ('aaaaaaaa-0000-0000-0000-0000000014a1', 'pr-a@test.dev');
insert into public.users (id, name, email) values ('aaaaaaaa-0000-0000-0000-0000000014a1', 'A', 'pr-a@test.dev')
on conflict (id) do update set
  name = excluded.name,
  email = excluded.email;
insert into public.exercises (id, name) values
  ('e0000000-0000-0000-0000-0000000014e1', 'Bench Press'),
  ('e0000000-0000-0000-0000-0000000014e2', 'Row');

-- The weights checkNewPRs() would announce, as "exercise weight" (mirrors
-- backend/src/nudgeScheduler.js, using the same get_user_max_weight).
create function pg_temp.alerts() returns text language sql as $$
  select coalesce(string_agg(e.name || ' ' || s.weight, ', ' order by e.name, s.weight), '')
  from public.workout_sets s
  join public.workouts w on w.id = s.workout_id
  join public.exercises e on e.id = s.exercise_id
  cross join lateral public.get_user_max_weight(w.user_id, s.exercise_id, s.id) as best
  where not s.pr_notified and best > 0 and s.weight > best;
$$;
-- What the backend does after a run: every pending set is marked.
create function pg_temp.run_check() returns void language sql as $$
  update public.workout_sets set pr_notified = true where not pr_notified;
$$;
create function pg_temp.sets(variadic p_weights numeric[]) returns jsonb language sql as $$
  select jsonb_agg(jsonb_build_object('exercise_id', 'e0000000-0000-0000-0000-0000000014e1', 'set_number', i, 'weight', w, 'reps', 5))
  from unnest(p_weights) with ordinality as t(w, i);
$$;

select set_config('request.jwt.claim.sub', 'aaaaaaaa-0000-0000-0000-0000000014a1', true);

-- last week's best is 60, then today's 80 is a record, announced once
select public.update_workout_with_sets(null, 'Old', date '2026-12-07', pg_temp.sets(60));
select pg_temp.run_check();
create temp table today as select id from public.update_workout_with_sets(null, 'Monday', date '2026-12-14', pg_temp.sets(80));
do $$ begin
  if pg_temp.alerts() <> 'Bench Press 80' then raise exception 'FAIL setup: the first record must alert, got "%"', pg_temp.alerts(); end if;
end $$;

-- 1. renamed before the check has run: still waiting to be announced
select public.update_workout_with_sets((select id from today), 'Mon', date '2026-12-14', pg_temp.sets(80));
do $$ begin
  if pg_temp.alerts() <> 'Bench Press 80' then raise exception 'FAIL 1: a record not yet announced was lost, got "%"', pg_temp.alerts(); end if;
end $$;
select pg_temp.run_check();

-- 2. THE FIX: renaming doesn't reset the flag
select public.update_workout_with_sets((select id from today), 'Push', date '2026-12-14', pg_temp.sets(80));
do $$ begin
  if exists (select 1 from public.workout_sets where not pr_notified) then raise exception 'FAIL 2: renaming reset pr_notified'; end if;
  if pg_temp.alerts() <> '' then raise exception 'FAIL 2b: renaming alerts again: %', pg_temp.alerts(); end if;
end $$;

-- 3. adding a lighter set doesn't alert, for it or for the old record
select public.update_workout_with_sets((select id from today), 'Push', date '2026-12-14', pg_temp.sets(80, 70));
do $$ begin
  if exists (select 1 from public.workout_sets where not pr_notified) then raise exception 'FAIL 3: a lighter set was left pending'; end if;
  if pg_temp.alerts() <> '' then raise exception 'FAIL 3b: a lighter set alerts: %', pg_temp.alerts(); end if;
end $$;

-- 4. a heavier set does alert, and only that set
select public.update_workout_with_sets((select id from today), 'Push', date '2026-12-14', pg_temp.sets(80, 70, 82.5));
do $$ begin
  if pg_temp.alerts() <> 'Bench Press 82.5' then raise exception 'FAIL 4: a heavier set must alert, got "%"', pg_temp.alerts(); end if;
  if (select count(*) from public.workout_sets where not pr_notified) <> 1 then raise exception 'FAIL 4b: only the heavier set should be pending'; end if;
end $$;
select pg_temp.run_check();

-- 5. another exercise doesn't inherit the flag
select public.update_workout_with_sets((select id from today), 'Push', date '2026-12-14',
  pg_temp.sets(82.5) || '[{"exercise_id":"e0000000-0000-0000-0000-0000000014e2","set_number":1,"weight":40,"reps":8}]'::jsonb);
do $$ begin
  if (select pr_notified from public.workout_sets where exercise_id = 'e0000000-0000-0000-0000-0000000014e2') then raise exception 'FAIL 5: a new exercise was marked notified'; end if;
  if not (select pr_notified from public.workout_sets where weight = 82.5) then raise exception 'FAIL 5b: bench press lost its flag'; end if;
end $$;
select pg_temp.run_check();

-- 6. older builds: save_workout_with_sets behaves the same on a re-save
select public.save_workout_with_sets('Push', date '2026-12-14', pg_temp.sets(82.5, 75));
do $$ begin
  if pg_temp.alerts() <> '' or exists (select 1 from public.workout_sets where not pr_notified) then
    raise exception 'FAIL 6: save_workout_with_sets reset the flag';
  end if;
end $$;
select public.save_workout_with_sets('Push', date '2026-12-14', pg_temp.sets(82.5, 85));
do $$ begin
  if pg_temp.alerts() <> 'Bench Press 85' then raise exception 'FAIL 6b: a heavier set must alert, got "%"', pg_temp.alerts(); end if;
end $$;

rollback;
\echo 'pr_notified: all tests passed'
