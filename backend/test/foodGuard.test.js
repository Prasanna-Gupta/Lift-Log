import { test } from 'node:test';
import assert from 'node:assert/strict';
import Fastify from 'fastify';
import { clientAddress, createCache, createRateLimiter, normaliseQuery, validFdcId } from '../src/foodGuard.js';

test('rate limiter allows the limit per window, then resets', () => {
  let t = 0;
  const rl = createRateLimiter({ limit: 2, windowMs: 1000, now: () => t });
  assert.equal(rl.check('a'), true);
  assert.equal(rl.check('a'), true);
  assert.equal(rl.check('a'), false);
  assert.equal(rl.check('b'), true, 'each key has its own budget');
  assert.equal(rl.retryAfter('a'), 1);
  t = 1000;
  assert.equal(rl.check('a'), true);
});

test('cache expires entries and evicts the least recently used', () => {
  let t = 0;
  const c = createCache({ max: 2, ttlMs: 100, now: () => t });
  c.set('x', 1);
  c.set('y', 2);
  assert.equal(c.get('x'), 1); // x is now the most recent
  c.set('z', 3);               // evicts y
  assert.equal(c.get('y'), undefined);
  assert.equal(c.get('x'), 1);
  t = 100;
  assert.equal(c.get('x'), undefined);
});

test('fdcId and query validation', () => {
  assert.equal(validFdcId('171688'), true);
  for (const bad of ['', '0', '-1', '12a', '../search', '12345678901', undefined]) assert.equal(validFdcId(bad), false, String(bad));
  assert.equal(normaliseQuery('  peanut   butter '), 'peanut butter');
  assert.equal(normaliseQuery('   '), null);
  assert.equal(normaliseQuery('x'.repeat(101)), null);
  assert.equal(normaliseQuery(['a']), null);
});

async function app() {
  process.env.USDA_API_KEY = 'test-key';
  // A fresh copy of the routes, so each test starts with empty limits and caches.
  const { default: foodRoutes } = await import(`../src/routes/food.js?fresh=${Math.random()}`);
  const fastify = Fastify();
  fastify.register(foodRoutes);
  return fastify;
}

function stubFetch() {
  const calls = [];
  globalThis.fetch = async (url) => {
    calls.push(String(url));
    return { ok: true, json: async () => ({ foods: [{ fdcId: 1, description: 'Banana', foodNutrients: [] }] }) };
  };
  return calls;
}

test('repeat searches are answered from the cache', async () => {
  const calls = stubFetch();
  const fastify = await app();
  const a = await fastify.inject({ url: '/food/search?q=Banana' });
  const b = await fastify.inject({ url: '/food/search?q=%20banana%20' });
  assert.equal(a.statusCode, 200);
  assert.deepEqual(b.json(), a.json());
  assert.equal(calls.length, 1);
});

test('a bad food id never reaches USDA', async () => {
  const calls = stubFetch();
  const fastify = await app();
  const res = await fastify.inject({ url: '/food/..%2Ffoods%2Flist/portions' });
  assert.equal(res.statusCode, 400);
  assert.equal(calls.length, 0);
});

test('one client is limited to 30 USDA lookups a minute', async () => {
  stubFetch();
  const fastify = await app();
  let last;
  for (let i = 0; i < 31; i++) last = await fastify.inject({ url: `/food/search?q=food${i}` });
  assert.equal(last.statusCode, 429);
  assert.ok(Number(last.headers['retry-after']) >= 1);
});

test('the client address comes from Cloudflare, never from X-Forwarded-For', () => {
  const from = (headers) => clientAddress({ headers, socket: { remoteAddress: '10.0.0.1' } });
  assert.equal(from({ 'cf-connecting-ip': '203.0.113.7' }), '203.0.113.7');
  assert.equal(from({ 'cf-connecting-ip': '203.0.113.7', 'x-forwarded-for': '1.2.3.4, 203.0.113.7' }), '203.0.113.7');
  assert.equal(from({ 'x-forwarded-for': '1.2.3.4' }), '10.0.0.1');
  assert.equal(from({ 'cf-connecting-ip': 'not an address' }), '10.0.0.1');
  assert.equal(from({ 'cf-connecting-ip': '1.2.3.4, 5.6.7.8' }), '10.0.0.1');
});

test('faking X-Forwarded-For does not get a new limit', async () => {
  stubFetch();
  const fastify = await app();
  const search = (i, client) => fastify.inject({
    url: `/food/search?q=spoof${i}`,
    headers: { 'cf-connecting-ip': client, 'x-forwarded-for': `198.51.100.${i}, ${client}` },
  });
  for (let i = 0; i < 30; i++) assert.equal((await search(i, '203.0.113.7')).statusCode, 200);
  assert.equal((await search(30, '203.0.113.7')).statusCode, 429);
  assert.equal((await search(31, '203.0.113.8')).statusCode, 200, 'another phone has its own limit');
});
