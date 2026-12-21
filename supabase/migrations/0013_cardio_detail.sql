-- 0013: what the cardio detail screen shows.
--
-- Tapping a band workout in the feed now opens a detail screen with distance,
-- pace or speed, and heart rate. distance_meters has been in cardio_sessions
-- since the baseline but the sync never filled it; from this build on it
-- does, and it also stores the session's heart rate (average, lowest,
-- highest) as Health Connect aggregates them.
--
-- Sessions synced before this build keep nulls (the sync re-reads only the
-- last 3 days), and the screen leaves those numbers out.

-- 1) heart rate per session, in beats per minute
alter table public.cardio_sessions add column if not exists avg_heart_rate integer;
alter table public.cardio_sessions add column if not exists min_heart_rate integer;
alter table public.cardio_sessions add column if not exists max_heart_rate integer;

-- 2) the feed view gains the distance (appended, so existing columns keep
--    their positions); everything else is exactly as in 0011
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
    s.active_calories as steps_active_calories,
    c.distance_meters as cardio_distance_meters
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
