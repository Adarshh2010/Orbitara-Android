'use strict';

/**
 * Writes one reader's notification lines for one day.
 *
 * The app plans each day itself (DailyLoop.kt): which beats, at what times, with
 * hand-written fallback lines. It then sends the facts behind that plan here — sign, today's
 * Moon, their person, the question they asked yesterday, language, country — and this
 * writes lines that sound like a sharp friend who reads charts, not like an app.
 *
 * ## Rules the model is held to (and that `validateItems` enforces after it)
 *
 * - Use only the facts given. No invented transits, dates, predictions or events.
 * - Title <= 42 characters, body <= 100. One idea per notification; leave one thing unsaid.
 * - No emoji, no exclamation marks, no hashtags, none of the words that make a notification
 *   read as generated ("cosmic", "universe", "energy", "journey", "unlock", ...).
 * - The reader's name in at most one line of the day.
 * - Gender is used for grammatical agreement only, never for stereotypes.
 * - Written in the reader's language; country only shapes idiom and time words.
 *
 * ## Cost
 *
 * One small GPT-6 Luna call per reader per day (Gemini Flash if it fails), cached in Firestore at
 * notification_copy/{uid}_{date}, so a retry or a second device costs nothing.
 */

const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const aiService = require('./aiService');
const pricing = require('../pricing');

const BEATS = new Set(['GLANCE', 'CARD', 'SKY', 'PERSON', 'ASK_THREAD', 'STREAK', 'JOURNAL', 'WEEK_AHEAD', 'WIN_BACK']);
const DATE_RE = /^\d{4}-\d{2}-\d{2}$/;
const TIME_RE = /^([01]\d|2[0-3]):[0-5]\d$/;
const TITLE_MAX = 48;
const BODY_MAX = 120;

const BANNED = [
  'cosmic', 'universe', 'energy', 'energies', 'vibe', 'journey', 'unlock', 'delve',
  'manifest', 'embrace', 'celestial', 'divine', 'destiny awaits', 'the stars say',
  "don't miss", 'dont miss', 'act now', 'limited time', '!', '#', '{', '}',
];
const EMOJI_RE = /[\u{1F300}-\u{1FAFF}\u{2600}-\u{27BF}\u{2B50}\u{1F000}-\u{1F2FF}]/u;

const BEAT_BRIEFS = {
  GLANCE: 'Morning. Today\'s reading is ready. If a headline is given, build on it; otherwise name the Moon sign. Make them want the "why". Opens the Today screen.',
  CARD: 'Their tarot card for today is waiting, unrevealed. Never name a card. Opens the daily card.',
  SKY: 'A real sky fact from eventToday, eventTomorrow or moonSign (only what is given). Say what it changes for them. Opens the sky.',
  PERSON: 'Evening, about the reader and their person (use the person\'s first name). Relationship angle tied to the Moon sign if given. Opens Ask.',
  ASK_THREAD: 'They asked something recently (recentQuestions / openLoop). Invite them back to it; quote at most 6 words of it. Opens Ask.',
  STREAK: 'Night. They have not opened today and their streak (given) ends at midnight. True deadline, no guilt. Opens Today.',
  JOURNAL: 'Night reflection prompt: one line about how today really went. Opens the journal.',
  WEEK_AHEAD: 'Sunday evening. Their week ahead is ready to read. Opens Ask.',
  WIN_BACK: 'They have been away daysAway days. Warm, specific, zero guilt. The Moon changes sign about every 2.3 days; you may use that. Opens Today.',
};

function str(v, max) {
  return typeof v === 'string' ? v.replace(/\s+/g, ' ').trim().slice(0, max) : '';
}

