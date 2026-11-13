/**
 * Editorial content (`content/{id}`, history in `content/{id}/versions/{n}`).
 *
 * Lifecycle: draft → scheduled → published → archived (unpublish returns to draft).
 * Every save and every lifecycle change writes a version snapshot, so "who changed the
 * live horoscope copy, and what did it say before" always has an answer.
 * Scheduled items are published by publishDueContent(), run every 15 minutes.
 */

const crypto = require('node:crypto');
const { getFirestore } = require('firebase-admin/firestore');
const { validator, jsonBytes } = require('../admin/controlUtil');

const TYPES = Object.freeze([
  'daily_card', 'daily_horoscope', 'cosmic_climate', 'celestial_event', 'article', 'guidance',
  'tarot_meaning', 'numerology', 'zodiac', 'home_section', 'explore_section', 'banner', 'paywall_copy',
]);
const STATUSES = Object.freeze(['draft', 'scheduled', 'published', 'archived']);
const LIMITS = Object.freeze({ title: 200, body: 20000, dataBytes: 20000, tags: 20, tag: 40 });
const LOCALE_RE = /^[a-z]{2}(-[A-Z]{2})?$/;
const TAG_RE = /^[a-z0-9][a-z0-9 _-]*$/i;
const MAX_SCHEDULE_AHEAD_MS = 366 * 24 * 3600 * 1000;

function col() {
  return getFirestore().collection('content');
}

/** Validates editable fields. `partial` allows missing fields (PUT). */
function validateContent(body, { partial = false } = {}) {
  const v = validator();
  const b = body || {};
  const out = {};
  if (!partial || b.type !== undefined) out.type = v.oneOf(b.type, 'type', TYPES, { required: true });
  if (!partial || b.title !== undefined) out.title = v.str(b.title, 'title', { required: true, max: LIMITS.title });
  if (!partial || b.body !== undefined) {
    if (b.body === undefined || b.body === null) out.body = '';
    else if (typeof b.body !== 'string') v.fail('body must be text');
    else if (b.body.length > LIMITS.body) v.fail(`body must be at most ${LIMITS.body} characters`);
    else out.body = b.body.replace(/\u0000/g, '');
  }
  if (!partial || b.data !== undefined) {
    const data = b.data === undefined || b.data === null ? {} : b.data;
    if (typeof data !== 'object' || Array.isArray(data)) v.fail('data must be a JSON object');
    else if (jsonBytes(data) > LIMITS.dataBytes) v.fail(`data must be at most ${LIMITS.dataBytes / 1000} KB of JSON`);
    else out.data = JSON.parse(JSON.stringify(data));
  }
  if (!partial || b.locale !== undefined) {
    out.locale = b.locale === undefined || b.locale === null ? 'en' : v.str(b.locale, 'locale', { max: 5, pattern: LOCALE_RE });
  }
  if (!partial || b.tags !== undefined) {
    const tags = b.tags === undefined || b.tags === null ? [] : b.tags;
    if (!Array.isArray(tags)) v.fail('tags must be a list');
    else if (tags.length > LIMITS.tags) v.fail(`at most ${LIMITS.tags} tags`);
    else {
      const clean = tags.map((t, i) => v.str(t, `tags[${i}]`, { required: true, max: LIMITS.tag, pattern: TAG_RE }));
      if (clean.every((t) => typeof t === 'string')) out.tags = [...new Set(clean.map((t) => t.toLowerCase()))];
    }
  }
  for (const key of Object.keys(b)) {
    if (!['type', 'title', 'body', 'data', 'locale', 'tags', 'reason'].includes(key)) {
      v.fail(`Unknown field: ${key} (status changes use /publish, /schedule, /archive, /unpublish)`);
    }
  }
  v.done();
  return out;
}

/** Public item shape (admin view). */
function toItem(id, d) {
  return {
    id,
    type: d.type,
    title: d.title,
    body: d.body || '',
    data: d.data || {},
    status: d.status,
    publishAt: d.publishAtMs ? new Date(d.publishAtMs).toISOString() : null,
    publishedAt: d.publishedAtMs ? new Date(d.publishedAtMs).toISOString() : null,
    locale: d.locale || 'en',
    tags: d.tags || [],
    updatedAt: d.updatedAtMs ? new Date(d.updatedAtMs).toISOString() : null,
    updatedBy: d.updatedBy || null,
    version: d.version || 1,
  };
}

