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
 *  - Everywhere until they turn it off: agreeing to the Terms and Privacy Policy at sign-up
 *    includes the weekly email (the sign-up screens say so), and every email has a one-click
 *    unsubscribe.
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
const shell = require('./emailShell');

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
  return true;
}

function firstName(user) {
  const raw = String(user.firstName || user.name || '').trim().split(/\s+/)[0] || '';
  return raw.length > 0 && raw.length <= 30 ? raw : '';
}

const SITE_ASSETS = () => (process.env.EMAIL_ASSET_URL || 'https://myorbitara.app/assets/email').replace(/\/+$/, '');
const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
// Orbitara's own faces: Newsreader to read, Cormorant for display, DM Sans for small labels.
// Apple Mail, iOS Mail, Outlook for Mac and Samsung Mail load them; Gmail keeps the fallbacks.
const SERIF = "Newsreader,Georgia,'Noto Serif',serif";
const DISPLAY = "'Cormorant Garamond',Cormorant,Georgia,'Noto Serif',serif";
const SANS = "'DM Sans','Avenir Next',Avenir,'Segoe UI',Roboto,'Helvetica Neue',sans-serif";
const INK = '#1C1917';
const SOFT = '#57534E';
const MUTED = '#8A8178';
const GOLD = '#9A7B38';
const RULE = '#E7E5E4';
// White, not cream: cream reads as yellow on phones and turns muddy in mail apps' dark mode.
const PAPER = '#FFFFFF';
const CARD = '#F2EDE2';

/** The reader's local date for [date]. */
function localParts(date, tz) {
  const d = new Date(date.getTime() + tz * 60000);
  return { day: d.getUTCDate(), month: MONTHS[d.getUTCMonth()], weekday: d.getUTCDay() };
}

const WEEKDAY_NAMES = ['Sunday', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'];
const LONG_MONTHS = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'];

/** One sky event as the start of a sentence: "the Full Moon arrives in your 10th house". */
function eventPhrase(it) {
  if (it.kind === 'new_moon' || it.kind === 'full_moon') {
    const name = it.kind === 'new_moon' ? 'New Moon' : 'Full Moon';
    return it.house ? `the ${name} arrives in your ${weeklySky.ordinal(it.house)} house` : `the ${name} arrives in ${weeklySky.SIGNS[it.sign]}`;
  }
  return it.title;
}

/** The reader's birth date as {y, m, d}, from whichever field the app saved it in, or null. */
function birthDateOf(user) {
  for (const v of [user.birthDate, user.profile_birthDate, user.dateOfBirth, user.dob]) {
    if (v && typeof v.toDate === 'function') {
      const t = v.toDate();
      return { y: t.getUTCFullYear(), m: t.getUTCMonth() + 1, d: t.getUTCDate() };
    }
    if (typeof v === 'string' && /^\d{4}-\d{2}-\d{2}/.test(v)) {
      const [y, m, d] = v.slice(0, 10).split('-').map(Number);
      if (m >= 1 && m <= 12 && d >= 1 && d <= 31) return { y, m, d };
    }
  }
  const y = Number(user.birthYear || user.profile_birthYear);
  const m = Number(user.birthMonth || user.profile_birthMonth);
  const d = Number(user.birthDay || user.profile_birthDay);
  return y > 1900 && m >= 1 && m <= 12 && d >= 1 && d <= 31 ? { y, m, d } : null;
}

function signOrNull(v) {
  return Number.isInteger(v) && v >= 0 && v <= 11 ? v : null;
}

/** The sidereal Sun sign on the birth date (the Sun moves about 1° a day, so noon is close enough). */
function sunSignOf(user, prefs) {
  const saved = signOrNull(prefs.sunSign);
  if (saved !== null) return saved;
  const b = birthDateOf(user);
  return b ? weeklySky.siderealSign('Sun', new Date(Date.UTC(b.y, b.m - 1, b.d, 12))) : null;
}

/**
 * One week of sky per (week, sign the houses count from, time zone), shared by every reader
 * with the same three. The email costs no paid API: this is local astronomy, done once per
 * combination per run instead of once per reader.
 */
const PLAN_CACHE = new Map();
function planFor(anchor, from, tz) {
  const key = `${Math.floor(from.getTime() / 3600000)}|${anchor}|${tz}`;
  let plan = PLAN_CACHE.get(key);
  if (!plan) {
    if (PLAN_CACHE.size > 500) PLAN_CACHE.clear();
    plan = weeklySky.days({ risingSign: anchor, from, tzOffsetMinutes: tz });
    PLAN_CACHE.set(key, plan);
  }
  return plan;
}

const WEEKDAY_SHORT = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];

