-- 1) logged_workouts: workouts that have at least one set.
--    "Empty day-cards" (workouts rows with no sets) are a deliberate planning feature, but they must not count
--    toward streaks, heatmaps, workout counts or "trained today". The app used to fetch every workout and then
--    make extra chunked IN(...) requests to learn which had sets; this view does it in one query.
--    security_invoker = true: RLS of the calling user applies to both tables, exactly as for the old two-step
--    client logic. Note: "select w.*" is expanded when the view is created; if columns are added to
--    public.workouts later, recreate the view to expose them.
create or replace view public.logged_workouts
with (security_invoker = true) as
select w.*
from public.workouts w
where exists (select 1 from public.workout_sets s where s.workout_id = w.id);

revoke all on public.logged_workouts from public, anon;
grant select on public.logged_workouts to authenticated;

-- 2) Indexes for foreign keys / filters the app actually uses (the schema had none besides primary keys and
--    unique constraints, so lookups by workout_id, user_id, etc. scanned whole tables as history grew).
create index if not exists workout_sets_workout_id_idx          on public.workout_sets (workout_id);
create index if not exists workout_sets_exercise_id_idx         on public.workout_sets (exercise_id);
create index if not exists workouts_date_idx                    on public.workouts (date);
create index if not exists workout_template_exercises_tpl_idx   on public.workout_template_exercises (template_id, "position");
create index if not exists activity_feed_user_created_idx       on public.activity_feed (user_id, created_at desc);
create index if not exists activity_feed_workout_ref_id_idx     on public.activity_feed (workout_ref_id);
create index if not exists diet_logs_user_date_idx              on public.diet_logs (user_id, date);
create index if not exists group_members_user_id_idx            on public.group_members (user_id);
create index if not exists device_tokens_user_id_idx            on public.device_tokens (user_id);
create index if not exists nudges_to_user_created_idx           on public.nudges (to_user_id, created_at desc);
