/**
 * The messages that keep a reader close, beyond "Your week":
 *
 *  welcome     a thank-you email the moment an account is created (users/{uid} written with an
 *              email for the first time, within two days of the document's creation, so existing
 *              readers are never welcomed twice)
 *  birthday    on the reader's birthday at 9 am their time: an email from the Orbitara team with
 *              their year ahead, and a push
 *  comeback    when a reader goes quiet: a push after 5 days, an email after 10 ("your sky kept
 *              moving") and after 30 ("something big is coming"); each once per absence, reset
 *              when they come back (keyed on the lastActiveAt they had when it was sent)
 *  report      every report a reader buys, emailed to them as the PDF (transactional: sent even
 *              to readers who unsubscribed from the weekly email)
 *
 * Rules: at most one lifecycle message per reader per day; marketing emails (birthday,
 * comeback) respect weeklyEmail.enabled === false; pushes respect the reader's notification
 * switch and quiet hours; deleted and blocked accounts get nothing.
 */
const { getFirestore, FieldPath } = require('firebase-admin/firestore');
const { envSecret } = require('../envSecret');
const weeklySky = require('./weeklySky');
const weekly = require('./weeklyEmailService');
const shell = require('./emailShell');
const notifications = require('./notificationService');

const DAY_MS = 86400000;
const MONTHS = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'];
const PAGE = 300;

function localNow(now, user) {
  const tz = Number.isInteger(user.tzOffsetMinutes) ? user.tzOffsetMinutes : 0;
  return new Date(now.getTime() + tz * 60000);
}

function dayKey(d) {
  return d.toISOString().slice(0, 10);
}

function millis(v) {
  if (!v) return null;
  if (typeof v === 'number') return v;
  if (typeof v.toMillis === 'function') return v.toMillis();
  if (v instanceof Date) return v.getTime();
  const n = Date.parse(v);
  return Number.isFinite(n) ? n : null;
}

function isActiveAccount(user) {
  return !!user && user.status !== 'deleted' && user.status !== 'blocked' && user.blocked !== true && !user.deletedAt;
}

function hasEmail(user) {
  return typeof user.email === 'string' && /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(user.email.trim());
}

function marketingAllowed(user) {
  const prefs = user.weeklyEmail || {};
  return isActiveAccount(user) && hasEmail(user) && prefs.enabled !== false && prefs.bounced !== true;
}

function footer(user, { marketing = true } = {}) {
  const base = 'You get this because you have an Orbitara account.';
  return marketing ? `${base} <a href="${weekly.unsubscribeUrl(user.uid)}" style="color:#57534E">Unsubscribe</a>` : base;
}

function headers(user) {
  const unsub = weekly.unsubscribeUrl(user.uid);
  return { 'List-Unsubscribe': `<${unsub}>`, 'List-Unsubscribe-Post': 'List-Unsubscribe=One-Click' };
}

function signs(user) {
  const prefs = user.weeklyEmail || {};
  const rising = weekly.signOrNull(prefs.risingSign);
  const sun = weekly.sunSignOf(user, prefs);
  return { rising, sun, anchor: rising ?? sun };
}

function dateLabel(d) {
  return `${d.getUTCDate()} ${MONTHS[d.getUTCMonth()]} ${d.getUTCFullYear()}`;
}

