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

const SITE_ASSETS = () => (process.env.EMAIL_ASSET_URL || 'https://myorbitara.app/assets/email').replace(/\/+$/, '');
const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
const SERIF = "'Cormorant Garamond',Georgia,'Times New Roman',serif";
const SANS = "Helvetica,Arial,sans-serif";
const INK = '#1C1917';
const SOFT = '#57534E';
const MUTED = '#8A8178';
const GOLD = '#9A7B38';
const RULE = '#DDD5C6';
const PAPER = '#F8F5EE';
const CARD = '#F2EDE2';

/** The reader's local date for [date]. */
function localParts(date, tz) {
  const d = new Date(date.getTime() + tz * 60000);
  return { day: d.getUTCDate(), month: MONTHS[d.getUTCMonth()], weekday: d.getUTCDay() };
}

/**
 * The designed email: the reader's sign plate (re-inked Hevelius engraving), the week as a dated
 * almanac, a practice card and the week's question set as a pull quote. Tables and inline styles
 * only, so it holds in Gmail, Apple Mail and Outlook; the serif is Cormorant where the mail app
 * loads web fonts and Georgia elsewhere.
 */
function renderHtml({ prefs, w, tz, from, greeting, open, unsub, birthTimeNote }) {
  const rising = Number.isInteger(prefs.risingSign) ? prefs.risingSign : null;
  const sun = Number.isInteger(prefs.sunSign) ? prefs.sunSign : null;
  const plateSign = weeklySky.SIGNS[rising ?? sun ?? 4].toLowerCase();
  const eyebrow = rising !== null ? `YOUR WEEK &middot; ${weeklySky.SIGNS[rising].toUpperCase()} RISING` : 'YOUR WEEK';
  const start = localParts(from, tz);
  const end = localParts(new Date(from.getTime() + 6 * DAY_MS), tz);
  const range = start.month === end.month ? `${start.day} &ndash; ${end.day} ${end.month}` : `${start.day} ${start.month} &ndash; ${end.day} ${end.month}`;
  const WEEKDAY = ['SUN', 'MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT'];

  const rows = w.items.length ? w.items.map((it, i) => {
    const p = localParts(it.on, tz);
    const glyph = it.kind === 'new_moon' ? '&#9679;' : it.kind === 'full_moon' ? '&#9675;' : '&#10022;';
    return `<tr>
<td width="74" valign="top" style="padding:22px 0;${i ? `border-top:1px solid ${RULE};` : ''}">
<div style="font-family:${SANS};font-size:11px;letter-spacing:2px;color:${GOLD}">${WEEKDAY[p.weekday]}</div>
<div style="font-family:${SERIF};font-size:40px;line-height:44px;color:${INK}">${p.day}</div>
<div style="font-family:${SANS};font-size:11px;letter-spacing:1px;color:${MUTED}">${p.month.toUpperCase()}</div>
</td>
<td valign="top" style="padding:22px 0 22px 8px;${i ? `border-top:1px solid ${RULE};` : ''}">
<div style="font-family:${SERIF};font-size:23px;line-height:29px;color:${INK}"><span style="color:${GOLD};font-size:15px">${glyph}</span>&nbsp; ${escapeHtml(it.title)}</div>
<div style="font-family:${SANS};font-size:15px;line-height:24px;color:${SOFT};padding-top:6px">${escapeHtml(it.body)}</div>
</td></tr>`;
  }).join('') : `<tr><td colspan="2" style="padding:22px 0;font-family:${SERIF};font-size:21px;line-height:30px;color:${INK}">${escapeHtml(w.lines[0])}</td></tr>`;

  return `<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<meta name="color-scheme" content="light"><meta name="supported-color-schemes" content="light">
<link href="https://fonts.googleapis.com/css2?family=Cormorant+Garamond:ital,wght@0,400;0,500;1,400&display=swap" rel="stylesheet">
<title>Your week</title></head>
<body style="margin:0;padding:0;background:${PAPER}">
<div style="display:none;max-height:0;overflow:hidden;opacity:0">${escapeHtml(w.headline)}. One practice and one question for the week.</div>
<table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="background:${PAPER}"><tr><td align="center" style="padding:28px 16px 40px">
<table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="max-width:600px">

<tr><td style="padding:0 8px 22px">
<table role="presentation" width="100%" cellpadding="0" cellspacing="0"><tr>
<td style="font-family:${SERIF};font-size:22px;letter-spacing:5px;color:${INK}">ORBITARA</td>
<td align="right" style="font-family:${SANS};font-size:12px;letter-spacing:1.5px;color:${MUTED}">${range}</td>
</tr></table>
<div style="height:1px;background:${INK};margin-top:12px;line-height:1px;font-size:0">&nbsp;</div>
<div style="height:1px;background:${RULE};margin-top:3px;line-height:1px;font-size:0">&nbsp;</div>
</td></tr>

<tr><td align="center" style="padding:6px 8px 0"><img src="${SITE_ASSETS()}/sign-${plateSign}.png" width="440" alt="" style="display:block;width:100%;max-width:440px;height:auto;border:0"></td></tr>

<tr><td align="center" style="padding:18px 24px 0">
<div style="font-family:${SANS};font-size:11px;letter-spacing:3px;color:${GOLD}">${eyebrow}</div>
<div style="font-family:${SERIF};font-style:italic;font-size:20px;color:${SOFT};padding-top:14px">${escapeHtml(greeting)}</div>
<div style="font-family:${SERIF};font-size:40px;line-height:46px;color:${INK};padding-top:8px">${escapeHtml(w.headline)}</div>
<div style="font-family:${SERIF};font-size:18px;color:${GOLD};padding-top:16px">&#10022; &nbsp;&#10022;&nbsp; &#10022;</div>
</td></tr>

<tr><td style="padding:26px 8px 0">
<div style="font-family:${SANS};font-size:11px;letter-spacing:3px;color:${GOLD};padding-bottom:4px">THE WEEK IN YOUR SKY</div>
<table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="border-top:1px solid ${INK};border-bottom:1px solid ${INK}">${rows}</table>
</td></tr>

<tr><td style="padding:30px 8px 0">
<table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="background:${CARD};border-radius:18px"><tr><td style="padding:26px 28px">
<div style="font-family:${SANS};font-size:11px;letter-spacing:3px;color:${GOLD}">THIS WEEK&rsquo;S PRACTICE</div>
<div style="font-family:${SERIF};font-size:23px;line-height:31px;color:${INK};padding-top:10px">${escapeHtml(w.practice)}</div>
<div style="padding-top:14px"><a href="${open}" style="font-family:${SANS};font-size:14px;color:${INK};text-decoration:underline">Begin in Orbitara &rarr;</a></div>
</td></tr></table>
</td></tr>

<tr><td align="center" style="padding:40px 28px 0">
<div style="font-family:${SANS};font-size:11px;letter-spacing:3px;color:${GOLD}">A QUESTION TO WRITE ABOUT</div>
<div style="font-family:${SERIF};font-size:64px;line-height:40px;color:${GOLD};padding-top:18px">&ldquo;</div>
<div style="font-family:${SERIF};font-style:italic;font-size:30px;line-height:39px;color:${INK}">${escapeHtml(w.prompt)}</div>
</td></tr>

${birthTimeNote ? `<tr><td align="center" style="padding:24px 36px 0;font-family:${SANS};font-size:13px;line-height:20px;color:${MUTED}">${escapeHtml(birthTimeNote)}</td></tr>` : ''}

<tr><td align="center" style="padding:34px 8px 0">
<a href="${open}" style="display:inline-block;background:${INK};color:${PAPER};text-decoration:none;font-family:${SANS};font-size:15px;letter-spacing:.5px;padding:16px 34px;border-radius:999px">Open your week</a>
</td></tr>

<tr><td align="center" style="padding:48px 8px 0">
<div style="height:1px;background:${RULE};line-height:1px;font-size:0">&nbsp;</div>
<div style="font-family:${SERIF};font-size:18px;letter-spacing:4px;color:${INK};padding-top:22px">ORBITARA</div>
<div style="font-family:${SERIF};font-style:italic;font-size:16px;color:${SOFT};padding-top:4px">The sky you were born under</div>
<div style="font-family:${SANS};font-size:11px;line-height:18px;color:${MUTED};padding-top:18px">Dates from the planets&rsquo; real positions, in your whole-sign houses.<br>You get this because you have an Orbitara account. <a href="${unsub}" style="color:${MUTED}">Unsubscribe</a></div>
</td></tr>

</table></td></tr></table></body></html>`;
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

  const html = renderHtml({ user, prefs, w, tz, from, greeting, open, unsub, birthTimeNote });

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
