-- Tests for public.update_workout_with_sets (0007). Fails loudly on any broken expectation.
\set ON_ERROR_STOP on
begin;

insert into auth.users (id, email) values
  ('aaaaaaaa-0000-0000-0000-0000000007a1', 'upd-a@test.dev'),
  ('bbbbbbbb-0000-0000-0000-0000000007b2', 'upd-b@test.dev');
insert into public.users (id, name, email) values
  ('aaaaaaaa-0000-0000-0000-0000000007a1', 'A', 'upd-a@test.dev'),
  ('bbbbbbbb-0000-0000-0000-0000000007b2', 'B', 'upd-b@test.dev')
on conflict (id) do update set
  name = excluded.name,
  email = excluded.email;
insert into public.exercises (id, name) values
  ('e0000000-0000-0000-0000-0000000007e1', 'Bench Press'),
  ('e0000000-0000-0000-0000-0000000007e2', 'Row');

set local role authenticated;
select set_config('request.jwt.claim.sub', 'aaaaaaaa-0000-0000-0000-0000000007a1', true);

-- 1. first save (no id) creates the workout, its sets, one feed post and a streak
create temp table first_save as
  select id from public.update_workout_with_sets(null, 'Monday', date '2026-12-14',
    '[{"exercise_id":"e0000000-0000-0000-0000-0000000007e1","set_number":1,"weight":60,"reps":10}]'::jsonb);
do $$ begin
  if (select count(*) from public.workouts) <> 1 then raise exception 'FAIL 1: expected one workout'; end if;
  if (select count(*) from public.workout_sets) <> 1 then raise exception 'FAIL 1b: expected one set'; end if;
  if (select count(*) from public.activity_feed where activity_type = 'workout') <> 1 then raise exception 'FAIL 1c: feed trigger did not fire'; end if;
  if (select current_streak from public.streaks where user_id = 'aaaaaaaa-0000-0000-0000-0000000007a1') <> 1 then raise exception 'FAIL 1d: streak not started'; end if;
end $$;

-- 2. THE FIX: renaming and editing after saving updates the same workout
do $$ declare v_id uuid := (select id from first_save); v_new uuid; begin
  select id into v_new from public.update_workout_with_sets(v_id, 'Push', date '2026-12-14',
    '[{"exercise_id":"e0000000-0000-0000-0000-0000000007e1","set_number":1,"weight":60,"reps":10},
      {"exercise_id":"e0000000-0000-0000-0000-0000000007e1","set_number":2,"weight":65,"reps":8}]'::jsonb);
  if v_new <> v_id then raise exception 'FAIL 2: workout id changed'; end if;
  if (select count(*) from public.workouts) <> 1 then raise exception 'FAIL 2b: rename created a second workout'; end if;
  if (select title from public.workouts) <> 'Push' then raise exception 'FAIL 2c: title not updated'; end if;
  if (select count(*) from public.workout_sets) <> 2 then raise exception 'FAIL 2d: sets not replaced'; end if;
  if (select count(*) from public.activity_feed where activity_type = 'workout') <> 1 then raise exception 'FAIL 2e: feed post duplicated'; end if;
  if (select current_streak from public.streaks where user_id = 'aaaaaaaa-0000-0000-0000-0000000007a1') <> 1 then raise exception 'FAIL 2f: same-day resave changed the streak'; end if;
end $$;

-- 3. renaming onto a title already logged that day is refused and changes nothing
select public.update_workout_with_sets(null, 'Pull', date '2026-12-14',
  '[{"exercise_id":"e0000000-0000-0000-0000-0000000007e2","set_number":1,"weight":50,"reps":12}]'::jsonb);
do $$ begin
  begin
    perform public.update_workout_with_sets((select id from first_save), 'Pull', date '2026-12-14',
      '[{"exercise_id":"e0000000-0000-0000-0000-0000000007e1","set_number":1,"weight":99,"reps":1}]'::jsonb);
    raise exception 'FAIL 3: expected a unique violation';
  exception when unique_violation then null; end;
  if (select title from public.workouts where id = (select id from first_save)) <> 'Push' then raise exception 'FAIL 3b: refused rename changed the title'; end if;
  if (select count(*) from public.workout_sets where workout_id = (select id from first_save)) <> 2 then raise exception 'FAIL 3c: refused rename touched the sets'; end if;
end $$;

-- 4. an id from another date is not reused: it saves a new workout on the given date
do $$ begin
  perform public.update_workout_with_sets((select id from first_save), 'Push', date '2026-12-21',
    '[{"exercise_id":"e0000000-0000-0000-0000-0000000007e1","set_number":1,"weight":70,"reps":5}]'::jsonb);
  if (select count(*) from public.workouts where date = '2026-12-14') <> 2 then raise exception 'FAIL 4: last week''s workout was moved'; end if;
  if (select count(*) from public.workouts where date = '2026-12-21') <> 1 then raise exception 'FAIL 4b: new date not saved'; end if;
end $$;

-- 5. someone else's workout id is not updated
select set_config('request.jwt.claim.sub', 'bbbbbbbb-0000-0000-0000-0000000007b2', true);
do $$ begin
  perform public.update_workout_with_sets((select id from first_save), 'Hijack', date '2026-12-14', '[]'::jsonb);
end $$;
reset role;
do $$ begin
  if (select title from public.workouts where id = (select id from first_save)) <> 'Push' then raise exception 'FAIL 5: B renamed A''s workout'; end if;
  if (select count(*) from public.workout_sets where workout_id = (select id from first_save)) <> 2 then raise exception 'FAIL 5b: B touched A''s sets'; end if;
  if (select count(*) from public.workouts where user_id = 'bbbbbbbb-0000-0000-0000-0000000007b2') <> 1 then raise exception 'FAIL 5c: B''s call should save B''s own workout'; end if;
end $$;
set local role authenticated;

-- 6. signed out is refused
select set_config('request.jwt.claim.sub', '', true);
do $$ begin
  begin perform public.update_workout_with_sets(null, 'X', date '2026-12-14', '[]'::jsonb); raise exception 'FAIL 6: unauthenticated call allowed';
  exception when sqlstate '28000' then null; end;
end $$;

rollback;   -- leaves the scratch database clean
\echo 'update_workout_with_sets: all tests passed'
