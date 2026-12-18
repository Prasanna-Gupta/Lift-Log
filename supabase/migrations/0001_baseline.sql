-- Baseline of the live Supabase 'public' schema, captured 2026-12-13 with pg_dump (schema only).
-- Prerequisite extension (not part of a public-schema dump):
create extension if not exists pg_trgm with schema public;
-- NOT captured here: auth.users trigger(s) and storage.* buckets/policies (outside the public schema).
-- Those are recorded in 0006, so the migrations together now rebuild a working project.
--
-- PostgreSQL database dump
--


-- Dumped from database version 17.12
-- Dumped by pg_dump version 18.7

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

--
-- Name: public; Type: SCHEMA; Schema: -; Owner: -
--



--
-- Name: SCHEMA public; Type: COMMENT; Schema: -; Owner: -
--



--
-- Name: cleanup_feed_on_delete(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.cleanup_feed_on_delete() RETURNS trigger
    LANGUAGE plpgsql SECURITY DEFINER
    SET search_path TO 'public'
    AS $$
begin
  delete from activity_feed
  where reference_id = old.id
    and activity_type = tg_argv[0];
  return old;
end;
$$;


SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- Name: groups; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.groups (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    name text NOT NULL,
    invite_code text NOT NULL,
    created_by uuid NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: create_group(text); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.create_group(p_name text) RETURNS public.groups
    LANGUAGE plpgsql SECURITY DEFINER
    SET search_path TO 'public'
    AS $$
declare
  v_group groups;
  v_code text;
  v_attempts int := 0;
begin
  loop
    v_code := upper(substr(md5(random()::text || clock_timestamp()::text), 1, 6));
    begin
      insert into groups (name, invite_code, created_by)
      values (p_name, v_code, auth.uid())
      returning * into v_group;
      exit;
    exception when unique_violation then
      v_attempts := v_attempts + 1;
      if v_attempts > 5 then
        raise exception 'Could not generate a unique invite code, try again';
      end if;
    end;
  end loop;

  insert into group_members (group_id, user_id) values (v_group.id, auth.uid());
  return v_group;
end;
$$;


--
-- Name: delete_group(uuid); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.delete_group(p_group_id uuid) RETURNS void
    LANGUAGE plpgsql SECURITY DEFINER
    SET search_path TO 'public'
    AS $$
begin
  if not exists (
    select 1 from groups where id = p_group_id and created_by = auth.uid()
  ) then
    raise exception 'Only the group creator can delete this group';
  end if;

  delete from groups where id = p_group_id;
end;
$$;


--
-- Name: get_group_leaderboard(uuid); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.get_group_leaderboard(p_group_id uuid) RETURNS TABLE(user_id uuid, name text, avatar_url text, workouts_this_week bigint)
    LANGUAGE plpgsql STABLE SECURITY DEFINER
    SET search_path TO 'public'
    AS $$
begin
  if not is_member_of(p_group_id) then
    raise exception 'Not a member of this group';
  end if;

  return query
  select
    u.id, u.name, u.avatar_url, count(distinct w.id)
  from group_members gm
  join users u on u.id = gm.user_id
  left join workouts w
    on w.user_id = u.id
    and w.date >= date_trunc('week', current_date)::date
    and exists (select 1 from workout_sets ws where ws.workout_id = w.id)
  where gm.group_id = p_group_id
    and u.show_on_leaderboard = true
  group by u.id, u.name, u.avatar_url
  order by count(distinct w.id) desc;
end;
$$;


--
-- Name: get_group_leaderboard_internal(uuid); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.get_group_leaderboard_internal(p_group_id uuid) RETURNS TABLE(user_id uuid, name text, avatar_url text, workouts_this_week bigint)
    LANGUAGE sql STABLE SECURITY DEFINER
    SET search_path TO 'public'
    AS $$
  select
    u.id, u.name, u.avatar_url, count(distinct w.id)
  from group_members gm
  join users u on u.id = gm.user_id
  left join workouts w
    on w.user_id = u.id
    and w.date >= date_trunc('week', current_date)::date
    and exists (select 1 from workout_sets ws where ws.workout_id = w.id)
  where gm.group_id = p_group_id
    and u.show_on_leaderboard = true
  group by u.id, u.name, u.avatar_url
  order by count(distinct w.id) desc;
$$;


--
-- Name: get_local_food_portions(bigint); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.get_local_food_portions(p_fdc_id bigint) RETURNS TABLE(label text, grams double precision)
    LANGUAGE sql STABLE
    AS $$
  select label, grams from local_food_portions where fdc_id = p_fdc_id order by grams;
$$;


--
-- Name: get_template_counts(uuid); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.get_template_counts(p_user_id uuid) RETURNS TABLE(template_id uuid, exercise_count bigint)
    LANGUAGE sql STABLE
    AS $$
  select template_id, count(*)
  from workout_template_exercises
  where template_id in (select id from workout_templates where user_id = p_user_id)
  group by template_id;
$$;


--
-- Name: get_today_calories_burned(uuid, date); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.get_today_calories_burned(p_user_id uuid, p_date date) RETURNS integer
    LANGUAGE sql STABLE
    AS $$
  select coalesce(sum(calories_burned), 0)::int
  from cardio_sessions
  where user_id = p_user_id and date = p_date;
$$;


--
-- Name: get_user_max_weight(uuid, uuid, uuid); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.get_user_max_weight(p_user_id uuid, p_exercise_id uuid, p_exclude_set_id uuid) RETURNS numeric
    LANGUAGE sql STABLE SECURITY DEFINER
    SET search_path TO 'public'
    AS $$
  select coalesce(max(ws.weight), 0)
  from workout_sets ws
  join workouts w on w.id = ws.workout_id
  where w.user_id = p_user_id
    and ws.exercise_id = p_exercise_id
    and ws.id != p_exclude_set_id;
$$;


--
-- Name: handle_new_auth_user(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.handle_new_auth_user() RETURNS trigger
    LANGUAGE plpgsql SECURITY DEFINER
    SET search_path TO 'public'
    AS $$
begin
  insert into public.users (id, name, email, avatar_url)
  values (
    new.id,
    coalesce(new.raw_user_meta_data->>'full_name', new.email),
    new.email,
    new.raw_user_meta_data->>'avatar_url'
  )
  on conflict (id) do update set avatar_url = excluded.avatar_url;
  return new;
end;
$$;


--
-- Name: is_member_of(uuid); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.is_member_of(p_group_id uuid) RETURNS boolean
    LANGUAGE sql STABLE SECURITY DEFINER
    SET search_path TO 'public'
    AS $$
  select exists (
    select 1 from group_members
    where group_id = p_group_id and user_id = auth.uid()
  );
$$;


--
-- Name: is_member_of_any_shared_group(uuid); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.is_member_of_any_shared_group(target_user uuid) RETURNS boolean
    LANGUAGE sql STABLE SECURITY DEFINER
    SET search_path TO 'public'
    AS $$
  select exists (
    select 1
    from group_members gm1
    join group_members gm2 on gm1.group_id = gm2.group_id
    where gm1.user_id = auth.uid()
      and gm2.user_id = target_user
  );
$$;


--
-- Name: join_group_via_code(text); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.join_group_via_code(p_invite_code text) RETURNS public.groups
    LANGUAGE plpgsql SECURITY DEFINER
    SET search_path TO 'public'
    AS $$
declare
  v_group groups;
begin
  select * into v_group from groups where invite_code = p_invite_code;
  if v_group.id is null then
    raise exception 'Invalid invite code';
  end if;

  insert into group_members (group_id, user_id)
  values (v_group.id, auth.uid())
  on conflict (group_id, user_id) do nothing;

  return v_group;
end;
$$;


--
-- Name: leave_group(uuid); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.leave_group(p_group_id uuid) RETURNS void
    LANGUAGE plpgsql SECURITY DEFINER
    SET search_path TO 'public'
    AS $$
begin
  if exists (select 1 from groups where id = p_group_id and created_by = auth.uid()) then
    raise exception 'The creator cannot leave — delete the group instead';
  end if;

  delete from group_members
  where group_id = p_group_id and user_id = auth.uid();
end;
$$;


--
-- Name: log_to_feed(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.log_to_feed() RETURNS trigger
    LANGUAGE plpgsql SECURITY DEFINER
    SET search_path TO 'public'
    AS $$
begin
  insert into activity_feed (user_id, activity_type, reference_id)
  values (new.user_id, tg_argv[0], new.id);
  return new;
end;
$$;


--
-- Name: log_workout_to_feed_from_set(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.log_workout_to_feed_from_set() RETURNS trigger
    LANGUAGE plpgsql SECURITY DEFINER
    SET search_path TO 'public'
    AS $$
declare
  v_user_id uuid;
begin
  select w.user_id into v_user_id from workouts w where w.id = new.workout_id;
  if v_user_id is null then
    return new;
  end if;

  insert into activity_feed (user_id, activity_type, reference_id)
  values (v_user_id, 'workout', new.workout_id)
  on conflict (activity_type, reference_id) do nothing;

  return new;
end;
$$;


--
-- Name: workouts; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.workouts (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id uuid NOT NULL,
    date date NOT NULL,
    notes text,
    photo_url text,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    title text
);


--
-- Name: save_workout_with_sets(text, date, jsonb); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.save_workout_with_sets(p_title text, p_date date, p_sets jsonb) RETURNS public.workouts
    LANGUAGE plpgsql SECURITY DEFINER
    SET search_path TO 'public'
    AS $$
declare
  v_workout workouts;
begin
  insert into workouts (user_id, date, title)
  values (auth.uid(), p_date, p_title)
  on conflict (user_id, date, title) do update set title = excluded.title
  returning * into v_workout;

  delete from workout_sets where workout_id = v_workout.id;

  insert into workout_sets (workout_id, exercise_id, set_number, weight, reps)
  select
    v_workout.id,
    (elem->>'exercise_id')::uuid,
    (elem->>'set_number')::int,
    (elem->>'weight')::numeric,
    (elem->>'reps')::int
  from jsonb_array_elements(p_sets) as elem;

  return v_workout;
end;
$$;


--
-- Name: search_local_foods(text, integer); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.search_local_foods(p_query text, p_limit integer DEFAULT 25) RETURNS TABLE(fdc_id bigint, description text, data_type text, brand_owner text, calories_per_100g double precision, protein_per_100g double precision, fat_per_100g double precision, fiber_per_100g double precision)
    LANGUAGE sql STABLE
    AS $$
  select
    lf.fdc_id, lf.description, lf.data_type, lf.brand_owner,
    lf.calories_per_100g, lf.protein_per_100g, lf.fat_per_100g, lf.fiber_per_100g
  from local_foods lf
  where lf.description % p_query
     or lf.description ilike '%' || p_query || '%'
  order by
    (lf.data_type = 'foundation') desc,
    similarity(lf.description, p_query) desc
  limit p_limit;
$$;


--
-- Name: shares_group_with(uuid); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.shares_group_with(target_user uuid) RETURNS boolean
    LANGUAGE sql STABLE SECURITY DEFINER
    SET search_path TO 'public'
    AS $$
  select exists (
    select 1
    from group_members gm1
    join group_members gm2 on gm1.group_id = gm2.group_id
    where gm1.user_id = auth.uid()
      and gm2.user_id = target_user
  );
$$;


--
-- Name: update_streak_from_set(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.update_streak_from_set() RETURNS trigger
    LANGUAGE plpgsql SECURITY DEFINER
    SET search_path TO 'public'
    AS $$
declare
  s record;
  v_user_id uuid;
  v_date date;
  days_since int;
begin
  select w.user_id, w.date into v_user_id, v_date
  from workouts w where w.id = new.workout_id;

  if v_user_id is null or v_date is null then
    return new;
  end if;

  select * into s from streaks where user_id = v_user_id for update;

  if not found then
    insert into streaks (user_id, current_streak, longest_streak, last_logged_date, warning_used)
    values (v_user_id, 1, 1, v_date, false);
    return new;
  end if;

  if s.last_logged_date is null then
    update streaks
    set current_streak = 1, longest_streak = greatest(longest_streak, 1),
        last_logged_date = v_date, warning_used = false
    where user_id = v_user_id;
    return new;
  end if;

  days_since := v_date - s.last_logged_date;

  if days_since <= 0 then
    return new;
  elsif days_since = 1 then
    update streaks
    set current_streak = s.current_streak + 1,
        longest_streak = greatest(s.longest_streak, s.current_streak + 1),
        last_logged_date = v_date, warning_used = false
    where user_id = v_user_id;
  elsif days_since = 2 and not s.warning_used then
    update streaks
    set current_streak = s.current_streak + 1,
        longest_streak = greatest(s.longest_streak, s.current_streak + 1),
        last_logged_date = v_date, warning_used = true
    where user_id = v_user_id;
  else
    update streaks
    set current_streak = 1,
        longest_streak = greatest(s.longest_streak, 1),
        last_logged_date = v_date, warning_used = false
    where user_id = v_user_id;
  end if;

  return new;
end;
$$;


--
-- Name: update_streak_on_workout(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.update_streak_on_workout() RETURNS trigger
    LANGUAGE plpgsql SECURITY DEFINER
    SET search_path TO 'public'
    AS $$
declare
  s record;
  days_since int;
begin
  select * into s from streaks where user_id = new.user_id for update;

  if not found then
    insert into streaks (user_id, current_streak, longest_streak, last_logged_date, warning_used)
    values (new.user_id, 1, 1, new.date, false);
    return new;
  end if;

  if s.last_logged_date is null then
    update streaks
    set current_streak = 1, longest_streak = greatest(longest_streak, 1),
        last_logged_date = new.date, warning_used = false
    where user_id = new.user_id;
    return new;
  end if;

  days_since := new.date - s.last_logged_date;

  if days_since <= 0 then
    -- Already logged on/after this date (same day re-save, or backfilled date) — no change.
    return new;
  elsif days_since = 1 then
    update streaks
    set current_streak = s.current_streak + 1,
        longest_streak = greatest(s.longest_streak, s.current_streak + 1),
        last_logged_date = new.date, warning_used = false
    where user_id = new.user_id;
  elsif days_since = 2 and not s.warning_used then
    -- Single-miss grace: streak survives, marked as having used its one warning.
    update streaks
    set current_streak = s.current_streak + 1,
        longest_streak = greatest(s.longest_streak, s.current_streak + 1),
        last_logged_date = new.date, warning_used = true
    where user_id = new.user_id;
  else
    update streaks
    set current_streak = 1,
        longest_streak = greatest(s.longest_streak, 1),
        last_logged_date = new.date, warning_used = false
    where user_id = new.user_id;
  end if;

  return new;
end;
$$;


--
-- Name: activity_feed; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.activity_feed (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id uuid NOT NULL,
    activity_type text NOT NULL,
    reference_id uuid NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    friends_notified boolean DEFAULT false NOT NULL,
    workout_ref_id uuid,
    CONSTRAINT activity_feed_activity_type_check CHECK ((activity_type = ANY (ARRAY['workout'::text, 'diet'::text])))
);


--
-- Name: body_weight_logs; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.body_weight_logs (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id uuid NOT NULL,
    weight_kg numeric NOT NULL,
    date date NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: cardio_sessions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.cardio_sessions (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id uuid NOT NULL,
    external_id text NOT NULL,
    activity_type text NOT NULL,
    title text,
    start_time timestamp with time zone NOT NULL,
    end_time timestamp with time zone NOT NULL,
    calories_burned integer,
    distance_meters double precision,
    date date NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: daily_steps; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.daily_steps (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id uuid NOT NULL,
    date date NOT NULL,
    steps integer NOT NULL,
    synced_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: device_tokens; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.device_tokens (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id uuid NOT NULL,
    fcm_token text NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: diet_logs; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.diet_logs (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id uuid NOT NULL,
    date date NOT NULL,
    meal_label text,
    calories integer NOT NULL,
    protein_g numeric NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    fat_g numeric,
    fiber_g numeric,
    nutrients jsonb DEFAULT '{}'::jsonb
);


--
-- Name: exercises; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.exercises (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    name text NOT NULL,
    muscle_group text,
    equipment_type text
);


--
-- Name: users; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.users (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    name text NOT NULL,
    email text NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    height_cm numeric,
    age integer,
    gender text,
    activity_level text,
    goal text,
    unit_preference text DEFAULT 'metric'::text,
    onboarding_completed boolean DEFAULT false,
    fat_target_g numeric,
    fiber_target_g numeric,
    date_of_birth date,
    nudge_cutoff_time time without time zone DEFAULT '20:00:00'::time without time zone,
    nudge_enabled boolean DEFAULT true,
    avatar_url text,
    feed_visible boolean DEFAULT true,
    last_weekly_summary_date date,
    feed_visible_workouts boolean DEFAULT true NOT NULL,
    feed_visible_diet boolean DEFAULT true NOT NULL,
    show_in_status_row boolean DEFAULT true NOT NULL,
    show_on_leaderboard boolean DEFAULT true NOT NULL,
    feed_visible_cardio boolean DEFAULT true NOT NULL
);


--
-- Name: workout_sets; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.workout_sets (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    workout_id uuid NOT NULL,
    exercise_id uuid NOT NULL,
    set_number integer NOT NULL,
    weight numeric NOT NULL,
    reps integer NOT NULL,
    pr_notified boolean DEFAULT false NOT NULL
);


--
-- Name: feed_items; Type: VIEW; Schema: public; Owner: -
--

CREATE VIEW public.feed_items AS
 SELECT af.id,
    af.user_id,
    u.name AS user_name,
    af.activity_type,
    af.reference_id,
    af.created_at,
    w.title AS workout_title,
    ( SELECT count(DISTINCT ws.exercise_id) AS count
           FROM public.workout_sets ws
          WHERE (ws.workout_id = w.id)) AS workout_exercise_count,
    d.meal_label,
    d.calories AS diet_calories,
    d.protein_g AS diet_protein_g,
    u.avatar_url,
    c.activity_type AS cardio_activity_type,
    c.title AS cardio_title,
    c.calories_burned AS cardio_calories,
    (EXTRACT(epoch FROM (c.end_time - c.start_time)) / (60)::numeric) AS cardio_duration_minutes
   FROM ((((public.activity_feed af
     JOIN public.users u ON ((u.id = af.user_id)))
     LEFT JOIN public.workouts w ON (((af.activity_type = 'workout'::text) AND (w.id = af.reference_id))))
     LEFT JOIN public.diet_logs d ON (((af.activity_type = 'diet'::text) AND (d.id = af.reference_id))))
     LEFT JOIN public.cardio_sessions c ON (((af.activity_type = 'cardio'::text) AND (c.id = af.reference_id))))
  WHERE (((af.activity_type = 'workout'::text) AND (u.feed_visible_workouts = true)) OR ((af.activity_type = 'diet'::text) AND (u.feed_visible_diet = true)) OR ((af.activity_type = 'cardio'::text) AND (u.feed_visible_cardio = true)))
  ORDER BY af.created_at DESC;


--
-- Name: group_members; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.group_members (
    group_id uuid NOT NULL,
    user_id uuid NOT NULL,
    joined_at timestamp with time zone DEFAULT now() NOT NULL,
    join_notified boolean DEFAULT false NOT NULL
);


--
-- Name: leaderboard_rank_state; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.leaderboard_rank_state (
    group_id uuid NOT NULL,
    user_id uuid NOT NULL,
    last_rank integer NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: local_food_portions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.local_food_portions (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    fdc_id bigint NOT NULL,
    label text NOT NULL,
    grams double precision NOT NULL
);


--
-- Name: local_foods; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.local_foods (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    fdc_id bigint NOT NULL,
    description text NOT NULL,
    data_type text NOT NULL,
    brand_owner text,
    calories_per_100g double precision,
    protein_per_100g double precision,
    fat_per_100g double precision,
    fiber_per_100g double precision,
    CONSTRAINT local_foods_data_type_check CHECK ((data_type = ANY (ARRAY['foundation'::text, 'sr_legacy'::text])))
);


--
-- Name: notifications; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.notifications (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id uuid NOT NULL,
    type text NOT NULL,
    title text NOT NULL,
    body text NOT NULL,
    reference_type text,
    reference_id uuid,
    is_read boolean DEFAULT false NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: nudges; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.nudges (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    from_user_id uuid,
    to_user_id uuid NOT NULL,
    message text NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    seen boolean DEFAULT false NOT NULL,
    type text DEFAULT 'missed_workout'::text NOT NULL
);


--
-- Name: streaks; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.streaks (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id uuid NOT NULL,
    current_streak integer DEFAULT 0 NOT NULL,
    longest_streak integer DEFAULT 0 NOT NULL,
    last_logged_date date,
    warning_used boolean DEFAULT false NOT NULL,
    last_notified_streak integer DEFAULT 0 NOT NULL
);


--
-- Name: profile_summary; Type: VIEW; Schema: public; Owner: -
--

CREATE VIEW public.profile_summary AS
 SELECT u.id AS user_id,
    u.name,
    u.email,
    u.avatar_url,
    u.created_at,
    u.height_cm,
    u.date_of_birth,
    u.activity_level,
    u.goal,
    u.feed_visible,
    bw.weight_kg AS latest_weight_kg,
    s.current_streak,
    s.longest_streak,
    s.last_logged_date,
    s.warning_used,
    ( SELECT count(DISTINCT w.id) AS count
           FROM public.workouts w
          WHERE ((w.user_id = u.id) AND (EXISTS ( SELECT 1
                   FROM public.workout_sets ws
                  WHERE (ws.workout_id = w.id))))) AS workout_count
   FROM ((public.users u
     LEFT JOIN LATERAL ( SELECT body_weight_logs.weight_kg
           FROM public.body_weight_logs
          WHERE (body_weight_logs.user_id = u.id)
          ORDER BY body_weight_logs.date DESC
         LIMIT 1) bw ON (true))
     LEFT JOIN public.streaks s ON ((s.user_id = u.id)));


--
-- Name: progress_photos; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.progress_photos (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id uuid NOT NULL,
    storage_path text NOT NULL,
    date date NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: reactions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.reactions (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    activity_feed_id uuid NOT NULL,
    user_id uuid NOT NULL,
    reaction_type text NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    notified_at timestamp with time zone,
    CONSTRAINT reactions_type_check CHECK ((reaction_type = ANY (ARRAY['flex'::text, 'fire'::text, 'clap'::text])))
);


--
-- Name: workout_template_exercises; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.workout_template_exercises (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    template_id uuid NOT NULL,
    exercise_id uuid NOT NULL,
    "position" integer NOT NULL
);


--
-- Name: workout_templates; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.workout_templates (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id uuid NOT NULL,
    name text NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: activity_feed activity_feed_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.activity_feed
    ADD CONSTRAINT activity_feed_pkey PRIMARY KEY (id);


--
-- Name: body_weight_logs body_weight_logs_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.body_weight_logs
    ADD CONSTRAINT body_weight_logs_pkey PRIMARY KEY (id);


--
-- Name: body_weight_logs body_weight_logs_user_date_unique; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.body_weight_logs
    ADD CONSTRAINT body_weight_logs_user_date_unique UNIQUE (user_id, date);


--
-- Name: cardio_sessions cardio_sessions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cardio_sessions
    ADD CONSTRAINT cardio_sessions_pkey PRIMARY KEY (id);


--
-- Name: cardio_sessions cardio_sessions_user_id_external_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cardio_sessions
    ADD CONSTRAINT cardio_sessions_user_id_external_id_key UNIQUE (user_id, external_id);


--
-- Name: daily_steps daily_steps_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.daily_steps
    ADD CONSTRAINT daily_steps_pkey PRIMARY KEY (id);


--
-- Name: daily_steps daily_steps_user_id_date_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.daily_steps
    ADD CONSTRAINT daily_steps_user_id_date_key UNIQUE (user_id, date);


--
-- Name: device_tokens device_tokens_fcm_token_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.device_tokens
    ADD CONSTRAINT device_tokens_fcm_token_key UNIQUE (fcm_token);


--
-- Name: device_tokens device_tokens_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.device_tokens
    ADD CONSTRAINT device_tokens_pkey PRIMARY KEY (id);


--
-- Name: diet_logs diet_logs_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.diet_logs
    ADD CONSTRAINT diet_logs_pkey PRIMARY KEY (id);


--
-- Name: exercises exercises_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.exercises
    ADD CONSTRAINT exercises_pkey PRIMARY KEY (id);


--
-- Name: group_members group_members_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.group_members
    ADD CONSTRAINT group_members_pkey PRIMARY KEY (group_id, user_id);


--
-- Name: groups groups_invite_code_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.groups
    ADD CONSTRAINT groups_invite_code_key UNIQUE (invite_code);


--
-- Name: groups groups_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.groups
    ADD CONSTRAINT groups_pkey PRIMARY KEY (id);


--
-- Name: leaderboard_rank_state leaderboard_rank_state_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.leaderboard_rank_state
    ADD CONSTRAINT leaderboard_rank_state_pkey PRIMARY KEY (group_id, user_id);


--
-- Name: local_food_portions local_food_portions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.local_food_portions
    ADD CONSTRAINT local_food_portions_pkey PRIMARY KEY (id);


--
-- Name: local_foods local_foods_fdc_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.local_foods
    ADD CONSTRAINT local_foods_fdc_id_key UNIQUE (fdc_id);


--
-- Name: local_foods local_foods_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.local_foods
    ADD CONSTRAINT local_foods_pkey PRIMARY KEY (id);


--
-- Name: notifications notifications_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notifications
    ADD CONSTRAINT notifications_pkey PRIMARY KEY (id);


--
-- Name: nudges nudges_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.nudges
    ADD CONSTRAINT nudges_pkey PRIMARY KEY (id);


--
-- Name: progress_photos progress_photos_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.progress_photos
    ADD CONSTRAINT progress_photos_pkey PRIMARY KEY (id);


--
-- Name: reactions reactions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reactions
    ADD CONSTRAINT reactions_pkey PRIMARY KEY (id);


--
-- Name: reactions reactions_unique_user_activity; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reactions
    ADD CONSTRAINT reactions_unique_user_activity UNIQUE (activity_feed_id, user_id);


--
-- Name: streaks streaks_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.streaks
    ADD CONSTRAINT streaks_pkey PRIMARY KEY (id);


--
-- Name: streaks streaks_user_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.streaks
    ADD CONSTRAINT streaks_user_id_key UNIQUE (user_id);


--
-- Name: workout_templates unique_user_template_name; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.workout_templates
    ADD CONSTRAINT unique_user_template_name UNIQUE (user_id, name);


--
-- Name: users users_email_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.users
    ADD CONSTRAINT users_email_key UNIQUE (email);


--
-- Name: users users_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.users
    ADD CONSTRAINT users_pkey PRIMARY KEY (id);


--
-- Name: workout_sets workout_sets_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.workout_sets
    ADD CONSTRAINT workout_sets_pkey PRIMARY KEY (id);


--
-- Name: workout_template_exercises workout_template_exercises_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.workout_template_exercises
    ADD CONSTRAINT workout_template_exercises_pkey PRIMARY KEY (id);


--
-- Name: workout_templates workout_templates_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.workout_templates
    ADD CONSTRAINT workout_templates_pkey PRIMARY KEY (id);


--
-- Name: workouts workouts_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.workouts
    ADD CONSTRAINT workouts_pkey PRIMARY KEY (id);


--
-- Name: workouts workouts_user_date_title_unique; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.workouts
    ADD CONSTRAINT workouts_user_date_title_unique UNIQUE (user_id, date, title);


--
-- Name: activity_feed_unique_ref; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX activity_feed_unique_ref ON public.activity_feed USING btree (activity_type, reference_id);


--
-- Name: cardio_sessions_user_date_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX cardio_sessions_user_date_idx ON public.cardio_sessions USING btree (user_id, date);


--
-- Name: local_food_portions_fdc_id_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX local_food_portions_fdc_id_idx ON public.local_food_portions USING btree (fdc_id);


--
-- Name: local_foods_description_trgm_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX local_foods_description_trgm_idx ON public.local_foods USING gin (description public.gin_trgm_ops);


--
-- Name: notifications_user_id_created_at_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX notifications_user_id_created_at_idx ON public.notifications USING btree (user_id, created_at DESC);


--
-- Name: reactions_activity_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reactions_activity_idx ON public.reactions USING btree (activity_feed_id);


--
-- Name: reactions_unnotified_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX reactions_unnotified_idx ON public.reactions USING btree (created_at) WHERE (notified_at IS NULL);


--
-- Name: diet_logs diet_feed_cleanup_trigger; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER diet_feed_cleanup_trigger AFTER DELETE ON public.diet_logs FOR EACH ROW EXECUTE FUNCTION public.cleanup_feed_on_delete('diet');


--
-- Name: diet_logs diet_feed_trigger; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER diet_feed_trigger AFTER INSERT ON public.diet_logs FOR EACH ROW EXECUTE FUNCTION public.log_to_feed('diet');


--
-- Name: workout_sets trg_feed_on_set; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_feed_on_set AFTER INSERT ON public.workout_sets FOR EACH ROW EXECUTE FUNCTION public.log_workout_to_feed_from_set();


--
-- Name: workout_sets trg_streak_on_set; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_streak_on_set AFTER INSERT ON public.workout_sets FOR EACH ROW EXECUTE FUNCTION public.update_streak_from_set();


--
-- Name: workouts workout_feed_cleanup_trigger; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER workout_feed_cleanup_trigger AFTER DELETE ON public.workouts FOR EACH ROW EXECUTE FUNCTION public.cleanup_feed_on_delete('workout');


--
-- Name: activity_feed activity_feed_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.activity_feed
    ADD CONSTRAINT activity_feed_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: activity_feed activity_feed_workout_ref_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.activity_feed
    ADD CONSTRAINT activity_feed_workout_ref_id_fkey FOREIGN KEY (workout_ref_id) REFERENCES public.workouts(id) ON DELETE CASCADE;


--
-- Name: body_weight_logs body_weight_logs_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.body_weight_logs
    ADD CONSTRAINT body_weight_logs_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: cardio_sessions cardio_sessions_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.cardio_sessions
    ADD CONSTRAINT cardio_sessions_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: daily_steps daily_steps_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.daily_steps
    ADD CONSTRAINT daily_steps_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: device_tokens device_tokens_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.device_tokens
    ADD CONSTRAINT device_tokens_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: diet_logs diet_logs_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.diet_logs
    ADD CONSTRAINT diet_logs_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: group_members group_members_group_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.group_members
    ADD CONSTRAINT group_members_group_id_fkey FOREIGN KEY (group_id) REFERENCES public.groups(id) ON DELETE CASCADE;


--
-- Name: group_members group_members_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.group_members
    ADD CONSTRAINT group_members_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: groups groups_created_by_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.groups
    ADD CONSTRAINT groups_created_by_fkey FOREIGN KEY (created_by) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: leaderboard_rank_state leaderboard_rank_state_group_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.leaderboard_rank_state
    ADD CONSTRAINT leaderboard_rank_state_group_id_fkey FOREIGN KEY (group_id) REFERENCES public.groups(id) ON DELETE CASCADE;


--
-- Name: leaderboard_rank_state leaderboard_rank_state_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.leaderboard_rank_state
    ADD CONSTRAINT leaderboard_rank_state_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: local_food_portions local_food_portions_fdc_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.local_food_portions
    ADD CONSTRAINT local_food_portions_fdc_id_fkey FOREIGN KEY (fdc_id) REFERENCES public.local_foods(fdc_id) ON DELETE CASCADE;


--
-- Name: notifications notifications_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notifications
    ADD CONSTRAINT notifications_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: nudges nudges_from_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.nudges
    ADD CONSTRAINT nudges_from_user_id_fkey FOREIGN KEY (from_user_id) REFERENCES public.users(id);


--
-- Name: nudges nudges_to_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.nudges
    ADD CONSTRAINT nudges_to_user_id_fkey FOREIGN KEY (to_user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: progress_photos progress_photos_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.progress_photos
    ADD CONSTRAINT progress_photos_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: reactions reactions_activity_feed_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reactions
    ADD CONSTRAINT reactions_activity_feed_id_fkey FOREIGN KEY (activity_feed_id) REFERENCES public.activity_feed(id) ON DELETE CASCADE;


--
-- Name: reactions reactions_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.reactions
    ADD CONSTRAINT reactions_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: streaks streaks_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.streaks
    ADD CONSTRAINT streaks_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: workout_sets workout_sets_exercise_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.workout_sets
    ADD CONSTRAINT workout_sets_exercise_id_fkey FOREIGN KEY (exercise_id) REFERENCES public.exercises(id);


--
-- Name: workout_sets workout_sets_workout_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.workout_sets
    ADD CONSTRAINT workout_sets_workout_id_fkey FOREIGN KEY (workout_id) REFERENCES public.workouts(id) ON DELETE CASCADE;


--
-- Name: workout_template_exercises workout_template_exercises_exercise_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.workout_template_exercises
    ADD CONSTRAINT workout_template_exercises_exercise_id_fkey FOREIGN KEY (exercise_id) REFERENCES public.exercises(id);


--
-- Name: workout_template_exercises workout_template_exercises_template_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.workout_template_exercises
    ADD CONSTRAINT workout_template_exercises_template_id_fkey FOREIGN KEY (template_id) REFERENCES public.workout_templates(id) ON DELETE CASCADE;


--
-- Name: workout_templates workout_templates_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.workout_templates
    ADD CONSTRAINT workout_templates_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: workouts workouts_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.workouts
    ADD CONSTRAINT workouts_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: local_food_portions Anyone can read local food portions; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Anyone can read local food portions" ON public.local_food_portions FOR SELECT USING (true);


--
-- Name: local_foods Anyone can read local foods; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Anyone can read local foods" ON public.local_foods FOR SELECT USING (true);


--
-- Name: groups Authenticated users can create groups; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Authenticated users can create groups" ON public.groups FOR INSERT WITH CHECK ((created_by = auth.uid()));


--
-- Name: reactions Authenticated users can read all reactions; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Authenticated users can read all reactions" ON public.reactions FOR SELECT TO authenticated USING (true);


--
-- Name: exercises Authenticated users can read exercises; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Authenticated users can read exercises" ON public.exercises FOR SELECT TO authenticated USING (true);


--
-- Name: group_members Members can view rosters of their groups; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Members can view rosters of their groups" ON public.group_members FOR SELECT USING (public.is_member_of(group_id));


--
-- Name: groups Members can view their groups; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Members can view their groups" ON public.groups FOR SELECT USING ((EXISTS ( SELECT 1
   FROM public.group_members gm
  WHERE ((gm.group_id = groups.id) AND (gm.user_id = auth.uid())))));


--
-- Name: reactions Users can add their own reactions; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can add their own reactions" ON public.reactions FOR INSERT TO authenticated WITH CHECK ((auth.uid() = user_id));


--
-- Name: diet_logs Users can delete own diet logs; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can delete own diet logs" ON public.diet_logs FOR DELETE TO authenticated USING ((auth.uid() = user_id));


--
-- Name: workout_sets Users can delete own workout sets; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can delete own workout sets" ON public.workout_sets FOR DELETE USING ((EXISTS ( SELECT 1
   FROM public.workouts w
  WHERE ((w.id = workout_sets.workout_id) AND (w.user_id = auth.uid())))));


--
-- Name: cardio_sessions Users can insert own cardio sessions; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can insert own cardio sessions" ON public.cardio_sessions FOR INSERT WITH CHECK ((auth.uid() = user_id));


--
-- Name: daily_steps Users can insert own daily steps; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can insert own daily steps" ON public.daily_steps FOR INSERT WITH CHECK ((auth.uid() = user_id));


--
-- Name: diet_logs Users can insert own diet logs; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can insert own diet logs" ON public.diet_logs FOR INSERT TO authenticated WITH CHECK ((auth.uid() = user_id));


--
-- Name: body_weight_logs Users can insert own weight logs; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can insert own weight logs" ON public.body_weight_logs FOR INSERT WITH CHECK ((auth.uid() = user_id));


--
-- Name: workout_sets Users can insert own workout sets; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can insert own workout sets" ON public.workout_sets FOR INSERT TO authenticated WITH CHECK ((EXISTS ( SELECT 1
   FROM public.workouts w
  WHERE ((w.id = workout_sets.workout_id) AND (w.user_id = auth.uid())))));


--
-- Name: workouts Users can insert own workouts; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can insert own workouts" ON public.workouts FOR INSERT TO authenticated WITH CHECK ((auth.uid() = user_id));


--
-- Name: device_tokens Users can manage own device tokens; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can manage own device tokens" ON public.device_tokens TO authenticated USING ((auth.uid() = user_id)) WITH CHECK ((auth.uid() = user_id));


--
-- Name: notifications Users can mark own notifications read; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can mark own notifications read" ON public.notifications FOR UPDATE USING ((auth.uid() = user_id)) WITH CHECK ((auth.uid() = user_id));


--
-- Name: activity_feed Users can read activity feed of shared-group members; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can read activity feed of shared-group members" ON public.activity_feed FOR SELECT USING (((auth.uid() = user_id) OR (public.is_member_of_any_shared_group(user_id) AND (EXISTS ( SELECT 1
   FROM public.users u
  WHERE ((u.id = activity_feed.user_id) AND (((activity_feed.activity_type = 'workout'::text) AND (u.feed_visible_workouts = true)) OR ((activity_feed.activity_type = 'diet'::text) AND (u.feed_visible_diet = true)))))))));


--
-- Name: cardio_sessions Users can read cardio sessions of shared-group members; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can read cardio sessions of shared-group members" ON public.cardio_sessions FOR SELECT USING (((auth.uid() = user_id) OR (public.is_member_of_any_shared_group(user_id) AND (EXISTS ( SELECT 1
   FROM public.users u
  WHERE ((u.id = cardio_sessions.user_id) AND (u.feed_visible_cardio = true)))))));


