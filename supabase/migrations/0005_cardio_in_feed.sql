-- Cardio sessions never reached the feed: the CHECK constraint on activity_feed allowed only 'workout' and 'diet',
-- no trigger wrote cardio rows, and the read policy had no cardio branch (so friends could not see them even if written).
-- This migration fixes all three, mirroring how diet entries work, and adds the UPDATE policy the sync needs (step 0).

-- 0) The Health Connect sync UPSERTS sessions (it re-reads the last few days and refines calories), but cardio_sessions
--    had no UPDATE policy, so re-syncing an already-synced session failed with an RLS error. Because the sync ran in one
--    try-block, that failure also skipped every later session and the daily-steps sync. Users may update their own rows.
drop policy if exists "Users can update own cardio sessions" on public.cardio_sessions;
create policy "Users can update own cardio sessions" on public.cardio_sessions
  for update to authenticated
  using (auth.uid() = user_id)
  with check (auth.uid() = user_id);

-- 1) allow the activity type
alter table public.activity_feed drop constraint if exists activity_feed_activity_type_check;
alter table public.activity_feed add constraint activity_feed_activity_type_check
  check (activity_type = any (array['workout'::text, 'diet'::text, 'cardio'::text]));

-- 2) friends may read cardio rows when the owner's privacy flag allows it (same rule as workouts and diet)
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
            or (activity_feed.activity_type = 'cardio'  and u.feed_visible_cardio = true)
          )
      )
    )
  );

-- 3) write a feed row when a cardio session is inserted; remove it when the session is deleted.
--    The Health Connect sync upserts the last few days of sessions, so a first sync can import older sessions:
--    those are marked friends_notified immediately (only sessions that ended within 6 hours trigger a push),
--    and created_at is the session's end time so the feed orders by when it happened.
create or replace function public.log_cardio_to_feed()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  insert into public.activity_feed (user_id, activity_type, reference_id, created_at, friends_notified)
  values (new.user_id, 'cardio', new.id, least(new.end_time, now()), new.end_time < now() - interval '6 hours')
  on conflict (activity_type, reference_id) do nothing;
  return new;
end;
$$;
revoke execute on function public.log_cardio_to_feed() from public, anon, authenticated;

drop trigger if exists cardio_feed_trigger on public.cardio_sessions;
create trigger cardio_feed_trigger
  after insert on public.cardio_sessions
  for each row execute function public.log_cardio_to_feed();

drop trigger if exists cardio_feed_cleanup_trigger on public.cardio_sessions;
create trigger cardio_feed_cleanup_trigger
  after delete on public.cardio_sessions
  for each row execute function public.cleanup_feed_on_delete('cardio');

-- 4) backfill the last 7 days so existing sessions appear (already marked notified: no push burst)
insert into public.activity_feed (user_id, activity_type, reference_id, created_at, friends_notified)
select cs.user_id, 'cardio', cs.id, least(cs.end_time, now()), true
from public.cardio_sessions cs
where cs.end_time >= now() - interval '7 days'
on conflict (activity_type, reference_id) do nothing;
