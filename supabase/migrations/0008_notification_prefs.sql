-- 0008: notification settings.
--
-- One row per user, read by the backend's checks and edited from the app's
-- Notification settings screen. A missing row means every default below, so
-- new users need nothing written for them.
--
-- Its own table rather than more columns on users: users rows are readable by
-- everyone who shares a group (profiles, leaderboard), and there's no reason
-- for friends to see someone's quiet hours. RLS here is own-row only.
--
-- Times are IST wall-clock, like users.nudge_cutoff_time before it: the
-- backend's checks run on IST days.

create table if not exists public.notification_prefs (
  user_id               uuid primary key references public.users(id) on delete cascade,
  workout_reminder      boolean not null default true,
  workout_reminder_time time    not null default '20:00',
  meal_reminder         boolean not null default true,
  meal_reminder_time    time    not null default '21:00',
  streaks               boolean not null default true,
  personal_records      boolean not null default true,
  weekly_recap          boolean not null default true,
  friend_activity       boolean not null default true,
  friend_highlights     boolean not null default true,
  group_joins           boolean not null default true,
  leaderboard           boolean not null default true,
  quiet_hours           boolean not null default true,
  quiet_start           time    not null default '22:30',
  quiet_end             time    not null default '07:00',
  updated_at            timestamptz not null default now()
);

alter table public.notification_prefs enable row level security;

drop policy if exists notification_prefs_select_own on public.notification_prefs;
drop policy if exists notification_prefs_insert_own on public.notification_prefs;
drop policy if exists notification_prefs_update_own on public.notification_prefs;
create policy notification_prefs_select_own on public.notification_prefs
  for select to authenticated using (auth.uid() = user_id);
create policy notification_prefs_insert_own on public.notification_prefs
  for insert to authenticated with check (auth.uid() = user_id);
create policy notification_prefs_update_own on public.notification_prefs
  for update to authenticated using (auth.uid() = user_id) with check (auth.uid() = user_id);

revoke all on public.notification_prefs from anon;
grant select, insert, update on public.notification_prefs to authenticated;
grant all on public.notification_prefs to service_role;

-- Carry over the one setting that existed: the workout reminder switch and time.
insert into public.notification_prefs (user_id, workout_reminder, workout_reminder_time)
select id, coalesce(nudge_enabled, true), coalesce(nudge_cutoff_time, '20:00')
from public.users
on conflict (user_id) do nothing;

-- users.nudge_enabled and users.nudge_cutoff_time are no longer read by the
-- backend. They stay so app builds from before this keep working.
