-- Tests for public.save_workout_template. Fails loudly (non-zero psql exit) on any broken expectation.
\set ON_ERROR_STOP on
begin;

insert into auth.users (id, email) values
  ('aaaaaaaa-0000-0000-0000-000000000001', 'a@test.dev'),
  ('bbbbbbbb-0000-0000-0000-000000000002', 'b@test.dev');
insert into public.users (id, name, email) values
  ('aaaaaaaa-0000-0000-0000-000000000001', 'A', 'a@test.dev'),
  ('bbbbbbbb-0000-0000-0000-000000000002', 'B', 'b@test.dev')
on conflict (id) do update set
  name = excluded.name,
  email = excluded.email;
insert into public.exercises (id, name) values
  ('e0000000-0000-0000-0000-000000000001', 'Bench Press'),
  ('e0000000-0000-0000-0000-000000000002', 'Overhead Press'),
  ('e0000000-0000-0000-0000-000000000003', 'Triceps Pushdown');

set local role authenticated;

-- 1. creates a template with exercises in order (0-based positions, matching the old client code)
select set_config('request.jwt.claim.sub', 'aaaaaaaa-0000-0000-0000-000000000001', true);
create temp table first_save as
  select id from public.save_workout_template('Push', array[
    'e0000000-0000-0000-0000-000000000001','e0000000-0000-0000-0000-000000000002','e0000000-0000-0000-0000-000000000003']::uuid[]);
do $$ begin
  if (select array_agg(exercise_id::text order by "position") from public.workout_template_exercises)
     is distinct from array['e0000000-0000-0000-0000-000000000001','e0000000-0000-0000-0000-000000000002','e0000000-0000-0000-0000-000000000003']
  then raise exception 'FAIL 1: exercises not stored in order'; end if;
  if (select min("position") from public.workout_template_exercises) <> 0 then raise exception 'FAIL 1b: positions must start at 0'; end if;
end $$;

-- 2. re-saving replaces the exercises and keeps the same template id
do $$ declare v_old uuid := (select id from first_save); v_new uuid; begin
  select id into v_new from public.save_workout_template('  Push  ', array['e0000000-0000-0000-0000-000000000002']::uuid[]);
  if v_new <> v_old then raise exception 'FAIL 2: template id changed on re-save'; end if;
  if (select count(*) from public.workout_template_exercises where template_id = v_old) <> 1 then raise exception 'FAIL 2b: exercises not replaced'; end if;
end $$;

-- 3. ATOMICITY: a failing save (unknown exercise) must leave the previous exercises intact
do $$ begin
  begin
    perform public.save_workout_template('Push', array['e0000000-0000-0000-0000-000000000001','deadbeef-0000-0000-0000-00000000dead']::uuid[]);
    raise exception 'FAIL 3: expected a foreign key violation';
  exception when foreign_key_violation then null; end;
  if (select count(*) from public.workout_template_exercises) <> 1 then raise exception 'FAIL 3b: failed save damaged the template'; end if;
end $$;

-- 4. per-user isolation: B gets their own 'Push' and cannot see A's rows
select set_config('request.jwt.claim.sub', 'bbbbbbbb-0000-0000-0000-000000000002', true);
select public.save_workout_template('Push', array['e0000000-0000-0000-0000-000000000003']::uuid[]);
do $$ begin
  if (select count(*) from public.workout_templates) <> 1 then raise exception 'FAIL 4: B sees another user''s template'; end if;
  if (select count(*) from public.workout_template_exercises) <> 1 then raise exception 'FAIL 4b: B sees another user''s exercises'; end if;
end $$;

-- 5. validation
select set_config('request.jwt.claim.sub', '', true);
do $$ begin
  begin perform public.save_workout_template('X', '{}'::uuid[]); raise exception 'FAIL 5: unauthenticated call allowed';
  exception when sqlstate '28000' then null; end;
end $$;
select set_config('request.jwt.claim.sub', 'aaaaaaaa-0000-0000-0000-000000000001', true);
do $$ begin
  begin perform public.save_workout_template('   ', '{}'::uuid[]); raise exception 'FAIL 5b: blank name allowed';
  exception when sqlstate '22023' then null; end;
  perform public.save_workout_template('Empty', null);   -- NULL list is treated as no exercises
end $$;

rollback;   -- leaves the scratch database clean
\echo 'save_workout_template: all tests passed'
