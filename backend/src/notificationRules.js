// Which setting, Android channel and screen each notification type belongs to,
// plus quiet hours. Pure, so it can be tested without Supabase.

export const DEFAULT_PREFS = Object.freeze({
  workout_reminder: true,
  workout_reminder_time: '20:00:00',
  meal_reminder: true,
  meal_reminder_time: '21:00:00',
  streaks: true,
  personal_records: true,
  weekly_recap: true,
  friend_activity: true,
  friend_highlights: true,
  group_joins: true,
  leaderboard: true,
  quiet_hours: true,
  quiet_start: '22:30:00',
  quiet_end: '07:00:00',
});

/**
 * pref: the notification_prefs switch that turns the type off (push AND inbox).
 * channel: the Android channel the app creates (reminders, progress, friends, leaderboard).
 * route: the screen a tap opens.
 * pushes: false for inbox-only types.
 */
export const TYPES = Object.freeze({
  missed_workout:          { pref: 'workout_reminder',  channel: 'reminders',   route: 'log_workout' },
  missed_diet_log:         { pref: 'meal_reminder',     channel: 'reminders',   route: 'diet' },
  streak_milestone:        { pref: 'streaks',           channel: 'progress',    route: 'profile' },
  streak_restarted:        { pref: 'streaks',           channel: 'progress',    route: 'log_workout' },
  new_pr:                  { pref: 'personal_records',  channel: 'progress',    route: 'progress' },
  weekly_summary:          { pref: 'weekly_recap',      channel: 'progress',    route: 'progress' },
  friend_activity:         { pref: 'friend_activity',   channel: 'friends',     route: 'feed_detail' },
  friend_pr:               { pref: 'friend_highlights', channel: 'friends',     route: 'home' },
  friend_streak_milestone: { pref: 'friend_highlights', channel: 'friends',     route: 'home' },
  group_member_joined:     { pref: 'group_joins',       channel: 'friends',     route: 'leaderboard' },
  // You just joined it yourself, in the app: inbox only.
  added_to_group:          { pref: null,                channel: 'friends',     route: 'home', pushes: false },
  leaderboard_number_one:  { pref: 'leaderboard',       channel: 'leaderboard', route: 'leaderboard' },
  leaderboard_rank_up:     { pref: 'leaderboard',       channel: 'leaderboard', route: 'leaderboard' },
  leaderboard_overtaken:   { pref: 'leaderboard',       channel: 'leaderboard', route: 'leaderboard' },
});

export function withDefaults(row) {
  const prefs = { ...DEFAULT_PREFS };
  if (row) for (const key of Object.keys(DEFAULT_PREFS)) if (row[key] !== null && row[key] !== undefined) prefs[key] = row[key];
  return prefs;
}

/** "07:00" or "07:00:00" -> minutes since midnight. */
export function toMinutes(time) {
  const [h, m] = String(time).split(':').map(Number);
  return h * 60 + (m || 0);
}

/** True when nowTime (HH:MM[:SS], IST) is inside quiet hours. Handles windows across midnight. */
export function inQuietHours(prefs, nowTime) {
  if (!prefs.quiet_hours) return false;
  const now = toMinutes(nowTime);
  const start = toMinutes(prefs.quiet_start);
  const end = toMinutes(prefs.quiet_end);
  if (start === end) return false;
  return start < end ? now >= start && now < end : now >= start || now < end;
}

/**
 * What to do with a notification of this type for someone with these prefs:
 * 'skip' (type turned off: no push, no inbox row), 'inbox' (saved, no push) or 'push'.
 */
export function deliveryFor(type, prefs, nowTime) {
  const rule = TYPES[type];
  if (!rule) return 'inbox';
  if (rule.pref && prefs[rule.pref] === false) return 'skip';
  if (rule.pushes === false) return 'inbox';
  if (inQuietHours(prefs, nowTime)) return 'inbox';
  return 'push';
}

/** True once nowTime (IST) has reached the reminder time. */
export function reminderDue(reminderTime, nowTime) {
  return toMinutes(nowTime) >= toMinutes(reminderTime);
}
