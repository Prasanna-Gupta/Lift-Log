-- The cardio detail screen: heart rate columns, distance in the feed, and who can open a session.
\set ON_ERROR_STOP on
begin;

insert into auth.users (id, email) values
  ('aaaaaaaa-0000-0000-0000-0000000cd001', 'detail-a@test.dev'),
  ('bbbbbbbb-0000-0000-0000-0000000cd002', 'detail-b@test.dev'),
  ('cccccccc-0000-0000-0000-0000000cd003', 'detail-c@test.dev');
insert into public.users (id, name, email, feed_visible_cardio) values
  ('aaaaaaaa-0000-0000-0000-0000000cd001', 'Ann',  'detail-a@test.dev', true),
  ('bbbbbbbb-0000-0000-0000-0000000cd002', 'Ben',  'detail-b@test.dev', true),
  ('cccccccc-0000-0000-0000-0000000cd003', 'Cleo', 'detail-c@test.dev', true)
on conflict (id) do update set
  name = excluded.name,
  email = excluded.email,
  feed_visible_cardio = excluded.feed_visible_cardio;
insert into public.groups (id, name, invite_code, created_by) values ('90000000-0000-0000-0000-00000000cd09', 'G', 'DETL01', 'aaaaaaaa-0000-0000-0000-0000000cd001');
insert into public.group_members (group_id, user_id) values
  ('90000000-0000-0000-0000-00000000cd09', 'aaaaaaaa-0000-0000-0000-0000000cd001'),
  ('90000000-0000-0000-0000-00000000cd09', 'bbbbbbbb-0000-0000-0000-0000000cd002');

-- 1. Ben's app upserts a session with distance and heart rate, as the sync does
select set_config('request.jwt.claim.sub', 'bbbbbbbb-0000-0000-0000-0000000cd002', true);
set local role authenticated;
insert into public.cardio_sessions (user_id, external_id, activity_type, title, start_time, end_time, calories_burned, distance_meters, avg_heart_rate, min_heart_rate, max_heart_rate, date)
  values ('bbbbbbbb-0000-0000-0000-0000000cd002', 'tm-1', 'Treadmill', null, now() - interval '50 minutes', now() - interval '14 minutes', 312, 4200, 142, 98, 168, current_date)
  on conflict (user_id, external_id) do update set distance_meters = excluded.distance_meters, avg_heart_rate = excluded.avg_heart_rate;
-- an older session without the new numbers still saves
insert into public.cardio_sessions (user_id, external_id, activity_type, start_time, end_time, date)
  values ('bbbbbbbb-0000-0000-0000-0000000cd002', 'old-2', 'Cycling', now() - interval '1 day 1 hour', now() - interval '1 day', current_date - 1);
reset role;

-- 2. the feed carries the distance; sessions without one show null, not 0
select set_config('request.jwt.claim.sub', 'aaaaaaaa-0000-0000-0000-0000000cd001', true);
set local role authenticated;
do $$ begin
  if (select cardio_distance_meters from public.feed_items where user_name = 'Ben' and cardio_activity_type = 'Treadmill') is distinct from 4200::double precision then
    raise exception 'FAIL 2: distance missing from feed_items'; end if;
  if (select cardio_distance_meters from public.feed_items where user_name = 'Ben' and cardio_activity_type = 'Cycling') is not null then
    raise exception 'FAIL 2b: a session without distance should show null'; end if;
end $$;

-- 3. Ann, in Ben's group, can open the session and read its heart rate and his week
do $$ begin
  if (select avg_heart_rate from public.cardio_sessions where external_id = 'tm-1') is distinct from 142 then
    raise exception 'FAIL 3: group member cannot read the heart rate'; end if;
  if (select count(*) from public.cardio_sessions where user_id = 'bbbbbbbb-0000-0000-0000-0000000cd002' and date >= current_date - 6) <> 2 then
    raise exception 'FAIL 3b: group member cannot read the week of sessions'; end if;
end $$;

-- 4. Cleo, a stranger, cannot open it
select set_config('request.jwt.claim.sub', 'cccccccc-0000-0000-0000-0000000cd003', true);
do $$ begin
  if exists (select 1 from public.cardio_sessions where user_id = 'bbbbbbbb-0000-0000-0000-0000000cd002') then
    raise exception 'FAIL 4: stranger can read cardio sessions'; end if;
end $$;

-- 5. Ben's Cardio privacy switch hides the session from Ann's detail screen too
reset role;
update public.users set feed_visible_cardio = false where name = 'Ben';
select set_config('request.jwt.claim.sub', 'aaaaaaaa-0000-0000-0000-0000000cd001', true);
set local role authenticated;
do $$ begin
  if exists (select 1 from public.cardio_sessions where user_id = 'bbbbbbbb-0000-0000-0000-0000000cd002') then
    raise exception 'FAIL 5: privacy switch ignored for the detail screen'; end if;
end $$;
reset role;

rollback;
\echo 'cardio_detail: all tests passed'
