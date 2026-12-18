-- Tests for public.logged_workouts and the indexes added in 0003.
\set ON_ERROR_STOP on
begin;

insert into auth.users (id, email) values
  ('aaaaaaaa-0000-0000-0000-0000000000a1', 'view-a@test.dev'),
  ('bbbbbbbb-0000-0000-0000-0000000000b2', 'view-b@test.dev');
insert into public.users (id, name, email) values
  ('aaaaaaaa-0000-0000-0000-0000000000a1', 'A', 'view-a@test.dev'),
  ('bbbbbbbb-0000-0000-0000-0000000000b2', 'B', 'view-b@test.dev')
on conflict (id) do update set
  name = excluded.name,
  email = excluded.email;
insert into public.exercises (id, name) values ('e0000000-0000-0000-0000-0000000000c1', 'Squat');

set local role authenticated;
select set_config('request.jwt.claim.sub', 'aaaaaaaa-0000-0000-0000-0000000000a1', true);

-- A: one workout WITH a set (via the real RPC), one empty day-card
select public.save_workout_with_sets('Legs', date '2026-01-10',
  '[{"exercise_id":"e0000000-0000-0000-0000-0000000000c1","set_number":1,"weight":100,"reps":5}]'::jsonb);
insert into public.workouts (user_id, date, title) values ('aaaaaaaa-0000-0000-0000-0000000000a1', date '2026-01-11', 'Plan only');

do $$ begin
  if (select count(*) from public.workouts) <> 2 then raise exception 'FAIL setup: expected 2 workouts'; end if;
  if (select count(*) from public.logged_workouts) <> 1 then raise exception 'FAIL 1: view must hide the empty day-card'; end if;
  if (select title from public.logged_workouts) <> 'Legs' then raise exception 'FAIL 1b: wrong workout returned'; end if;
end $$;

-- the view carries the same columns the app decodes
do $$ begin
  perform id, user_id, date, title from public.logged_workouts;
end $$;

-- adding a set to the empty day-card makes it appear
insert into public.workout_sets (workout_id, exercise_id, set_number, weight, reps)
  select id, 'e0000000-0000-0000-0000-0000000000c1', 1, 80, 8 from public.workouts where title = 'Plan only';
do $$ begin
  if (select count(*) from public.logged_workouts) <> 2 then raise exception 'FAIL 2: day-card with a set must appear'; end if;
end $$;

-- B sees none of A's workouts (no shared group), via both table and view
select set_config('request.jwt.claim.sub', 'bbbbbbbb-0000-0000-0000-0000000000b2', true);
do $$ begin
  if (select count(*) from public.logged_workouts) <> 0 then raise exception 'FAIL 3: RLS leak through the view'; end if;
end $$;

-- anonymous role has no access to the view
reset role;
set local role anon;
do $$ begin
  begin perform 1 from public.logged_workouts; raise exception 'FAIL 4: anon can read the view';
  exception when insufficient_privilege then null; end;
end $$;

-- the indexes exist
reset role;
do $$ declare missing text; begin
  select string_agg(i, ', ') into missing from unnest(array[
    'workout_sets_workout_id_idx','workout_sets_exercise_id_idx','workouts_date_idx','workout_template_exercises_tpl_idx',
    'activity_feed_user_created_idx','activity_feed_workout_ref_id_idx','diet_logs_user_date_idx',
    'group_members_user_id_idx','device_tokens_user_id_idx','nudges_to_user_created_idx']) as i
  where not exists (select 1 from pg_indexes where schemaname = 'public' and indexname = i);
  if missing is not null then raise exception 'FAIL 5: missing indexes: %', missing; end if;
end $$;

rollback;
\echo 'logged_workouts: all tests passed'
