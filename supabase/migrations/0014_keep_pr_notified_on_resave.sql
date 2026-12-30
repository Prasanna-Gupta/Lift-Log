-- 0014: saving a workout again doesn't announce the same record twice.
--
-- Both save functions replace a workout's sets by deleting and re-inserting
-- them, so every set came back with pr_notified = false. The backend's record
-- check (checkNewPRs) then saw the same record as new and alerted the lifter
-- and their friends again, even when only the title had changed.
--
-- Now a re-inserted set starts as notified when the workout already held a
-- notified set of the same exercise at the same or a heavier weight. A set
-- heavier than all of those is still checked, so a real record still alerts.
--
-- save_workout_with_sets had the same problem (saving again under the same
-- title replaces the sets), and older app builds still call it, so it gets the
-- same fix. Apart from pr_notified both functions are exactly as before.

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
  v_uid      uuid := auth.uid();
  v_workout  public.workouts;
  v_notified jsonb;   -- exercise id -> heaviest weight already notified in this workout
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

  select jsonb_object_agg(n.exercise_id, n.weight) into v_notified
  from (
    select s.exercise_id, max(s.weight) as weight
    from public.workout_sets s
    where s.workout_id = v_workout.id and s.pr_notified
    group by s.exercise_id
  ) n;

  delete from public.workout_sets where workout_id = v_workout.id;

  insert into public.workout_sets (workout_id, exercise_id, set_number, weight, reps, pr_notified)
  select
    v_workout.id,
    (elem->>'exercise_id')::uuid,
    (elem->>'set_number')::int,
    (elem->>'weight')::numeric,
    (elem->>'reps')::int,
    coalesce((elem->>'weight')::numeric <= (v_notified->>((elem->>'exercise_id')::uuid::text))::numeric, false)
  from jsonb_array_elements(coalesce(p_sets, '[]'::jsonb)) as elem;

  return v_workout;
end;
$$;

create or replace function public.save_workout_with_sets(p_title text, p_date date, p_sets jsonb)
returns public.workouts
language plpgsql
security definer
set search_path to 'public'
as $$
declare
  v_workout  workouts;
  v_notified jsonb;   -- exercise id -> heaviest weight already notified in this workout
begin
  insert into workouts (user_id, date, title)
  values (auth.uid(), p_date, p_title)
  on conflict (user_id, date, title) do update set title = excluded.title
  returning * into v_workout;

  select jsonb_object_agg(n.exercise_id, n.weight) into v_notified
  from (
    select s.exercise_id, max(s.weight) as weight
    from workout_sets s
    where s.workout_id = v_workout.id and s.pr_notified
    group by s.exercise_id
  ) n;

  delete from workout_sets where workout_id = v_workout.id;

  insert into workout_sets (workout_id, exercise_id, set_number, weight, reps, pr_notified)
  select
    v_workout.id,
    (elem->>'exercise_id')::uuid,
    (elem->>'set_number')::int,
    (elem->>'weight')::numeric,
    (elem->>'reps')::int,
    coalesce((elem->>'weight')::numeric <= (v_notified->>((elem->>'exercise_id')::uuid::text))::numeric, false)
  from jsonb_array_elements(p_sets) as elem;

  return v_workout;
end;
$$;

-- create or replace keeps the existing grants on both functions.