/** Keeps only the fields the prompt uses, bounded, so a client cannot stuff the prompt. */
function sanitizeFacts(body = {}) {
  const facts = {
    date: DATE_RE.test(body.date) ? body.date : '',
    timezone: str(body.timezone, 60),
    country: /^[A-Z]{2}$/.test(body.country || '') ? body.country : '',
    language: str(body.language, 30) || 'English',
    name: str(body.name, 24),
    gender: str(body.gender, 20),
    sign: str(body.sign, 16),
    moonSign: str(body.moonSign, 16),
    moonChangesSignToday: body.moonChangesSignToday === true,
    streak: Number.isFinite(body.streak) ? Math.max(0, Math.min(5000, Math.floor(body.streak))) : 0,
    daysAway: Number.isFinite(body.daysAway) ? Math.max(0, Math.min(365, Math.floor(body.daysAway))) : 0,
    person: str(body.person, 24),
    headline: str(body.headline, 120),
    openLoop: str(body.openLoop, 160),
    recentQuestions: Array.isArray(body.recentQuestions)
      ? body.recentQuestions.slice(0, 2).map((q) => ({ text: str(q && q.text, 200), category: str(q && q.category, 30) })).filter((q) => q.text)
      : [],
    eventToday: body.eventToday ? { title: str(body.eventToday.title, 80), subtitle: str(body.eventToday.subtitle, 120), impact: str(body.eventToday.impact, 240) } : null,
    eventTomorrow: body.eventTomorrow ? { title: str(body.eventTomorrow.title, 80), subtitle: str(body.eventTomorrow.subtitle, 120), impact: str(body.eventTomorrow.impact, 240) } : null,
    beats: Array.isArray(body.beats)
      ? body.beats
        .filter((b) => b && BEATS.has(b.beat))
        .slice(0, 5)
        .map((b) => ({ beat: b.beat, time: TIME_RE.test(b.time || '') ? b.time : '' }))
      : [],
  };
  return facts;
}

function buildPrompt(facts) {
  const system = [
    'You write the push notifications for Orbitara, a premium astrology app, for one reader for one day.',
    'Voice: a sharp, warm friend who reads charts. Plain words, specific, a little wry. Never sound like an app or a marketer.',
    'Each notification makes one point and leaves one thing unsaid, so the reader wants to tap.',
    'Use ONLY the facts provided. Never invent transits, dates, events, predictions, cards or outcomes.',
    `Title at most 42 characters. Body at most 100 characters. Sentence case.`,
    'No emoji. No exclamation marks. No hashtags. No questions in every line. Never use: cosmic, universe, energy, vibes, journey, unlock, delve, manifest, embrace, celestial, divine.',
    'Use the reader\'s name in at most one notification of the day.',
    'Gender is for grammatical agreement only; never stereotype by gender.',
    `Write in ${facts.language}. If the language is English and country is IN, natural Indian English is fine. Country only affects idiom, never facts.`,
    'Return JSON: {"items":[{"beat":"<BEAT>","title":"...","body":"..."}]} with exactly one item per requested beat, in the same order.',
  ].join(' ');

  const briefs = facts.beats.map((b) => `- ${b.beat}${b.time ? ` at ${b.time}` : ''}: ${BEAT_BRIEFS[b.beat]}`).join('\n');
  const known = { ...facts };
  delete known.beats;
  const user = `Reader facts (JSON):\n${JSON.stringify(known)}\n\nWrite these notifications:\n${briefs}`;
  return { system, user };
}

function acceptable(title, body) {
  const t = str(title, 200);
  const b = str(body, 400);
  if (t.length < 4 || t.length > TITLE_MAX || b.length < 8 || b.length > BODY_MAX) return false;
  const joined = `${t} ${b}`.toLowerCase();
  if (EMOJI_RE.test(joined)) return false;
  return !BANNED.some((w) => joined.includes(w));
}

