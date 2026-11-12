/**
 * The website's two lists, both POSTed from the site:
 *  - the beta list (`/`): an email and which phone it is for, in `waitlist/`;
 *  - investors and partners (`/partners`): a name and an email or phone, in `partner_interest/`.
 *
 * It is its own small function rather than a route on `api`, because `api` deliberately
 * refuses every browser origin (see createApp's CORS note) and this is the one public,
 * unauthenticated write the site makes. Keeping it apart means the website origins are
 * allowed here and nowhere else, and a flood of sign-ups can only scale this function.
 *
 * One document per address (the sha256 of the email or phone), so sending twice updates the
 * same entry instead of adding a second one. Admin SDK only: no client can read either list.
 */

const crypto = require('node:crypto');
const express = require('express');
const cors = require('cors');
const helmet = require('helmet');
const { rateLimit, ipKeyGenerator } = require('express-rate-limit');
const { getFirestore, FieldValue } = require('firebase-admin/firestore');

const ALLOWED_ORIGINS = new Set([
  'https://myorbitara.app',
  'https://www.myorbitara.app',
  'https://orbitara.app',
  'https://www.orbitara.app',
  'https://astrocat-22bb8.web.app',
  'https://astrocat-22bb8.firebaseapp.com',
]);
const LOCAL_ORIGIN_RE = /^http:\/\/(localhost|127\.0\.0\.1)(:\d+)?$/;

const PLATFORMS = new Set(['android', 'ios']);
// Deliberately loose: one @, a dot in the domain, no spaces. The real check is the
// invitation email arriving.
const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const MAX_EMAIL = 254;
const PHONE_RE = /^\+?[\d\s\-().]{7,24}$/;
const MAX_NAME = 120;

function allowOrigin(origin) {
  if (!origin) return true;
  if (ALLOWED_ORIGINS.has(origin)) return true;
  return process.env.FUNCTIONS_EMULATOR === 'true' && LOCAL_ORIGIN_RE.test(origin);
}

/** Returns `{ email, platform }` or `{ error }` with a sentence the site can show as is. */
function parseSignup(body) {
  const rawEmail = typeof body?.email === 'string' ? body.email.trim() : '';
  if (!rawEmail) return { error: 'Please enter your email address.' };
  if (rawEmail.length > MAX_EMAIL || !EMAIL_RE.test(rawEmail)) {
    return { error: 'That email address doesn’t look right.' };
  }
  const platform = typeof body?.platform === 'string' ? body.platform : '';
  if (!PLATFORMS.has(platform)) return { error: 'Choose Android or iPhone.' };
  return { email: rawEmail.toLowerCase(), platform };
}

/** Returns `{ name, contact, contactType }` or `{ error }`, like parseSignup. */
function parsePartner(body) {
  const name = typeof body?.name === 'string' ? body.name.trim().replace(/\s+/g, ' ') : '';
  if (!name) return { error: 'Please enter your name.' };
  if (name.length > MAX_NAME) return { error: 'That name is too long.' };
  const contact = typeof body?.contact === 'string' ? body.contact.trim() : '';
  if (!contact) return { error: 'Please enter an email or phone number.' };
  if (contact.includes('@')) {
    if (contact.length > MAX_EMAIL || !EMAIL_RE.test(contact)) return { error: 'That email address doesn’t look right.' };
    return { name, contact: contact.toLowerCase(), contactType: 'email' };
  }
  const digits = contact.replace(/\D/g, '');
  if (!PHONE_RE.test(contact) || digits.length < 7 || digits.length > 15) {
    return { error: 'That doesn’t look like an email or phone number.' };
  }
  return { name, contact: `${contact.startsWith('+') ? '+' : ''}${digits}`, contactType: 'phone' };
}

/** Creates the entry, or refreshes `update` on it when the same address sends again. */
async function saveOnce(collection, key, create, update) {
  const ref = getFirestore().collection(collection).doc(crypto.createHash('sha256').update(key).digest('hex'));
  await getFirestore().runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    if (snap.exists) {
      tx.update(ref, { ...update, updatedAt: FieldValue.serverTimestamp() });
    } else {
      tx.set(ref, {
        ...create,
        source: 'website',
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });
    }
  });
}

function createWaitlistApp() {
  const app = express();
  app.disable('x-powered-by');
  app.set('trust proxy', 1);
  app.use(helmet());
  app.use(cors({
    origin: (origin, done) => done(null, allowOrigin(origin)),
    methods: ['POST'],
    allowedHeaders: ['Content-Type'],
    maxAge: 86400,
  }));
  app.use(express.json({ limit: '4kb' }));

  // A person signs up once; a few retries for a typo is plenty.
  const limiter = rateLimit({
    windowMs: 15 * 60 * 1000,
    limit: 8,
    message: { error: 'Too many tries. Please wait a few minutes.' },
    standardHeaders: true,
    legacyHeaders: false,
    keyGenerator: (req) => ipKeyGenerator(req.ip),
  });

  // A sign-up from another site, or the hidden field a person never fills (answered as if it
  // worked, so a bot learns nothing). Returns true when the request is already answered.
  function refused(req, res) {
    if (!allowOrigin(req.get('origin'))) {
      res.status(403).json({ error: 'Not allowed' });
      return true;
    }
    if (typeof req.body?.company === 'string' && req.body.company.trim()) {
      res.status(200).json({ ok: true });
      return true;
    }
    return false;
  }

  function route(path, parse, store) {
    app.post(path, limiter, async (req, res) => {
      if (refused(req, res)) return undefined;
      const entry = parse(req.body);
      if (entry.error) return res.status(400).json({ error: entry.error });
      try {
        await store(entry);
      } catch (err) {
        console.error(`Website list write failed (${req.path}):`, err?.message);
        return res.status(500).json({ error: 'Something went wrong on our side. Please try again.' });
      }
      return res.status(200).json({ ok: true });
    });
  }

  // Deployed as its own function the paths are "/" and "/partners"; "/waitlist" serves
  // local runs and tests.
  route(['/', '/waitlist'], parseSignup, ({ email, platform }) => saveOnce('waitlist', email,
    { email, platform }, { platform }));
  route(['/partners', '/waitlist/partners'], parsePartner, ({ name, contact, contactType }) => saveOnce('partner_interest', contact,
    { name, contact, contactType }, { name }));

  app.use((req, res) => res.status(404).json({ error: 'Not found' }));
  // eslint-disable-next-line no-unused-vars
  app.use((err, req, res, next) => {
    if (err?.type === 'entity.too.large') return res.status(413).json({ error: 'Request body too large' });
    if (err?.type === 'entity.parse.failed') return res.status(400).json({ error: 'Malformed JSON body' });
    console.error('Unhandled waitlist error:', err?.message);
    return res.status(500).json({ error: 'Internal error' });
  });

  return app;
}

module.exports = { createWaitlistApp, parseSignup, parsePartner, allowOrigin };
