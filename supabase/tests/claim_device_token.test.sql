-- 0009: a phone's token moves to whoever signs in on it, and only to them.
\set ON_ERROR_STOP on
begin;

insert into auth.users (id, email) values
  ('aaaaaaaa-0000-0000-0000-0000000d0a01', 'tok-a@test.dev'),
  ('bbbbbbbb-0000-0000-0000-0000000d0b02', 'tok-b@test.dev')
on conflict do nothing;
insert into public.users (id, name, email) values
  ('aaaaaaaa-0000-0000-0000-0000000d0a01', 'A', 'tok-a@test.dev'),
  ('bbbbbbbb-0000-0000-0000-0000000d0b02', 'B', 'tok-b@test.dev')
on conflict (id) do nothing;

-- A signs in on the phone.
select set_config('request.jwt.claim.sub', 'aaaaaaaa-0000-0000-0000-0000000d0a01', true);
set local role authenticated;
select public.claim_device_token('phone-token-0000000000000001');
select public.claim_device_token('phone-token-0000000000000001');  -- again on next launch: still one row
reset role;
do $$ begin
  if (select count(*) from public.device_tokens where fcm_token = 'phone-token-0000000000000001') <> 1 then
    raise exception 'FAIL: claiming twice made two rows';
  end if;
  if (select user_id from public.device_tokens where fcm_token = 'phone-token-0000000000000001') <> 'aaaaaaaa-0000-0000-0000-0000000d0a01' then
    raise exception 'FAIL: token not assigned to A';
  end if;
end $$;

-- The old way (a plain upsert) is still refused for B: that was the bug.
select set_config('request.jwt.claim.sub', 'bbbbbbbb-0000-0000-0000-0000000d0b02', true);
set local role authenticated;
do $$ begin
  begin
    insert into public.device_tokens (user_id, fcm_token) values ('bbbbbbbb-0000-0000-0000-0000000d0b02', 'phone-token-0000000000000001')
      on conflict (fcm_token) do update set user_id = excluded.user_id;
    raise exception 'FAIL: plain upsert took over another account''s token';
  exception when insufficient_privilege then null;
  end;
end $$;

-- B signs in on the same phone: the token moves to B.
select public.claim_device_token('phone-token-0000000000000001');
reset role;
do $$ begin
  if (select user_id from public.device_tokens where fcm_token = 'phone-token-0000000000000001') <> 'bbbbbbbb-0000-0000-0000-0000000d0b02' then
    raise exception 'FAIL: token did not move to B';
  end if;
end $$;

-- B signs out: deleting their own row is allowed; A can't delete it.
select set_config('request.jwt.claim.sub', 'aaaaaaaa-0000-0000-0000-0000000d0a01', true);
set local role authenticated;
delete from public.device_tokens where fcm_token = 'phone-token-0000000000000001';
reset role;
do $$ begin
  if not exists (select 1 from public.device_tokens where fcm_token = 'phone-token-0000000000000001') then
    raise exception 'FAIL: A deleted B''s token';
  end if;
end $$;
select set_config('request.jwt.claim.sub', 'bbbbbbbb-0000-0000-0000-0000000d0b02', true);
set local role authenticated;
delete from public.device_tokens where fcm_token = 'phone-token-0000000000000001';
reset role;
do $$ begin
  if exists (select 1 from public.device_tokens where fcm_token = 'phone-token-0000000000000001') then
    raise exception 'FAIL: sign-out did not remove the token';
  end if;
end $$;

-- Signed out, or anonymous: refused.
select set_config('request.jwt.claim.sub', '', true);
set local role authenticated;
do $$ begin
  begin
    perform public.claim_device_token('phone-token-0000000000000002');
    raise exception 'FAIL: claimed without a user';
  exception when sqlstate '28000' then null;
  end;
end $$;
reset role;
do $$ begin
  if has_function_privilege('anon', 'public.claim_device_token(text)', 'execute') then
    raise exception 'FAIL: anon can execute claim_device_token';
  end if;
end $$;

-- Junk is refused.
select set_config('request.jwt.claim.sub', 'aaaaaaaa-0000-0000-0000-0000000d0a01', true);
set local role authenticated;
do $$ begin
  begin
    perform public.claim_device_token('short');
    raise exception 'FAIL: accepted a junk token';
  exception when sqlstate '22023' then null;
  end;
end $$;
reset role;

rollback;
\echo 'claim_device_token: all tests passed'
