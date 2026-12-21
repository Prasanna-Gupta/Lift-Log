-- 0010: drop users.nudge_enabled and users.nudge_cutoff_time.
--
-- 0008 copied both into notification_prefs (workout_reminder and
-- workout_reminder_time), and since then neither the backend nor the app reads
-- them: the app's UserProfileRow stopped mapping them in the audit fixes. They
-- were kept only for app builds older than the notifications release, and no
-- such build is in use any more.

alter table public.users
  drop column if exists nudge_enabled,
  drop column if exists nudge_cutoff_time;
