-- Tests for public.notification_prefs (0008).
\set ON_ERROR_STOP on
begin;

insert into auth.users (id, email) values
  ('aaaaaaaa-0000-0000-0000-0000000008a1', 'np-a@test.dev'),
  ('bbbbbbbb-0000-0000-0000-0000000008b2', 'np-b@test.dev');
insert into public.users (id, name, email) values
  ('aaaaaaaa-0000-0000-0000-0000000008a1', 'A', 'np-a@test.dev'),
  ('bbbbbbbb-0000-0000-0000-0000000008b2', 'B', 'np-b@test.dev')
on conflict (id) do update set name = excluded.name, email = excluded.email;
delete from public.notification_prefs
  where user_id in ('aaaaaaaa-0000-0000-0000-0000000008a1', 'bbbbbbbb-0000-0000-0000-0000000008b2');

-- 1. defaults match the approved design
insert into public.notification_prefs (user_id) values ('aaaaaaaa-0000-0000-0000-0000000008a1');
do $$ declare p public.notification_prefs; begin
  select * into p from public.notification_prefs where user_id = 'aaaaaaaa-0000-0000-0000-0000000008a1';
  if p.workout_reminder_time <> '20:00' or p.meal_reminder_time <> '21:00' then raise exception 'FAIL 1: reminder times'; end if;
  if p.quiet_start <> '22:30' or p.quiet_end <> '07:00' or not p.quiet_hours then raise exception 'FAIL 1b: quiet hours'; end if;
  if not (p.streaks and p.personal_records and p.weekly_recap and p.friend_activity and p.friend_highlights and p.group_joins and p.leaderboard) then
    raise exception 'FAIL 1c: every type should default on'; end if;
end $$;

set local role authenticated;

-- 2. a user reads and edits their own row
select set_config('request.jwt.claim.sub', 'aaaaaaaa-0000-0000-0000-0000000008a1', true);
update public.notification_prefs set meal_reminder_time = '20:30', leaderboard = false
  where user_id = 'aaaaaaaa-0000-0000-0000-0000000008a1';
do $$ begin
  if (select count(*) from public.notification_prefs) <> 1 then raise exception 'FAIL 2: should see only my own row'; end if;
  if (select leaderboard from public.notification_prefs) then raise exception 'FAIL 2b: update did not apply'; end if;
end $$;

-- 3. B can't see, change or create A's row
select set_config('request.jwt.claim.sub', 'bbbbbbbb-0000-0000-0000-0000000008b2', true);
do $$ begin
  if (select count(*) from public.notification_prefs) <> 0 then raise exception 'FAIL 3: B sees A''s settings'; end if;
  update public.notification_prefs set leaderboard = true where user_id = 'aaaaaaaa-0000-0000-0000-0000000008a1';
  begin
    insert into public.notification_prefs (user_id) values ('aaaaaaaa-0000-0000-0000-0000000008a1');
    raise exception 'FAIL 3b: inserted a row for someone else';
  exception when insufficient_privilege or unique_violation then null; end;
  -- B's own upsert, as the app does it
  insert into public.notification_prefs (user_id, quiet_hours) values ('bbbbbbbb-0000-0000-0000-0000000008b2', false)
    on conflict (user_id) do update set quiet_hours = excluded.quiet_hours;
end $$;
reset role;
do $$ begin
  if (select leaderboard from public.notification_prefs where user_id = 'aaaaaaaa-0000-0000-0000-0000000008a1') then raise exception 'FAIL 3c: B changed A''s row'; end if;
  if (select quiet_hours from public.notification_prefs where user_id = 'bbbbbbbb-0000-0000-0000-0000000008b2') then raise exception 'FAIL 3d: B''s upsert failed'; end if;
end $$;

-- 4. anonymous callers get nothing
set local role anon;
do $$ begin
  begin
    perform 1 from public.notification_prefs;
    raise exception 'FAIL 4: anon can read notification_prefs';
  exception when insufficient_privilege then null; end;
end $$;

rollback;
\echo 'notification_prefs: all tests passed'
