import Fastify from 'fastify';
import 'dotenv/config';

import foodRoutes from './routes/food.js';
import internalRoutes from './routes/internal.js';
import { startNudgeScheduler } from './nudgeScheduler.js';

// No trustProxy: Render only appends to X-Forwarded-For, so whatever a caller
// puts there stays in it. clientAddress() in foodGuard.js finds the real one.
const fastify = Fastify({ logger: true });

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
