import { initializeApp, cert } from 'firebase-admin/app';
import { getMessaging } from 'firebase-admin/messaging';
import { readFileSync } from 'fs';

const serviceAccount = JSON.parse(readFileSync('./firebase-service-account.json', 'utf-8'));
const app = initializeApp({ credential: cert(serviceAccount) });
const messaging = getMessaging(app);

const token = 'ch605AtgS_uWtVzCPorNfD:APA91bHx4sA3YLZze3RA_ge-Uo4lJFkq0MJnvxw4EnIdNDXgYuE9DG7vtEexzL2WImVez76KYPaapNEenm6Gel_RR0Fu1lCd3-3vgWoniFll4c8Zcx2duQU';

try {
  const result = await messaging.send({
    token,
    notification: { title: 'Direct test', body: 'If you see this, delivery works.' },
  });
  console.log('SUCCESS:', result);
} catch (err) {
  console.log('FAILED');
  console.log('Error code:', err.code);
  console.log('Error message:', err.message);
}
