import Fastify from 'fastify';
import 'dotenv/config';

import foodRoutes from './routes/food.js';
import internalRoutes from './routes/internal.js';
import { startNudgeScheduler } from './nudgeScheduler.js';

// Render sits in front as a proxy: trustProxy makes request.ip the phone's
// address (from X-Forwarded-For) rather than the proxy's, for rate limiting.
const fastify = Fastify({ logger: true, trustProxy: true });

fastify.get('/health', async () => ({ status: 'ok' }));

// Everything else the app reads and writes goes straight to Supabase, where
// row-level security checks who is asking. This server only proxies the food
// database (its API key must stay off the phone) and runs the notification
// checks. Don't add routes that read or write user data here: the server uses
// the service-role key, which bypasses RLS.

fastify.register(foodRoutes);
fastify.register(internalRoutes);

const port = process.env.PORT || 3000;

fastify.listen({ port, host: '0.0.0.0' }, (err) => {
  if (err) {
    fastify.log.error(err);
    process.exit(1);
  }
});

startNudgeScheduler();