/** The drawn Moon (website/assets/email/moon-NN.png) nearest a phase angle, 0 = new, 180 = full. */
function moonImg(angle, size, alt = '') {
  const step = Math.round((((angle % 360) + 360) % 360) / 22.5) % 16;
  return `<img src="${SITE_ASSETS()}/moon-${String(step).padStart(2, '0')}.png" width="${size}" height="${size}" alt="${alt}" style="display:inline-block;width:${size}px;height:${size}px;border:0;vertical-align:middle">`;
}

/** Planet symbols as text, never emoji (U+FE0E asks for the text form on iPhone). */
const PLANET_SYMBOL = { Sun: '&#9737;&#xFE0E;', Mercury: '&#9791;&#xFE0E;', Venus: '&#9792;&#xFE0E;', Mars: '&#9794;&#xFE0E;', Jupiter: '&#9795;&#xFE0E;', Saturn: '&#9796;&#xFE0E;' };

/** A second day in the same Moon sign says something new: what this point of the cycle is for. */
const PHASE_DAYS = {
  'New Moon': 'The sky is dark tonight. Rest, and decide quietly what you want next.',
  'Waxing crescent': 'Something new is taking shape. Give it one small step today.',
  'First quarter': 'A push point: the first obstacle shows up. Meet it rather than drop the plan.',
  'Waxing gibbous': 'Nearly there. Refine and adjust; this is not the day to start over.',
  'Full Moon': 'Feelings run high and things come to light. Notice what is shown, then let it settle.',
  'Waning gibbous': 'Share what you have learned, and say thank you to someone who helped.',
  'Last quarter': 'Clear out one thing: a drawer, a habit, a promise you cannot keep.',
  'Waning crescent': 'Low energy is normal now. Sleep early, finish rather than begin.',
};
const PLANET_EMOJI = { Sun: '☀️', Moon: '🌙', Mercury: '💬', Venus: '🌹', Mars: '🔥', Jupiter: '🌿', Saturn: '🪐' };

/** "2:58 pm" in the reader's own time. */
function clock(date, tz) {
  const d = new Date(date.getTime() + tz * 60000);
  const h = d.getUTCHours();
  const m = String(d.getUTCMinutes()).padStart(2, '0');
  return `${((h + 11) % 12) + 1}:${m} ${h < 12 ? 'am' : 'pm'}`;
}

/** "Wed 2 Dec" in the reader's own time. */
function dayLabel(date, tz) {
  const d = new Date(date.getTime() + tz * 60000);
  return `${WEEKDAY_SHORT[d.getUTCDay()]} ${d.getUTCDate()} ${MONTHS[d.getUTCMonth()]}`;
}

function listJoin(xs) {
  if (xs.length <= 1) return xs.join('');
  return `${xs.slice(0, -1).join(', ')} and ${xs[xs.length - 1]}`;
}

function eventEmoji(it) {
  if (it.kind === 'new_moon') return '🌑';
  if (it.kind === 'full_moon') return '🌕';
  return PLANET_EMOJI[it.planet] || '•';
}

/** The day the Moon passes through the reader's own Sun sign, as a sentence, or ''. */
function sunVisit(days, sun) {
  if (sun === null) return '';
  const d = days.find((x) => x.moonSign === sun);
  return d ? `On ${d.weekday} the Moon reaches ${weeklySky.SIGNS[sun]}, your own Sun sign. Days like this tend to feel the most like you: a good moment to ask for what you want.` : '';
}

