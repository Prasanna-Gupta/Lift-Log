-- 0011: daily steps in the feed, and active calories for the Diet screen.
--
-- The Health Connect sync has saved today's steps to daily_steps since the
-- start, but nothing ever showed them. Now each day's steps become one feed
-- row per person ("steps"), kept up to date as the count grows, and the sync
-- also stores the day's active calories (calories burned by movement, not
-- resting energy) for the "Burned" badge on Diet.
--
-- Visibility follows the existing Cardio privacy switch: steps are activity
-- from the same band, and a separate switch would be one more setting.

-- 1) active calories per day (null until a build that syncs them runs)
alter table public.daily_steps add column if not exists active_calories integer;

-- 2) group members may read each other's daily steps, as with cardio sessions
--    (feed_items is security_invoker, so its join needs this)
drop policy if exists "Users can read daily steps of shared-group members" on public.daily_steps;
create policy "Users can read daily steps of shared-group members" on public.daily_steps
  for select to authenticated
  using (
    public.is_member_of_any_shared_group(user_id)
    and exists (
      select 1 from public.users u
      where u.id = daily_steps.user_id and u.feed_visible_cardio = true
    )
  );

-- 3) allow the activity type, and let friends read it under the Cardio switch
alter table public.activity_feed drop constraint if exists activity_feed_activity_type_check;
alter table public.activity_feed add constraint activity_feed_activity_type_check
  check (activity_type = any (array['workout'::text, 'diet'::text, 'cardio'::text, 'steps'::text]));

drop policy if exists "Users can read activity feed of shared-group members" on public.activity_feed;
create policy "Users can read activity feed of shared-group members" on public.activity_feed
  for select to authenticated
  using (
    auth.uid() = user_id
    or (
      public.is_member_of_any_shared_group(user_id)
      and exists (
        select 1 from public.users u
        where u.id = activity_feed.user_id
          and (
               (activity_feed.activity_type = 'workout' and u.feed_visible_workouts = true)
            or (activity_feed.activity_type = 'diet'    and u.feed_visible_diet = true)
            or (activity_feed.activity_type in ('cardio', 'steps') and u.feed_visible_cardio = true)
          )
      )
    )
  );

-- 4) one feed row per person per day. The sync upserts the day's row every
--    time the app opens, so an update that changes the count moves the row to
--    the top of the feed. Steps never send a push (friends_notified = true).
create or replace function public.log_steps_to_feed()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  if tg_op = 'INSERT' then
    insert into public.activity_feed (user_id, activity_type, reference_id, created_at, friends_notified)
    values (new.user_id, 'steps', new.id, now(), true)
    on conflict (activity_type, reference_id) do nothing;
  elsif new.steps is distinct from old.steps then
    update public.activity_feed
    set created_at = now()
    where activity_type = 'steps' and reference_id = new.id;
  end if;
  return new;
end;
$$;
revoke execute on function public.log_steps_to_feed() from public, anon, authenticated;

drop trigger if exists steps_feed_trigger on public.daily_steps;
create trigger steps_feed_trigger
  after insert or update on public.daily_steps
  for each row execute function public.log_steps_to_feed();

drop trigger if exists steps_feed_cleanup_trigger on public.daily_steps;
create trigger steps_feed_cleanup_trigger
  after delete on public.daily_steps
  for each row execute function public.cleanup_feed_on_delete('steps');

-- 5) the feed view gains the steps columns (appended, so existing columns keep
--    their positions) and the steps branch of the visibility filter
create or replace view public.feed_items with (security_invoker = true) as
 select af.id,
    af.user_id,
    u.name as user_name,
    af.activity_type,
    af.reference_id,
    af.created_at,
    w.title as workout_title,
    ( select count(distinct ws.exercise_id) as count
           from public.workout_sets ws
          where (ws.workout_id = w.id)) as workout_exercise_count,
    d.meal_label,
    d.calories as diet_calories,
    d.protein_g as diet_protein_g,
    u.avatar_url,
    c.activity_type as cardio_activity_type,
    c.title as cardio_title,
    c.calories_burned as cardio_calories,
    (extract(epoch from (c.end_time - c.start_time)) / (60)::numeric) as cardio_duration_minutes,
    s.steps as steps_count,
    s.active_calories as steps_active_calories
   from public.activity_feed af
     join public.users u on u.id = af.user_id
     left join public.workouts w on af.activity_type = 'workout' and w.id = af.reference_id
     left join public.diet_logs d on af.activity_type = 'diet' and d.id = af.reference_id
     left join public.cardio_sessions c on af.activity_type = 'cardio' and c.id = af.reference_id
     left join public.daily_steps s on af.activity_type = 'steps' and s.id = af.reference_id
  where (af.activity_type = 'workout' and u.feed_visible_workouts = true)
     or (af.activity_type = 'diet' and u.feed_visible_diet = true)
     or (af.activity_type in ('cardio', 'steps') and u.feed_visible_cardio = true)
  order by af.created_at desc;

-- 6) "Burned" on Diet: the day's active calories from the band when synced,
--    otherwise the sum of that day's cardio sessions, as before.
create or replace function public.get_today_calories_burned(p_user_id uuid, p_date date)
returns integer
language sql
stable
set search_path = ''
as $$
  select greatest(
    coalesce((select ds.active_calories from public.daily_steps ds
              where ds.user_id = p_user_id and ds.date = p_date), 0),
    coalesce((select sum(cs.calories_burned) from public.cardio_sessions cs
              where cs.user_id = p_user_id and cs.date = p_date), 0)
  )::int;
$$;

-- 7) backfill: the last 3 days of steps (what the feed shows), no pushes
insert into public.activity_feed (user_id, activity_type, reference_id, created_at, friends_notified)
select ds.user_id, 'steps', ds.id, least(ds.synced_at, now()), true
from public.daily_steps ds
where ds.date >= current_date - 3
on conflict (activity_type, reference_id) do nothing;
