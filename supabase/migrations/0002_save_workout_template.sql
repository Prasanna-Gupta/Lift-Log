-- Atomic template save.
-- Replaces the client-side sequence upsert template -> delete exercises -> insert exercises,
-- which could leave a template with no exercises if the last step failed.
-- SECURITY INVOKER (the default) on purpose: RLS on workout_templates and
-- workout_template_exercises keeps enforcing "users manage their own rows".

create or replace function public.save_workout_template(p_name text, p_exercise_ids uuid[])
returns public.workout_templates
language plpgsql
set search_path = ''
as $$
declare
  v_uid      uuid := auth.uid();
  v_name     text := btrim(coalesce(p_name, ''));
  v_template public.workout_templates;
begin
  if v_uid is null then
    raise exception 'not authenticated' using errcode = '28000';
  end if;
  if v_name = '' then
    raise exception 'template name is required' using errcode = '22023';
  end if;

  insert into public.workout_templates (user_id, name)
  values (v_uid, v_name)
  on conflict (user_id, name) do update set name = excluded.name
  returning * into v_template;

  delete from public.workout_template_exercises
  where template_id = v_template.id;

  insert into public.workout_template_exercises (template_id, exercise_id, "position")
  select v_template.id, e.exercise_id, (e.ord - 1)::int
  from unnest(coalesce(p_exercise_ids, '{}'::uuid[])) with ordinality as e(exercise_id, ord);

  return v_template;
end;
$$;

revoke all on function public.save_workout_template(text, uuid[]) from public, anon;
grant execute on function public.save_workout_template(text, uuid[]) to authenticated;
