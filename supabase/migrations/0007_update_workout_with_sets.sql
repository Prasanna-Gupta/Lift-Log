-- 0007: save a workout, or update the one this draft already logged today.
--
-- save_workout_with_sets keys a workout on (user, date, title). Saving the
-- same draft again with edited sets already replaced them in place, but
-- renaming it after saving ("Monday" -> "Push") inserted a SECOND workout:
-- the old one stayed, so that day's volume counted twice and the feed showed
-- two posts.
--
-- This takes the id of the workout the draft logged earlier and updates it in
-- place, title included. The workout keeps its id, so its feed post and any
-- reactions on it stay put. With no id (first save), or an id that no longer
-- matches one of the caller's workouts on that date, it behaves exactly like
-- save_workout_with_sets.
--
-- SECURITY INVOKER (the default) on purpose: RLS on workouts and workout_sets
-- keeps enforcing "users manage their own rows". The feed and streak triggers
-- are SECURITY DEFINER and fire the same way as before; re-inserting sets for
-- an existing workout is a no-op for both.
--
-- save_workout_with_sets stays, so app builds from before this keep working.

create or replace function public.update_workout_with_sets(
  p_workout_id uuid,
  p_title      text,
  p_date       date,
  p_sets       jsonb
)
returns public.workouts
language plpgsql
set search_path = ''
as $$
declare
  v_uid     uuid := auth.uid();
  v_workout public.workouts;
begin
  if v_uid is null then
    raise exception 'not authenticated' using errcode = '28000';
  end if;

  if p_workout_id is not null then
    -- Renaming onto a title already used that day raises unique_violation
    -- (workouts_user_date_title_unique); the app turns that into a message.
    update public.workouts
    set title = p_title
    where id = p_workout_id and user_id = v_uid and date = p_date
    returning * into v_workout;
  end if;

  if v_workout.id is null then
    insert into public.workouts (user_id, date, title)
    values (v_uid, p_date, p_title)
    on conflict (user_id, date, title) do update set title = excluded.title
    returning * into v_workout;
  end if;

  delete from public.workout_sets where workout_id = v_workout.id;

  insert into public.workout_sets (workout_id, exercise_id, set_number, weight, reps)
  select
    v_workout.id,
    (elem->>'exercise_id')::uuid,
    (elem->>'set_number')::int,
    (elem->>'weight')::numeric,
    (elem->>'reps')::int
  from jsonb_array_elements(coalesce(p_sets, '[]'::jsonb)) as elem;

  return v_workout;
end;
$$;

revoke all on function public.update_workout_with_sets(uuid, text, date, jsonb) from public, anon;
grant execute on function public.update_workout_with_sets(uuid, text, date, jsonb) to authenticated;
