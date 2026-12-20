import cron from 'node-cron';
import { supabase } from './supabase.js';
import { sendPushNotification } from './firebase.js';
import * as copy from './notificationCopy.js';
import { TYPES, withDefaults, deliveryFor, reminderDue } from './notificationRules.js';

function nowTimeString() {
  const now = new Date();
  return now.toLocaleTimeString('en-GB', { timeZone: 'Asia/Kolkata', hour12: false });
}

// Formats a Date's *wall-clock* fields as YYYY-MM-DD. Used instead of
// toISOString() on IST dates, which would shift them back by the server's
// UTC offset and silently give the wrong day.
function formatDateFields(d) {
  const month = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${d.getFullYear()}-${month}-${day}`;
}

function todayDateString() {
  // The app's days are IST days: the client writes workouts.date and
  // diet_logs.date from the user's IST device clock, so the server has to
  // ask the same question in IST. Before 04:00 IST the day still counts as
  // yesterday, so a late-night session lands on the day it belongs to.
  const ist = nowInIST();
  if (ist.getHours() < 4) {
    ist.setDate(ist.getDate() - 1);
  }
  return formatDateFields(ist);
}

function nowInIST() {
  return new Date(new Date().toLocaleString('en-US', { timeZone: 'Asia/Kolkata' }));
}

async function sendAndCleanup(fcmToken, message) {
  const result = await sendPushNotification(fcmToken, message);
  if (result.staleToken) {
    await supabase.from('device_tokens').delete().eq('fcm_token', result.staleToken);
    console.log(`[cleanup] Removed stale token ${result.staleToken.slice(0, 12)}...`);
  }
  return result.success;
}

async function createNotification(userId, type, title, body, referenceType = null, referenceId = null) {
  const { data, error } = await supabase.from('notifications').insert({
    user_id: userId, type, title, body,
    reference_type: referenceType, reference_id: referenceId,
  }).select('id').single();
  if (error) console.error(`[notification] Failed to save for ${userId}:`, error.message);
  // The push carries the row's id, so tapping it marks the inbox entry read.
  return data?.id ?? null;
}

// Settings are read once per run; a user without a row gets the defaults.
let prefsCache = null;

async function loadAllPrefs() {
  const { data, error } = await supabase.from('notification_prefs').select('*');
  if (error) {
    // Fail open to the defaults rather than going silent: the table may not
    // exist yet if the backend is deployed before migration 0008 runs.
    console.error('[prefs] Failed to load notification_prefs, using defaults:', error.message);
    return new Map();
  }
  return new Map((data || []).map(row => [row.user_id, row]));
}

async function prefsFor(userId) {
  if (!prefsCache) prefsCache = await loadAllPrefs();
  return withDefaults(prefsCache.get(userId));
}

/**
 * Saves the inbox row and pushes, according to the type's setting and the
 * user's quiet hours. Returns what happened: 'skip', 'inbox' or 'push'.
 * options: { referenceType, referenceId, tag }
 */
async function notifyUser(userId, type, { title, body }, options = {}) {
  const { referenceType = null, referenceId = null, tag = null } = options;
  const prefs = await prefsFor(userId);
  const delivery = deliveryFor(type, prefs, nowTimeString());
  if (delivery === 'skip') return delivery;

  const notificationId = await createNotification(userId, type, title, body, referenceType, referenceId);
  if (delivery !== 'push') return delivery;

  const { data: tokens } = await supabase.from('device_tokens').select('fcm_token').eq('user_id', userId);
  if (!tokens || tokens.length === 0) return delivery;
  const rule = TYPES[type] ?? {};
  const message = {
    title, body, type,
    channel: rule.channel, route: rule.route, tag,
    referenceType, referenceId, notificationId,
  };
  for (const { fcm_token } of tokens) {
    await sendAndCleanup(fcm_token, message);
  }
  return delivery;
}

// Every user who shares at least one group with userId (excluding userId),
// mapped to the name of one group they share, for "· Morning Crew".
async function getSharedGroupMembers(userId) {
  const { data: myGroups } = await supabase.from('group_members').select('group_id, groups(name)').eq('user_id', userId);
  const groupNames = new Map((myGroups || []).map(g => [g.group_id, g.groups?.name ?? null]));
  if (groupNames.size === 0) return new Map();
  const { data: members } = await supabase.from('group_members').select('user_id, group_id').in('group_id', [...groupNames.keys()]);
  const shared = new Map();
  for (const m of members || []) {
    if (m.user_id === userId || shared.has(m.user_id)) continue;
    shared.set(m.user_id, groupNames.get(m.group_id));
  }
  return shared;
}

// The streak today would continue: the current one if the last workout was
// yesterday or today, otherwise nothing is at stake.
async function streakAtStake(userId, today) {
  const { data } = await supabase.from('streaks').select('current_streak, last_logged_date').eq('user_id', userId).limit(1);
  const s = data?.[0];
  if (!s?.last_logged_date) return 0;
  const yesterday = new Date(`${today}T00:00:00Z`);
  yesterday.setUTCDate(yesterday.getUTCDate() - 1);
  const yesterdayStr = yesterday.toISOString().slice(0, 10);
  return s.last_logged_date === yesterdayStr || s.last_logged_date === today ? s.current_streak : 0;
}

// Shared by the workout and meal reminders: once a day, after each user's own
// reminder time, if they haven't logged.
async function sendReminders({ prefKey, timeKey, loggedTable, nudgeType, notificationType, makeCopy, label }) {
  const currentTime = nowTimeString();
  const today = todayDateString();

  const { data: users, error } = await supabase.from('users').select('id, name');
  if (error) {
    console.error(`[${label}] Failed to fetch users:`, error.message);
    return;
  }

  for (const user of users || []) {
    const prefs = await prefsFor(user.id);
    if (!prefs[prefKey] || !reminderDue(prefs[timeKey], currentTime)) continue;

    const { data: loggedToday } = await supabase
      .from(loggedTable).select('id').eq('user_id', user.id).eq('date', today).limit(1);
    if (loggedToday && loggedToday.length > 0) continue;

    const { data: alreadyNudged } = await supabase
      .from('nudges').select('id').eq('to_user_id', user.id).eq('type', nudgeType)
      .gte('created_at', `${today}T00:00:00Z`).limit(1);
    if (alreadyNudged && alreadyNudged.length > 0) continue;

    const text = await makeCopy(user, today);
    await notifyUser(user.id, notificationType, text);
    await supabase.from('nudges').insert({ to_user_id: user.id, message: text.body, type: nudgeType });
    console.log(`[${label}] Reminded ${user.name}`);
  }
}

async function checkAndSendNudges() {
  await sendReminders({
    prefKey: 'workout_reminder', timeKey: 'workout_reminder_time',
    // logged_workouts leaves out day cards with no sets, which aren't a workout.
    loggedTable: 'logged_workouts',
    nudgeType: 'missed_workout', notificationType: 'missed_workout',
    makeCopy: async (user, today) => copy.missedWorkout(await streakAtStake(user.id, today)),
    label: 'workout reminder',
  });
}

async function checkMissedDietLog() {
  await sendReminders({
    prefKey: 'meal_reminder', timeKey: 'meal_reminder_time',
    loggedTable: 'diet_logs',
    nudgeType: 'missed_diet', notificationType: 'missed_diet_log',
    makeCopy: async () => copy.missedDiet(),
    label: 'meal reminder',
  });
}

async function checkStreakEvents() {
  const { data: streaks, error } = await supabase
    .from('streaks').select('user_id, current_streak, longest_streak, last_notified_streak');

  if (error) {
    console.error('[streak check] Failed to fetch streaks:', error.message);
    return;
  }

  for (const s of streaks || []) {
    if (s.current_streak === s.last_notified_streak) continue;

    const { data: userRows } = await supabase.from('users').select('id, name, feed_visible').eq('id', s.user_id).limit(1);
    const user = userRows?.[0];
    if (!user) continue;

    if (s.current_streak === 1 && s.last_notified_streak > 1) {
      await notifyUser(user.id, 'streak_restarted', copy.streakRestarted(s.longest_streak),
        { referenceType: 'streak', referenceId: user.id });
    } else if (copy.STREAK_MILESTONES.has(s.current_streak)) {
      console.log(`[streak check] ${user.name} reached ${s.current_streak} days`);
      await notifyUser(user.id, 'streak_milestone', copy.streakMilestone(s.current_streak),
        { referenceType: 'streak', referenceId: user.id });

      // Only milestones go to friends; restarts stay private.
      if (user.feed_visible !== false) {
        const shared = await getSharedGroupMembers(user.id);
        for (const friendId of shared.keys()) {
          await notifyUser(friendId, 'friend_streak_milestone', copy.friendStreakMilestone(user.name, s.current_streak),
            { referenceType: 'streak', referenceId: user.id });
        }
      }
    }

    await supabase.from('streaks').update({ last_notified_streak: s.current_streak }).eq('user_id', s.user_id);
  }
}

// Scans unprocessed sets for a new personal best. Notifies the lifter, and,
// if their feed is visible, everyone they share a group with.
async function checkNewPRs() {
  const { data: pendingSets, error } = await supabase
    .from('workout_sets')
    .select('id, workout_id, exercise_id, weight, reps')
    .eq('pr_notified', false)
    .limit(100);

  if (error) {
    console.error('[pr check] Failed to fetch pending sets:', error.message);
    return;
  }
  if (!pendingSets || pendingSets.length === 0) return;

  for (const set of pendingSets) {
    const { data: workoutRows } = await supabase
      .from('workouts').select('user_id').eq('id', set.workout_id).limit(1);
    const userId = workoutRows?.[0]?.user_id;

    if (!userId || !set.weight || set.weight <= 0) {
      await supabase.from('workout_sets').update({ pr_notified: true }).eq('id', set.id);
      continue;
    }

    const { data: priorMax } = await supabase.rpc('get_user_max_weight', {
      p_user_id: userId, p_exercise_id: set.exercise_id, p_exclude_set_id: set.id,
    });

    // The very first set of an exercise has nothing to beat, so it's not a
    // record worth a notification ("2.5 kg over your old best" needs one).
    if (priorMax && priorMax > 0 && set.weight > priorMax) {
      const { data: exerciseRows } = await supabase.from('exercises').select('name').eq('id', set.exercise_id).limit(1);
      const exerciseName = exerciseRows?.[0]?.name ?? 'an exercise';

      const { data: userRows } = await supabase.from('users').select('name, feed_visible').eq('id', userId).limit(1);
      const actor = userRows?.[0];

      await notifyUser(userId, 'new_pr', copy.newPr(exerciseName, set.weight, priorMax),
        { referenceType: 'workout_sets', referenceId: set.id });
      console.log(`[pr check] New PR for ${actor?.name ?? userId}: ${exerciseName} ${set.weight}kg`);

      if (actor?.feed_visible !== false) {
        const shared = await getSharedGroupMembers(userId);
        for (const friendId of shared.keys()) {
          await notifyUser(friendId, 'friend_pr', copy.friendPr(actor?.name ?? 'Someone', exerciseName, set.weight),
            { referenceType: 'workout_sets', referenceId: set.id });
        }
      }
    }

    await supabase.from('workout_sets').update({ pr_notified: true }).eq('id', set.id);
  }
}

// Group-scoped: only notifies users who share a group with the person who logged.
async function checkFriendActivity() {
  const { data: unnotified, error } = await supabase
    .from('activity_feed')
    .select('id, user_id, activity_type, reference_id')
    .eq('friends_notified', false)
    .limit(50);

  if (error) {
    console.error('[friend activity] Failed to fetch activity_feed:', error.message);
    return;
  }
  if (!unnotified || unnotified.length === 0) return;

  for (const item of unnotified) {
    const { data: actorRows } = await supabase.from('users').select('id, name, feed_visible_workouts, feed_visible_diet, feed_visible_cardio').eq('id', item.user_id).limit(1);
    const actor = actorRows?.[0];

    const visibleForThisType = item.activity_type === 'workout'
      ? actor?.feed_visible_workouts !== false
      : item.activity_type === 'diet'
        ? actor?.feed_visible_diet !== false
        : item.activity_type === 'cardio'
          ? actor?.feed_visible_cardio !== false
          : false; // unknown types never notify

    if (!actor || !visibleForThisType) {
      await supabase.from('activity_feed').update({ friends_notified: true }).eq('id', item.id);
      continue;
    }

    const shared = await getSharedGroupMembers(actor.id);
    if (shared.size === 0) {
      await supabase.from('activity_feed').update({ friends_notified: true }).eq('id', item.id);
      continue;
    }

    let what = null;
    let exerciseCount = 0;
    if (item.activity_type === 'workout') {
      const { data: w } = await supabase.from('workouts').select('title').eq('id', item.reference_id).limit(1);
      what = w?.[0]?.title ?? 'a workout';
      const { data: sets } = await supabase.from('workout_sets').select('exercise_id').eq('workout_id', item.reference_id);
      exerciseCount = new Set((sets || []).map(x => x.exercise_id)).size;
    } else if (item.activity_type === 'diet') {
      const { data: d } = await supabase.from('diet_logs').select('meal_label').eq('id', item.reference_id).limit(1);
      what = d?.[0]?.meal_label ?? 'food';
    } else if (item.activity_type === 'cardio') {
      const { data: c } = await supabase.from('cardio_sessions').select('title, activity_type').eq('id', item.reference_id).limit(1);
      what = c?.[0]?.title ?? c?.[0]?.activity_type ?? 'cardio';
    }

    for (const [friendId, groupName] of shared) {
      const text = copy.friendActivity(actor.name, item.activity_type, what, { exerciseCount, groupName });
      // The app folds these into one "N friends logged today" group.
      await notifyUser(friendId, 'friend_activity', text,
        { referenceType: item.activity_type, referenceId: item.reference_id, tag: `friend-${item.id}` });
    }

    await supabase.from('activity_feed').update({ friends_notified: true }).eq('id', item.id);
  }
}

// Tells a group's creator when someone joins with the invite code, and puts a
// confirmation in the joiner's inbox (no push: they just did it themselves).
// Skips the creator's own auto-add at group creation.
async function checkGroupJoins() {
  const { data: pending, error } = await supabase
    .from('group_members')
    .select('group_id, user_id')
    .eq('join_notified', false)
    .limit(100);

  if (error) {
    console.error('[group joins] Failed to fetch pending joins:', error.message);
    return;
  }
  if (!pending || pending.length === 0) return;

  for (const membership of pending) {
    const { data: groupRows } = await supabase.from('groups').select('id, name, created_by').eq('id', membership.group_id).limit(1);
    const group = groupRows?.[0];

    if (!group || membership.user_id === group.created_by) {
      await supabase.from('group_members').update({ join_notified: true })
        .eq('group_id', membership.group_id).eq('user_id', membership.user_id);
      continue;
    }

    const { data: joinerRows } = await supabase.from('users').select('name').eq('id', membership.user_id).limit(1);
    const joinerName = joinerRows?.[0]?.name ?? 'Someone';
    const { count } = await supabase.from('group_members')
      .select('user_id', { count: 'exact', head: true }).eq('group_id', group.id);

    await notifyUser(membership.user_id, 'added_to_group', copy.addedToGroup(group.name),
      { referenceType: 'group', referenceId: group.id });
    await notifyUser(group.created_by, 'group_member_joined', copy.groupMemberJoined(joinerName, group.name, count ?? 0),
      { referenceType: 'group', referenceId: group.id });
    console.log(`[group joins] ${joinerName} joined ${group.name}`);

    await supabase.from('group_members').update({ join_notified: true })
      .eq('group_id', membership.group_id).eq('user_id', membership.user_id);
  }
}

// Detects rank changes on each group's weekly leaderboard since the last check.
async function checkLeaderboardChanges() {
  const { data: groups, error } = await supabase.from('groups').select('id, name');
  if (error) {
    console.error('[leaderboard check] Failed to fetch groups:', error.message);
    return;
  }

  for (const group of groups || []) {
    const { data: entries, error: lbError } = await supabase.rpc('get_group_leaderboard_internal', { p_group_id: group.id });
    if (lbError) {
      console.error(`[leaderboard check] Failed for group ${group.name}:`, lbError.message);
      continue;
    }
    if (!entries) continue;

    for (let i = 0; i < entries.length; i++) {
      const entry = entries[i];
      const currentRank = i + 1;

      const { data: stateRows } = await supabase
        .from('leaderboard_rank_state').select('last_rank')
        .eq('group_id', group.id).eq('user_id', entry.user_id).limit(1);

      const previousRank = stateRows?.[0]?.last_rank;

      if (previousRank === undefined) {
        // First time seeing this member: record a baseline, don't notify.
        await supabase.from('leaderboard_rank_state').insert({
          group_id: group.id, user_id: entry.user_id, last_rank: currentRank,
        });
        continue;
      }

      // One notification per group at a time: a newer rank change replaces the last.
      const options = { referenceType: 'group', referenceId: group.id, tag: `leaderboard-${group.id}` };
      const ahead = entries[i - 1]?.name ?? null;
      if (currentRank < previousRank) {
        const text = currentRank === 1
          ? copy.leaderboardNumberOne(group.name, Number(entry.workouts_this_week ?? 0))
          : copy.leaderboardRankUp(group.name, currentRank, ahead);
        await notifyUser(entry.user_id, currentRank === 1 ? 'leaderboard_number_one' : 'leaderboard_rank_up', text, options);
      } else if (currentRank > previousRank) {
        await notifyUser(entry.user_id, 'leaderboard_overtaken', copy.leaderboardOvertaken(group.name, currentRank, ahead), options);
      }

      if (currentRank !== previousRank) {
        await supabase.from('leaderboard_rank_state')
          .update({ last_rank: currentRank, updated_at: new Date().toISOString() })
          .eq('group_id', group.id).eq('user_id', entry.user_id);
      }
    }
  }
}

async function checkWeeklySummary() {
  const ist = nowInIST();
  const isSunday = ist.getDay() === 0;
  // Any run from 18:00 IST onwards, not only one landing inside the 18th
  // hour: the trigger can be late, and last_weekly_summary_date below
  // already stops a second send on the same day.
  const isEveningWindow = ist.getHours() >= 18;
  if (!isSunday || !isEveningWindow) return;

  const todayStr = todayDateString();
  const weekAgo = new Date(ist);
  weekAgo.setDate(weekAgo.getDate() - 7);
  const weekAgoStr = formatDateFields(weekAgo);
  const twoWeeksAgo = new Date(ist);
  twoWeeksAgo.setDate(twoWeeksAgo.getDate() - 14);
  const twoWeeksAgoStr = formatDateFields(twoWeeksAgo);

  const { data: users, error } = await supabase.from('users').select('id, name, last_weekly_summary_date');
  if (error) {
    console.error('[weekly summary] Failed to fetch users:', error.message);
    return;
  }

  for (const user of users || []) {
    if (user.last_weekly_summary_date === todayStr) continue;

    // logged_workouts leaves out day cards with no sets.
    const { data: recent } = await supabase
      .from('logged_workouts').select('date').eq('user_id', user.id).gt('date', twoWeeksAgoStr).lte('date', todayStr);
    const count = (recent || []).filter(w => w.date > weekAgoStr).length;
    const previousCount = (recent || []).length - count;
    const streak = await streakAtStake(user.id, todayStr);

    const text = copy.weeklySummary(count, previousCount, streak);
    console.log(`[weekly summary] ${user.name}: ${text.title}`);
    await notifyUser(user.id, 'weekly_summary', text);

    await supabase.from('users').update({ last_weekly_summary_date: todayStr }).eq('id', user.id);
  }
}

const CHECKS = [
  ['nudges', checkAndSendNudges],
  ['diet', checkMissedDietLog],
  ['streaks', checkStreakEvents],
  ['prs', checkNewPRs],
  ['friend activity', checkFriendActivity],
  ['group joins', checkGroupJoins],
  ['leaderboard', checkLeaderboardChanges],
  ['weekly summary', checkWeeklySummary],
];

let runInFlight = false;

// One pass over every check. Each check is isolated, so one failing call to
// Supabase or FCM no longer skips the checks behind it. Safe to call more
// often than needed: every check guards against re-notifying.
export async function runAllChecks() {
  if (runInFlight) {
    console.log('[checks] Previous run still in flight, skipping this one');
    return { skipped: true };
  }
  runInFlight = true;
  prefsCache = null; // settings may have changed since the last run
  const startedAt = Date.now();
  const failed = [];
  try {
    for (const [name, check] of CHECKS) {
      try {
        await check();
      } catch (err) {
        failed.push(name);
        console.error(`[${name}] Check failed:`, err.message);
      }
    }
  } finally {
    runInFlight = false;
  }
  return { ran: CHECKS.length, failed, ms: Date.now() - startedAt };
}

export function startNudgeScheduler() {
  // On a sleeping host (Render's free plan spins the service down after 15
  // idle minutes) this timer does not fire, so there the checks are driven
  // by POST /internal/run-checks and this is turned off.
  if (process.env.DISABLE_IN_PROCESS_CRON === 'true') {
    console.log('In-process cron disabled; expecting POST /internal/run-checks');
    return;
  }
  cron.schedule('*/15 * * * *', () => {
    runAllChecks();
  });
  console.log('Nudge scheduler started (checks every 15 minutes)');
}
