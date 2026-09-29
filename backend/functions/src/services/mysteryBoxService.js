const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const pricing = require('../pricing');
const aiService = require('./aiService');
const budgetService = require('./budgetService');
const streakService = require('./streakService');
const reportWriting = require('./reportWritingService');
const { utcDateId } = require('../time');

/**
 * Streak mystery boxes: a sealed reading the reader earns by keeping a streak.
 *
 *  - `personality` opens on day 15: things about who they are that their chart shows and
 *    they rarely say out loud.
 *  - `relationships` opens on day 30: how they love, what they need, the pattern they
 *    repeat.
 *
 * Every rule that decides whether a box opens lives here, on the server:
 *  - Eligibility is the server's own count of distinct days the account opened the app
 *    (streakService.recordCheckIn), which a client cannot forge, AND the streak the
 *    device reports. A real N-day streak always meets both.
 *  - A box is written once and stored. Opening it again returns the same words and never
 *    calls the model, so it cannot be re-rolled for a better reading or used to run up cost.
 *  - While one request writes a box, a second one is refused (`opening`), so a burst of
 *    taps or a scripted loop cannot start parallel generations.
 *  - At most MAX_ATTEMPTS_PER_DAY failed attempts per box per UTC day.
 *  - The chart facts are validated by the same code as the natal report, and the model's
 *    words are cleaned by the same sanitiser.
 */

const BOXES = {
  personality: { day: 15, title: 'Your personality, unsealed' },
  relationships: { day: 30, title: 'How you love, unsealed' },
};

const COLLECTION = 'mysteryBoxes';
const MODEL = pricing.DEEP_MODEL;
const LOCK_MS = 120_000;
const MAX_ATTEMPTS_PER_DAY = 3;
const TIMEOUT_MS = 70_000;
const MAX_TOKENS = 1400;

class BoxError extends Error {
  constructor(status, code, message, extra = {}) {
    super(message);
    this.status = status;
    this.code = code;
    this.extra = extra;
  }
}

function boxRef(uid, box) {
  return getFirestore().collection('users').doc(uid).collection(COLLECTION).doc(box);
}

function millis(v) {
  if (!v) return 0;
  if (typeof v.toMillis === 'function') return v.toMillis();
  if (typeof v === 'number') return v;
  return 0;
}

/** Public view of one box. Content only once it is open. */
function publicBox(id, data, activeDays) {
  const def = BOXES[id];
  const opened = Boolean(data && data.status === 'open' && data.content);
  return {
    id,
    day: def.day,
    eligible: activeDays >= def.day,
    opened,
    content: opened ? data.content : null,
  };
}

// ─────────────────────────────────────────────────────────────────── prompt

function promptFor(box, facts) {
  const focus = box === 'personality'
    ? [
      'THE BOX: "Your personality, unsealed". The reader earned it with a 15-day streak.',
      'Reveal three things about who they are that their chart shows and they rarely say out loud: a quiet strength they undersell, a contradiction in how they come across versus how they feel inside, and the private way they recharge or protect themselves.',
      'Lean on the Sun, Moon, rising sign (if given), Mercury, Saturn, the element balance and the tightest aspects.',
    ]
    : [
      'THE BOX: "How you love, unsealed". The reader earned it with a 30-day streak.',
      'Reveal three things about them in relationships: what they need to feel safe with someone (and rarely ask for), the pattern they repeat when they are hurt or unsure, and what actually makes them fall for someone.',
      'Lean on Venus, Mars, the Moon, the 7th and 5th houses (if houses are given), and aspects to Venus, Mars and the Moon.',
      'Keep it about their own inner life and patterns; no predictions about a specific person, no advice to leave or stay with anyone.',
    ];

  const system = [
    'You write the hidden reading inside an Orbitara streak mystery box. It should feel like being seen: specific, warm, a little surprising, never flattering for its own sake and never harsh.',
    'Speak to the reader as "you". Use their first name (given as "name") once, in the opening.',
    'Every secret must rest on at least one real placement or aspect from the data, named plainly once ("Your Moon in Scorpio, the part of you that feels, ..."). Never invent a placement. If a house or rising sign is missing, do not mention it.',
    'Speak of tendencies, not certainties: "you probably...", "you may...". No medical, legal or financial advice.',
    'Plain text only: no markdown, no emoji, no bullet points, no calendar dates.',
    'Never use these words: sovereign, sacred, cosmic, divine, portal, manifest, vibration, energy field, karmic, soulmate, destiny, "the universe".',
    ...focus,
    '',
    'Return ONLY a JSON object with exactly these keys:',
    '{"opening": "one or two sentences, about 30 words, naming them and what the box holds",',
    ' "secrets": [',
    '   {"heading": "2 to 5 words", "text": "about 70 words"},',
    '   {"heading": "2 to 5 words", "text": "about 70 words"},',
    '   {"heading": "2 to 5 words", "text": "about 70 words"}],',
    ' "closing": "one sentence, about 20 words, something to try this week"}',
  ].join('\n');

  return { system, user: `DATA:\n${JSON.stringify(facts)}` };
}

