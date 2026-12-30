-- 0015: last_logged_dates: the latest date each workout title was trained.
--
-- The app worked this out by fetching every set the user ever logged, but the
-- API returns at most 1,000 rows per request. Past that, the "last trained"
-- dates came from whichever 1,000 sets Postgres happened to return.
--
-- One row per user and title, built on logged_workouts so day cards with no
-- sets don't count. security_invoker = true: the caller's RLS applies. RLS also
-- lets group members read each other's workouts, so the app filters by user_id.
create or replace view public.last_logged_dates
with (security_invoker = true) as
select user_id, title, max(date) as date
from public.logged_workouts
where title is not null
group by user_id, title;

revoke all on public.last_logged_dates from public, anon;
grant select on public.last_logged_dates to authenticated;