/** True facts that rotate by week, one per email. */
const FACTS = [
  'Every day of this email is named for a planet. Monday is the Moon&rsquo;s day, Tuesday belongs to Mars, Wednesday to Mercury, Thursday to Jupiter, Friday to Venus and Saturday to Saturn. French keeps it plainer still: lundi, mardi, mercredi, jeudi, vendredi.',
  'The Moon moves about 13&deg; across the sky every day, so it changes sign roughly every two and a half days. That is why your week has a different mood almost every other morning.',
  'The Western zodiac follows the seasons and the Vedic zodiac follows the stars. Over the centuries the two have drifted about 24&deg; apart, which is why your Vedic sign is often the one before your Western sign.',
  'Johannes Hevelius measured 1,564 stars by eye from his rooftop in Gda&#324;sk. His wife Elisabeth finished his star atlas and published it in 1690. The engraving at the top of this email comes from it.',
];

/**
 * The weekly edition, set to one system so it reads as designed, not generated:
 * two faces (Cormorant to display, Newsreader to read), four sizes (40 headline, 28 titles,
 * 18 text, 15 notes), four colours (ink, soft ink, rule, paper), an 8px rhythm, and one left
 * edge under a centred masthead. Every section opens the same way: a rule, then its title.
 * Emoji only where they carry information: the Moon's phase, the planet of an event, a birthday.
 * Tables and inline styles so it holds in Gmail, Apple Mail and Outlook.
 */
