/**
 * "Your week", by email, every Sunday, sent through Resend.
 *
 * Who gets it
 *  - Everyone with an Orbitara account and an email address, whether or not the app is still
 *    installed: the email is how we stay with a reader who deleted the app.
 *  - Never someone who deleted their account. Account deletion erases users/{uid} (see
 *    accountService.eraseAccountData), so they are simply no longer in the list; a soft-deleted
 *    or blocked account is skipped explicitly.
 *  - Never someone who unsubscribed (the link in every email, the one-click header, or the
 *    switch in the app). weeklyEmail.enabled === false is final until they turn it back on.
 *  - In the EU, EEA, UK and Switzerland only after the reader turned the email on in the app
 *    (weeklyEmail.enabled === true), because there marketing email needs consent. Elsewhere it
 *    is on until they turn it off, with an unsubscribe link in every email (CAN-SPAM).
 *
 * Sending
 *  - Batches of up to 100 through POST https://api.resend.com/emails/batch.
 *  - Each reader is marked with the week they were sent (weeklyEmail.lastWeek) before the next
 *    batch, so a run that times out, or a second run in the same week, never sends twice.
 *  - The scheduler runs hourly on Sunday; each run picks up where the last stopped.
 *
 * Secrets: RESEND_API_KEY (Secret Manager). Sender: WEEKLY_EMAIL_FROM, default
 * "Orbitara <weekly@myorbitara.app>"; the domain must be verified in Resend.
 */
const crypto = require('node:crypto');
const { getFirestore, FieldPath } = require('firebase-admin/firestore');
const { envSecret } = require('../envSecret');
const weeklySky = require('./weeklySky');

const CONSENT_COUNTRIES = new Set([
  'AT', 'BE', 'BG', 'HR', 'CY', 'CZ', 'DK', 'EE', 'FI', 'FR', 'DE', 'GR', 'HU', 'IE', 'IT', 'LV',
  'LT', 'LU', 'MT', 'NL', 'PL', 'PT', 'RO', 'SK', 'SI', 'ES', 'SE', 'IS', 'LI', 'NO', 'GB', 'UK', 'CH',
]);

// myorbitara.app is served by Vercel, which does not forward /api to Firebase, so links in the
// email go to the API function itself.
const API = () => (process.env.PUBLIC_API_URL || 'https://us-central1-astrocat-22bb8.cloudfunctions.net/api').replace(/\/+$/, '');
const FROM = () => process.env.WEEKLY_EMAIL_FROM || 'Orbitara <weekly@myorbitara.app>';
const BATCH = 100;
const DAY_MS = 86400000;
const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

/** ISO-like week id, Monday-based, e.g. "2026-W48". Same for every run in one week. */
function weekId(date = new Date()) {
  const d = new Date(Date.UTC(date.getUTCFullYear(), date.getUTCMonth(), date.getUTCDate()));
  const day = d.getUTCDay() || 7;
  d.setUTCDate(d.getUTCDate() + 4 - day);
  const yearStart = new Date(Date.UTC(d.getUTCFullYear(), 0, 1));
  const week = Math.ceil(((d - yearStart) / DAY_MS + 1) / 7);
  return `${d.getUTCFullYear()}-W${String(week).padStart(2, '0')}`;
}

function signingKey() {
  const base = envSecret('BACKEND_API_KEY') || envSecret('RESEND_API_KEY') || '';
  return `weekly-email-unsubscribe:${base}`;
}

function unsubscribeToken(uid) {
  return crypto.createHmac('sha256', signingKey()).update(String(uid)).digest('base64url');
}

function verifyToken(uid, token) {
  if (typeof uid !== 'string' || !uid || typeof token !== 'string' || !token) return false;
  const expected = Buffer.from(unsubscribeToken(uid));
  const given = Buffer.from(token);
  return expected.length === given.length && crypto.timingSafeEqual(expected, given);
}

function unsubscribeUrl(uid) {
  return `${API()}/email/unsubscribe?u=${encodeURIComponent(uid)}&t=${unsubscribeToken(uid)}`;
}

