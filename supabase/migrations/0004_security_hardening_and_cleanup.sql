-- 1) Backend-only RPCs. They do not check who is calling and are used only by the Render backend (service role),
--    yet anon/authenticated could execute them for ANY group or user id (leaderboard names/avatars, personal-best weights).
revoke execute on function public.get_group_leaderboard_internal(uuid)        from public, anon, authenticated;
revoke execute on function public.get_user_max_weight(uuid, uuid, uuid)       from public, anon, authenticated;
grant  execute on function public.get_group_leaderboard_internal(uuid)        to service_role;
grant  execute on function public.get_user_max_weight(uuid, uuid, uuid)       to service_role;

-- 2) App functions: signed-in users only. Anonymous callers had EXECUTE through Postgres's default PUBLIC grant.
revoke execute on function
  public.create_group(text), public.delete_group(uuid), public.get_group_leaderboard(uuid),
  public.get_local_food_portions(bigint), public.get_template_counts(uuid), public.get_today_calories_burned(uuid, date),
  public.join_group_via_code(text), public.leave_group(uuid), public.save_workout_with_sets(text, date, jsonb),
  public.search_local_foods(text, integer), public.is_member_of(uuid), public.is_member_of_any_shared_group(uuid),
  public.shares_group_with(uuid)
from public, anon;
grant execute on function
  public.create_group(text), public.delete_group(uuid), public.get_group_leaderboard(uuid),
  public.get_local_food_portions(bigint), public.get_template_counts(uuid), public.get_today_calories_burned(uuid, date),
  public.join_group_via_code(text), public.leave_group(uuid), public.save_workout_with_sets(text, date, jsonb),
  public.search_local_foods(text, integer), public.is_member_of(uuid), public.is_member_of_any_shared_group(uuid),
  public.shares_group_with(uuid)
to authenticated;

-- 3) Cleanup. update_streak_on_workout() is not attached to any trigger and is referenced nowhere;
--    the three policies below are identical (same command, role and condition) to reactions_select_all /
--    reactions_insert_own / reactions_delete_own, which stay.
drop function if exists public.update_streak_on_workout();
drop policy if exists "Authenticated users can read all reactions" on public.reactions;
drop policy if exists "Users can add their own reactions"           on public.reactions;
drop policy if exists "Users can remove their own reactions"        on public.reactions;

-- 4) Views that bypassed RLS. A view runs with its OWNER's rights unless security_invoker is set, so these two
--    ignored every policy on the tables beneath them, and anon holds SELECT on new views by default on Supabase.
--    * profile_summary (email, date of birth, height, weight, streaks of every user) is used by neither the app
--      nor the backend: drop it. Its definition remains in 0001_baseline.sql if it is ever wanted again.
--    * feed_items is used by the feed screen, which only filters by user_id on the CLIENT. With security_invoker the
--      policies on activity_feed / workouts / diet_logs / cardio_sessions / users apply (own rows, or a shared-group
--      member's rows when their privacy flag allows), which is the rule the app already intends.
drop view if exists public.profile_summary;
alter view public.feed_items set (security_invoker = true);
revoke all on public.feed_items from public, anon;
grant select on public.feed_items to authenticated;
