// Protects the USDA proxy. The USDA key allows about 1,000 requests an hour,
// and the routes need no login (food search works before sign-in finishes),
// so without limits anyone could use the quota up and break food search for
// every user. Pure and in-memory: one Render instance, nothing to share.

import { isIP } from 'node:net';

/**
 * The address the per-client limit counts by. Render's traffic comes through
 * Cloudflare, which sets CF-Connecting-IP to the caller's address itself.
 * X-Forwarded-For is never read: callers can put anything in it. Without a
 * valid CF-Connecting-IP this is the proxy's address, so those callers share
 * one limit rather than escape it.
 */
export function clientAddress(request) {
  const header = request.headers['cf-connecting-ip'];
  return isIP(header ?? '') ? header : request.socket.remoteAddress;
}

/** Fixed-window counter per key. check(key) is true while the key is under [limit] in the current window. */
export function createRateLimiter({ limit, windowMs, now = () => Date.now() }) {
  const windows = new Map();
  return {
    check(key) {
      const t = now();
      let w = windows.get(key);
      if (!w || t - w.start >= windowMs) {
        w = { start: t, count: 0 };
        windows.set(key, w);
      }
      if (w.count >= limit) return false;
      w.count += 1;
      // Old windows are dropped as the map grows, so it can't grow without bound.
      if (windows.size > 10_000) {
        for (const [k, v] of windows) if (t - v.start >= windowMs) windows.delete(k);
      }
      return true;
    },
    /** Seconds until [key]'s window resets, for Retry-After. */
    retryAfter(key) {
      const w = windows.get(key);
      if (!w) return 0;
      return Math.max(1, Math.ceil((w.start + windowMs - now()) / 1000));
    },
  };
}

/** Small LRU cache with expiry. Food data barely changes, so repeat searches skip USDA. */
export function createCache({ max, ttlMs, now = () => Date.now() }) {
  const entries = new Map();
  return {
    get(key) {
      const e = entries.get(key);
      if (!e) return undefined;
      if (now() - e.at >= ttlMs) {
        entries.delete(key);
        return undefined;
      }
      // Re-insert so the Map's order stays least-recently-used first.
      entries.delete(key);
      entries.set(key, e);
      return e.value;
    },
    set(key, value) {
      entries.delete(key);
      entries.set(key, { value, at: now() });
      while (entries.size > max) entries.delete(entries.keys().next().value);
    },
    get size() {
      return entries.size;
    },
  };
}

/** USDA FoodData Central ids are positive integers. Anything else never reaches USDA's URL. */
export function validFdcId(value) {
  return typeof value === 'string' && /^[1-9]\d{0,9}$/.test(value);
}

/** The search text, tidied; null when empty or too long to be a food name. */
export function normaliseQuery(q) {
  if (typeof q !== 'string') return null;
  const tidy = q.trim().replace(/\s+/g, ' ');
  if (tidy.length === 0 || tidy.length > 100) return null;
  return tidy;
}
