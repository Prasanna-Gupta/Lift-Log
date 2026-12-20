// What every notification says, kept apart from the checks that decide when to
// send one, so the wording can be tested without Supabase or Firebase.
// Approved design: the "Notifications" row of the KineZen design canvas.
// No emoji; the title says what happened.

/** 80 -> "80", 82.5 -> "82.5", 82.25 -> "82.25" */
export function kg(n) {
  return String(Math.round(Number(n) * 100) / 100);
}

const MILESTONE_LINES = {
  7: 'A full week without missing a day.',
  14: 'Two weeks without missing a day.',
  30: 'A whole month. This is a habit now.',
  50: 'Fifty days in a row.',
  100: 'Triple digits. 100 days in a row.',
  200: '200 days in a row.',
  365: 'A full year, every single day.',
};

export const STREAK_MILESTONES = new Set(Object.keys(MILESTONE_LINES).map(Number));

export function milestoneLine(days) {
  return MILESTONE_LINES[days] ?? `${days} days in a row.`;
}

/** streak: the run that today would continue (0 or 1 means nothing at stake). */
export function missedWorkout(streak) {
  if (streak >= 2) {
    return {
      title: `Your ${streak}-day streak is on the line`,
      body: 'No workout logged yet. Log one before 4 AM to keep it.',
    };
  }
  return { title: 'No workout yet today', body: 'Still time for a session. Even 20 minutes counts.' };
}

export function missedDiet() {
  return { title: 'Meals not logged yet', body: "Add today's food so your calories and protein stay on track." };
}

export function streakMilestone(days) {
  return { title: `${days}-day streak`, body: milestoneLine(days) };
}

export function streakRestarted(longest) {
  return {
    title: 'Day 1, again',
    body: longest > 1 ? `Your best is ${longest} days. Today starts the next run.` : 'Today starts the next run.',
  };
}

export function newPr(exercise, weight, previousBest) {
  return { title: `New PR: ${exercise}`, body: `${kg(weight)} kg, ${kg(weight - previousBest)} kg over your old best.` };
}

export function weeklySummary(count, previousCount, streak) {
  if (count === 0) {
    return { title: 'Your week: no workouts', body: 'New week tomorrow. One session gets you going.' };
  }
  const title = `Your week: ${count} workout${count === 1 ? '' : 's'}`;
  let compare;
  if (count > previousCount) compare = `Up from ${previousCount} the week before.`;
  else if (count < previousCount) compare = `Down from ${previousCount} the week before.`;
  else compare = 'Same as the week before.';
  const streakPart = streak >= 2 ? ` Streak: ${streak} days.` : '';
  return { title, body: compare + streakPart };
}

/** kind: 'workout' | 'diet' | 'cardio'. what: workout title, meal label or cardio title. */
export function friendActivity(name, kind, what, { exerciseCount = 0, groupName = null } = {}) {
  const label = kind === 'diet' ? String(what || 'food').toLowerCase() : (what || (kind === 'cardio' ? 'cardio' : 'a workout'));
  const title = `${name} logged ${label}`;
  const parts = [];
  if (kind === 'workout' && exerciseCount > 0) parts.push(`${exerciseCount} exercise${exerciseCount === 1 ? '' : 's'}`);
  if (groupName) parts.push(groupName);
  return { title, body: parts.join(' · ') || 'Tap to see it in your feed.' };
}

export function friendPr(name, exercise, weight) {
  return { title: `${name} hit a PR`, body: `${exercise}, ${kg(weight)} kg` };
}

export function friendStreakMilestone(name, days) {
  return { title: `${name} is on a ${days}-day streak`, body: milestoneLine(days) };
}

export function groupMemberJoined(name, groupName, memberCount) {
  return { title: `${name} joined ${groupName}`, body: `Your group has ${memberCount} members now.` };
}

export function addedToGroup(groupName) {
  return { title: `You're in ${groupName}`, body: 'Your workouts now show in the group feed and leaderboard.' };
}

export function leaderboardNumberOne(groupName, workouts) {
  return {
    title: `You're #1 in ${groupName}`,
    body: `Top of the week with ${workouts} workout${workouts === 1 ? '' : 's'}. Hold it till Sunday.`,
  };
}

export function leaderboardRankUp(groupName, rank, aheadName) {
  return {
    title: `Up to #${rank} in ${groupName}`,
    body: aheadName ? `Just behind ${aheadName} this week.` : 'Keep going this week.',
  };
}

export function leaderboardOvertaken(groupName, rank, passerName) {
  return {
    title: passerName ? `${passerName} passed you` : `Down to #${rank} in ${groupName}`,
    body: `You're #${rank} in ${groupName} this week.`,
  };
}