/** Keeps the items that answer a requested beat and pass the style rules. */
function validateItems(raw, facts) {
  const wanted = new Set(facts.beats.map((b) => b.beat));
  const items = Array.isArray(raw && raw.items) ? raw.items : Array.isArray(raw) ? raw : [];
  const seen = new Set();
  const out = [];
  let nameUses = 0;
  for (const it of items) {
    if (!it || !wanted.has(it.beat) || seen.has(it.beat)) continue;
    const title = str(it.title, 200);
    const body = str(it.body, 400);
    if (!acceptable(title, body)) continue;
    if (facts.name && `${title} ${body}`.includes(facts.name)) {
      nameUses += 1;
      if (nameUses > 1) continue;
    }
    seen.add(it.beat);
    out.push({ beat: it.beat, title, body });
  }
  return out;
}

function parseJson(text) {
  const cleaned = String(text || '').trim().replace(/^```(?:json)?/i, '').replace(/```$/, '').trim();
  return JSON.parse(cleaned);
}

/**
 * @returns {{status:number, body:object}}
 */
/**
 * The client names the day, and the day is the cache key, so it must be today in some time
 * zone: server UTC date ±1. Otherwise a scripted client could ask for a fresh generation per
 * call by inventing dates.
 */
function isPlausibleDate(date, nowMs = Date.now()) {
  const t = Date.parse(`${date}T12:00:00Z`);
  if (!Number.isFinite(t)) return false;
  return Math.abs(t - nowMs) <= 36 * 3_600_000;
}

async function handleNotificationCopy({ uid, body, db = null, generate = null, nowMs = Date.now(), takeQuota = null }) {
  const facts = sanitizeFacts(body);
  if (!facts.date || facts.beats.length === 0) return { status: 400, body: { error: 'date and beats are required' } };
  if (!isPlausibleDate(facts.date, nowMs)) return { status: 400, body: { error: 'date must be today' } };

  const store = db || getFirestore();
  const ref = store.collection('notification_copy').doc(`${uid}_${facts.date}`);
  const cached = await ref.get().catch(() => null);
  if (cached && cached.exists) {
    const data = cached.data() || {};
    const items = Array.isArray(data.items) ? data.items.filter((i) => facts.beats.some((b) => b.beat === i.beat)) : [];
    if (items.length) return { status: 200, body: { items, cached: true } };
  }

  // A cache miss costs a model call: bounded per user per UTC day, whatever the dates sent.
  if (takeQuota && !(await takeQuota())) return { status: 429, body: { error: 'copy limit reached for today' } };

  const { system, user } = buildPrompt(facts);
  // GPT-6 Luna writes the lines for well under a tenth of a cent; Gemini Flash takes over only
  // when Luna fails or returns nothing usable.
  const viaGemini = (s, u) => aiService.callGemini({
    contents: [{ role: 'user', parts: [{ text: u }] }],
    systemInstruction: { parts: [{ text: s }] },
    generationConfig: { temperature: 0.85, maxOutputTokens: 600, responseMimeType: 'application/json' },
  }, 'notificationCopy');
  const viaLuna = (s, u) => aiService.callOpenRouter(pricing.NOTIFICATION_MODEL, u, s, 600, { jsonMode: true, timeoutMs: 25_000 });
  const runs = generate ? [generate] : [viaLuna, viaGemini];

  let items = [];
  for (const run of runs) {
    try {
      items = validateItems(parseJson(await run(system, user)), facts);
    } catch (err) {
      console.warn('[notificationCopy] generation failed:', err.message);
      items = [];
    }
    if (items.length) break;
  }
  if (items.length === 0) return { status: 503, body: { error: 'copy unavailable' } };

  await ref.set({
    uid,
    items,
    createdAt: FieldValue.serverTimestamp(),
    // Read by a TTL policy on this collection; the copy is useless after the day it is for.
    expireAt: new Date(Date.parse(`${facts.date}T00:00:00Z`) + 3 * 86_400_000),
  }).catch(() => {});
  return { status: 200, body: { items, cached: false } };
}

module.exports = {
  handleNotificationCopy,
  sanitizeFacts,
  buildPrompt,
  validateItems,
  acceptable,
  isPlausibleDate,
  BEATS,
};
