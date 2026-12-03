'use strict';

/**
 * The password reset email, sent by us from our own domain. Firebase makes the one-time code; the
 * link opens website/account/action.html. Firebase would otherwise send it from the project's
 * firebaseapp.com address, and it does not let this project change its email templates.
 *
 * A known and an unknown address get the same answer, so this cannot be used to find accounts.
 * At most 3 emails an hour and 6 a day go to one address, whoever asks.
 */
const crypto = require('crypto');
const { getAuth } = require('firebase-admin/auth');
const { getFirestore } = require('firebase-admin/firestore');
const shell = require('./emailShell');
const lifecycle = require('./lifecycleService');

const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const HOUR = 3600000;
const PER_HOUR = 3;
const PER_DAY = 6;
const FROM = () => process.env.ACCOUNT_EMAIL_FROM || 'Orbitara <noreply@myorbitara.app>';

function cleanEmail(value) {
  const email = typeof value === 'string' ? value.trim().toLowerCase() : '';
  return email.length <= 254 && EMAIL_RE.test(email) ? email : null;
}

/** Takes one of the address's sends; false when there are none left. */
async function takeSend(email, now, db) {
  const id = crypto.createHash('sha256').update(email).digest('hex');
  const ref = db.collection('password_resets').doc(id);
  return db.runTransaction(async (t) => {
    const doc = await t.get(ref);
    const sent = (doc.exists && Array.isArray(doc.data().sent) ? doc.data().sent : []).filter((at) => now - at < 24 * HOUR);
    if (sent.length >= PER_DAY || sent.filter((at) => now - at < HOUR).length >= PER_HOUR) return false;
    t.set(ref, { sent: [...sent, now] });
    return true;
  });
}

/** Firebase's link, on our own page. Only the one-time code is taken from it. */
function ourLink(firebaseLink) {
  const code = new URL(firebaseLink).searchParams.get('oobCode');
  if (!code) throw new Error('No reset code');
  return `${shell.SITE()}/account/action?mode=resetPassword&oobCode=${encodeURIComponent(code)}`;
}

function message(email, href) {
  return {
    from: FROM(), to: [email], reply_to: 'support@myorbitara.app',
    subject: 'Reset your Orbitara password',
    html: shell.render({
      preheader: 'Choose a new password for your account.',
      plate: null,
      title: 'Choose a new password',
      paragraphs: [
        shell.p('Someone asked to reset the password for your Orbitara account. If it was you, tap the button below.'),
        shell.p('The link works once, for about an hour.', 0),
      ],
      cta: { label: 'Choose a new password', href },
      signoff: 'See you soon,',
      footer: 'If you did not ask for this, ignore this email. Your password stays the same.',
    }),
    text: `Choose a new password for your Orbitara account:\n\n${href}\n\nThe link works once, for about an hour. If you did not ask for this, ignore this email.\n\nThe Orbitara team`,
  };
}

/** 'sent' for every address that may be one of ours, or 'invalid' / 'limited'. Throws when sending fails. */
async function request(value, { now = Date.now(), db = getFirestore(), auth = getAuth(), send = lifecycle.sendOne } = {}) {
  const email = cleanEmail(value);
  if (!email) return 'invalid';
  if (!(await takeSend(email, now, db))) return 'limited';
  // Looked up first: with email enumeration protection on, Firebase answers a link request for an
  // unknown address with a plain internal error, which cannot be told from a real failure.
  try {
    await auth.getUserByEmail(email);
  } catch (error) {
    if (error.code === 'auth/user-not-found') return 'sent';
    throw error;
  }
  await send(message(email, ourLink(await auth.generatePasswordResetLink(email))));
  return 'sent';
}

module.exports = { request, ourLink, message, cleanEmail };
