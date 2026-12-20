// Run with: npm test  (node's built-in test runner, no extra packages)
import { test } from 'node:test';
import assert from 'node:assert/strict';
import * as copy from '../src/notificationCopy.js';
import { DEFAULT_PREFS, TYPES, withDefaults, inQuietHours, deliveryFor, reminderDue } from '../src/notificationRules.js';

test('missed workout mentions the streak only when there is one to lose', () => {
  assert.equal(copy.missedWorkout(15).title, 'Your 15-day streak is on the line');
  assert.equal(copy.missedWorkout(1).title, 'No workout yet today');
  assert.equal(copy.missedWorkout(0).body, 'Still time for a session. Even 20 minutes counts.');
});

test('PR copy shows the gain over the old best', () => {
  assert.deepEqual(copy.newPr('Bench press', 80, 77.5), { title: 'New PR: Bench press', body: '80 kg, 2.5 kg over your old best.' });
  assert.equal(copy.friendPr('Aarav', 'Deadlift', 140).body, 'Deadlift, 140 kg');
});

test('streak copy', () => {
  assert.deepEqual(copy.streakMilestone(30), { title: '30-day streak', body: 'A whole month. This is a habit now.' });
  assert.equal(copy.streakRestarted(21).body, 'Your best is 21 days. Today starts the next run.');
  assert.equal(copy.friendStreakMilestone('Aarav', 7).title, 'Aarav is on a 7-day streak');
  assert.ok(copy.STREAK_MILESTONES.has(365) && !copy.STREAK_MILESTONES.has(8));
});

test('weekly summary compares with the week before', () => {
  assert.deepEqual(copy.weeklySummary(4, 3, 15), { title: 'Your week: 4 workouts', body: 'Up from 3 the week before. Streak: 15 days.' });
  assert.equal(copy.weeklySummary(1, 1, 0).body, 'Same as the week before.');
  assert.equal(copy.weeklySummary(1, 2, 0).title, 'Your week: 1 workout');
  assert.equal(copy.weeklySummary(0, 2, 0).title, 'Your week: no workouts');
});

test('friend activity', () => {
  assert.deepEqual(copy.friendActivity('Meera', 'workout', 'Leg day', { exerciseCount: 6, groupName: 'Morning Crew' }),
    { title: 'Meera logged Leg day', body: '6 exercises · Morning Crew' });
  assert.equal(copy.friendActivity('Meera', 'diet', 'Lunch', { groupName: 'Morning Crew' }).title, 'Meera logged lunch');
  assert.equal(copy.friendActivity('Rohan', 'cardio', 'Evening run').title, 'Rohan logged Evening run');
});

test('leaderboard and group copy', () => {
  assert.equal(copy.leaderboardNumberOne('Morning Crew', 5).body, 'Top of the week with 5 workouts. Hold it till Sunday.');
  assert.equal(copy.leaderboardRankUp('Morning Crew', 2, 'Aarav').body, 'Just behind Aarav this week.');
  assert.deepEqual(copy.leaderboardOvertaken('Morning Crew', 3, 'Aarav'), { title: 'Aarav passed you', body: "You're #3 in Morning Crew this week." });
  assert.equal(copy.groupMemberJoined('Rohan', 'Morning Crew', 5).body, 'Your group has 5 members now.');
  assert.equal(copy.addedToGroup('Morning Crew').title, "You're in Morning Crew");
});

test('no notification uses emoji or the bare app name as its title', () => {
  const all = [copy.missedWorkout(3), copy.missedDiet(), copy.streakMilestone(7), copy.weeklySummary(2, 1, 3)];
  for (const { title, body } of all) {
    assert.notEqual(title, 'KineZen');
    assert.doesNotMatch(title + body, /\p{Extended_Pictographic}/u);
  }
});

test('quiet hours wrap past midnight', () => {
  const p = withDefaults(null); // 22:30 to 07:00
  assert.equal(inQuietHours(p, '23:00:00'), true);
  assert.equal(inQuietHours(p, '02:15:00'), true);
  assert.equal(inQuietHours(p, '07:00:00'), false);
  assert.equal(inQuietHours(p, '22:29:59'), false);
  assert.equal(inQuietHours({ ...p, quiet_hours: false }, '23:00'), false);
  assert.equal(inQuietHours({ ...p, quiet_start: '13:00', quiet_end: '15:00' }, '14:00'), true);
});

test('delivery: off means nothing, quiet hours mean inbox only, joining a group never pushes', () => {
  const p = withDefaults({ leaderboard: false });
  assert.equal(deliveryFor('leaderboard_rank_up', p, '12:00'), 'skip');
  assert.equal(deliveryFor('new_pr', p, '12:00'), 'push');
  assert.equal(deliveryFor('new_pr', p, '23:30'), 'inbox');
  assert.equal(deliveryFor('added_to_group', p, '12:00'), 'inbox');
});

test('every type has a channel the app creates and a screen to open', () => {
  const channels = new Set(['reminders', 'progress', 'friends', 'leaderboard']);
  for (const [type, rule] of Object.entries(TYPES)) {
    assert.ok(channels.has(rule.channel), `${type} channel`);
    assert.ok(rule.route, `${type} route`);
    if (rule.pref) assert.ok(rule.pref in DEFAULT_PREFS, `${type} pref`);
  }
});

test('reminders are due from their own time', () => {
  assert.equal(reminderDue('20:00:00', '19:59:00'), false);
  assert.equal(reminderDue('20:00:00', '20:00:00'), true);
  assert.equal(reminderDue('21:00', '20:30:00'), false);
});

test('missing settings fall back to the defaults', () => {
  const p = withDefaults({ meal_reminder_time: '20:30:00', streaks: null });
  assert.equal(p.meal_reminder_time, '20:30:00');
  assert.equal(p.streaks, true);
  assert.equal(p.workout_reminder_time, '20:00:00');
});
