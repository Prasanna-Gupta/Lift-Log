import { timingSafeEqual } from 'crypto';
import { runAllChecks } from '../nudgeScheduler.js';

function secretMatches(provided, expected) {
  const a = Buffer.from(String(provided));
  const b = Buffer.from(expected);
  // timingSafeEqual throws on a length mismatch, so compare lengths first.
  // The length of the secret is not worth hiding; its contents are.
  if (a.length !== b.length) return false;
  return timingSafeEqual(a, b);
}

export default async function internalRoutes(fastify) {
  // Runs one pass of the nudge checks on demand. Needed because a host that
  // sleeps when idle cannot be relied on to fire an in-process timer: an
  // outside scheduler calls this instead, which also wakes the service.
  fastify.post('/internal/run-checks', async (request, reply) => {
    const expected = process.env.INTERNAL_TRIGGER_SECRET;
    if (!expected) {
      return reply.code(503).send({ error: 'INTERNAL_TRIGGER_SECRET is not configured' });
    }

    const provided = request.headers['x-trigger-secret'];
    if (!provided || !secretMatches(provided, expected)) {
      request.log.warn('Rejected /internal/run-checks: bad or missing secret');
      return reply.code(401).send({ error: 'unauthorized' });
    }

    const result = await runAllChecks();
    return reply.send(result);
  });
}