function renderHtml({ user, plan, tz, open, unsub, birthTimeNote, rising, sun, birthdayDay }) {
  const w = plan.week;
  const days = plan.days;
  const plateSign = weeklySky.SIGNS[rising ?? sun ?? 4];
  const anchored = rising !== null || sun !== null;
  const first = days[0].date;
  const last = days[days.length - 1].date;
  const range = first.getUTCMonth() === last.getUTCMonth()
    ? `${first.getUTCDate()}&ndash;${last.getUTCDate()} ${LONG_MONTHS[last.getUTCMonth()]}`
    : `${first.getUTCDate()} ${LONG_MONTHS[first.getUTCMonth()]} &ndash; ${last.getUTCDate()} ${LONG_MONTHS[last.getUTCMonth()]}`;
  const name = firstName(user);

  // The system.
  const LNUM = "font-variant-numeric:lining-nums;font-feature-settings:'lnum'";
  const T1 = `font-family:${DISPLAY};font-weight:500;font-size:40px;line-height:44px;color:${INK};${LNUM}`;
  const T2 = `font-family:${DISPLAY};font-weight:500;font-size:28px;line-height:32px;color:${INK};${LNUM}`;
  const T3 = `font-family:${SERIF};font-size:18px;line-height:28px;color:${INK};${LNUM}`;
  const T4 = `font-family:${SERIF};font-style:italic;font-size:15px;line-height:24px;color:${SOFT};${LNUM}`;
  const p = (html, gap = 16) => `<p style="margin:0 0 ${gap}px;${T3}">${html}</p>`;
  const note = (html, gap = 16) => `<p style="margin:0 0 ${gap}px;${T4}">${html}</p>`;
  const runIn = (label, html, gap = 8) => `<p style="margin:0 0 ${gap}px;${T3}"><i>${label}</i>&ensp;${html}</p>`;
  const section = (title, body) => `
<tr><td style="padding:48px 0 0">
<div class="ob-rule" style="height:1px;background:${RULE};line-height:1px;font-size:0">&nbsp;</div>
<div style="${T2};padding:32px 0 24px">${title}</div>
${body}
</td></tr>`;

  // The letter: how the Moon moves this week, where it goes, and what happens.
  const waxing = days[days.length - 1].phase.lit > days[0].phase.lit;
  const moonSigns = [...new Set(days.map((d) => d.moonSign))];
  const houses = [...new Set(days.map((d) => weeklySky.ordinal(d.moonHouse)))];
  const housePath = anchored
    ? ` In your chart that is your ${listJoin(houses)} house${houses.length > 1 ? 's' : ''}, and each day below says what that touches.`
    : '';
  const big = days.flatMap((d) => d.events);
  const eventLine = big.length
    ? `${big.length === 1 ? 'One date stands out' : `${big.length} dates stand out`}: ${escapeHtml(listJoin(big.map((it) => `${eventPhrase(it)} on ${WEEKDAY_NAMES[new Date(it.on.getTime() + tz * 60000).getUTCDay()]}`)))}.`
    : 'No planet changes sign this week, so the Moon sets the tone day by day. A good week to finish what you started.';
  const visit = sunVisit(days, sun);
  const letter = [
    p(name ? `Dear ${escapeHtml(name)},` : 'Hello,'),
    p(`This week the Moon is ${waxing ? 'growing' : 'waning'}, from ${days[0].phase.lit}% lit on Monday to ${days[days.length - 1].phase.lit}% on Saturday: ${waxing ? 'a time for building and saying yes' : 'a time for finishing, clearing and resting'}. It passes through ${listJoin(moonSigns.map((s) => weeklySky.SIGNS[s]))}.${housePath}`),
    p(eventLine),
    visit ? p(visit) : '',
    birthdayDay ? p(`And on ${birthdayDay.weekday} it is your birthday. The Sun comes back to where it stood when you were born, and your new year begins. Happy birthday from all of us at Orbitara.`) : '',
    p('Below is your week, one day at a time. Every time is in your own time zone.', 0),
  ].join('');

  // At a glance: every dated moment of the week, in order.
  const rows = [];
  for (const d of days) {
    if (d.ingress) rows.push({ at: d.ingress.at, icon: moonImg(weeklySky.phaseOf(d.ingress.at).angle, 18), text: `Moon enters ${weeklySky.SIGNS[d.ingress.to]}`, strong: false });
    for (const it of d.events) {
      const icon = it.kind === 'new_moon' ? moonImg(0, 18) : it.kind === 'full_moon' ? moonImg(180, 18)
        : `<span style="font-family:${SERIF};font-size:18px;color:${GOLD}">${PLANET_SYMBOL[it.planet] || '&middot;'}</span>`;
      rows.push({ at: it.on, icon, text: it.title, strong: true });
    }
  }
  rows.sort((a, b) => a.at - b.at);
  const glance = rows.length
    ? `<table role="presentation" width="100%" cellpadding="0" cellspacing="0">${rows.map((r, i) => `
<tr>
<td width="32" valign="top" class="ob-line" style="padding:14px 0;${i ? `border-top:1px solid ${RULE};` : ''}line-height:28px">${r.icon}</td>
<td valign="top" class="ob-line" style="padding:12px 0;${i ? `border-top:1px solid ${RULE};` : ''}">
<div style="${T4};font-variant-numeric:lining-nums tabular-nums">${dayLabel(r.at, tz)}, ${clock(r.at, tz)}</div>
<div style="${T3}${r.strong ? ';font-weight:500' : ''}">${escapeHtml(r.text)}</div>
</td>
</tr>`).join('')}</table>`
    : p('A quiet week: no sign changes and no New or Full Moon.', 0);

  // Monday to Saturday: the same five lines every day.
  const dayBlocks = days.map((d, i) => {
    const same = i > 0 && days[i - 1].moonSign === d.moonSign;
    const where = d.moonHouse ? `, your ${weeklySky.ordinal(d.moonHouse)} house` : '';
    const ruler = `${d.ruler.planet === 'Moon' || d.ruler.planet === 'Sun' ? 'The ' : ''}${d.ruler.planet}&rsquo;s day`;
    const ingress = d.ingress ? ` Into ${weeklySky.SIGNS[d.ingress.to]} at ${clock(d.ingress.at, tz)}.` : '';
    const events = d.events.map((it) => p(`<span style="font-weight:500">${escapeHtml(it.title)}</span>, ${clock(it.on, tz)}. ${escapeHtml(it.body)}`)).join('');
    const birthday = d === birthdayDay
      ? p('<span style="font-weight:500">Your birthday.</span> Your solar return: the Sun is back where it was when you were born. Set one intention for the year ahead.')
      : '';
    const theme = d.theme ? ` The Moon lights your ${weeklySky.ordinal(d.moonHouse)} house: ${escapeHtml(d.theme)}.` : '';
    return `
<tr><td style="padding:${i ? 32 : 0}px 0 32px">
<table role="presentation" width="100%" cellpadding="0" cellspacing="0"><tr>
<td valign="bottom" style="${T2}">${moonImg(d.phase.angle, 22, d.phase.name)}&nbsp;&nbsp;${d.weekday}</td>
<td valign="bottom" align="right" style="${T4};padding-bottom:2px">${d.date.getUTCDate()} ${LONG_MONTHS[d.date.getUTCMonth()]}</td>
</tr></table>
${note(`${ruler}. ${d.phase.name}, ${d.phase.lit}% lit. Moon in ${weeklySky.SIGNS[d.moonSign]}${where}.${ingress}`, 16)}
${events}${birthday}
${same
    ? p(`${d.ingress ? `The ${d.mood} mood holds until ${clock(d.ingress.at, tz)}, when the Moon moves into ${weeklySky.SIGNS[d.ingress.to]}.` : `The Moon stays in ${weeklySky.SIGNS[d.moonSign]}, so the ${d.mood} mood carries on from yesterday.`} ${escapeHtml(PHASE_DAYS[d.phase.name] || '')}`, 0)
    : `${p(`A ${d.mood} day.${theme}`)}
${runIn('Good for', `${escapeHtml(d.good)}.`)}
${runIn('Go easy on', `${escapeHtml(d.easy)}.`, 0)}`}
</td></tr>
${i < days.length - 1 ? `<tr><td><div class="ob-rule" style="height:1px;background:${RULE};line-height:1px;font-size:0">&nbsp;</div></td></tr>` : ''}`;
  }).join('');

  const weekIndex = Math.floor(first.getTime() / (7 * DAY_MS));
  const fact = FACTS[weekIndex % FACTS.length];

  return `<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<meta name="color-scheme" content="light dark"><meta name="supported-color-schemes" content="light dark">
<style>
  body, table, td, div, p, a { -webkit-text-size-adjust:100%; word-break:break-word; }
  @media (max-width:480px) {
    .ob-pad { padding:32px 18px 48px !important; }
    .ob-t1 { font-size:32px !important; line-height:38px !important; }
  }
  @media (prefers-color-scheme: dark) {
    body, .ob-page { background:#121212 !important; }
    .ob-page td, .ob-page div, .ob-page p, .ob-page span, .ob-page i { color:#ECE7DE !important; }
    .ob-page .ob-rule { background:#34312C !important; }
    .ob-page .ob-line { border-color:#34312C !important; }
    .ob-page .ob-btn { background:#ECE7DE !important; }
    .ob-page .ob-btn a { color:#121212 !important; }
    .ob-page a { color:#ECE7DE !important; }
  }
</style>
<link href="https://fonts.googleapis.com/css2?family=Cormorant+Garamond:wght@500&family=Newsreader:ital,opsz,wght@0,6..72,400;0,6..72,500;1,6..72,400&display=swap" rel="stylesheet">
<title>Your week</title></head>
<body class="ob-page" style="margin:0;padding:0;background:${PAPER}">
<div style="display:none;max-height:0;overflow:hidden;opacity:0">${escapeHtml(w.headline)}. Your week, Monday to Saturday, with the Moon&rsquo;s exact times.</div>
<table role="presentation" width="100%" cellpadding="0" cellspacing="0" class="ob-page" style="background:${PAPER}"><tr><td align="center" class="ob-pad" style="padding:48px 20px 64px">
<table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="max-width:560px;text-align:left">

<tr><td align="center" style="text-align:center">
<img src="${SITE_ASSETS()}/wordmark.png" width="200" alt="ORBITARA" style="display:block;margin:0 auto;width:200px;max-width:70%;height:auto;border:0;${T2};letter-spacing:8px;color:${GOLD}">
<div style="${T4};padding-top:16px">The week ahead, ${range}</div>
<div class="ob-rule" style="height:1px;background:${INK};line-height:1px;font-size:0;margin-top:24px">&nbsp;</div>
<img src="${SITE_ASSETS()}/sign-${plateSign.toLowerCase()}.png" width="360" alt="${plateSign}, from Hevelius&rsquo;s star atlas" style="display:block;margin:40px auto 0;width:100%;max-width:360px;height:auto;border:0">
<div style="${T4};padding-top:8px">${plateSign}${rising !== null ? ', your rising sign' : sun !== null ? ', your Sun sign' : ''}, from Hevelius&rsquo;s star atlas, 1690</div>
<div class="ob-t1" style="${T1};padding:32px 0 0">${escapeHtml(w.headline)}</div>
<table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="margin-top:32px"><tr>
${days.map((d) => `<td width="16%" align="center" valign="top" style="text-align:center;padding:0 2px">
<div style="${T4};font-style:normal;font-size:12px;letter-spacing:1px">${d.weekday.slice(0, 3).toUpperCase()}</div>
<div style="padding:8px 0 6px">${moonImg(d.phase.angle, 34, d.phase.name)}</div>
<div style="${T4};font-size:13px">${weeklySky.SIGNS[d.moonSign].slice(0, 3)}</div>
</td>`).join('')}
</tr></table>
</td></tr>

<tr><td style="padding:40px 0 0">${letter}</td></tr>
${section('At a glance', glance)}
${section('Day by day', `<table role="presentation" width="100%" cellpadding="0" cellspacing="0">${dayBlocks}</table>`)}
${section('If you do one thing', p(escapeHtml(w.practice), 0))}
${section('A question to write about', `<p style="margin:0;${T2};font-style:italic">${escapeHtml(w.prompt)}</p>`)}
${section('Did you know', p(fact, 0))}

<tr><td style="padding:48px 0 0">
<div class="ob-rule" style="height:1px;background:${RULE};line-height:1px;font-size:0">&nbsp;</div>
${birthTimeNote ? `<div style="padding-top:32px">${note(escapeHtml(birthTimeNote), 0)}</div>` : ''}
<table role="presentation" cellpadding="0" cellspacing="0" style="margin-top:32px"><tr><td class="ob-btn" style="background:${INK}">
<a href="${open}" style="display:block;padding:16px 32px;font-family:${SERIF};font-size:16px;line-height:24px;color:${PAPER};text-decoration:none">Open your week in Orbitara</a>
</td></tr></table>
<div style="padding-top:40px">${p('Until next Sunday,', 0)}${p('<i>Orbitara</i>', 0)}</div>
</td></tr>

<tr><td style="padding:48px 0 0">
<div class="ob-rule" style="height:1px;background:${RULE};line-height:1px;font-size:0">&nbsp;</div>
<div style="padding-top:24px">${note(`Times are in your time zone. Worked out from the planets&rsquo; real positions this week, in the sidereal zodiac with whole-sign houses${rising !== null ? ' counted from your rising sign' : sun !== null ? ' counted from your Sun sign' : ''}. You get this because you have an Orbitara account. <a href="${unsub}" style="color:${SOFT}">Unsubscribe</a>`, 0)}</div>
</td></tr>

</table></td></tr></table></body></html>`;
}

