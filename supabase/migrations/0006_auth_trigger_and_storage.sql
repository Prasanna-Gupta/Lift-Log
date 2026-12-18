-- 0006: record the auth.users signup trigger and the storage bucket in the
-- repo, and close three gaps found while auditing them.
--
-- Why this exists: pg_dump of the public schema captured
-- handle_new_auth_user() but NOT the trigger that calls it, because that
-- trigger lives on auth.users. Nor did it capture the storage bucket or its
-- policies. Rebuilding a project from migrations alone therefore produced a
-- database where signup silently created no public.users row and progress
-- photos had nowhere to go. Everything below is written to be idempotent, so
-- applying it to the live project is a no-op where it already matches.

-- ---------------------------------------------------------------------------
-- 1. Signup trigger
-- ---------------------------------------------------------------------------
-- Two changes from what is live:
--   * search_path is pinned to '' rather than 'public'. The body already
--     schema-qualifies every table, but operators (->>) resolve through
--     search_path too, so '' is the only setting that cannot be steered.
--   * avatar_url is no longer overwritten on conflict. The old
--     "set avatar_url = excluded.avatar_url" wiped a photo the user had
--     uploaded themselves, and wiped it to NULL when the identity provider
--     sent no avatar at all. coalesce keeps whatever the row already has.
create or replace function public.handle_new_auth_user()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  insert into public.users (id, name, email, avatar_url)
  values (
    new.id,
    coalesce(new.raw_user_meta_data ->> 'full_name', new.email, 'Lifter'),
    new.email,
    new.raw_user_meta_data ->> 'avatar_url'
  )
  on conflict (id) do update
    set avatar_url = coalesce(public.users.avatar_url, excluded.avatar_url);
  return new;
end;
$$;

revoke execute on function public.handle_new_auth_user() from public, anon, authenticated;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
  after insert on auth.users
  for each row execute function public.handle_new_auth_user();

-- ---------------------------------------------------------------------------
-- 2. Progress-photos bucket
-- ---------------------------------------------------------------------------
-- The bucket had no size limit and no MIME allow-list, so any authenticated
-- user could push arbitrary bytes of any size into their own folder and
-- exhaust the project's storage quota. The client sends image/jpeg (the
-- Android picker names every file .jpg); the wider list below leaves room for
-- the real content type once the client reports it.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
  'progress-photos',
  'progress-photos',
  false,
  10485760, -- 10 MB
  array['image/jpeg', 'image/png', 'image/webp', 'image/heic', 'image/heif']
)
on conflict (id) do update
  set public             = excluded.public,
      file_size_limit    = excluded.file_size_limit,
      allowed_mime_types = excluded.allowed_mime_types;

-- ---------------------------------------------------------------------------
-- 3. Bucket policies
-- ---------------------------------------------------------------------------
-- The three live policies are restated here so a rebuilt project gets them,
-- plus the UPDATE policy that was missing. Without UPDATE, re-uploading to a
-- path that already exists fails the same way the cardio upsert did in 0005:
-- RLS has no permissive policy for the command, so it denies.
-- Every policy scopes a user to a folder named for their own uid.
drop policy if exists "Users can view own progress photos" on storage.objects;
create policy "Users can view own progress photos"
  on storage.objects for select
  using (
    bucket_id = 'progress-photos'
    and (storage.foldername(name))[1] = (select auth.uid())::text
  );

drop policy if exists "Users can upload own progress photos" on storage.objects;
create policy "Users can upload own progress photos"
  on storage.objects for insert
  with check (
    bucket_id = 'progress-photos'
    and (storage.foldername(name))[1] = (select auth.uid())::text
  );

drop policy if exists "Users can update own progress photos" on storage.objects;
create policy "Users can update own progress photos"
  on storage.objects for update
  using (
    bucket_id = 'progress-photos'
    and (storage.foldername(name))[1] = (select auth.uid())::text
  )
  with check (
    bucket_id = 'progress-photos'
    and (storage.foldername(name))[1] = (select auth.uid())::text
  );

drop policy if exists "Users can delete own progress photos" on storage.objects;
create policy "Users can delete own progress photos"
  on storage.objects for delete
  using (
    bucket_id = 'progress-photos'
    and (storage.foldername(name))[1] = (select auth.uid())::text
  );