--
-- Name: diet_logs Users can read diet logs of shared-group members; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can read diet logs of shared-group members" ON public.diet_logs FOR SELECT USING (((auth.uid() = user_id) OR (public.is_member_of_any_shared_group(user_id) AND (EXISTS ( SELECT 1
   FROM public.users u
  WHERE ((u.id = diet_logs.user_id) AND (u.feed_visible_diet = true)))))));


--
-- Name: cardio_sessions Users can read own cardio sessions; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can read own cardio sessions" ON public.cardio_sessions FOR SELECT USING ((auth.uid() = user_id));


--
-- Name: daily_steps Users can read own daily steps; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can read own daily steps" ON public.daily_steps FOR SELECT USING ((auth.uid() = user_id));


--
-- Name: notifications Users can read own notifications; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can read own notifications" ON public.notifications FOR SELECT USING ((auth.uid() = user_id));


--
-- Name: users Users can read own row; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can read own row" ON public.users FOR SELECT TO authenticated USING ((auth.uid() = id));


--
-- Name: streaks Users can read own streak; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can read own streak" ON public.streaks FOR SELECT TO authenticated USING ((auth.uid() = user_id));


--
-- Name: body_weight_logs Users can read own weight logs; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can read own weight logs" ON public.body_weight_logs FOR SELECT USING ((auth.uid() = user_id));


