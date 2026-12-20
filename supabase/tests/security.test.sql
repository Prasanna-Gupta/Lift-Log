-- Security regression tests: anonymous access, function privileges, reaction policies, and that the save path
-- (RPC + triggers) still works for signed-in users after the privilege changes in 0004.
\set ON_ERROR_STOP on
begin;

-- ===== seed one row in EVERY table (as superuser, bypassing RLS) =====
insert into auth.users (id, email) values
  ('aaaaaaaa-0000-0000-0000-00000000a001', 'sec-a@test.dev'),
  ('bbbbbbbb-0000-0000-0000-00000000b002', 'sec-b@test.dev'),
  ('cccccccc-0000-0000-0000-00000000c003', 'sec-c@test.dev');
insert into public.users (id, name, email) values
  ('aaaaaaaa-0000-0000-0000-00000000a001', 'A', 'sec-a@test.dev'),
  ('bbbbbbbb-0000-0000-0000-00000000b002', 'B', 'sec-b@test.dev'),
  ('cccccccc-0000-0000-0000-00000000c003', 'C', 'sec-c@test.dev')
on conflict (id) do update set
  name = excluded.name,
  email = excluded.email;
insert into public.exercises (id, name) values ('e0000000-0000-0000-0000-00000000e001', 'Squat');
insert into public.workouts (id, user_id, date) values ('10000000-0000-0000-0000-000000000001', 'aaaaaaaa-0000-0000-0000-00000000a001', date '2026-01-01');
insert into public.workout_sets (workout_id, exercise_id, set_number, weight, reps)
  values ('10000000-0000-0000-0000-000000000001', 'e0000000-0000-0000-0000-00000000e001', 1, 100, 5);   -- triggers fill activity_feed + streaks
insert into public.body_weight_logs (user_id, weight_kg, date) values ('aaaaaaaa-0000-0000-0000-00000000a001', 80, date '2026-01-01');
insert into public.cardio_sessions (user_id, external_id, activity_type, start_time, end_time, date)
  values ('aaaaaaaa-0000-0000-0000-00000000a001', 'x1', 'Running', now(), now(), date '2026-01-01');
insert into public.daily_steps (user_id, date, steps) values ('aaaaaaaa-0000-0000-0000-00000000a001', date '2026-01-01', 1000);
insert into public.device_tokens (user_id, fcm_token) values ('aaaaaaaa-0000-0000-0000-00000000a001', 'tok');
insert into public.diet_logs (user_id, date, calories, protein_g) values ('aaaaaaaa-0000-0000-0000-00000000a001', date '2026-01-01', 500, 30);
insert into public.groups (id, name, invite_code, created_by) values ('90000000-0000-0000-0000-000000000009', 'G', 'ABC123', 'aaaaaaaa-0000-0000-0000-00000000a001');
insert into public.group_members (group_id, user_id) values
  ('90000000-0000-0000-0000-000000000009', 'aaaaaaaa-0000-0000-0000-00000000a001'),
  ('90000000-0000-0000-0000-000000000009', 'bbbbbbbb-0000-0000-0000-00000000b002');
insert into public.leaderboard_rank_state (group_id, user_id, last_rank) values ('90000000-0000-0000-0000-000000000009', 'aaaaaaaa-0000-0000-0000-00000000a001', 1);
insert into public.notifications (user_id, type, title, body) values ('aaaaaaaa-0000-0000-0000-00000000a001', 't', 'T', 'B');
insert into public.nudges (to_user_id, message) values ('aaaaaaaa-0000-0000-0000-00000000a001', 'm');
insert into public.notification_prefs (user_id) values ('aaaaaaaa-0000-0000-0000-00000000a001') on conflict do nothing;
insert into public.progress_photos (user_id, storage_path, date) values ('aaaaaaaa-0000-0000-0000-00000000a001', 'p', date '2026-01-01');
insert into public.streaks (user_id) values ('aaaaaaaa-0000-0000-0000-00000000a001') on conflict do nothing;
insert into public.workout_templates (id, user_id, name) values ('70000000-0000-0000-0000-000000000007', 'aaaaaaaa-0000-0000-0000-00000000a001', 'T');
insert into public.workout_template_exercises (template_id, exercise_id, position) values ('70000000-0000-0000-0000-000000000007', 'e0000000-0000-0000-0000-00000000e001', 0);
insert into public.local_foods (fdc_id, description, data_type) values (1, 'Apple', 'foundation');
insert into public.local_food_portions (fdc_id, label, grams) values (1, 'one', 100);
insert into public.reactions (activity_feed_id, user_id, reaction_type)
  select id, 'bbbbbbbb-0000-0000-0000-00000000b002', 'fire' from public.activity_feed limit 1;

