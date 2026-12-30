-- Tests for public.last_logged_dates (0015).
\set ON_ERROR_STOP on
begin;

insert into auth.users (id, email) values
  ('aaaaaaaa-0000-0000-0000-0000000015a1', 'last-a@test.dev'),
  ('bbbbbbbb-0000-0000-0000-0000000015b2', 'last-b@test.dev');
insert into public.users (id, name, email) values
  ('aaaaaaaa-0000-0000-0000-0000000015a1', 'A', 'last-a@test.dev'),
  ('bbbbbbbb-0000-0000-0000-0000000015b2', 'B', 'last-b@test.dev')
on conflict (id) do update set
  name = excluded.name,
  email = excluded.email;
insert into public.exercises (id, name) values ('e0000000-0000-0000-0000-0000000015e1', 'Squat');

set local role authenticated;
select set_config('request.jwt.claim.sub', 'aaaaaaaa-0000-0000-0000-0000000015a1', true);

-- A: 300 days alternating Push and Pull, 4 sets each = 1,200 sets, then a
-- newer Push day card with no sets
insert into public.workouts (user_id, date, title)
  select 'aaaaaaaa-0000-0000-0000-0000000015a1', date '2026-01-01' + d, case when d % 2 = 0 then 'Push' else 'Pull' end
  from generate_series(0, 299) as d;
insert into public.workout_sets (workout_id, exercise_id, set_number, weight, reps)
  select w.id, 'e0000000-0000-0000-0000-0000000015e1', n, 60, 8
  from public.workouts w cross join generate_series(1, 4) as n;
insert into public.workouts (user_id, date, title) values
  ('aaaaaaaa-0000-0000-0000-0000000015a1', date '2026-12-01', 'Push'),
  ('aaaaaaaa-0000-0000-0000-0000000015a1', date '2026-12-01', 'Plan only');

do $$ begin
  if (select count(*) from public.workout_sets) <> 1200 then raise exception 'FAIL setup: expected 1,200 sets'; end if;
  if (select count(*) from public.last_logged_dates) <> 2 then raise exception 'FAIL 1: expected one row per trained title'; end if;
  if (select date from public.last_logged_dates where title = 'Push') <> date '2026-01-01' + 298 then raise exception 'FAIL 1b: wrong Push date'; end if;
  if (select date from public.last_logged_dates where title = 'Pull') <> date '2026-01-01' + 299 then raise exception 'FAIL 1c: wrong Pull date'; end if;
end $$;

-- B shares no group with A and sees nothing
select set_config('request.jwt.claim.sub', 'bbbbbbbb-0000-0000-0000-0000000015b2', true);
do $$ begin
  if (select count(*) from public.last_logged_dates) <> 0 then raise exception 'FAIL 2: RLS leak through the view'; end if;
end $$;

-- B in A's group: allowed by RLS, but as A's own rows, so the app's user_id
-- filter keeps them out of B's dates. A's privacy switch hides them.
reset role;
insert into public.groups (id, name, invite_code, created_by) values
  ('90000000-0000-0000-0000-000000001509', 'G', 'LAST15', 'aaaaaaaa-0000-0000-0000-0000000015a1');
insert into public.group_members (group_id, user_id) values
  ('90000000-0000-0000-0000-000000001509', 'aaaaaaaa-0000-0000-0000-0000000015a1'),
  ('90000000-0000-0000-0000-000000001509', 'bbbbbbbb-0000-0000-0000-0000000015b2')
on conflict do nothing;
set local role authenticated;
do $$ begin
  if exists (select 1 from public.last_logged_dates where user_id = 'bbbbbbbb-0000-0000-0000-0000000015b2') then raise exception 'FAIL 3: A''s dates counted as B''s'; end if;
  if (select count(*) from public.last_logged_dates) <> 2 then raise exception 'FAIL 3b: group members'' rows should follow RLS'; end if;
end $$;
reset role;
update public.users set feed_visible_workouts = false where id = 'aaaaaaaa-0000-0000-0000-0000000015a1';
set local role authenticated;
do $$ begin
  if (select count(*) from public.last_logged_dates) <> 0 then raise exception 'FAIL 3c: privacy switch ignored'; end if;
end $$;

-- signed out: no access
reset role;
set local role anon;
do $$ begin
  begin perform 1 from public.last_logged_dates; raise exception 'FAIL 4: anon can read the view';
  exception when insufficient_privilege then null; end;
end $$;

rollback;
\echo 'last_logged_dates: all tests passed'