--
-- Name: users Users can read profiles of shared-group members; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can read profiles of shared-group members" ON public.users FOR SELECT USING (public.is_member_of_any_shared_group(id));


--
-- Name: workout_sets Users can read workout sets of shared-group members; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can read workout sets of shared-group members" ON public.workout_sets FOR SELECT USING ((EXISTS ( SELECT 1
   FROM public.workouts w
  WHERE ((w.id = workout_sets.workout_id) AND ((w.user_id = auth.uid()) OR (public.is_member_of_any_shared_group(w.user_id) AND (EXISTS ( SELECT 1
           FROM public.users u
          WHERE ((u.id = w.user_id) AND (u.feed_visible_workouts = true))))))))));


--
-- Name: workouts Users can read workouts of shared-group members; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can read workouts of shared-group members" ON public.workouts FOR SELECT USING (((auth.uid() = user_id) OR (public.is_member_of_any_shared_group(user_id) AND (EXISTS ( SELECT 1
   FROM public.users u
  WHERE ((u.id = workouts.user_id) AND (u.feed_visible_workouts = true)))))));


--
-- Name: reactions Users can remove their own reactions; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can remove their own reactions" ON public.reactions FOR DELETE TO authenticated USING ((auth.uid() = user_id));


--
-- Name: daily_steps Users can update own daily steps; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can update own daily steps" ON public.daily_steps FOR UPDATE USING ((auth.uid() = user_id)) WITH CHECK ((auth.uid() = user_id));


