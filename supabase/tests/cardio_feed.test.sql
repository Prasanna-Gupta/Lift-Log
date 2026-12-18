-- Cardio sessions reach the feed, with the right visibility, timing and cleanup.
\set ON_ERROR_STOP on
begin;

insert into auth.users (id, email) values
  ('aaaaaaaa-0000-0000-0000-0000000ca001', 'cardio-a@test.dev'),
  ('bbbbbbbb-0000-0000-0000-0000000ca002', 'cardio-b@test.dev'),
  ('cccccccc-0000-0000-0000-0000000ca003', 'cardio-c@test.dev');
insert into public.users (id, name, email, feed_visible_cardio) values
  ('aaaaaaaa-0000-0000-0000-0000000ca001', 'Ann',  'cardio-a@test.dev', true),
  ('bbbbbbbb-0000-0000-0000-0000000ca002', 'Ben',  'cardio-b@test.dev', true),
  ('cccccccc-0000-0000-0000-0000000ca003', 'Cleo', 'cardio-c@test.dev', true)
on conflict (id) do update set
  name = excluded.name,
  email = excluded.email,
  feed_visible_cardio = excluded.feed_visible_cardio;
insert into public.groups (id, name, invite_code, created_by) values ('90000000-0000-0000-0000-00000000ca09', 'G', 'CARD01', 'aaaaaaaa-0000-0000-0000-0000000ca001');
insert into public.group_members (group_id, user_id) values
  ('90000000-0000-0000-0000-00000000ca09', 'aaaaaaaa-0000-0000-0000-0000000ca001'),
  ('90000000-0000-0000-0000-00000000ca09', 'bbbbbbbb-0000-0000-0000-0000000ca002');

-- 1. the activity type is allowed; junk types still are not
do $$ begin
  begin
    insert into public.activity_feed (user_id, activity_type, reference_id)
      values ('aaaaaaaa-0000-0000-0000-0000000ca001', 'bogus', gen_random_uuid());
    raise exception 'FAIL 1: bogus activity type accepted';
  exception when check_violation then null; end;
end $$;

-- 2. Ben's app inserts sessions as a signed-in user (exactly as the sync does): the trigger must fire for him
select set_config('request.jwt.claim.sub', 'bbbbbbbb-0000-0000-0000-0000000ca002', true);
set local role authenticated;
insert into public.cardio_sessions (user_id, external_id, activity_type, title, start_time, end_time, calories_burned, date)
  values ('bbbbbbbb-0000-0000-0000-0000000ca002', 'fresh-1', 'Running', 'Morning run', now() - interval '40 minutes', now() - interval '10 minutes', 300, current_date);
insert into public.cardio_sessions (user_id, external_id, activity_type, title, start_time, end_time, calories_burned, date)
  values ('bbbbbbbb-0000-0000-0000-0000000ca002', 'old-1', 'Walking', 'Old walk', now() - interval '2 days 1 hour', now() - interval '2 days', 100, current_date - 2);
reset role;

do $$ begin
  if (select count(*) from public.activity_feed where activity_type = 'cardio') <> 2 then raise exception 'FAIL 2: expected 2 cardio feed rows'; end if;
  if (select friends_notified from public.activity_feed af join public.cardio_sessions cs on cs.id = af.reference_id where cs.external_id = 'fresh-1') then
    raise exception 'FAIL 2b: a fresh session should still notify friends'; end if;
  if not (select friends_notified from public.activity_feed af join public.cardio_sessions cs on cs.id = af.reference_id where cs.external_id = 'old-1') then
    raise exception 'FAIL 2c: an imported old session must not trigger a push'; end if;
  if (select abs(extract(epoch from (af.created_at - cs.end_time))) from public.activity_feed af join public.cardio_sessions cs on cs.id = af.reference_id where cs.external_id = 'old-1') > 1 then
    raise exception 'FAIL 2d: feed time should be the session end time'; end if;
end $$;

