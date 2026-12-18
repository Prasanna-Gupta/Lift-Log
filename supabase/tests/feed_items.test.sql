-- feed_items must show a user their own items and those of shared-group members (honouring privacy flags),
-- with full detail columns, and nothing for strangers or anonymous callers.
\set ON_ERROR_STOP on
begin;

insert into auth.users (id, email) values
  ('aaaaaaaa-0000-0000-0000-00000000f001', 'feed-a@test.dev'),
  ('bbbbbbbb-0000-0000-0000-00000000f002', 'feed-b@test.dev'),
  ('cccccccc-0000-0000-0000-00000000f003', 'feed-c@test.dev');
insert into public.users (id, name, email, feed_visible_workouts, feed_visible_diet) values
  ('aaaaaaaa-0000-0000-0000-00000000f001', 'Ann',   'feed-a@test.dev', true, true),
  ('bbbbbbbb-0000-0000-0000-00000000f002', 'Ben',   'feed-b@test.dev', true, true),
  ('cccccccc-0000-0000-0000-00000000f003', 'Cleo',  'feed-c@test.dev', true, true)
on conflict (id) do update set
  name = excluded.name,
  email = excluded.email,
  feed_visible_workouts = excluded.feed_visible_workouts,
  feed_visible_diet = excluded.feed_visible_diet;
insert into public.exercises (id, name) values ('e0000000-0000-0000-0000-00000000f0e1', 'Row');
-- group: Ann + Ben. Cleo is a stranger.
insert into public.groups (id, name, invite_code, created_by) values ('90000000-0000-0000-0000-0000000000f9', 'G', 'FEED01', 'aaaaaaaa-0000-0000-0000-00000000f001');
insert into public.group_members (group_id, user_id) values
  ('90000000-0000-0000-0000-0000000000f9', 'aaaaaaaa-0000-0000-0000-00000000f001'),
  ('90000000-0000-0000-0000-0000000000f9', 'bbbbbbbb-0000-0000-0000-00000000f002');

-- one workout each (feed rows come from the triggers) + a diet log for Ben
insert into public.workouts (id, user_id, date, title) values
  ('10000000-0000-0000-0000-0000000000a1', 'aaaaaaaa-0000-0000-0000-00000000f001', date '2026-01-01', 'Ann Pull'),
  ('10000000-0000-0000-0000-0000000000b2', 'bbbbbbbb-0000-0000-0000-00000000f002', date '2026-01-01', 'Ben Pull'),
  ('10000000-0000-0000-0000-0000000000c3', 'cccccccc-0000-0000-0000-00000000f003', date '2026-01-01', 'Cleo Pull');
insert into public.workout_sets (workout_id, exercise_id, set_number, weight, reps)
  select id, 'e0000000-0000-0000-0000-00000000f0e1', 1, 50, 10 from public.workouts where title like '% Pull';
insert into public.diet_logs (user_id, date, calories, protein_g, meal_label)
  values ('bbbbbbbb-0000-0000-0000-00000000f002', date '2026-01-01', 650, 40, 'Lunch');

select set_config('request.jwt.claim.sub', 'aaaaaaaa-0000-0000-0000-00000000f001', true);
set local role authenticated;

-- 1. Ann sees her own and Ben's items, with full details, and not Cleo's
do $$ declare names text; begin
  select string_agg(user_name || ':' || activity_type, ',' order by user_name, activity_type) into names from public.feed_items;
  if names is distinct from 'Ann:workout,Ben:diet,Ben:workout' then raise exception 'FAIL 1: Ann sees %', names; end if;
  if (select workout_title from public.feed_items where user_name = 'Ben' and activity_type = 'workout') is distinct from 'Ben Pull'
    then raise exception 'FAIL 1b: workout detail lost'; end if;
  if (select workout_exercise_count from public.feed_items where user_name = 'Ben' and activity_type = 'workout') is distinct from 1
    then raise exception 'FAIL 1c: exercise count lost'; end if;
  if (select diet_calories from public.feed_items where user_name = 'Ben' and activity_type = 'diet') is distinct from 650
    then raise exception 'FAIL 1d: diet detail lost'; end if;
end $$;

-- 2. the stranger sees only herself
select set_config('request.jwt.claim.sub', 'cccccccc-0000-0000-0000-00000000f003', true);
do $$ begin
  if (select string_agg(user_name, ',') from public.feed_items) is distinct from 'Cleo' then raise exception 'FAIL 2: stranger sees other users'' items'; end if;
end $$;

-- 3. Ben's privacy toggle still hides his diet from Ann
reset role;
update public.users set feed_visible_diet = false where name = 'Ben';
select set_config('request.jwt.claim.sub', 'aaaaaaaa-0000-0000-0000-00000000f001', true);
set local role authenticated;
do $$ begin
  if exists (select 1 from public.feed_items where user_name = 'Ben' and activity_type = 'diet') then raise exception 'FAIL 3: privacy flag ignored'; end if;
  if not exists (select 1 from public.feed_items where user_name = 'Ben' and activity_type = 'workout') then raise exception 'FAIL 3b: workout hidden by diet flag'; end if;
end $$;

-- 4. anonymous callers get nothing, and profile_summary is gone
reset role;
set local role anon;
do $$ declare n bigint; begin
  begin select count(*) into n from public.feed_items; if n <> 0 then raise exception 'FAIL 4: anon reads % feed rows', n; end if;
  exception when insufficient_privilege then null; end;
end $$;
reset role;
do $$ begin
  if to_regclass('public.profile_summary') is not null then raise exception 'FAIL 4b: profile_summary still exists'; end if;
end $$;

rollback;
\echo 'feed_items: all tests passed'