--
-- Name: users Users can update own row; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can update own row" ON public.users FOR UPDATE TO authenticated USING ((auth.uid() = id)) WITH CHECK ((auth.uid() = id));


--
-- Name: body_weight_logs Users can update own weight logs; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can update own weight logs" ON public.body_weight_logs FOR UPDATE USING ((auth.uid() = user_id)) WITH CHECK ((auth.uid() = user_id));


--
-- Name: workout_sets Users can update own workout sets; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can update own workout sets" ON public.workout_sets FOR UPDATE USING ((EXISTS ( SELECT 1
   FROM public.workouts w
  WHERE ((w.id = workout_sets.workout_id) AND (w.user_id = auth.uid())))));


--
-- Name: workouts Users can update own workouts; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users can update own workouts" ON public.workouts FOR UPDATE USING ((auth.uid() = user_id)) WITH CHECK ((auth.uid() = user_id));


--
-- Name: progress_photos Users manage own photo records; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users manage own photo records" ON public.progress_photos TO authenticated USING ((auth.uid() = user_id)) WITH CHECK ((auth.uid() = user_id));


--
-- Name: workout_template_exercises Users manage own template exercises; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users manage own template exercises" ON public.workout_template_exercises TO authenticated USING ((EXISTS ( SELECT 1
   FROM public.workout_templates t
  WHERE ((t.id = workout_template_exercises.template_id) AND (t.user_id = auth.uid()))))) WITH CHECK ((EXISTS ( SELECT 1
   FROM public.workout_templates t
  WHERE ((t.id = workout_template_exercises.template_id) AND (t.user_id = auth.uid())))));