/**
 * The subject line: the reader's name and the one thing that matters most this week, in plain
 * words. Birthday weeks lead with the birthday; a New or Full Moon leads when there is one; a
 * slow planet changing sign leads over a fast one; otherwise the Moon's visit to their own Sun
 * sign. Never "newsletter", never a clickbait question. Under 60 characters where it can be, so
 * a phone shows it whole.
 */
function weeklySubject(args) {
  const line = subjectLine(args);
  return line.charAt(0).toUpperCase() + line.slice(1);
}

function subjectLine({ name, w, plan, birthdayDay, sun, user, from }) {
  // Like a good almanac it speaks to the reader by name, Sun sign, birth month, rising sign or
  // element, a different one each week (emailShell.addresses). The birthday always leads.
  const bd = user ? birthDateOf(user) : null;
  const western = shell.westernSign(bd);
  const rising = signOrNull((user && user.weeklyEmail || {}).risingSign);
  const moonInSun = sun !== null && plan.days.some((d) => d.moonSign === sun);
  const who = shell.addressFor({ name, western, month: shell.monthName(bd), rising: rising !== null ? weeklySky.SIGNS[rising] : null, moonInSun }, from || new Date());
  const Who = name ? `${name}, ` : '';
  if (birthdayDay) {
    return `${Who}your birthday is ${birthdayDay.weekday}. Here is what your new year brings`;
  }
  const events = plan.days.flatMap((d) => d.events.map((it) => ({ it, day: d.weekday })));
  const moon = events.find((e) => e.it.kind === 'new_moon' || e.it.kind === 'full_moon');
  const slow = events.find((e) => e.it.planet === 'Jupiter' || e.it.planet === 'Saturn');
  if (slow) return `${who}${slow.it.title} on ${slow.day}. This one lasts`;
  if (moon) {
    const where = moon.it.house ? `your ${weeklySky.ordinal(moon.it.house)} house` : weeklySky.SIGNS[moon.it.sign];
    return moon.it.kind === 'full_moon'
      ? `${who}a Full Moon lights ${where} on ${moon.day}`
      : `${who}a New Moon in ${where}: a clean start on ${moon.day}`;
  }
  if (events.length) return `${who}${events[0].it.title} on ${events[0].day}`;
  const visit = sun !== null ? plan.days.find((d) => d.moonSign === sun) : null;
  if (visit) return `${who}${visit.weekday} is the day that feels most like you`;
  return `${who}your week: ${w.headline.charAt(0).toLowerCase()}${w.headline.slice(1)}`;
}