function escapeHtml(s) {
  return String(s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]);
}

/** Who may receive this week's email. Pure, so the rules are tested in one place. */
function isEligible(user, thisWeek) {
  if (!user || typeof user.email !== 'string' || !EMAIL_RE.test(user.email.trim())) return false;
  if (user.status === 'deleted' || user.status === 'blocked' || user.blocked === true || user.deletedAt) return false;
  const prefs = user.weeklyEmail || {};
  if (prefs.enabled === false) return false;
  if (prefs.lastWeek === thisWeek) return false;
  if (prefs.bounced === true) return false;
  const country = String(user.country || '').toUpperCase();
  if (CONSENT_COUNTRIES.has(country) && prefs.enabled !== true) return false;
  return true;
}

function firstName(user) {
  const raw = String(user.name || '').trim().split(/\s+/)[0] || '';
  return raw.length > 0 && raw.length <= 30 ? raw : '';
}

/** Subject, HTML and text for one reader. Paper, ink and gold, like the app. */
function composeEmail(user, { from = new Date() } = {}) {
  const prefs = user.weeklyEmail || {};
  const tz = Number.isInteger(user.tzOffsetMinutes) ? user.tzOffsetMinutes : 0;
  const w = weeklySky.week({ risingSign: prefs.risingSign, from, tzOffsetMinutes: tz });
  const name = firstName(user);
  const greeting = name ? `${name}, here is your week.` : 'Here is your week.';
  const subject = `Your week: ${w.headline}`;
  const unsub = unsubscribeUrl(user.uid);
  const open = `${API()}/open/week`;
  const birthTimeNote = w.needsBirthTime
    ? 'Add your birth time in Orbitara and these dates will name the part of your life they touch.'
    : '';

  const text = [
    greeting,
    '',
    w.headline,
    '',
    ...w.lines,
    '',
    `This week's practice: ${w.practice}`,
    `A question to write about: ${w.prompt}`,
    birthTimeNote ? `\n${birthTimeNote}` : '',
    '',
    `Open your week in Orbitara: ${open}`,
    '',
    `You get this because you have an Orbitara account. Unsubscribe: ${unsub}`,
  ].join('\n');

  const lines = w.lines.map((l) => `<p style="margin:0 0 14px;font-size:17px;line-height:1.55;color:#1C1917">${escapeHtml(l)}</p>`).join('');
  const html = `<!doctype html><html><body style="margin:0;background:#F8F5EE">
<table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="background:#F8F5EE"><tr><td align="center" style="padding:40px 20px">
<table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="max-width:560px;font-family:Georgia,'Times New Roman',serif">
<tr><td style="font-size:12px;letter-spacing:3px;color:#9A7B38;padding-bottom:28px">ORBITARA &middot; YOUR WEEK</td></tr>
<tr><td style="font-size:17px;color:#57534E;padding-bottom:10px">${escapeHtml(greeting)}</td></tr>
<tr><td style="font-size:32px;line-height:1.2;color:#1C1917;padding-bottom:26px">${escapeHtml(w.headline)}</td></tr>
<tr><td style="border-top:1px solid #D6D0C4;padding-top:24px">${lines}</td></tr>
<tr><td style="border-top:1px solid #D6D0C4;padding:22px 0 6px;font-size:12px;letter-spacing:2px;color:#9A7B38">THIS WEEK'S PRACTICE</td></tr>
<tr><td style="font-size:17px;line-height:1.55;color:#1C1917;padding-bottom:20px">${escapeHtml(w.practice)}</td></tr>
<tr><td style="font-size:12px;letter-spacing:2px;color:#9A7B38;padding-bottom:6px">A QUESTION TO WRITE ABOUT</td></tr>
<tr><td style="font-size:20px;font-style:italic;line-height:1.45;color:#1C1917;padding-bottom:26px">${escapeHtml(w.prompt)}</td></tr>
${birthTimeNote ? `<tr><td style="font-size:15px;line-height:1.5;color:#57534E;padding-bottom:22px">${escapeHtml(birthTimeNote)}</td></tr>` : ''}
<tr><td style="padding-bottom:36px"><a href="${open}" style="display:inline-block;background:#1C1917;color:#F8F5EE;text-decoration:none;font-family:Helvetica,Arial,sans-serif;font-size:15px;padding:14px 26px;border-radius:999px">Open your week</a></td></tr>
<tr><td style="border-top:1px solid #D6D0C4;padding-top:18px;font-family:Helvetica,Arial,sans-serif;font-size:12px;line-height:1.6;color:#78716C">You get this because you have an Orbitara account. <a href="${unsub}" style="color:#78716C">Unsubscribe</a></td></tr>
</table></td></tr></table></body></html>`;

  return {
    from: FROM(),
    to: [user.email.trim()],
    subject,
    html,
    text,
    headers: {
      'List-Unsubscribe': `<${unsub}>`,
      'List-Unsubscribe-Post': 'List-Unsubscribe=One-Click',
    },
  };
}