--
-- Name: workout_templates Users manage own templates; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY "Users manage own templates" ON public.workout_templates TO authenticated USING ((auth.uid() = user_id)) WITH CHECK ((auth.uid() = user_id));


--
-- Name: activity_feed; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.activity_feed ENABLE ROW LEVEL SECURITY;

--
-- Name: body_weight_logs; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.body_weight_logs ENABLE ROW LEVEL SECURITY;

--
-- Name: cardio_sessions; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.cardio_sessions ENABLE ROW LEVEL SECURITY;

--
-- Name: daily_steps; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.daily_steps ENABLE ROW LEVEL SECURITY;

--
-- Name: device_tokens; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.device_tokens ENABLE ROW LEVEL SECURITY;

--
-- Name: diet_logs; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.diet_logs ENABLE ROW LEVEL SECURITY;

--
-- Name: exercises; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.exercises ENABLE ROW LEVEL SECURITY;

--
-- Name: group_members; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.group_members ENABLE ROW LEVEL SECURITY;

--
-- Name: groups; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.groups ENABLE ROW LEVEL SECURITY;

--
-- Name: leaderboard_rank_state; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.leaderboard_rank_state ENABLE ROW LEVEL SECURITY;

--
-- Name: local_food_portions; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.local_food_portions ENABLE ROW LEVEL SECURITY;