/** What the app sees: no editor identity, no workflow fields. */
function toPublicItem(id, d) {
  return {
    id,
    type: d.type,
    title: d.title,
    body: d.body || '',
    data: d.data || {},
    locale: d.locale || 'en',
    tags: d.tags || [],
    publishedAt: d.publishedAtMs ? new Date(d.publishedAtMs).toISOString() : null,
    version: d.version || 1,
  };
}

/**
 * Applies `change(current)` to an item in a transaction and files a version snapshot.
 * `change` returns the patch, or throws { status, message } to refuse.
 */
async function mutateItem(id, by, action, change) {
  const db = getFirestore();
  const ref = col().doc(id);
  return db.runTransaction(async (t) => {
    const snap = await t.get(ref);
    if (!snap.exists) throw Object.assign(new Error('No content item with that id'), { status: 404 });
    const current = snap.data();
    const patch = change(current);
    const version = (Number(current.version) || 1) + 1;
    const now = Date.now();
    const next = { ...current, ...patch, version, updatedAtMs: now, updatedBy: by };
    t.set(ref, next);
    t.set(ref.collection('versions').doc(String(version).padStart(6, '0')), {
      version, atMs: now, by, action, snapshot: snapshotOf(next),
    });
    return next;
  });
}

function snapshotOf(d) {
  return {
    type: d.type, title: d.title, body: d.body, data: d.data, status: d.status,
    locale: d.locale, tags: d.tags, publishAtMs: d.publishAtMs || null,
  };
}

async function createItem(fields, by) {
  const id = `c_${crypto.randomBytes(8).toString('hex')}`;
  const now = Date.now();
  const doc = {
    ...fields, status: 'draft', publishAtMs: null, publishedAtMs: null,
    version: 1, createdAtMs: now, createdBy: by, updatedAtMs: now, updatedBy: by,
  };
  const ref = col().doc(id);
  await ref.set(doc);
  await ref.collection('versions').doc('000001').set({ version: 1, atMs: now, by, action: 'create', snapshot: snapshotOf(doc) });
  return { id, doc };
}

function refuse(status, message) {
  throw Object.assign(new Error(message), { status });
}

const TRANSITIONS = {
  publish: (cur) => {
    if (cur.status === 'published') refuse(409, 'Already published');
    return { status: 'published', publishedAtMs: Date.now(), publishAtMs: null };
  },
  schedule: (cur, { publishAtMs }) => {
    if (cur.status === 'published') refuse(409, 'Unpublish first, then schedule');
    return { status: 'scheduled', publishAtMs };
  },
  archive: (cur) => {
    if (cur.status === 'archived') refuse(409, 'Already archived');
    return { status: 'archived', publishAtMs: null };
  },
  unpublish: (cur) => {
    if (cur.status !== 'published' && cur.status !== 'scheduled') refuse(409, 'Only published or scheduled items can be unpublished');
    return { status: 'draft', publishAtMs: null };
  },
};

function validatePublishAt(raw) {
  const ms = typeof raw === 'string' ? Date.parse(raw) : NaN;
  if (!Number.isFinite(ms)) refuse(400, 'publishAt must be an ISO date-time');
  if (ms <= Date.now() + 30 * 1000) refuse(400, 'publishAt must be in the future (use publish to go live now)');
  if (ms > Date.now() + MAX_SCHEDULE_AHEAD_MS) refuse(400, 'publishAt must be within a year');
  return ms;
}

/** Publishes scheduled items whose time has come. Returns the number published. */
async function publishDueContent(now = Date.now()) {
  const snap = await col().where('status', '==', 'scheduled').get();
  let published = 0;
  for (const doc of snap.docs) {
    const d = doc.data();
    if (!(Number(d.publishAtMs) <= now)) continue;
    try {
      await mutateItem(doc.id, 'scheduler', 'scheduled_publish', (cur) => {
        if (cur.status !== 'scheduled' || !(Number(cur.publishAtMs) <= now)) refuse(409, 'no longer due');
        return { status: 'published', publishedAtMs: Number(cur.publishAtMs), publishAtMs: null };
      });
      published += 1;
    } catch (error) {
      if (error.status !== 409) console.error(`Scheduled publish failed for ${doc.id}:`, error.message);
    }
  }
  return published;
}

module.exports = {
  TYPES,
  STATUSES,
  LIMITS,
  validateContent,
  toItem,
  toPublicItem,
  mutateItem,
  createItem,
  TRANSITIONS,
  validatePublishAt,
  publishDueContent,
  refuse,
};
