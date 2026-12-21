# Nudge scheduling

## Why this is not just node-cron

`startNudgeScheduler()` in `backend/src/nudgeScheduler.js` registers a 15-minute
`node-cron` timer. That timer only fires while the process is alive, and Render's
free plan spins a web service down after 15 idle minutes. On that plan the
scheduler therefore runs only when somebody happens to be using the app — which
is backwards, since the whole point of a nudge is reaching someone who *isn't*
opening it.

The fix is to drive the checks from outside Render. `POST /internal/run-checks`
runs one pass of all eight checks, and an hourly call from Supabase both wakes
the service and triggers the run. The service then goes back to sleep, costing
roughly 180 instance-hours a month against the free plan's 750. Keeping it awake
with an uptime pinger would also work, but at ~730 hours it consumes nearly the
whole allowance and leaves no headroom.

Every check guards against re-notifying, so running more often than needed is
safe. `runAllChecks()` also holds an in-process lock, so an overlapping call
returns `{"skipped": true}` rather than doubling up.

## Setup

Deploy the backend first, and leave the in-process timer running until the
trigger is confirmed working. A misconfiguration then leaves the old behaviour
rather than no nudges at all.

### 1. Render environment

| Variable | Value |
| --- | --- |
| `INTERNAL_TRIGGER_SECRET` | output of `openssl rand -hex 32` |
| `DISABLE_IN_PROCESS_CRON` | leave unset for now |

Without the secret, `/internal/run-checks` answers `503` and refuses to run.

### 2. Confirm the endpoint

```bash
curl -i -X POST https://YOUR-SERVICE.onrender.com/internal/run-checks \
  -H "X-Trigger-Secret: THE_SECRET"
```

Expect `200` and `{"ran":8,"failed":[],"ms":...}`. A `401` means the header did
not match; a `503` means the variable is not set on the service.

### 3. Enable the Postgres extensions

Dashboard → Database → Extensions, enable `pg_cron` and `pg_net`. (The
dashboard is the documented path; `create extension` in the SQL editor can trip
over schema placement.)

### 4. Schedule the hourly call

```sql
select cron.schedule(
  'kinezen-nudge-checks',
  '0 * * * *',
  $$
  select net.http_post(
    url     := 'https://YOUR-SERVICE.onrender.com/internal/run-checks',
    headers := jsonb_build_object(
                 'Content-Type',     'application/json',
                 'X-Trigger-Secret', 'THE_SECRET'
               ),
    timeout_milliseconds := 120000
  );
  $$
);
```

The timeout matters. `net.http_post` defaults to 2000 ms, and a cold start on
Render's free plan takes around 50 seconds — Render holds the request while the
service boots, so the call needs room to wait.

The secret is stored in plain text in `cron.job.command`, readable by the
`postgres` role. To keep it out of there, put it in Vault (already enabled on
this project) and read it back in the command:

```sql
select vault.create_secret('THE_SECRET', 'kinezen_trigger_secret');
```

```sql
'X-Trigger-Secret', (select decrypted_secret
                       from vault.decrypted_secrets
                      where name = 'kinezen_trigger_secret')
```

### 5. Turn off the in-process timer

Once step 6 shows successful runs, set `DISABLE_IN_PROCESS_CRON=true` on Render.
The service logs `In-process cron disabled; expecting POST /internal/run-checks`
on boot when this is active.

## Verifying

**`cron.job_run_details` is not enough.** `net.http_post` only queues the
request and returns an id; the HTTP outcome never reaches the caller. A cron run
is therefore reported as `succeeded` whenever the SQL statement ran, even if the
request timed out or came back `401`.

```sql
-- Did the schedule fire? (says nothing about the HTTP result)
select runid, status, return_message, start_time
  from cron.job_run_details
 where jobid = (select jobid from cron.job where jobname = 'kinezen-nudge-checks')
 order by start_time desc
 limit 5;
```

```sql
-- Did the request actually succeed? This is the one that matters.
select id, status_code, timed_out, error_msg, left(content, 200) as content, created
  from net._http_response
 order by created desc
 limit 5;
```

A healthy row has `status_code = 200`, `timed_out = false`, `error_msg` null, and
`content` holding `{"ran":8,...}`. Responses are kept for six hours only, so
check soon after a run.

Expect the occasional `timed_out` row on the first call after a long idle
period: Render may take longer than the timeout to wake, while still receiving
and serving the request. Persistent timeouts with no nudges arriving are the
real signal.

## Trade-offs of the hourly schedule

A user whose `notification_prefs.workout_reminder_time` is 21:30 is nudged at 22:00. `0,30 * * * *`
halves that lag at roughly double the instance-hours. Nothing in the checks is
time-critical — the friend-activity check already ignores anything older than
six hours.

`checkWeeklySummary` fires on the first run at or after 18:00 IST on a Sunday,
and `users.last_weekly_summary_date` stops a second send that day. It does not
depend on a run landing inside a particular hour.

## Changing or removing the schedule

```sql
select cron.unschedule('kinezen-nudge-checks');
```

Re-running `cron.schedule` with the same job name replaces the existing job.
