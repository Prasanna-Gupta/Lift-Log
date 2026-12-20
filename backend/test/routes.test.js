import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync, readdirSync } from 'node:fs';

// The server holds the service-role key, which bypasses row-level security,
// so any route that reads or writes user data by id is open to the internet.
// The early /workouts, /diet-logs, /feed, /streaks, /nudges and
// /devices/register routes were exactly that. The app talks to Supabase
// directly; this server only proxies the food API and runs the checks.
test('only the food proxy and the internal trigger are served', () => {
  const index = readFileSync(new URL('../src/index.js', import.meta.url), 'utf8');
  const registered = [...index.matchAll(/fastify\.register\((\w+)\)/g)].map((m) => m[1]).sort();
  assert.deepEqual(registered, ['foodRoutes', 'internalRoutes']);
  const files = readdirSync(new URL('../src/routes/', import.meta.url)).sort();
  assert.deepEqual(files, ['food.js', 'internal.js']);
});
