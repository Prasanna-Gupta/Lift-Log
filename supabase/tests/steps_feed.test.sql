-- Daily steps reach the feed (one row per day, refreshed as the count grows),
-- friends see them under the Cardio switch, and "Burned" prefers active calories.
\set ON_ERROR_STOP on
begin;

insert into auth.users (id, email) values
  ('aaaaaaaa-0000-0000-0000-0000000ff001', 'steps-a@test.dev'),
  ('bbbbbbbb-0000-0000-0000-0000000ff002', 'steps-b@test.dev'),
  ('cccccccc-0000-0000-0000-0000000ff003', 'steps-c@test.dev');
insert into public.users (id, name, email, feed_visible_cardio) values
  ('aaaaaaaa-0000-0000-0000-0000000ff001', 'Ann',  'steps-a@test.dev', true),
  ('bbbbbbbb-0000-0000-0000-0000000ff002', 'Ben',  'steps-b@test.dev', true),
  ('cccccccc-0000-0000-0000-0000000ff003', 'Cleo', 'steps-c@test.dev', true)
on conflict (id) do update set name = excluded.name, email = excluded.email, feed_visible_cardio = excluded.feed_visible_cardio;
insert into public.groups (id, name, invite_code, created_by) values ('90000000-0000-0000-0000-00000000ff09', 'G', 'STEP01', 'aaaaaaaa-0000-0000-0000-0000000ff001');
insert into public.group_members (group_id, user_id) values
  ('90000000-0000-0000-0000-00000000ff09', 'aaaaaaaa-0000-0000-0000-0000000ff001'),
  ('90000000-0000-0000-0000-00000000ff09', 'bbbbbbbb-0000-0000-0000-0000000ff002');

-- 1. Ben's sync upserts today's steps as himself: one feed row, no push
select set_config('request.jwt.claim.sub', 'bbbbbbbb-0000-0000-0000-0000000ff002', true);
set local role authenticated;
insert into public.daily_steps (user_id, date, steps, active_calories)
  values ('bbbbbbbb-0000-0000-0000-0000000ff002', current_date, 1200, 60)
  on conflict (user_id, date) do update set steps = excluded.steps, active_calories = excluded.active_calories;
reset role;
do $$ begin
  if (select count(*) from public.activity_feed where activity_type = 'steps') <> 1 then raise exception 'FAIL 1: expected 1 steps feed row'; end if;
  if not (select friends_notified from public.activity_feed where activity_type = 'steps') then raise exception 'FAIL 1b: steps must never push'; end if;
end $$;

-- 2. a later sync with more steps updates the same row and moves it up
update public.activity_feed set created_at = now() - interval '3 hours' where activity_type = 'steps';
select set_config('request.jwt.claim.sub', 'bbbbbbbb-0000-0000-0000-0000000ff002', true);
set local role authenticated;
insert into public.daily_steps (user_id, date, steps, active_calories)
  values ('bbbbbbbb-0000-0000-0000-0000000ff002', current_date, 6400, 310)
  on conflict (user_id, date) do update set steps = excluded.steps, active_calories = excluded.active_calories;
reset role;
do $$ begin
  if (select count(*) from public.activity_feed where activity_type = 'steps') <> 1 then raise exception 'FAIL 2: upsert duplicated the feed row'; end if;
  if (select created_at from public.activity_feed where activity_type = 'steps') < now() - interval '1 minute' then
    raise exception 'FAIL 2b: a new count should move the row to now'; end if;
end $$;

-- 3. Ann (same group) sees Ben's steps and calories through feed_items
select set_config('request.jwt.claim.sub', 'aaaaaaaa-0000-0000-0000-0000000ff001', true);
set local role authenticated;
do $$ begin
  if (select steps_count from public.feed_items where activity_type = 'steps' and user_name = 'Ben') is distinct from 6400 then
    raise exception 'FAIL 3: Ann should see Ben''s 6400 steps'; end if;
  if (select steps_active_calories from public.feed_items where activity_type = 'steps' and user_name = 'Ben') is distinct from 310 then
    raise exception 'FAIL 3b: active calories missing'; end if;
end $$;
reset role;

-- 4. Cleo (no shared group) sees nothing, and neither does Ann once Ben turns Cardio off
select set_config('request.jwt.claim.sub', 'cccccccc-0000-0000-0000-0000000ff003', true);
set local role authenticated;
do $$ begin
  if exists (select 1 from public.feed_items where activity_type = 'steps') then raise exception 'FAIL 4: stranger sees steps'; end if;
  if exists (select 1 from public.daily_steps where user_id = 'bbbbbbbb-0000-0000-0000-0000000ff002') then raise exception 'FAIL 4b: stranger reads daily_steps'; end if;
end $$;
reset role;
update public.users set feed_visible_cardio = false where id = 'bbbbbbbb-0000-0000-0000-0000000ff002';
select set_config('request.jwt.claim.sub', 'aaaaaaaa-0000-0000-0000-0000000ff001', true);
set local role authenticated;
do $$ begin
  if exists (select 1 from public.feed_items where activity_type = 'steps') then raise exception 'FAIL 4c: privacy switch ignored for steps'; end if;
end $$;
reset role;
update public.users set feed_visible_cardio = true where id = 'bbbbbbbb-0000-0000-0000-0000000ff002';

-- 5. Burned: active calories win over the session sum when larger, sessions still count without them
insert into public.cardio_sessions (user_id, external_id, activity_type, start_time, end_time, calories_burned, date)
  values ('bbbbbbbb-0000-0000-0000-0000000ff002', 'ride-1', 'Cycling', now() - interval '1 hour', now() - interval '20 minutes', 250, current_date);
insert into public.cardio_sessions (user_id, external_id, activity_type, start_time, end_time, calories_burned, date)
  values ('bbbbbbbb-0000-0000-0000-0000000ff002', 'ride-0', 'Cycling', now() - interval '1 day 1 hour', now() - interval '1 day', 180, current_date - 1);
do $$ begin
  if public.get_today_calories_burned('bbbbbbbb-0000-0000-0000-0000000ff002', current_date) <> 310 then
    raise exception 'FAIL 5: expected the 310 active calories'; end if;
  if public.get_today_calories_burned('bbbbbbbb-0000-0000-0000-0000000ff002', current_date - 1) <> 180 then
    raise exception 'FAIL 5b: without a steps row the session sum is used'; end if;
end $$;

-- 6. deleting the day removes its feed row
delete from public.daily_steps where user_id = 'bbbbbbbb-0000-0000-0000-0000000ff002';
do $$ begin
  if exists (select 1 from public.activity_feed where activity_type = 'steps') then raise exception 'FAIL 6: orphan steps feed row'; end if;
end $$;

do $$ begin raise notice 'steps_feed: all tests passed'; end $$;
rollback;