/** Subject, HTML and text for one reader. Paper, ink and gold, like the app. */
function composeEmail(user, { from = new Date() } = {}) {
  const prefs = user.weeklyEmail || {};
  const tz = Number.isInteger(user.tzOffsetMinutes) ? user.tzOffsetMinutes : 0;
  const rising = signOrNull(prefs.risingSign);
  const sun = sunSignOf(user, prefs);
  const plan = planFor(rising ?? sun, from, tz);
  const w = plan.week;
  const name = firstName(user);
  const unsub = unsubscribeUrl(user.uid);
  const open = `${API()}/open/week`;
  const bd = birthDateOf(user);
  const birthdayDay = bd ? plan.days.find((d) => d.date.getUTCMonth() + 1 === bd.m && d.date.getUTCDate() === bd.d) || null : null;
  const subject = weeklySubject({ name, w, plan, birthdayDay, sun, user, from });
  const birthTimeNote = rising !== null
    ? ''
    : sun !== null
      ? 'The houses here are counted from your Sun sign. Add your birth time in Orbitara and they will be counted from your rising sign, which is more exact.'
      : 'Add your birth date and birth time in Orbitara and every day here will name the part of your life it touches.';

  const dayText = plan.days.map((d) => [
    `${d.weekday.toUpperCase()} ${d.date.getUTCDate()} ${MONTHS[d.date.getUTCMonth()]}`,
    `${d.phase.name}, ${d.phase.lit}% lit. Moon in ${weeklySky.SIGNS[d.moonSign]}${d.moonHouse ? `, your ${weeklySky.ordinal(d.moonHouse)} house` : ''}.`,
    d.ingress ? `The Moon moves into ${weeklySky.SIGNS[d.ingress.to]} at ${clock(d.ingress.at, tz)}.` : '',
    ...d.events.map((it) => `${it.title} (${clock(it.on, tz)}). ${it.body}`),
    d === birthdayDay ? 'Your birthday: your solar return, the Sun back where it was when you were born.' : '',
    `A ${d.mood} day.${d.theme ? ` The Moon lights your ${weeklySky.ordinal(d.moonHouse)} house: ${d.theme}.` : ''}`,
    `Good for: ${d.good}.`,
    `Go easy on: ${d.easy}.`,
  ].filter(Boolean).join('\n')).join('\n\n');

  const text = [
    name ? `Dear ${name},` : 'Hello,',
    '',
    w.headline,
    '',
    sunVisit(plan.days, sun),
    birthdayDay ? `On ${birthdayDay.weekday} it is your birthday. Happy birthday from all of us at Orbitara.` : '',
    '',
    dayText,
    '',
    `If you do one thing: ${w.practice}`,
    `A question for your journal: ${w.prompt}`,
    birthTimeNote ? `\n${birthTimeNote}` : '',
    '',
    `Open your week in Orbitara: ${open}`,
    '',
    `Times are in your time zone. You get this because you have an Orbitara account. Unsubscribe: ${unsub}`,
  ].join('\n');

  const html = renderHtml({ user, plan, tz, open, unsub, birthTimeNote, rising, sun, birthdayDay });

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
  // For the birthday email and the Sun sign fallback (lifecycleService, birthDateOf).
  if (typeof body.birthDate === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(body.birthDate)) patch.birthDate = body.birthDate;
  if (typeof body.firstName === 'string' && body.firstName.trim() && body.firstName.length <= 40) patch.firstName = body.firstName.trim();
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
  firstName,
  birthDateOf,
  sunSignOf,
  signOrNull,
  API,
  FROM,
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
