-- 0009: a phone's push token follows whoever is signed in on it.
--
-- device_tokens.fcm_token is unique, and RLS only lets a user touch their own
-- rows. So when a second account signed in on a phone, its upsert of the
-- phone's token hit the first account's row and was refused: the phone kept
-- getting the FIRST account's notifications, and the new account got none.
--
-- claim_device_token moves the token to the caller. SECURITY DEFINER because
-- the row belongs to someone else at that moment; it can only ever assign the
-- token to auth.uid(), never to another user, and only whoever holds the token
-- (the phone itself) can call it with that value. Signing out now deletes the
-- caller's own row, which RLS already allows.

create or replace function public.claim_device_token(p_token text)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_user uuid := auth.uid();
begin
  if v_user is null then
    raise exception 'not signed in' using errcode = '28000';
  end if;
  if p_token is null or length(p_token) < 20 or length(p_token) > 4096 then
    raise exception 'invalid token' using errcode = '22023';
  end if;
  insert into public.device_tokens (user_id, fcm_token)
  values (v_user, p_token)
  on conflict (fcm_token) do update set user_id = excluded.user_id, created_at = now();
end;
$$;

revoke all on function public.claim_device_token(text) from public, anon;
grant execute on function public.claim_device_token(text) to authenticated, service_role;