--
-- Name: local_foods; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.local_foods ENABLE ROW LEVEL SECURITY;

--
-- Name: notifications; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.notifications ENABLE ROW LEVEL SECURITY;

--
-- Name: nudges; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.nudges ENABLE ROW LEVEL SECURITY;

--
-- Name: progress_photos; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.progress_photos ENABLE ROW LEVEL SECURITY;

--
-- Name: reactions; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.reactions ENABLE ROW LEVEL SECURITY;

--
-- Name: reactions reactions_delete_own; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY reactions_delete_own ON public.reactions FOR DELETE TO authenticated USING ((auth.uid() = user_id));


--
-- Name: reactions reactions_insert_own; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY reactions_insert_own ON public.reactions FOR INSERT TO authenticated WITH CHECK ((auth.uid() = user_id));


--
-- Name: reactions reactions_select_all; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY reactions_select_all ON public.reactions FOR SELECT TO authenticated USING (true);


--
-- Name: reactions reactions_update_own; Type: POLICY; Schema: public; Owner: -
--

CREATE POLICY reactions_update_own ON public.reactions FOR UPDATE TO authenticated USING ((auth.uid() = user_id)) WITH CHECK ((auth.uid() = user_id));


--
-- Name: streaks; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.streaks ENABLE ROW LEVEL SECURITY;

--
-- Name: users; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.users ENABLE ROW LEVEL SECURITY;

--
-- Name: workout_sets; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.workout_sets ENABLE ROW LEVEL SECURITY;

--
-- Name: workout_template_exercises; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.workout_template_exercises ENABLE ROW LEVEL SECURITY;

--
-- Name: workout_templates; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.workout_templates ENABLE ROW LEVEL SECURITY;

--
-- Name: workouts; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.workouts ENABLE ROW LEVEL SECURITY;

--
-- PostgreSQL database dump complete
--