-- 3. the sync upserts the same session again (calories refined): no second feed row, and the feed shows the new value
select set_config('request.jwt.claim.sub', 'bbbbbbbb-0000-0000-0000-0000000ca002', true);
set local role authenticated;
insert into public.cardio_sessions (user_id, external_id, activity_type, title, start_time, end_time, calories_burned, date)
  values ('bbbbbbbb-0000-0000-0000-0000000ca002', 'fresh-1', 'Running', 'Morning run', now() - interval '40 minutes', now() - interval '10 minutes', 350, current_date)
  on conflict (user_id, external_id) do update set calories_burned = excluded.calories_burned;
reset role;
do $$ begin
  if (select count(*) from public.activity_feed where activity_type = 'cardio') <> 2 then raise exception 'FAIL 3: upsert created a duplicate feed row'; end if;
end $$;

-- 4. Ann (shares a group with Ben) sees his cardio with details; Cleo (stranger) does not
select set_config('request.jwt.claim.sub', 'aaaaaaaa-0000-0000-0000-0000000ca001', true);
set local role authenticated;
do $$ begin
  if (select count(*) from public.feed_items where activity_type = 'cardio' and user_name = 'Ben') <> 2 then raise exception 'FAIL 4: Ann should see Ben''s 2 cardio items'; end if;
  if (select cardio_calories from public.feed_items where user_name = 'Ben' and cardio_title = 'Morning run') is distinct from 350 then raise exception 'FAIL 4b: updated calories not shown'; end if;
  if (select cardio_activity_type from public.feed_items where user_name = 'Ben' and cardio_title = 'Old walk') is distinct from 'Walking' then raise exception 'FAIL 4c: cardio detail missing'; end if;
end $$;
select set_config('request.jwt.claim.sub', 'cccccccc-0000-0000-0000-0000000ca003', true);
do $$ begin
  if exists (select 1 from public.feed_items where activity_type = 'cardio') then raise exception 'FAIL 4d: stranger sees cardio items'; end if;
end $$;

-- 5. Ben's privacy toggle hides cardio from Ann, but not from Ben himself
reset role;
update public.users set feed_visible_cardio = false where name = 'Ben';
select set_config('request.jwt.claim.sub', 'aaaaaaaa-0000-0000-0000-0000000ca001', true);
set local role authenticated;
do $$ begin
  if exists (select 1 from public.feed_items where activity_type = 'cardio') then raise exception 'FAIL 5: privacy flag ignored for cardio'; end if;
end $$;
reset role;

-- 5b. the UPDATE policy: a user can refine their own sessions, never a friend's, and cannot hand a row to someone else
select set_config('request.jwt.claim.sub', 'aaaaaaaa-0000-0000-0000-0000000ca001', true);
set local role authenticated;
do $$ declare n int; begin
  update public.cardio_sessions set calories_burned = 1 where external_id = 'fresh-1';      -- Ben's session, Ann is a friend
  get diagnostics n = row_count;
  if n <> 0 then raise exception 'FAIL 5b: updated a friend''s session (% rows)', n; end if;
end $$;
select set_config('request.jwt.claim.sub', 'bbbbbbbb-0000-0000-0000-0000000ca002', true);
do $$ begin
  begin
    update public.cardio_sessions set user_id = 'aaaaaaaa-0000-0000-0000-0000000ca001' where external_id = 'fresh-1';
    raise exception 'FAIL 5c: reassigned a session to another user';
  exception when insufficient_privilege then null; end;
end $$;
reset role;
do $$ begin
  if (select calories_burned from public.cardio_sessions where external_id = 'fresh-1') is distinct from 350 then raise exception 'FAIL 5d: session was modified'; end if;
end $$;

-- 6. deleting a session removes its feed row
delete from public.cardio_sessions where external_id = 'old-1';
do $$ begin
  if (select count(*) from public.activity_feed where activity_type = 'cardio') <> 1 then raise exception 'FAIL 6: feed row not cleaned up'; end if;
end $$;

rollback;
\echo 'cardio_feed: all tests passed'