const WEEKDAYS = ['Sunday', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'];

/** Three days before the birthday. */
function birthdayWeekPush(name, weekday, now = new Date()) {
  return {
    id: `birthday-week-${now.getUTCFullYear()}`,
    title: `🎂 ${name ? `${name}, your` : 'Your'} birthday is ${weekday}`,
    body: 'Your solar return is coming. See what your new year has in store ✨',
    deepLink: 'orbitara://sky-ahead',
  };
}

function birthdayPush(name, now = new Date()) {
  return {
    id: `birthday-${now.getUTCFullYear()}`,
    title: name ? `🎂 Happy birthday, ${name}!` : '🎂 Happy birthday!',
    body: 'Your solar return is today. From all of us at Orbitara, happy new year ✨',
    deepLink: 'orbitara://sky-ahead',
  };
}

const PLANET_EMOJI = { Jupiter: '🌿', Saturn: '🪐', Mars: '🔥', Venus: '🌹', Mercury: '💬', Sun: '☀️', Moon: '🌙' };

// ── The emails ───────────────────────────────────────────────────────────────

function welcomeEmail(user) {
  const name = weekly.firstName(user);
  const { sun } = signs(user);
  const plate = sun !== null ? weeklySky.SIGNS[sun] : 'Pegasus';
  const html = shell.render({
    preheader: 'Thank you for joining Orbitara. Here is everything waiting for you.',
    plate: sun !== null ? plate : null,
    plateCaption: sun !== null ? `${plate}, your Sun sign, from Hevelius&rsquo;s star atlas, 1690` : '',
    title: name ? `Welcome, ${shell.escapeHtml(name)} ✨` : 'Welcome to Orbitara ✨',
    paragraphs: [
      shell.p('Thank you for joining Orbitara. We are so glad you are here. 🙏'),
      shell.p('Orbitara reads your sky the way astronomers measure it: real planetary positions from NASA&rsquo;s JPL, the stars of the Yale Bright Star Catalogue, in both the Western and the Vedic zodiac. Then it turns all of that into plain words about your own life.'),
    ],
    sections: [
      shell.section('What is waiting for you', shell.datedList([
        { when: 'Every morning', emoji: '🌅', title: 'Your reading for the day', body: 'For your Sun, Moon or Rising sign.' },
        { when: 'Whenever you need it', emoji: '💬', title: 'Ask anything', body: 'Love, work, family or what comes next, answered from your own chart. Your first questions are on us.' },
        { when: 'Any time', emoji: '🪐', title: 'Your birth chart, Western and Vedic', body: 'Every planet and house, read in plain words.' },
        { when: 'When you are curious about someone', emoji: '💞', title: 'Compatibility', body: 'How the two of you meet, clash and grow.' },
        { when: 'Every Sunday', emoji: '🌙', title: 'Your week, by email', body: 'The Moon day by day, the dates that matter and one question to sit with.' },
      ])),
    ],
    cta: { label: 'Open Orbitara', href: `${weekly.SITE()}/open/week` },
    signoff: 'Welcome to the sky you were born under,',
    footer: footer(user),
  });
  return {
    from: weekly.FROM(), to: [user.email.trim()], headers: headers(user),
    subject: name ? `Welcome to Orbitara, ${name} ✨` : 'Welcome to Orbitara ✨',
    html,
    text: `Thank you for joining Orbitara${name ? `, ${name}` : ''}.\n\nEvery morning: your reading for the day.\nWhenever you need it: ask anything, answered from your chart.\nAny time: your birth chart, Western and Vedic.\nEvery Sunday: your week, by email.\n\nOpen Orbitara: ${weekly.SITE()}/open/week\n\nWith love,\nThe Orbitara team\n\nUnsubscribe: ${weekly.unsubscribeUrl(user.uid)}`,
  };
}

function birthdayEmail(user, now = new Date()) {
  const name = weekly.firstName(user);
  const { sun, anchor } = signs(user);
  const ahead = weeklySky.yearAhead({ risingSign: anchor, from: now }).slice(0, 5);
  const plate = sun !== null ? weeklySky.SIGNS[sun] : null;
  const html = shell.render({
    preheader: 'Your solar return is today. Here is what your new year brings.',
    plate,
    plateCaption: plate ? `${plate}, your Sun sign, from Hevelius&rsquo;s star atlas, 1690` : '',
    title: name ? `Happy birthday, ${shell.escapeHtml(name)} 🎂` : 'Happy birthday 🎂',
    paragraphs: [
      shell.p('Today the Sun comes back to the exact place it stood when you were born. Astrologers call it your solar return: the first day of your own new year. 🌞'),
      shell.p('From all of us at Orbitara: thank you for letting us read the sky with you. We hope this year is generous to you. 💛'),
    ],
    sections: [
      ahead.length ? shell.section('Your year ahead ✨', shell.datedList(ahead.map((it) => ({
        when: dateLabel(it.on), emoji: PLANET_EMOJI[it.planet] || '✨', title: it.title, body: it.body,
      })))) : '',
      shell.section('A small birthday ritual 🕯️', [
        shell.p('1. Light a candle, or simply sit by a window for five minutes.'),
        shell.p('2. Write one sentence that begins &ldquo;This year I will&hellip;&rdquo;.'),
        shell.p('3. Save it in your Orbitara journal, and read it again on your next birthday.', 0),
      ].join('')),
    ],
    cta: { label: 'See your year ahead', href: `${weekly.SITE()}/open/week` },
    signoff: 'Happy birthday, and happy new year,',
    footer: footer(user),
  });
  return {
    from: weekly.FROM(), to: [user.email.trim()], headers: headers(user),
    subject: name ? `🎂 Happy birthday, ${name}! Your new year starts today` : '🎂 Happy birthday! Your new year starts today',
    html,
    text: `Happy birthday${name ? `, ${name}` : ''}!\n\nToday is your solar return: the Sun is back where it stood when you were born.\n\nYour year ahead:\n${ahead.map((it) => `${dateLabel(it.on)}: ${it.title}. ${it.body}`).join('\n')}\n\nWith love,\nThe Orbitara team\n\nUnsubscribe: ${weekly.unsubscribeUrl(user.uid)}`,
  };
}

function comebackEmail(user, kind, now = new Date()) {
  const name = weekly.firstName(user);
  const { anchor, sun } = signs(user);
  const plate = sun !== null ? weeklySky.SIGNS[sun] : null;
  if (kind === 'comeback30') {
    const big = weeklySky.yearAhead({ risingSign: anchor, from: now }).slice(0, 3);
    const lead = big[0];
    const html = shell.render({
      preheader: lead ? `${lead.title} on ${dateLabel(lead.on)}.` : 'Your sky has a lot coming.',
      plate, plateCaption: plate ? `${plate}, your Sun sign` : '',
      title: 'Something big is coming ✨',
      paragraphs: [
        shell.p(`${name ? `${shell.escapeHtml(name)}, it` : 'It'} has been a while, and your sky has been busy. These are the next big changes in your chart, the slow ones that shape whole seasons of your life.`),
      ],
      sections: [shell.section('Coming up for you', shell.datedList(big.map((it) => ({
        when: dateLabel(it.on), emoji: PLANET_EMOJI[it.planet] || '✨', title: it.title, body: it.body,
      }))))],
      cta: { label: 'Ask what it means for you', href: `${weekly.SITE()}/open/week` },
      signoff: 'We kept your chart ready for you,',
      footer: footer(user),
    });
    return {
      from: weekly.FROM(), to: [user.email.trim()], headers: headers(user),
      subject: lead ? `${name ? `${name}, ` : ''}${lead.title} on ${dateLabel(lead.on)} ✨` : 'Something big is coming in your sky ✨',
      html,
      text: `${big.map((it) => `${dateLabel(it.on)}: ${it.title}. ${it.body}`).join('\n')}\n\nOpen Orbitara: ${weekly.SITE()}/open/week\n\nUnsubscribe: ${weekly.unsubscribeUrl(user.uid)}`,
    };
  }
  const w = weeklySky.week({ risingSign: anchor, from: now, tzOffsetMinutes: user.tzOffsetMinutes || 0 });
  const html = shell.render({
    preheader: `${w.headline}, and more in the week ahead.`,
    plate, plateCaption: plate ? `${plate}, your Sun sign` : '',
    title: 'Your sky kept moving 🌙',
    paragraphs: [
      shell.p(`${name ? `${shell.escapeHtml(name)}, we` : 'We'} missed you. While you were away the Moon went all the way round your chart. Here is what the next seven days bring.`),
    ],
    sections: [shell.section('The week ahead', w.lines.map((l) => shell.p(shell.escapeHtml(l), 12)).join(''))],
    cta: { label: 'See your week', href: `${weekly.SITE()}/open/week` },
    signoff: 'Your chart is waiting,',
    footer: footer(user),
  });
  return {
    from: weekly.FROM(), to: [user.email.trim()], headers: headers(user),
    subject: `${name ? `${name}, ` : ''}your sky kept moving while you were away 🌙`,
    html,
    text: `${w.lines.join('\n')}\n\nOpen Orbitara: ${weekly.SITE()}/open/week\n\nUnsubscribe: ${weekly.unsubscribeUrl(user.uid)}`,
  };
}

/** The PDF a reader bought, to their own email. Transactional: no unsubscribe gate. */
function reportEmail(user, { title, filename, pdfBase64 }) {
  const name = weekly.firstName(user);
  const safeTitle = String(title || 'Your Orbitara report').slice(0, 120);
  const html = shell.render({
    preheader: `${safeTitle} is attached as a PDF, yours to keep.`,
    plate: null,
    title: 'Your report is here 📜',
    paragraphs: [
      shell.p(`${name ? `${shell.escapeHtml(name)}, thank` : 'Thank'} you for your purchase. 💛`),
      shell.p(`<b>${shell.escapeHtml(safeTitle)}</b> is attached to this email as a PDF. It is yours to keep: save it, print it, or share it with someone you love.`),
      shell.p('You can also open it any time in Orbitara, under Profile.', 0),
    ],
    cta: { label: 'Open Orbitara', href: `${weekly.SITE()}/open/week` },
    signoff: 'Enjoy the read,',
    footer: footer(user, { marketing: false }),
  });
  const file = String(filename || 'Orbitara report.pdf').replace(/[^\w .()-]/g, '').slice(0, 80) || 'Orbitara report.pdf';
  return {
    from: weekly.FROM(), to: [user.email.trim()],
    subject: `📜 ${safeTitle}: your PDF is attached`,
    html,
    text: `Thank you for your purchase. ${safeTitle} is attached as a PDF.\n\nThe Orbitara team`,
    attachments: [{ filename: file.endsWith('.pdf') ? file : `${file}.pdf`, content: pdfBase64 }],
  };
}

// ── Sending ──────────────────────────────────────────────────────────────────

/** One email through Resend (POST /emails; the batch endpoint takes no attachments). */
async function sendOne(message, { fetchImpl = fetch, apiKey = envSecret('RESEND_API_KEY') } = {}) {
  if (!apiKey) throw new Error('RESEND_API_KEY is not set');
  const res = await fetchImpl('https://api.resend.com/emails', {
    method: 'POST',
    headers: { Authorization: `Bearer ${apiKey}`, 'Content-Type': 'application/json' },
    body: JSON.stringify(message),
  });
  if (!res.ok) throw new Error(`Resend ${res.status}: ${(await res.text().catch(() => '')).slice(0, 300)}`);
  return res.json().catch(() => ({}));
}

/** A push to the reader's device, if they have one and allow it now. */
async function pushTo(user, { id, title, body, deepLink }, now = new Date()) {
  if (!user.fcmToken || !notifications.isReachableAccount(user) || notifications.isQuietHoursFor(user, now.getTime())) return false;
  const message = notifications.buildMessage({ id, title, body, deepLink, templateKey: null });
  message.data.type = 'lifecycle';
  const [result] = await notifications.sendToTokens([user.fcmToken], message);
  return !!(result && result.ok);
}

// ── Deciding ─────────────────────────────────────────────────────────────────

/**
 * What one reader is due at [now], or null: birthday first, then the longest absence not yet
 * marked. Pure, so the rules are tested in one place. Acts only in the reader's 9 am hour, and
 * at most once a day.
 */
function dueFor(user, now = new Date()) {
  if (!isActiveAccount(user)) return null;
  const local = localNow(now, user);
  if (local.getUTCHours() !== 9) return null;
  const life = user.lifecycle || {};
  const today = dayKey(local);
  if (life.lastDay === today) return null;
  const bd = weekly.birthDateOf(user);
  if (bd && bd.m === local.getUTCMonth() + 1 && bd.d === local.getUTCDate() && life.birthdayYear !== local.getUTCFullYear()) {
    return 'birthday';
  }
  if (bd) {
    const soon = new Date(local.getTime() + 3 * DAY_MS);
    if (bd.m === soon.getUTCMonth() + 1 && bd.d === soon.getUTCDate() && life.birthdayWeekYear !== soon.getUTCFullYear()) {
      return 'birthdayWeek';
    }
  }
  const last = millis(user.lastActiveAt);
  if (!last) return null;
  const away = (now.getTime() - last) / DAY_MS;
  for (const [kind, days] of [['comeback30', 30], ['comeback10', 10], ['comeback5', 5]]) {
    if (away >= days && life[kind] !== last) return kind;
  }
  return null;
}

async function deliver(user, kind, now, send) {
  const name = weekly.firstName(user);
  let emailed = false;
  let pushed = false;
  if (kind === 'birthday') {
    if (marketingAllowed(user)) { await send(birthdayEmail(user, now)); emailed = true; }
    pushed = await pushTo(user, birthdayPush(name, now), now).catch(() => false);
  } else if (kind === 'birthdayWeek') {
    const day = WEEKDAYS[new Date(localNow(now, user).getTime() + 3 * DAY_MS).getUTCDay()];
    pushed = await pushTo(user, birthdayWeekPush(name, day, now), now).catch(() => false);
    } else if (kind === 'comeback5') {
    const { anchor } = signs(user);
    const sign = weeklySky.siderealSign('Moon', now);
    const house = weeklySky.houseOf(sign, anchor);
    const d = { moonSign: sign, moonHouse: house, mood: weeklySky.MOON_DAYS[sign].mood };
    pushed = await pushTo(user, {
      id: `comeback5-${dayKey(now)}`,
      title: `${name ? `${name}, the` : 'The'} Moon is in ${weeklySky.SIGNS[d.moonSign]} today 🌙`,
      body: `A ${d.mood} day${d.moonHouse ? ` in your ${weeklySky.ordinal(d.moonHouse)} house` : ''}. See what your week holds.`,
      deepLink: 'orbitara://week',
    }, now).catch(() => false);
  } else if (marketingAllowed(user)) {
    await send(comebackEmail(user, kind, now));
    emailed = true;
  }
  return { emailed, pushed };
}

/** The hourly run. Walks every reader in id order; cheap, since it acts only in each reader's 9 am hour. */
async function runLifecycle({ now = new Date(), db = getFirestore(), send = sendOne, budgetMs = 240000 } = {}) {
  const started = Date.now();
  let after = '';
  const counts = { birthday: 0, birthdayWeek: 0, comeback5: 0, comeback10: 0, comeback30: 0, emails: 0, pushes: 0, errors: 0 };
  for (;;) {
    let q = db.collection('users').orderBy(FieldPath.documentId()).limit(PAGE);
    if (after) q = q.startAfter(after);
    const page = await q.get();
    if (page.empty) break;
    for (const doc of page.docs) {
      const user = { uid: doc.id, ...doc.data() };
      const kind = dueFor(user, now);
      if (!kind) continue;
      try {
        const { emailed, pushed } = await deliver(user, kind, now, send);
        const today = dayKey(localNow(now, user));
        const mark = { 'lifecycle.lastDay': today };
        if (kind === 'birthday') mark['lifecycle.birthdayYear'] = localNow(now, user).getUTCFullYear();
        else if (kind === 'birthdayWeek') mark['lifecycle.birthdayWeekYear'] = new Date(localNow(now, user).getTime() + 3 * DAY_MS).getUTCFullYear();
        else mark[`lifecycle.${kind}`] = millis(user.lastActiveAt);
        await doc.ref.update(mark);
        counts[kind] += 1;
        if (emailed) counts.emails += 1;
        if (pushed) counts.pushes += 1;
      } catch (e) {
        counts.errors += 1;
        console.error(`lifecycle ${kind} failed for ${doc.id}:`, e.message);
      }
    }
    after = page.docs[page.docs.length - 1].id;
    if (page.size < PAGE || Date.now() - started > budgetMs) break;
  }
  return counts;
}

/** The welcome email, from the users/{uid} write trigger. Returns true when it was sent. */
async function maybeWelcome(before, after, createdMs, { now = Date.now(), send = sendOne } = {}) {
  if (!after || !hasEmail(after) || !isActiveAccount(after)) return false;
  if ((after.lifecycle || {}).welcomeSentAt || (before && (before.lifecycle || {}).welcomeSentAt)) return false;
  if (before && hasEmail(before)) return false;
  if (!createdMs || now - createdMs > 2 * DAY_MS) return false;
  await send(welcomeEmail(after));
  return true;
}

module.exports = {
  welcomeEmail, birthdayEmail, comebackEmail, reportEmail,
  sendOne, pushTo, dueFor, birthdayPush, birthdayWeekPush, deliver, runLifecycle, maybeWelcome, marketingAllowed,
};
