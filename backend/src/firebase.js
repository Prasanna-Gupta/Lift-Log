import { initializeApp, cert } from 'firebase-admin/app';
import { getMessaging } from 'firebase-admin/messaging';
import { readFileSync } from 'fs';
import 'dotenv/config';

function loadServiceAccount() {
  // Deployed: service account JSON is base64-encoded into an env var,
  // since the raw credential file can't be committed to git.
  if (process.env.FIREBASE_SERVICE_ACCOUNT_BASE64) {
    const json = Buffer.from(process.env.FIREBASE_SERVICE_ACCOUNT_BASE64, 'base64').toString('utf-8');
    return JSON.parse(json);
  }
  // Local dev: fall back to the gitignored file directly, unchanged from before.
  const path = process.env.FIREBASE_SERVICE_ACCOUNT_PATH || './firebase-service-account.json';
  return JSON.parse(readFileSync(path, 'utf-8'));
}

const serviceAccount = loadServiceAccount();
const app = initializeApp({
  credential: cert(serviceAccount),
});
const messaging = getMessaging(app);

/**
 * Sends one notification. On Android it goes as a data message, so the app
 * draws it itself: the KineZen icon and colour, its channel, the "Log workout"
 * button, and friend activity folded into one group. (A notification message
 * would be drawn by the system whenever the app is in the background, with
 * none of that.) iOS gets a plain alert.
 *
 * message: { title, body, type, channel, route, tag?, referenceType?, referenceId?, notificationId? }
 */
export async function sendPushNotification(fcmToken, message) {
  const data = {
    title: message.title,
    body: message.body,
    type: message.type ?? '',
    channel: message.channel ?? 'progress',
    route: message.route ?? 'home',
    tag: message.tag ?? '',
    reference_type: message.referenceType ?? '',
    reference_id: message.referenceId ?? '',
    notification_id: message.notificationId ?? '',
  };
  try {
    await messaging.send({
      token: fcmToken,
      data, // FCM data values must all be strings
      android: { priority: message.channel === 'friends' ? 'normal' : 'high' },
      apns: { payload: { aps: { alert: { title: message.title, body: message.body } } } },
    });
    return { success: true };
  } catch (err) {
    console.error(`Failed to send push to token ${fcmToken.slice(0, 12)}...:`, err.message);
    if (err.code === 'messaging/registration-token-not-registered') {
      return { success: false, staleToken: fcmToken };
    }
    return { success: false };
  }
}