-- a table added later without a seed row would make the anonymous check below vacuous, so insist on one
do $$ declare r record; n bigint; empty text := ''; begin
  for r in select c.relname from pg_class c join pg_namespace ns on ns.oid = c.relnamespace
           where ns.nspname = 'public' and c.relkind = 'r' order by 1 loop
    execute format('select count(*) from public.%I', r.relname) into n;
    if n = 0 then empty := empty || r.relname || ' '; end if;
  end loop;
  if empty <> '' then raise exception 'SEED MISSING: add a row for new table(s): %', empty; end if;
end $$;

-- ===== 1. anonymous users read nothing (RLS is the only barrier: anon holds table grants, as on Supabase) =====
set local role anon;
do $$ declare r record; n bigint; leaked text := ''; begin
  for r in select c.relname from pg_class c join pg_namespace ns on ns.oid = c.relnamespace
           where ns.nspname = 'public' and c.relkind in ('r', 'v', 'p')
             and c.relname not in ('local_foods', 'local_food_portions') order by 1 loop
    begin
      execute format('select count(*) from public.%I', r.relname) into n;
      if n > 0 then leaked := leaked || r.relname || '(' || n || ') '; end if;
    exception when insufficient_privilege then null;     -- blocked outright: also fine
    end;
  end loop;
  if leaked <> '' then raise exception 'FAIL 1: anon can read rows from: %', leaked; end if;
  if (select count(*) from public.local_foods) <> 1 then raise exception 'FAIL 1b: public food data should stay readable'; end if;
end $$;
do $$ begin
  begin insert into public.workouts (user_id, date) values ('aaaaaaaa-0000-0000-0000-00000000a001', date '2026-02-02');
        raise exception 'FAIL 1c: anon could insert';
  exception when insufficient_privilege then null; end;
end $$;
reset role;

-- ===== 2. function privileges =====
do $$ declare r record; offenders text := ''; begin
  for r in select p.oid, p.proname || '(' || pg_get_function_identity_arguments(p.oid) || ')' as sig
           from pg_proc p join pg_namespace n on n.oid = p.pronamespace
           where n.nspname = 'public' and p.prokind = 'f' and p.prorettype <> 'trigger'::regtype
             and not exists (select 1 from pg_depend d where d.objid = p.oid and d.deptype = 'e') loop
    if has_function_privilege('anon', r.oid, 'execute') then offenders := offenders || r.sig || ' '; end if;
  end loop;
  if offenders <> '' then raise exception 'FAIL 2: anon can execute: %', offenders; end if;