async function sendBatch(messages, { fetchImpl = fetch, apiKey = envSecret('RESEND_API_KEY'), idempotencyKey } = {}) {
  if (!apiKey) throw new Error('RESEND_API_KEY is not set');
  const res = await fetchImpl('https://api.resend.com/emails/batch', {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${apiKey}`,
      'Content-Type': 'application/json',
      ...(idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : {}),
    },
    body: JSON.stringify(messages),
  });
  if (!res.ok) {
    const detail = await res.text().catch(() => '');
    throw new Error(`Resend ${res.status}: ${detail.slice(0, 300)}`);
  }
  return res.json().catch(() => ({}));
}

/** Saves the reader's choice and the signs the email is written for. */
async function savePrefs(uid, body = {}, { db = getFirestore() } = {}) {
  const patch = {};
  if (typeof body.enabled === 'boolean') {
    patch['weeklyEmail.enabled'] = body.enabled;
    patch['weeklyEmail.changedAt'] = Date.now();
  }
  for (const key of ['sunSign', 'risingSign']) {
    if (body[key] === null) patch[`weeklyEmail.${key}`] = null;
    else if (Number.isInteger(body[key]) && body[key] >= 0 && body[key] <= 11) patch[`weeklyEmail.${key}`] = body[key];
  }
  if (Number.isInteger(body.tzOffsetMinutes) && body.tzOffsetMinutes >= -720 && body.tzOffsetMinutes <= 840) {
    patch.tzOffsetMinutes = body.tzOffsetMinutes;
  }
  if (typeof body.country === 'string' && /^[A-Za-z]{2}$/.test(body.country)) patch.country = body.country.toUpperCase();
  if (!Object.keys(patch).length) return { saved: false };
  const ref = db.collection('users').doc(uid);
  const snap = await ref.get();
  if (!snap.exists) return { saved: false };
  await ref.update(patch);
  return { saved: true };
}

async function unsubscribe(uid, { db = getFirestore() } = {}) {
  const ref = db.collection('users').doc(uid);
  const snap = await ref.get();
  if (!snap.exists) return false;
  await ref.update({ 'weeklyEmail.enabled': false, 'weeklyEmail.changedAt': Date.now(), 'weeklyEmail.unsubscribedAt': Date.now() });
  return true;
}

/**
 * One scheduler run: walks users in id order from the saved cursor, sends to the eligible,
 * and stops before [budgetMs]. Returns counts for the log.
 */
async function runWeeklyEmail({ now = new Date(), budgetMs = 240000, db = getFirestore(), send = sendBatch } = {}) {
  const started = Date.now();
  const thisWeek = weekId(now);
  const cursorRef = db.collection('system_state').doc('weekly_email');
  const cursorSnap = await cursorRef.get().catch(() => null);
  const saved = cursorSnap && cursorSnap.exists ? cursorSnap.data() : {};
  if (saved.week === thisWeek && saved.done) return { week: thisWeek, sent: 0, skipped: 0, done: true };
  let after = saved.week === thisWeek ? String(saved.lastUid || '') : '';
  let sent = 0;
  let skipped = 0;
  let done = false;

  while (Date.now() - started < budgetMs) {
    let q = db.collection('users').orderBy(FieldPath.documentId()).limit(BATCH);
    if (after) q = q.startAfter(after);
    const page = await q.get();
    if (page.empty) { done = true; break; }
    const due = [];
    for (const doc of page.docs) {
      const user = { uid: doc.id, ...doc.data() };
      if (isEligible(user, thisWeek)) due.push(user); else skipped++;
    }
    if (due.length) {
      const messages = due.map((u) => composeEmail(u, { from: now }));
      await send(messages, { idempotencyKey: `weekly-${thisWeek}-${due[0].uid}-${due.length}` });
      const batch = db.batch();
      for (const u of due) batch.update(db.collection('users').doc(u.uid), { 'weeklyEmail.lastWeek': thisWeek, 'weeklyEmail.lastSentAt': Date.now() });
      await batch.commit();
      sent += due.length;
    }
    after = page.docs[page.docs.length - 1].id;
    await cursorRef.set({ week: thisWeek, lastUid: after, done: false, updatedAt: Date.now() }, { merge: true });
    if (page.size < BATCH) { done = true; break; }
  }
  if (done) await cursorRef.set({ week: thisWeek, lastUid: '', done: true, updatedAt: Date.now() }, { merge: true });
  return { week: thisWeek, sent, skipped, done };
}

/** The page the email's button opens: it hands over to the app, or offers the stores. */
function openWeekPage() {
  return `<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><meta name="robots" content="noindex"><title>Your week · Orbitara</title></head>
<body style="margin:0;background:#F8F5EE;font-family:Georgia,serif;color:#1C1917"><div style="max-width:480px;margin:72px auto;padding:0 24px">
<p style="font-size:12px;letter-spacing:3px;color:#9A7B38">ORBITARA</p><h1 style="font-weight:normal;font-size:40px;margin:8px 0 14px">Your week</h1>
<p style="font-size:17px;line-height:1.55;color:#57534E">Opening Orbitara. If nothing happens, open it below, or get the app.</p>
<a href="orbitara://week" style="display:block;text-align:center;margin-top:14px;padding:14px;border-radius:999px;background:#1C1917;color:#F8F5EE;text-decoration:none;font-family:Helvetica,Arial,sans-serif">Open Orbitara</a>
<a href="https://apps.apple.com/app/id6835958379" style="display:block;text-align:center;margin-top:12px;padding:14px;border-radius:999px;border:1px solid #D6D0C4;color:#1C1917;text-decoration:none;font-family:Helvetica,Arial,sans-serif">Get it on the App Store</a>
<a href="https://play.google.com/store/apps/details?id=com.orbitara.astrology" style="display:block;text-align:center;margin-top:12px;padding:14px;border-radius:999px;border:1px solid #D6D0C4;color:#1C1917;text-decoration:none;font-family:Helvetica,Arial,sans-serif">Get it on Google Play</a>
</div><script>setTimeout(function(){location.href='orbitara://week'},150)</script></body></html>`;
}

function unsubscribePage(ok) {
  const message = ok
    ? 'You will not get the weekly email any more. You can turn it back on in Orbitara, under Profile.'
    : 'This link has expired or is not valid. You can turn the weekly email off in Orbitara, under Profile.';
  return `<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Orbitara</title></head>
<body style="margin:0;background:#F8F5EE;font-family:Georgia,serif;color:#1C1917"><div style="max-width:480px;margin:80px auto;padding:0 24px">
<p style="font-size:12px;letter-spacing:3px;color:#9A7B38">ORBITARA</p><h1 style="font-weight:normal;font-size:30px">${ok ? 'Unsubscribed' : 'Link not valid'}</h1>
<p style="font-size:17px;line-height:1.55">${message}</p></div></body></html>`;
}

module.exports = {
  weekId,
  unsubscribeToken,
  verifyToken,
  unsubscribeUrl,
  isEligible,
  composeEmail,
  sendBatch,
  savePrefs,
  unsubscribe,
  runWeeklyEmail,
  unsubscribePage,
  openWeekPage,
  CONSENT_COUNTRIES,
};