function cleanContent(box, raw, facts) {
  const ctx = reportWriting.sanitiseContext('natal', facts);
  const line = (v, words) => reportWriting.trimToWords(reportWriting.sanitiseText(v, ctx, { multiline: false }), words);
  const opening = line(raw.opening, 60);
  const closing = line(raw.closing, 40);
  const secrets = (Array.isArray(raw.secrets) ? raw.secrets : [])
    .slice(0, 3)
    .map((s) => ({
      heading: line(s && s.heading, 8).replace(/[.:;]+$/, ''),
      text: line(s && s.text, 110),
    }))
    .filter((s) => s.heading && s.text && s.text.split(/\s+/).length >= 20);
  if (!opening || secrets.length < 3) throw new Error('The reading came back incomplete');
  return { title: BOXES[box].title, opening, secrets, closing: closing || null };
}

// ─────────────────────────────────────────────────────────────────── flow

/**
 * Claims the right to write a box: refuses while another request holds it, and counts
 * attempts per UTC day. Returns the stored content when the box is already open.
 */
async function claim(uid, box, nowMs) {
  const db = getFirestore();
  const ref = boxRef(uid, box);
  const today = utcDateId(new Date(nowMs));
  return db.runTransaction(async (t) => {
    const doc = await t.get(ref);
    const data = doc.exists ? doc.data() : {};
    if (data.status === 'open' && data.content) return { content: data.content };
    if (data.status === 'writing' && millis(data.lockUntil) > nowMs) {
      throw new BoxError(409, 'opening', 'This box is already opening');
    }
    const attempts = data.attemptDay === today ? Number(data.attempts) || 0 : 0;
    if (attempts >= MAX_ATTEMPTS_PER_DAY) {
      throw new BoxError(429, 'try_tomorrow', 'This box could not be opened today. Try again tomorrow.');
    }
    t.set(ref, {
      status: 'writing',
      lockUntil: nowMs + LOCK_MS,
      attemptDay: today,
      attempts: attempts + 1,
      updatedAt: FieldValue.serverTimestamp(),
    }, { merge: true });
    return { content: null };
  });
}

async function release(uid, box) {
  await boxRef(uid, box).set({ status: 'sealed', lockUntil: 0, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
}

async function store(uid, box, content) {
  await boxRef(uid, box).set({
    status: 'open',
    content,
    lockUntil: 0,
    openedAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  }, { merge: true });
}

async function write(uid, box, facts) {
  const prompt = promptFor(box, facts);
  const result = await aiService.callOpenRouter(MODEL, prompt.user, prompt.system, MAX_TOKENS, {
    temperature: 0.85,
    jsonMode: true,
    timeoutMs: TIMEOUT_MS,
    returnUsage: true,
  });
  const text = typeof result === 'string' ? result : result.text;
  const usage = typeof result === 'string' ? null : result.usage;
  await budgetService.recordSpend({
    uid,
    modelId: MODEL,
    inputTokens: usage ? usage.prompt_tokens : budgetService.estimateTokens(prompt.system + prompt.user),
    outputTokens: usage ? usage.completion_tokens : budgetService.estimateTokens(text),
  }).catch(() => {});
  return cleanContent(box, reportWriting.parseJsonObject(text), facts);
}

/**
 * GET /mystery-box: both boxes with eligibility and, when open, their content.
 */
async function status({ uid, tz, clientStreak }) {
  const tally = await streakService.recordCheckIn(uid, tz, Number.isInteger(clientStreak) ? clientStreak : 0);
  const snaps = await Promise.all(Object.keys(BOXES).map((id) => boxRef(uid, id).get()));
  const boxes = Object.keys(BOXES).map((id, i) => publicBox(id, snaps[i].exists ? snaps[i].data() : null, tally.activeDays));
  return { activeDays: tally.activeDays, boxes };
}

/**
 * POST /mystery-box/open `{ box, currentStreak, facts }`.
 * Returns `{ box, content, replayed }` or throws BoxError.
 */
async function open({ uid, tz, body, nowMs = Date.now() }) {
  const box = typeof body.box === 'string' ? body.box : '';
  // Own keys only: `BOXES['__proto__']` is an object, not undefined.
  const def = Object.prototype.hasOwnProperty.call(BOXES, box) ? BOXES[box] : null;
  if (!def) throw new BoxError(400, 'unknown_box', 'Unknown box');

  const clientStreak = Number(body.currentStreak);
  const streak = Number.isInteger(clientStreak) && clientStreak > 0 ? clientStreak : 0;
  const tally = await streakService.recordCheckIn(uid, tz, streak);
  if (tally.activeDays < def.day || streak < def.day) {
    throw new BoxError(403, 'box_locked', 'This box is still sealed', {
      activeDays: tally.activeDays,
      needed: def.day,
    });
  }

  const claimed = await claim(uid, box, nowMs);
  if (claimed.content) return { box, content: claimed.content, replayed: true };

  let facts;
  try {
    facts = reportWriting.validateFacts('natal', body.facts);
  } catch (err) {
    await release(uid, box);
    throw new BoxError(400, 'invalid_facts', 'Invalid chart facts', { detail: err.message });
  }

  try {
    const content = await write(uid, box, facts);
    await store(uid, box, content);
    return { box, content, replayed: false };
  } catch (err) {
    console.error(`[mystery-box] ${box} failed for ${uid}:`, err.message);
    await release(uid, box);
    throw new BoxError(503, 'unavailable', 'The box could not be opened just now');
  }
}

module.exports = { BOXES, BoxError, status, open, promptFor, cleanContent, MAX_ATTEMPTS_PER_DAY };
