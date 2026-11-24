#!/usr/bin/env node
/**
 * Sends one test copy of "Your week" to one address, so the owner can see it in a real inbox.
 *
 *   RESEND_API_KEY=$(firebase functions:secrets:access RESEND_API_KEY) \
 *     node scripts/send-test-weekly.cjs you@example.com --name "Adarsh" --dob 1998-12-03 --tz 330 [--rising 7]
 *
 * The key is read from the environment only and is never printed. Nothing is written to
 * Firestore and no other reader gets anything.
 */
const svc = require('../src/services/weeklyEmailService');

const args = process.argv.slice(2);
const to = args.find((a) => !a.startsWith('--') && /@/.test(a));
const opt = (k) => { const i = args.indexOf(`--${k}`); return i >= 0 ? args[i + 1] : undefined; };
if (!to) { console.error('Usage: node scripts/send-test-weekly.cjs you@example.com [--name N] [--dob YYYY-MM-DD] [--tz 330] [--rising 0-11]'); process.exit(1); }
if (!process.env.RESEND_API_KEY) { console.error('RESEND_API_KEY is not set in this shell.'); process.exit(1); }

const rising = opt('rising');
const user = {
  uid: 'test-preview',
  email: to,
  name: opt('name') || '',
  birthDate: opt('dob'),
  tzOffsetMinutes: Number(opt('tz') || 330),
  weeklyEmail: rising !== undefined ? { risingSign: Number(rising) } : {},
};
const mail = svc.composeEmail(user, { from: new Date() });
mail.subject = `[Test] ${mail.subject}`;
svc.sendBatch([mail], { idempotencyKey: `weekly-test-${Date.now()}` })
  .then(() => console.log(`Sent "${mail.subject}" to ${to}`))
  .catch((e) => { console.error(`Not sent: ${e.message}`); process.exit(1); });