end $$;
do $$ declare f text; begin
  foreach f in array array['public.get_group_leaderboard_internal(uuid)', 'public.get_user_max_weight(uuid,uuid,uuid)'] loop
    if has_function_privilege('authenticated', f, 'execute') then raise exception 'FAIL 2b: authenticated can execute backend-only %', f; end if;
    if not has_function_privilege('service_role', f, 'execute') then raise exception 'FAIL 2c: backend (service_role) lost access to %', f; end if;
  end loop;
  foreach f in array array['public.create_group(text)', 'public.delete_group(uuid)', 'public.get_group_leaderboard(uuid)',
      'public.get_local_food_portions(bigint)', 'public.get_template_counts(uuid)', 'public.get_today_calories_burned(uuid,date)',
      'public.join_group_via_code(text)', 'public.leave_group(uuid)', 'public.save_workout_with_sets(text,date,jsonb)',
      'public.save_workout_template(text,uuid[])', 'public.update_workout_with_sets(uuid,text,date,jsonb)', 'public.claim_device_token(text)', 'public.search_local_foods(text,integer)', 'public.is_member_of(uuid)',
      'public.is_member_of_any_shared_group(uuid)', 'public.shares_group_with(uuid)'] loop
    if not has_function_privilege('authenticated', f, 'execute') then raise exception 'FAIL 2d: signed-in users lost access to %', f; end if;
  end loop;
end $$;

-- ===== 3. the save path (RPC + triggers) still works for a signed-in user =====
set local role authenticated;
select set_config('request.jwt.claim.sub', 'cccccccc-0000-0000-0000-00000000c003', true);
select public.save_workout_with_sets('Push', date '2026-03-03',
  '[{"exercise_id":"e0000000-0000-0000-0000-00000000e001","set_number":1,"weight":60,"reps":8}]'::jsonb);
do $$ begin
  if (select count(*) from public.activity_feed where user_id = 'cccccccc-0000-0000-0000-00000000c003') <> 1 then raise exception 'FAIL 3: feed trigger did not fire'; end if;
  if (select count(*) from public.streaks where user_id = 'cccccccc-0000-0000-0000-00000000c003') <> 1 then raise exception 'FAIL 3b: streak trigger did not fire'; end if;
end $$;

-- ===== 4. reactions: exactly one policy per command, same behaviour as before =====
reset role;
do $$ begin
  if (select count(*) from pg_policies where schemaname = 'public' and tablename = 'reactions') <> 4 then raise exception 'FAIL 4: expected 4 reaction policies'; end if;
  if (select count(distinct cmd) from pg_policies where schemaname = 'public' and tablename = 'reactions') <> 4 then raise exception 'FAIL 4b: duplicate policy for one command'; end if;
  if exists (select 1 from pg_proc where proname = 'update_streak_on_workout') then raise exception 'FAIL 4c: orphan function still present'; end if;
end $$;
set local role authenticated;
select set_config('request.jwt.claim.sub', 'aaaaaaaa-0000-0000-0000-00000000a001', true);
do $$ begin
  if (select count(*) from public.reactions) <> 1 then raise exception 'FAIL 4d: members must read reactions'; end if;
  insert into public.reactions (activity_feed_id, user_id, reaction_type)
    select id, 'aaaaaaaa-0000-0000-0000-00000000a001', 'clap' from public.activity_feed where user_id = 'aaaaaaaa-0000-0000-0000-00000000a001' limit 1;
  begin
    insert into public.reactions (activity_feed_id, user_id, reaction_type)
      select id, 'bbbbbbbb-0000-0000-0000-00000000b002', 'clap' from public.activity_feed limit 1;
    raise exception 'FAIL 4e: inserted a reaction as someone else';
  exception when insufficient_privilege then null; end;
  delete from public.reactions where user_id = 'bbbbbbbb-0000-0000-0000-00000000b002';          -- not mine: must delete nothing
  if (select count(*) from public.reactions where user_id = 'bbbbbbbb-0000-0000-0000-00000000b002') <> 1 then raise exception 'FAIL 4f: deleted someone else''s reaction'; end if;
  delete from public.reactions where user_id = 'aaaaaaaa-0000-0000-0000-00000000a001';           -- mine: allowed
  if exists (select 1 from public.reactions where user_id = 'aaaaaaaa-0000-0000-0000-00000000a001') then raise exception 'FAIL 4g: could not delete own reaction'; end if;
end $$;

rollback;
\echo 'security: all tests passed'
