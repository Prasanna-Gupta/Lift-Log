-- Tests for 0006: the signup trigger and the progress-photos bucket.
begin;
set local client_min_messages = warning;

-- ---------------------------------------------------------------------------
-- Signup trigger
-- ---------------------------------------------------------------------------
insert into auth.users (id, email, raw_user_meta_data) values
  ('11111111-1111-1111-1111-111111111111', 'ada@example.com',
   '{"full_name": "Ada", "avatar_url": "https://img/ada.png"}'::jsonb),
  ('22222222-2222-2222-2222-222222222222', 'no-name@example.com', '{}'::jsonb);

do $$
declare n text; a text;
begin
  select name, avatar_url into n, a from public.users
   where id = '11111111-1111-1111-1111-111111111111';
  if n is distinct from 'Ada' then
    raise exception 'signup trigger did not copy full_name, got %', n;
  end if;
  if a is distinct from 'https://img/ada.png' then
    raise exception 'signup trigger did not copy avatar_url, got %', a;
  end if;

  -- No full_name in the metadata: the email stands in, and name is NOT NULL
  -- so a missing value would have aborted signup outright.
  select name into n from public.users
   where id = '22222222-2222-2222-2222-222222222222';
  if n is distinct from 'no-name@example.com' then
    raise exception 'expected the email as a fallback name, got %', n;
  end if;
end $$;

-- The ON CONFLICT branch, driven through the real trigger rather than a
-- hand-copy of its body: seeding public.users before auth.users means the
-- trigger finds a row already there, which is what happens when a user has
-- uploaded their own avatar or the provider re-creates their identity.
-- Their own avatar must survive; this is what the old
-- "set avatar_url = excluded.avatar_url" destroyed.
insert into public.users (id, name, email, avatar_url) values
  ('33333333-3333-3333-3333-333333333333', 'Grace', 'grace@example.com', 'https://img/mine.png');
insert into auth.users (id, email, raw_user_meta_data) values
  ('33333333-3333-3333-3333-333333333333', 'grace@example.com',
   '{"full_name": "Grace", "avatar_url": "https://img/provider.png"}'::jsonb);

-- ...but an empty avatar_url must still be filled from the provider, so the
-- fix cannot simply stop writing the column.
insert into public.users (id, name, email) values
  ('44444444-4444-4444-4444-444444444444', 'Hopper', 'hopper@example.com');
insert into auth.users (id, email, raw_user_meta_data) values
  ('44444444-4444-4444-4444-444444444444', 'hopper@example.com',
   '{"avatar_url": "https://img/hopper.png"}'::jsonb);

do $$
begin
  if (select avatar_url from public.users
       where id = '33333333-3333-3333-3333-333333333333')
     is distinct from 'https://img/mine.png' then
    raise exception 'the signup trigger replaced the user''s own avatar with the provider''s (got %)',
      (select avatar_url from public.users where id = '33333333-3333-3333-3333-333333333333');
  end if;

  if (select avatar_url from public.users
       where id = '44444444-4444-4444-4444-444444444444')
     is distinct from 'https://img/hopper.png' then
    raise exception 'the provider avatar should fill an empty avatar_url (got %)',
      (select avatar_url from public.users where id = '44444444-4444-4444-4444-444444444444');
  end if;
end $$;

do $$
begin
  if not exists (
    select 1 from pg_trigger
     where tgrelid = 'auth.users'::regclass
       and tgname = 'on_auth_user_created' and not tgisinternal
  ) then
    raise exception 'on_auth_user_created is missing from auth.users';
  end if;

  if (select prosecdef from pg_proc where oid = 'public.handle_new_auth_user()'::regprocedure) is not true then
    raise exception 'handle_new_auth_user must be SECURITY DEFINER';
  end if;

  -- Stored as search_path="" once set to the empty string.
  if not exists (
    select 1 from pg_proc
     where oid = 'public.handle_new_auth_user()'::regprocedure
       and proconfig @> array['search_path=""']
  ) then
    raise exception 'handle_new_auth_user must pin search_path to the empty string, got %',
      (select proconfig from pg_proc where oid = 'public.handle_new_auth_user()'::regprocedure);
  end if;
end $$;

-- ---------------------------------------------------------------------------
-- Bucket configuration
-- ---------------------------------------------------------------------------
do $$
declare b record;
begin
  select * into b from storage.buckets where id = 'progress-photos';
  if b is null then raise exception 'progress-photos bucket is missing'; end if;
  if b.public then raise exception 'progress-photos must not be public'; end if;
  if b.file_size_limit is null then
    raise exception 'progress-photos has no file size limit';
  end if;
  if b.allowed_mime_types is null or 'application/pdf' = any (b.allowed_mime_types) then
    raise exception 'progress-photos should allow images only, got %', b.allowed_mime_types;
  end if;
  if not ('image/jpeg' = any (b.allowed_mime_types)) then
    raise exception 'the client uploads image/jpeg, which must be allowed';
  end if;
end $$;

-- ---------------------------------------------------------------------------
-- Bucket policies: all four commands present, each scoped to the user's folder
-- ---------------------------------------------------------------------------
do $$
declare missing text;
begin
  select string_agg(c, ', ') into missing
    from unnest(array['SELECT', 'INSERT', 'UPDATE', 'DELETE']) as c
   where not exists (
     select 1 from pg_policies
      where schemaname = 'storage' and tablename = 'objects' and cmd = c
        and (coalesce(qual, '') || coalesce(with_check, '')) like '%progress-photos%'
   );
  if missing is not null then
    raise exception 'progress-photos has no policy for: %', missing;
  end if;
end $$;

-- The folder check is what separates users; prove it with the real helper.
do $$
begin
  if (storage.foldername('11111111-1111-1111-1111-111111111111/1734500000.jpg'))[1]
     <> '11111111-1111-1111-1111-111111111111' then
    raise exception 'foldername() did not return the owning uid';
  end if;
end $$;

-- A user may only touch their own folder.
set local role authenticated;
set local request.jwt.claim.sub = '11111111-1111-1111-1111-111111111111';

insert into storage.objects (bucket_id, name)
  values ('progress-photos', '11111111-1111-1111-1111-111111111111/mine.jpg');

do $$
begin
  begin
    insert into storage.objects (bucket_id, name)
      values ('progress-photos', '22222222-2222-2222-2222-222222222222/theirs.jpg');
    raise exception 'RLS let a user write into another user''s folder';
  exception when insufficient_privilege then
    null; -- expected
  end;
end $$;

do $$
begin
  if (select count(*) from storage.objects) <> 1 then
    raise exception 'a user should see only their own photo, saw %',
      (select count(*) from storage.objects);
  end if;
end $$;

-- Re-uploading over an existing path: this is the case that had no policy.
update storage.objects set metadata = '{"size": 1}'::jsonb
 where name = '11111111-1111-1111-1111-111111111111/mine.jpg';

do $$
begin
  if (select metadata from storage.objects
       where name = '11111111-1111-1111-1111-111111111111/mine.jpg') is null then
    raise exception 'the UPDATE policy did not allow a re-upload';
  end if;
end $$;

reset role;
select 'auth_trigger_and_storage: all tests passed';
rollback;
