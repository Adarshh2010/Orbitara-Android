/**
 * Sample responses for visual QA. Loaded ONLY when the URL has ?mock=1, and the shell shows
 * a "Sample data — not live" banner the whole time. Nothing here is real.
 * Add &role=analyst (or support, content_editor, super_admin) to preview permission hiding.
 */

/* ------------------------------------------------------------------ helpers */

let seed = 20261005;
function rnd() { seed = (seed * 1664525 + 1013904223) % 4294967296; return seed / 4294967296; }
const ri = (a, b) => Math.floor(a + rnd() * (b - a + 1));
const pick = (arr) => arr[Math.floor(rnd() * arr.length)];
const round2 = (n) => Math.round(n * 100) / 100;
const NOW = Date.now();
const iso = (msAgo) => new Date(NOW - msAgo).toISOString();
const dayIso = (daysAgo) => new Date(NOW - daysAgo * 86400000).toISOString().slice(0, 10);
const MIN = 60000; const HOUR = 3600000; const DAY = 86400000;
const hex = (n) => Array.from({ length: n }, () => '0123456789abcdef'[ri(0, 15)]).join('');
const uidGen = () => Array.from({ length: 28 }, () => 'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz0123456789'[ri(0, 57)]).join('');
const m = (value, previous) => ({ value, previous, deltaPct: previous ? round2(((value - previous) / previous) * 100) : null, status: 'ok' });

const PERMISSIONS = ['dashboard.read', 'analytics.read', 'users.read', 'users.pii', 'users.block', 'users.delete', 'users.export', 'payments.read', 'payments.manage', 'payments.grant', 'reports.read', 'reports.manage', 'ai.read', 'engine.read', 'engine.test', 'content.read', 'content.write', 'content.publish', 'notifications.read', 'notifications.write', 'notifications.send', 'paywall.read', 'paywall.write', 'flags.read', 'flags.write', 'config.read', 'config.write', 'support.read', 'system.read', 'security.read', 'security.manage', 'audit.read', 'data.manage'];
const ROLES = [
  { key: 'owner', label: 'Owner', permissions: [...PERMISSIONS] },
  { key: 'super_admin', label: 'Super Admin', permissions: PERMISSIONS.filter((p) => p !== 'security.manage') },
  { key: 'support', label: 'Support', permissions: ['dashboard.read', 'users.read', 'users.block', 'payments.read', 'payments.manage', 'reports.read', 'reports.manage', 'support.read', 'notifications.read', 'system.read'] },
  { key: 'content_editor', label: 'Content Editor', permissions: ['dashboard.read', 'content.read', 'content.write', 'content.publish', 'notifications.read', 'notifications.write', 'paywall.read', 'flags.read', 'config.read'] },
  { key: 'analyst', label: 'Analyst', permissions: ['dashboard.read', 'analytics.read', 'payments.read', 'reports.read', 'ai.read', 'engine.read', 'notifications.read', 'paywall.read', 'flags.read', 'system.read'] },
];
const roleParam = new URLSearchParams(location.search).get('role');
const ROLE = ROLES.find((r) => r.key === roleParam) || ROLES[0];

/* ------------------------------------------------------------------ fixtures */

const FIRST = ['Priya', 'Arjun', 'Ananya', 'Rohan', 'Kavya', 'Vikram', 'Isha', 'Aditya', 'Meera', 'Karan', 'Sneha', 'Rahul', 'Diya', 'Nikhil', 'Pooja', 'Siddharth', 'Neha', 'Aarav', 'Riya', 'Dev', 'Emma', 'Liam', 'Sofia', 'Noah', 'Maya', 'Lucas', 'Zara', 'Omar', 'Hana', 'Leo'];
const LAST = ['Sharma', 'Patel', 'Iyer', 'Reddy', 'Nair', 'Gupta', 'Kapoor', 'Menon', 'Das', 'Joshi', 'Verma', 'Rao', 'Singh', 'Bose', 'Mehta', 'Carter', 'Silva', 'Khan', 'Tanaka', 'Moreau'];
const COUNTRIES = ['IN', 'IN', 'IN', 'IN', 'IN', 'US', 'US', 'GB', 'AE', 'CA', 'AU', 'SG', 'NP'];
const SIGNS = ['Aries', 'Taurus', 'Gemini', 'Cancer', 'Leo', 'Virgo', 'Libra', 'Scorpio', 'Sagittarius', 'Capricorn', 'Aquarius', 'Pisces'];
const VERSIONS = ['1.8.2', '1.8.1', '1.8.0', '1.7.4'];
const DEVICES = ['Pixel 8', 'Galaxy S23', 'Redmi Note 13', 'OnePlus 12', 'iPhone 15', 'iPhone 13', 'Galaxy A54', 'Vivo V29'];

const PRODUCTS = [
  { productId: 'orbitara_pro_weekly', label: 'Pro · Weekly', type: 'subscription', usd: 2.99, period: 'weekly' },
  { productId: 'orbitara_pro_monthly', label: 'Pro · Monthly', type: 'subscription', usd: 7.99, period: 'monthly' },
  { productId: 'orbitara_pro_yearly', label: 'Pro · Yearly', type: 'subscription', usd: 39.99, period: 'yearly' },
  { productId: 'report_natal', label: 'Natal chart report', type: 'one_time', usd: 4.99 },
  { productId: 'report_compatibility', label: 'Compatibility report', type: 'one_time', usd: 3.99 },
  { productId: 'report_forecast_2027', label: 'Forecast 2027', type: 'one_time', usd: 5.99 },
  { productId: 'questions_10', label: '10 questions', type: 'consumable', usd: 1.99 },
];

const users = Array.from({ length: 146 }, (_, i) => {
  const f = pick(FIRST); const l = pick(LAST);
  const signupAgo = ri(0, 120) * DAY + ri(0, 23) * HOUR;
  const sub = rnd() < 0.12 ? 'pro' : rnd() < 0.05 ? 'trial' : rnd() < 0.06 ? 'expired' : 'free';
  const status = i % 41 === 7 ? 'blocked' : i % 53 === 11 ? 'deleted' : 'active';
  const country = pick(COUNTRIES);
  return {
    uid: uidGen(), name: `${f} ${l}`, email: `${f.toLowerCase()}.${l.toLowerCase()}${ri(1, 99)}@example.com`,
    signupAt: iso(signupAgo), lastActiveAt: iso(Math.min(signupAgo, ri(0, 14) * DAY + ri(0, 600) * MIN)),
    country, platform: rnd() < 0.82 ? 'android' : 'ios', appVersion: pick(VERSIONS), subscription: sub, status, device: pick(DEVICES),
    sign: pick(SIGNS),
  };
}).sort((a, b) => b.signupAt.localeCompare(a.signupAt));

const purchases = Array.from({ length: 180 }, () => {
  const u = pick(users.filter((x) => x.status !== 'deleted'));
  const p = pick(PRODUCTS);
  const inr = u.country === 'IN';
  const r = rnd();
  const status = r < 0.86 ? 'completed' : r < 0.91 ? 'refunded' : r < 0.96 ? 'failed' : 'pending';
  return {
    id: hex(20), transactionId: rnd() < 0.8 ? `GPA.${ri(3300, 3399)}-${ri(1000, 9999)}-${ri(1000, 9999)}-${ri(10000, 99999)}` : `${ri(200000000000000, 299999999999999)}`,
    uid: u.uid, userEmail: u.email, productId: p.productId, productLabel: p.label,
    amount: inr ? Math.round(p.usd * 83 / 10) * 10 - 1 : p.usd, currency: inr ? 'INR' : u.country === 'GB' ? 'GBP' : 'USD', amountUsd: p.usd,
    at: iso(ri(0, 40) * DAY + ri(0, 1400) * MIN), store: u.platform === 'ios' ? 'app_store' : 'play_store',
    status, eventType: p.type === 'subscription' ? 'INITIAL_PURCHASE' : 'NON_RENEWING_PURCHASE', environment: 'production',
  };
}).sort((a, b) => b.at.localeCompare(a.at));

const REPORT_TYPES = ['compatibility', 'natal', 'forecast2027', 'partner_change'];
const jobs = Array.from({ length: 128 }, (_, i) => {
  const u = pick(users);
  const r = rnd();
  const status = i < 2 ? 'generating' : i < 4 ? 'queued' : r < 0.78 ? 'delivered' : r < 0.86 ? 'generated' : r < 0.95 ? 'failed' : 'cancelled';
  const created = iso(i * 37 * MIN + ri(0, 30) * MIN);
  const gen = ['delivered', 'generated'].includes(status) ? ri(14000, 62000) : status === 'failed' ? ri(3000, 90000) : null;
  return {
    id: `rj_${hex(16)}`, uid: u.uid, userEmail: u.email, type: pick(REPORT_TYPES), status, createdAt: created, updatedAt: created,
    paid: rnd() < 0.8, generationMs: gen, delivery: status === 'delivered' ? 'delivered' : status === 'failed' ? 'failed' : 'pending',
    model: rnd() < 0.85 ? 'claude-sonnet-4-5' : 'gemini-2.5-flash', promptVersion: pick(['report@1a2b3c4d', 'report@9f8e7d6c']), engineVersion: 'calc-2026.09.2',
    costUsd: gen ? round2(0.012 + rnd() * 0.05) : null, attempts: status === 'failed' ? ri(1, 3) : 1,
    error: status === 'failed' ? pick(['Model timeout after 90 s', 'Provider returned 529 (overloaded)', 'Ephemeris lookup failed: missing birth time zone', 'Output failed validation: section "Career" empty']) : undefined,
  };
});

const templates = [
  ['morning', 'Your sky this morning', 'The Moon moves into {moonSign}. See what it means for you today.', 'orbitara://today'],
  ['evening', 'A quiet minute tonight', 'Look back on today with one reflection question.', 'orbitara://journal'],
  ['relationship', 'Between you and {partner}', 'Venus touches your shared chart this week.', 'orbitara://compatibility'],
  ['ask', 'You have a question waiting', 'Ask anything about your chart — your answer cites the exact placement.', 'orbitara://ask'],
  ['tarot', 'Your card is ready', 'Draw today’s card and read what it reflects.', 'orbitara://tarot'],
  ['daily_card', 'Today’s card', '{cardName}: {oneLine}', 'orbitara://daily-card'],
  ['compatibility', 'Your compatibility report is ready', 'See where you meet and where you differ.', 'orbitara://reports'],
  ['forecast2027', '2027, month by month', 'Your forecast is ready to read.', 'orbitara://reports/forecast2027'],
  ['purchase', 'Thank you', 'Pro is active. Everything is unlocked.', 'orbitara://pro'],
  ['reengagement', 'The sky kept moving', 'A lot changed in your chart since your last visit.', 'orbitara://today'],
].map(([key, title, body, deepLink], i) => ({ id: `tpl_${key}`, key, title, body, deepLink, active: i !== 7, updatedAt: iso(ri(1, 40) * DAY) }));

const campaigns = [
  { id: 'cmp_1', name: 'Win-back · 14 days inactive', templateId: 'tpl_reengagement', audience: { preset: 'inactive_days', inactiveDays: 14 }, schedule: { type: 'daily', time: '19:30', timezone: 'user' }, status: 'scheduled', stats: { targeted: 2310, sent: 2288, delivered: null, opened: 214, clicked: 168, converted: 21 } },
  { id: 'cmp_2', name: 'Compatibility nudge', templateId: 'tpl_compatibility', audience: { preset: 'viewed_compat_no_purchase' }, schedule: { type: 'once', at: iso(-2 * DAY), timezone: 'Asia/Kolkata' }, status: 'draft', stats: { targeted: 0, sent: 0, delivered: 0, opened: 0, clicked: 0, converted: 0 } },
  { id: 'cmp_3', name: 'Diwali forecast launch', templateId: 'tpl_forecast2027', audience: { preset: 'all', country: 'IN' }, schedule: { type: 'once', at: iso(9 * DAY), timezone: 'Asia/Kolkata' }, status: 'sent', stats: { targeted: 18420, sent: 18102, delivered: null, opened: 2104, clicked: 1488, converted: 162 } },
  { id: 'cmp_4', name: 'Chart reminder', templateId: '', title: 'Your chart is waiting', body: 'You saved your birth details — open your chart in one tap.', deepLink: 'orbitara://chart', audience: { preset: 'profile_no_chart' }, schedule: { type: 'daily', time: '10:00', timezone: 'user' }, status: 'paused', stats: { targeted: 940, sent: 902, delivered: null, opened: 133, clicked: 101, converted: 0 } },
].map((c) => {
  const t = templates.find((x) => x.id === c.templateId);
  return { title: t ? t.title : '', body: t ? t.body : '', deepLink: t ? t.deepLink : '', frequencyCapHours: 24, respectQuietHours: true, ...c };
});

const contentItems = [
  ['daily_card', 'The Star — renewal', 'published'], ['daily_horoscope', 'Leo · 5 October', 'published'], ['cosmic_climate', 'Mercury enters Libra', 'published'],
  ['celestial_event', 'Full Moon in Aries', 'scheduled'], ['article', 'What your Moon sign actually measures', 'published'], ['article', 'Rahu and Ketu, without the fear', 'draft'],
  ['guidance', 'When a reading feels generic', 'published'], ['tarot_meaning', 'Three of Cups', 'published'], ['numerology', 'Life path 7', 'published'],
  ['zodiac', 'Scorpio overview', 'published'], ['home_section', 'Today · hero', 'published'], ['explore_section', 'Learn the basics', 'draft'],
  ['banner', 'Forecast 2027 is here', 'scheduled'], ['paywall_copy', 'Pro — evidence-first copy', 'draft'], ['article', 'Houses explained in five minutes', 'archived'],
].map(([type, title, status], i) => ({
  id: `c_${hex(10)}`, type, title, status, body: `${title}. This is placeholder body text used only in sample mode to check the layout of the editor and preview.`,
  data: type === 'daily_card' ? { card: 'The Star', arcana: 'major' } : type === 'daily_horoscope' ? { sign: 'Leo', date: dayIso(0) } : {},
  publishAt: status === 'scheduled' ? iso(-ri(1, 6) * DAY) : undefined, locale: i % 5 === 3 ? 'hi' : 'en', tags: i % 3 ? ['evergreen'] : ['daily', 'sky'],
  updatedAt: iso(ri(1, 300) * HOUR), updatedBy: pick(['binod@example.com', 'editor@example.com']), version: ri(1, 7),
}));

const flags = [
  ['palmistry', 'Palm reading', true, 100, 'Camera-based palm lines reading.'],
  ['forecast2027', 'Forecast 2027', true, 100, 'Paid yearly forecast report.'],
  ['sound', 'Ambient sound', true, 50, 'Soundscapes in meditation and journal.'],
  ['orba', 'Orba companion', false, 0, 'Conversational companion (private beta).'],
  ['journal', 'Journal', true, 100, 'Daily reflection journal.'],
  ['tarot', 'Tarot', true, 100, 'Daily card and spreads.'],
  ['compatibility', 'Compatibility', true, 100, 'Partner compatibility and reports.'],
  ['new_ai_model', 'New AI model', true, 10, 'Route a share of Ask traffic to the newer model.'],
].map(([key, label, enabled, rollout, description]) => ({ key, label, enabled, rollout, description, updatedAt: iso(ri(1, 30) * DAY), updatedBy: 'binod@example.com' }));

const placements = {
  pro: { headline: 'Every reading, with its receipt', subtitle: 'Unlimited questions, full chart and reports — each one names the placement it came from.', benefits: ['Unlimited Ask, with sources', 'Full Vedic birth chart', 'Daily guidance tuned to your transits', 'Compatibility for any partner'], cta: 'Start Pro', productOrder: ['orbitara_pro_yearly', 'orbitara_pro_monthly', 'orbitara_pro_weekly'], priceDisplay: 'per_week', trialMessaging: '3 days free, then billed yearly. Cancel anytime in Play Store.', enabled: true },
  compatibility: { headline: 'See where you meet', subtitle: 'A full compatibility report for the two of you.', benefits: ['Synastry across 9 bodies', 'Strengths and friction, explained', 'Yours to keep'], cta: 'Unlock report', productOrder: ['report_compatibility'], priceDisplay: 'total', trialMessaging: '', enabled: true },
  natal: { headline: 'Your chart, read in full', subtitle: '', benefits: ['30 pages', 'Houses, yogas and dashas'], cta: 'Get my report', productOrder: ['report_natal'], priceDisplay: 'total', trialMessaging: '', enabled: true },
  ask: { headline: 'Keep asking', subtitle: 'You’ve used today’s free questions.', benefits: ['10 more questions', 'Every answer cites your chart'], cta: 'Get 10 questions', productOrder: ['questions_10', 'orbitara_pro_weekly'], priceDisplay: 'total', trialMessaging: '', enabled: true },
  forecast2027: { headline: '2027, month by month', subtitle: '', benefits: ['12 monthly chapters', 'Key transit dates'], cta: 'Unlock forecast', productOrder: ['report_forecast_2027'], priceDisplay: 'total', trialMessaging: '', enabled: true },
  tarot: { headline: 'Deeper spreads', subtitle: '', benefits: ['Celtic cross', 'Saved readings'], cta: 'Start Pro', productOrder: ['orbitara_pro_monthly'], priceDisplay: 'per_month', trialMessaging: '', enabled: false },
};
const experiments = [
  { id: 'exp_1', name: 'Pro headline: receipt vs. outcome', placement: 'pro', status: 'running', variants: [{ id: 'A', weight: 50, overrides: {} }, { id: 'B', weight: 50, overrides: { headline: 'Know what your chart actually says' } }], startedAt: iso(9 * DAY), stoppedAt: null },
  { id: 'exp_2', name: 'Weekly first in product order', placement: 'pro', status: 'stopped', variants: [{ id: 'A', weight: 50, overrides: {} }, { id: 'B', weight: 50, overrides: { productOrder: ['orbitara_pro_weekly', 'orbitara_pro_yearly'] } }], startedAt: iso(40 * DAY), stoppedAt: iso(20 * DAY) },
];

const config = {
  minSupportedVersionCode: 180, latestVersionCode: 182, maintenance: { enabled: false, message: '' },
  announcement: { enabled: true, title: 'Forecast 2027 is here', body: 'Your year, month by month.', link: 'orbitara://reports/forecast2027', level: 'info' },
  supportEmail: 'support@example.com', privacyUrl: 'https://example.com/privacy', termsUrl: 'https://example.com/terms',
  featureDefaults: { showStreaks: true, journalPrompts: true }, notificationDefaults: { morningTime: '08:00', eveningEnabled: true, maxPerDay: 2 },
};

const admins = [
  { email: 'binod@example.com', role: 'owner', roleLabel: 'Owner', active: true, addedBy: null, addedAt: iso(200 * DAY), lastLoginAt: iso(12 * MIN) },
  { email: 'support.lead@example.com', role: 'support', roleLabel: 'Support', active: true, addedBy: 'binod@example.com', addedAt: iso(60 * DAY), lastLoginAt: iso(5 * HOUR) },
  { email: 'editor@example.com', role: 'content_editor', roleLabel: 'Content Editor', active: true, addedBy: 'binod@example.com', addedAt: iso(45 * DAY), lastLoginAt: iso(2 * DAY) },
  { email: 'growth@example.com', role: 'analyst', roleLabel: 'Analyst', active: true, addedBy: 'binod@example.com', addedAt: iso(30 * DAY), lastLoginAt: iso(26 * HOUR) },
  { email: 'old.contractor@example.com', role: 'super_admin', roleLabel: 'Super Admin', active: false, addedBy: 'binod@example.com', addedAt: iso(120 * DAY), lastLoginAt: iso(70 * DAY) },
];

const AUDIT_ACTIONS = [['paywall.update', 'paywall:pro', 'Testing evidence-first headline'], ['users.block', 'user:', 'Chargeback fraud pattern'], ['flags.update', 'flag:new_ai_model', 'Ramp to 10% after eval'], ['reports.retry', 'report:rj_', 'Provider outage resolved'], ['content.publish', 'content:c_', ''], ['notifications.send', 'campaign:cmp_3', 'Diwali launch'], ['users.reveal', 'user:', 'Ticket 482: wrong ascendant'], ['payments.grant', 'user:', 'Refund dispute goodwill'], ['config.update', 'config:app', 'Raise min version for crash fix'], ['security.key.rotated', 'key:REVENUECAT_SECRET', 'Quarterly rotation']];
const audit = Array.from({ length: 64 }, (_, i) => {
  const [action, tgt, reason] = AUDIT_ACTIONS[i % AUDIT_ACTIONS.length];
  const a = pick(admins.slice(0, 4));
  return { id: hex(12), at: iso(i * 97 * MIN + ri(0, 60) * MIN), actorEmail: a.email, actorRole: a.role, action, target: tgt.endsWith(':') || tgt.endsWith('_') ? `${tgt}${tgt.startsWith('user') ? pick(users).uid : hex(10)}` : tgt, reason, ip: `103.${ri(10, 250)}.${ri(1, 250)}.${ri(1, 250)}`, userAgent: pick(['Mozilla/5.0 (Macintosh; Intel Mac OS X 14_5) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/129.0 Safari/537.36', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/129.0 Safari/537.36', 'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/129.0 Mobile Safari/537.36']), meta: {} };
});

const engineTests = [
  { id: 't1', name: 'Delhi 1990 reference', birth: { date: '1990-08-15', time: '06:30', lat: 28.6139, lon: 77.209, tzOffset: 5.5 }, expected: { Sun: 'Cancer', Moon: 'Taurus', Ascendant: 'Leo' }, lastRun: { at: iso(3 * HOUR), passed: true, results: {} } },
  { id: 't2', name: 'Mumbai 1985 night birth', birth: { date: '1985-01-23', time: '23:10', lat: 19.076, lon: 72.8777, tzOffset: 5.5 }, expected: { Sun: 'Capricorn', Moon: 'Scorpio' }, lastRun: { at: iso(3 * HOUR), passed: true, results: {} } },
  { id: 't3', name: 'London DST edge', birth: { date: '2001-03-25', time: '01:30', lat: 51.5072, lon: -0.1276, tzOffset: 0 }, expected: { Sun: 'Pisces', Moon: 'Aquarius' }, lastRun: { at: iso(3 * HOUR), passed: false, results: {} } },
  { id: 't4', name: 'New York 1978', birth: { date: '1978-11-02', time: '14:05', lat: 40.7128, lon: -74.006, tzOffset: -5 }, expected: {}, lastRun: null },
];

/* ------------------------------------------------------------------ helpers for routes */

const rangeDays = (r) => (r === 'today' ? 1 : r === '30d' ? 30 : r === '90d' ? 90 : 7);
function paginate(items, q) {
  const limit = Math.min(100, Number(q.limit) || 50);
  const start = Number(q.cursor) || 0;
  const page = items.slice(start, start + limit);
  return { items: page, nextCursor: start + limit < items.length ? String(start + limit) : null, total: items.length };
}
function health(state, detail) { return { state, detail }; }
const revenueSeries = Array.from({ length: 30 }, (_, i) => {
  const d = 29 - i; const wk = [1.12, 0.95, 0.9, 0.93, 1.0, 1.18, 1.3][new Date(NOW - d * DAY).getDay()];
  const gross = round2((240 + i * 4.2 + ri(-40, 60)) * wk);
  return { date: dayIso(d), grossUsd: gross, refundsUsd: round2(rnd() < 0.5 ? ri(0, 18) + rnd() : 0), dau: Math.round((2350 + i * 18 + ri(-120, 140)) * (wk > 1.1 ? 1.06 : 1)) };
});

function userDetail(u) {
  const ps = purchases.filter((p) => p.uid === u.uid);
  const active = u.subscription === 'pro' || u.subscription === 'trial';
  return {
    account: { uid: u.uid, name: u.name, email: u.email, signupAt: u.signupAt, lastActiveAt: u.lastActiveAt, device: u.device, platform: u.platform, appVersion: u.appVersion, country: u.country, status: u.status, blockedReason: u.status === 'blocked' ? 'Repeated chargebacks across three accounts' : undefined },
    astrology: { hasBirthProfile: true, chartStatus: 'ready', zodiacSign: u.sign },
    behavior: { lastSessionAt: u.lastActiveAt, featuresUsed: [['daily_reading', 64], ['ask', 23], ['tarot', 17], ['compatibility', 4], ['journal', 9], ['chart', 12]].map(([feature, count]) => ({ feature, count, lastAt: iso(ri(1, 200) * HOUR) })), questionsAsked: 23, reportsGenerated: jobs.filter((j) => j.uid === u.uid).length || 1, notificationInteractions: { received: 48, opened: 11 } },
    monetization: { activeSubscription: active ? { productId: 'orbitara_pro_yearly', period: 'yearly', expiresAt: iso(-210 * DAY), willRenew: u.subscription === 'pro' } : null, purchases: ps.filter((p) => p.status !== 'refunded'), refunds: ps.filter((p) => p.status === 'refunded'), revenueUsd: round2(ps.filter((p) => p.status === 'completed').reduce((a, p) => a + p.amountUsd, 0)), questionBalance: 7 },
    support: { tickets: [], reportFailures: jobs.filter((j) => j.uid === u.uid && j.status === 'failed').map((j) => ({ jobId: j.id, type: j.type, at: j.createdAt, error: j.error })), accountStatus: u.status },
  };
}

function timeline(u) {
  return [
    { at: iso(2 * HOUR), kind: 'question', title: 'Asked a question', detail: 'Feature: ask · answered in 4.1 s' },
    { at: iso(5 * HOUR), kind: 'notification', title: 'Opened “Your sky this morning”', detail: 'Template: morning' },
    { at: iso(26 * HOUR), kind: 'report_delivered', title: 'Compatibility report delivered', detail: 'Job rj_3f9a… · 31.2 s' },
    { at: iso(26 * HOUR + 2 * MIN), kind: 'report_generated', title: 'Compatibility report generated', detail: 'claude-sonnet-4-5 · report@1a2b3c4d' },
    { at: iso(26 * HOUR + 3 * MIN), kind: 'report_started', title: 'Report started', detail: null },
    { at: iso(26 * HOUR + 4 * MIN), kind: 'revenuecat', title: 'RevenueCat: NON_RENEWING_PURCHASE', detail: 'report_compatibility · ₹329 · Google Play' },
    { at: iso(26 * HOUR + 5 * MIN), kind: 'purchase', title: 'Purchased Compatibility report', detail: null },
    { at: iso(26 * HOUR + 7 * MIN), kind: 'paywall', title: 'Saw compatibility paywall', detail: 'Variant A' },
    { at: iso(9 * DAY), kind: 'chart', title: 'Opened birth chart', detail: null },
    { at: iso(9 * DAY + 4 * MIN), kind: 'birth_profile', title: 'Saved birth profile', detail: 'Birth details stored (hidden)' },
    { at: u.signupAt, kind: 'signup', title: 'Signed up with Google', detail: `${u.device} · v${u.appVersion}` },
  ];
}

let recentLogin = false; // first sensitive action in a session asks for re-confirmation
function needsRecent() {
  if (recentLogin) return null;
  recentLogin = true;
  return { status: 401, body: { error: 'Please confirm it is you: sign in again to continue.', reauth: true } };
}
const reasonCheck = (b) => (!b || String(b.reason || '').trim().length < 8 ? { status: 400, body: { error: 'A reason of at least 8 characters is required' } } : null);

/* ------------------------------------------------------------------ routes */

const R = [];
const on = (method, pattern, fn) => R.push({ method, re: new RegExp(`^${pattern.replace(/:[a-zA-Z]+/g, '([^/]+)')}$`), fn });

on('GET', '/me', () => ({ email: ROLE.key === 'owner' ? 'binod@example.com' : `${ROLE.key}@example.com`, name: ROLE.key === 'owner' ? 'Binod' : `Sample ${ROLE.label}`, role: ROLE.key, roleLabel: ROLE.label, permissions: ROLE.permissions, sessionStartedAt: iso(42 * MIN) }));
on('POST', '/security/session-ping', () => ({ ok: true }));

on('GET', '/overview', (q) => {
  const n = rangeDays(q.range);
  const s = (base) => Math.round(base * n * (0.92 + rnd() * 0.16));
  const rev = round2(revenueSeries.slice(-n).reduce((a, r) => a + r.grossUsd, 0));
  const installs = s(690);
  return {
    kpis: {
      revenueUsd: m(rev, round2(rev * 0.89)), activeUsers: m(n === 1 ? 2861 : n === 7 ? 7420 : 15880, n === 1 ? 2710 : n === 7 ? 7010 : 15020), newUsers: m(s(520), s(500)),
      newPurchases: m(s(31), s(29)), proSubscribers: m(1284, 1236), reportsGenerated: m(s(46), s(44)), questionsAsked: m(s(1840), s(1700)),
      failedPayments: m(s(2), s(3)), failedReports: m(s(3), s(2)),
      notificationDelivery: { value: null, status: 'not_connected', hint: 'FCM delivery receipts are not exported. Enable BigQuery export for Cloud Messaging.' },
    },
    funnel: [['Installs', installs], ['Activated', Math.round(installs * 0.66)], ['Paywall', Math.round(installs * 0.35)], ['Purchase', Math.round(installs * 0.046)], ['Pro', Math.round(installs * 0.031)]].map(([step, value]) => ({ step, value })),
    revenueSeries: revenueSeries.map((r) => ({ date: r.date, amountUsd: r.grossUsd })),
    activeSeries: revenueSeries.map((r) => ({ date: r.date, dau: r.dau })),
    health: { api: health('healthy', 'p95 410 ms · 0.2% errors'), ai: health('warning', 'Fallback rate 6.2% in the last hour'), reports: health('healthy', 'Queue 3 · none stuck'), payments: health('healthy', 'Webhook last event 4 min ago'), fcm: health('unknown', 'Delivery receipts not connected') },
    alerts: [
      { id: 'a1', severity: 'warning', title: 'AI fallback rate above 5%', detail: 'Primary model returned 529 for 41 of 660 Ask requests in the last hour.', link: '#/ai' },
      { id: 'a2', severity: 'critical', title: '3 report jobs failed today', detail: 'Two timed out at 90 s; one failed output validation.', link: '#/reports?status=failed' },
      { id: 'a3', severity: 'info', title: 'API key rotation due', detail: 'REVENUECAT_SECRET was last rotated 94 days ago.', link: '#/security?tab=keys' },
    ],
    generatedAt: new Date().toISOString(),
  };
});

on('GET', '/realtime', () => ({
  usersOnline: ri(96, 140), reportsGenerating: ri(1, 4), aiRequestsLast5m: ri(48, 80), apiFailuresLast5m: ri(0, 3), paymentFailuresLast24h: 2,
  backendLatencyMsP50: ri(140, 190), backendLatencyMsP95: ri(380, 520),
  errorAlerts: [{ at: iso(6 * MIN), route: 'POST /ai/ask', message: 'Upstream 529 overloaded (fell back to secondary model)', count: 12 }, { at: iso(31 * MIN), route: 'POST /reports/compatibility', message: 'Generation timeout after 90000 ms', count: 2 }],
  series: Array.from({ length: 60 }, (_, i) => ({ minute: iso((59 - i) * MIN), requests: ri(140, 260), errors: rnd() < 0.15 ? ri(1, 4) : 0, p50: ri(130, 200) })),
}));

on('GET', '/revenue', () => {
  const sum = (n) => round2(revenueSeries.slice(-n).reduce((a, r) => a + r.grossUsd, 0));
  return {
    today: m(revenueSeries[29].grossUsd, revenueSeries[28].grossUsd), d7: m(sum(7), round2(sum(14) - sum(7))), d30: m(sum(30), round2(sum(30) * 0.9)), lifetime: { value: 41286.4, status: 'ok' },
    mrr: m(6820.5, 6410.2), arpu: m(0.43, 0.41), arppu: m(9.84, 9.7), conversionRate: m(0.046, 0.043),
    refunds: m(round2(revenueSeries.reduce((a, r) => a + r.refundsUsd, 0)), 141.2), churnRate: m(0.061, 0.066),
    series: revenueSeries.map((r) => ({ date: r.date, grossUsd: r.grossUsd, refundsUsd: r.refundsUsd })),
    byProduct: PRODUCTS.map((p) => { const c = ri(20, 420); return { productId: p.productId, label: p.label, count: c, amountUsd: round2(c * p.usd) }; }),
    source: 'webhook',
  };
});

on('GET', '/analytics/dimensions', () => ({ countries: ['IN', 'US', 'GB', 'AE', 'CA', 'AU', 'SG', 'NP'], appVersions: VERSIONS, sources: ['organic', 'google_ads', 'instagram', 'referral', 'aso'], platforms: ['android', 'ios'] }));
on('GET', '/analytics/funnel', (q) => {
  const k = q.country === 'IN' ? 0.68 : q.country ? 0.08 : 1;
  const base = Math.round(14820 * k);
  const steps = [['Acquisition', [['install', 'Install', 1], ['first_open', 'First open', 0.94], ['signup', 'Sign up', 0.71]]], ['Activation', [['birth_profile', 'Birth profile saved', 0.61], ['chart_viewed', 'Chart viewed', 0.52], ['first_insight', 'First insight', 0.47]]], ['Engagement', [['ask', 'Asked a question', 0.31], ['tarot', 'Tarot', 0.24], ['compatibility', 'Compatibility', 0.17], ['journal', 'Journal', 0.09], ['daily_card', 'Daily card', 0.38]]], ['Monetization', [['paywall_viewed', 'Paywall viewed', 0.35], ['checkout_started', 'Checkout started', 0.081], ['purchase', 'Purchase', 0.046]]]];
  let prev = null;
  return { stages: steps.map(([group, ss]) => ({ group, steps: ss.map(([key, label, r]) => { const users = Math.round(base * r); const out = { key, label, users, conversionFromPrev: prev ? round2(users / prev) : null }; prev = users; return out; }) })) };
});
on('GET', '/analytics/retention', () => {
  const cohorts = Array.from({ length: 14 }, (_, i) => {
    const age = i; const size = ri(380, 640);
    const d1 = round2(0.38 + rnd() * 0.08); const d3 = round2(d1 * (0.62 + rnd() * 0.08)); const d7 = round2(d3 * (0.7 + rnd() * 0.08)); const d30 = round2(d7 * (0.55 + rnd() * 0.1));
    return { cohortDate: dayIso(age), size, d1: age >= 1 ? d1 : null, d3: age >= 3 ? d3 : null, d7: age >= 7 ? d7 : null, d30: age >= 30 ? d30 : null };
  });
  return { cohorts, average: { d1: 0.41, d3: 0.27, d7: 0.2, d30: null } };
});
on('GET', '/analytics/revenue', () => ({ revenuePerInstall: m(0.52, 0.48), revenuePerActivated: m(0.86, 0.8), revenuePerPayer: m(11.3, 10.9), subscriptionConversion: m(0.031, 0.029), reportPurchaseConversion: { value: null, status: 'no_data', hint: 'Needs report_paywall_viewed events from app 1.8.2+' } }));
on('GET', '/analytics/breakdown', (q) => {
  const keys = { country: ['IN', 'US', 'GB', 'AE', 'CA', 'AU', 'SG', 'NP'], appVersion: VERSIONS, source: ['organic', 'aso', 'instagram', 'google_ads', 'referral'], platform: ['android', 'ios'] }[q.dimension] || ['IN'];
  const mult = q.metric === 'revenue' ? 3.1 : q.metric === 'purchase' ? 0.05 : q.metric === 'paywall_viewed' ? 0.35 : q.metric === 'activated' ? 0.66 : 1;
  return { rows: keys.map((key, i) => ({ key, value: q.metric === 'revenue' ? round2(9800 / (i + 1.2) * mult / 3) : Math.round((9800 / (i + 1.2)) * mult) })) };
});

on('GET', '/ai', (q) => {
  const n = rangeDays(q.range); const hours = n === 1 ? 24 : Math.min(72, n * 24);
  const series = Array.from({ length: hours }, (_, i) => { const d = new Date(NOW - (hours - 1 - i) * HOUR); const req = ri(90, 260); return { hour: d.toISOString().slice(0, 13), requests: req, failures: rnd() < 0.3 ? ri(1, 9) : 0, avgLatencyMs: ri(2100, 4200), costUsd: round2(req * 0.0042) }; });
  const total = series.reduce((a, s) => a + s.requests, 0); const fails = series.reduce((a, s) => a + s.failures, 0); const cost = round2(series.reduce((a, s) => a + s.costUsd, 0));
  return {
    totals: { requests: total, success: total - fails, failures: fails, avgLatencyMs: 3120, avgCostUsd: round2(cost / total * 1000) / 1000, totalCostUsd: cost, tokensIn: total * 2850, tokensOut: total * 610, fallbackRate: 0.038 },
    byModel: [{ model: 'claude-sonnet-4-5', requests: Math.round(total * 0.78), failures: Math.round(fails * 0.7), avgLatencyMs: 3300, costUsd: round2(cost * 0.86) }, { model: 'claude-haiku-4-5', requests: Math.round(total * 0.18), failures: Math.round(fails * 0.2), avgLatencyMs: 1450, costUsd: round2(cost * 0.09) }, { model: 'gemini-2.5-flash', requests: Math.round(total * 0.04), failures: Math.round(fails * 0.1), avgLatencyMs: 1900, costUsd: round2(cost * 0.05) }],
    byFeature: [['ask', 0.52], ['daily_reading', 0.21], ['report', 0.08], ['tarot', 0.1], ['compatibility', 0.06], ['journal', 0.03]].map(([feature, sh]) => ({ feature, requests: Math.round(total * sh), failures: Math.round(fails * sh), costUsd: round2(cost * sh) })),
    series,
    promptVersions: [{ feature: 'ask', version: '1a2b3c4d', firstSeenAt: iso(5 * HOUR + 40 * MIN) }, { feature: 'report', version: '9f8e7d6c', firstSeenAt: iso(2 * DAY) }, { feature: 'daily_reading', version: '77aa01be', firstSeenAt: iso(4 * DAY) }, { feature: 'ask', version: 'c0ffee12', firstSeenAt: iso(11 * DAY) }],
    recentFailures: [{ at: iso(6 * MIN), feature: 'ask', model: 'claude-sonnet-4-5', error: '529 overloaded — served by fallback' }, { at: iso(48 * MIN), feature: 'report', model: 'claude-sonnet-4-5', error: 'Timeout after 90 s' }, { at: iso(3 * HOUR), feature: 'tarot', model: 'claude-haiku-4-5', error: 'Output failed JSON schema: missing "card"' }],
  };
});

on('GET', '/system', () => ({
  overall: health('warning', 'AI fallback above threshold'),
  sections: {
    backend: { uptimePct: 99.97, errorRatePct: 0.21, latencyP50Ms: 162, latencyP95Ms: 410, health: health('healthy', 'All routes responding') },
    database: { readLatencyMs: 38, health: health('healthy', 'Firestore reads normal') },
    ai: { errorRatePct: 1.4, costTodayUsd: 18.42, providers: [{ name: 'Anthropic', health: health('warning', '529s') }, { name: 'Google', health: health('healthy', '') }], health: health('warning', 'Primary provider overloaded intermittently') },
    payments: { revenuecat: health('healthy', 'Last webhook 4 min ago'), store: health('healthy', ''), failedLast24h: 2, health: health('healthy', '') },
    reports: { queueLength: 3, failedLast24h: 3, stuck: 0, health: health('healthy', '') },
    notifications: { fcm: health('unknown', 'Delivery receipts not connected'), deliveryFailuresLast24h: null, health: health('unknown', 'Sends succeed; delivery cannot be confirmed yet') },
  },
  checkedAt: new Date().toISOString(),
}));

on('GET', '/users', (q) => {
  const term = String(q.q || '').toLowerCase();
  let list = users.filter((u) => {
    if (term) {
      const f = q.field || 'any';
      const hay = f === 'uid' ? u.uid.toLowerCase() : f === 'email' ? u.email : f === 'name' ? u.name.toLowerCase() : `${u.uid.toLowerCase()} ${u.email} ${u.name.toLowerCase()}`;
      if (!hay.includes(term)) return false;
    }
    if (q.status && u.status !== q.status) return false;
    if (q.subscription && u.subscription !== q.subscription) return false;
    if (q.country && u.country !== q.country) return false;
    if (q.signupFrom && u.signupAt.slice(0, 10) < q.signupFrom) return false;
    if (q.signupTo && u.signupAt.slice(0, 10) > q.signupTo) return false;
    return true;
  });
  const sort = q.sort || 'newest';
  if (sort === 'oldest') {
    list.sort((a, b) => (a.signupAt || '').localeCompare(b.signupAt || ''));
  } else if (sort === 'last_active') {
    list.sort((a, b) => (b.lastActiveAt || '').localeCompare(a.lastActiveAt || '') || (b.signupAt || '').localeCompare(a.signupAt || ''));
  } else {
    list.sort((a, b) => (b.signupAt || '').localeCompare(a.signupAt || ''));
  }
  list = list.map(({ device, sign, ...rest }) => rest);
  return paginate(list, q);
});
on('GET', '/users/:uid', (q, b, [uid]) => { const u = users.find((x) => x.uid === uid); return u ? userDetail(u) : { status: 404, body: { error: 'User not found' } }; });
on('GET', '/users/:uid/timeline', (q, b, [uid]) => { const u = users.find((x) => x.uid === uid) || users[0]; return { events: timeline(u) }; });
on('POST', '/users/:uid/reveal', (q, b) => reasonCheck(b) || needsRecent() || { birthDate: '1994-07-21', birthTime: '05:42', birthPlace: 'Pune, Maharashtra, India' });
on('POST', '/users/:uid/block', (q, b, [uid]) => { const r = reasonCheck(b); if (r) return r; const u = users.find((x) => x.uid === uid); if (u) u.status = 'blocked'; return { status: 'blocked' }; });
on('POST', '/users/:uid/unblock', (q, b, [uid]) => { const r = reasonCheck(b); if (r) return r; const u = users.find((x) => x.uid === uid); if (u) u.status = 'active'; return { status: 'active' }; });
on('POST', '/users/:uid/delete', (q, b, [uid]) => { const r = reasonCheck(b) || needsRecent(); if (r) return r; if (b.confirm !== uid) return { status: 400, body: { error: 'Confirmation does not match' } }; const u = users.find((x) => x.uid === uid); if (u) u.status = 'deleted'; return { status: 'deleted', hardDeleteAfter: iso(-30 * DAY) }; });
on('POST', '/users/:uid/restore', (q, b, [uid]) => { const r = reasonCheck(b); if (r) return r; const u = users.find((x) => x.uid === uid); if (u) u.status = 'active'; return { status: 'active' }; });
on('POST', '/users/:uid/export', (q, b, [uid]) => reasonCheck(b) || needsRecent() || { data: { sample: true, uid, note: 'Sample export — not real data' } });

on('GET', '/payments/purchases', (q) => paginate(purchases.filter((p) => (!q.status || p.status === q.status) && (!q.productId || p.productId.includes(q.productId)) && (!q.from || p.at.slice(0, 10) >= q.from) && (!q.to || p.at.slice(0, 10) <= q.to)), q));
on('GET', '/payments/refunds', (q) => paginate(purchases.filter((p) => p.status === 'refunded'), q));
on('GET', '/payments/failed', (q) => paginate(purchases.filter((p) => p.status === 'failed'), q));
on('GET', '/payments/subscriptions', () => {
  const subs = users.filter((u) => u.subscription !== 'free').map((u) => { const p = pick(PRODUCTS.slice(0, 3)); const st = u.subscription === 'pro' ? (rnd() < 0.85 ? 'active' : 'cancelled') : u.subscription === 'trial' ? 'trial' : 'expired'; return { uid: u.uid, userEmail: u.email, productId: p.productId, period: p.period, status: st, startedAt: u.signupAt, expiresAt: iso(st === 'expired' ? ri(1, 40) * DAY : -ri(2, 300) * DAY), willRenew: st === 'active' || st === 'trial' }; });
  return { counts: { weekly: 212, monthly: 486, yearly: 586, active: 1284, trial: 96, cancelled: 141, expired: 388 }, items: subs };
});
on('GET', '/payments/products', () => ({ items: PRODUCTS.map((p) => { const n = ri(30, 420); return { productId: p.productId, label: p.label, type: p.type, purchases: n, revenueUsd: round2(n * p.usd), refunds: ri(0, 9) }; }) }));
on('POST', '/payments/users/:uid/verify', () => ({ revenuecat: { entitlements: ['pro'], activeSubscriptions: ['orbitara_pro_yearly'], nonSubscriptions: ['report_compatibility'] }, app: { isPro: false, natalChartUnlocked: false, forecast2027Unlocked: false, compatibilityUnlocked: true }, consistent: false, differences: ['RevenueCat has an active “pro” entitlement but the app has isPro = false'] }));
on('POST', '/payments/users/:uid/resync', (q, b) => reasonCheck(b) || { before: { isPro: false, natalChartUnlocked: false, compatibilityUnlocked: true }, after: { isPro: true, natalChartUnlocked: false, compatibilityUnlocked: true } });
on('POST', '/payments/users/:uid/grant', (q, b) => reasonCheck(b) || needsRecent() || { granted: { id: hex(8), grant: b.grant, expiresAt: b.expiresAt || null } });
on('GET', '/payments/revenuecat-link/:uid', (q, b, [uid]) => ({ url: `https://app.revenuecat.com/customers/sample/${uid}` }));

on('GET', '/reports', (q) => paginate(jobs.filter((j) => (!q.type || j.type === q.type) && (!q.status || j.status === q.status)), q));
on('GET', '/reports/health', () => ({ total: 412, generatedPct: 95.4, failedPct: 3.4, stuckPct: 0.5, avgGenerationMs: 31800, stuckThresholdMin: 10, byType: [{ type: 'compatibility', total: 214, failed: 6, stuck: 1 }, { type: 'natal', total: 98, failed: 4, stuck: 1 }, { type: 'forecast2027', total: 82, failed: 3, stuck: 0 }, { type: 'partner_change', total: 18, failed: 1, stuck: 0 }] }));
on('GET', '/reports/:id', (q, b, [id]) => {
  const j = jobs.find((x) => x.id === id) || jobs[5];
  const t0 = new Date(j.createdAt).getTime();
  const logs = [{ at: new Date(t0).toISOString(), level: 'info', message: 'Job queued (paid, RevenueCat transaction verified)' }, { at: new Date(t0 + 2000).toISOString(), level: 'info', message: `Engine ${j.engineVersion}: chart computed in 84 ms` }, { at: new Date(t0 + 2500).toISOString(), level: 'info', message: `Prompt ${j.promptVersion} → ${j.model}` }];
  if (j.status === 'failed') logs.push({ at: new Date(t0 + 60000).toISOString(), level: 'warn', message: 'Attempt 1 failed, retrying with backoff' }, { at: new Date(t0 + 92000).toISOString(), level: 'error', message: j.error });
  else if (j.generationMs) logs.push({ at: new Date(t0 + j.generationMs).toISOString(), level: 'info', message: `Generated 9 sections in ${(j.generationMs / 1000).toFixed(1)} s` });
  if (j.status === 'delivered') logs.push({ at: new Date(t0 + (j.generationMs || 0) + 1500).toISOString(), level: 'info', message: 'Delivered: push sent and report visible in app' });
  return { ...j, logs, input: { type: j.type, partnerCount: j.type === 'compatibility' ? 2 : 1, locale: 'en', hasBirthTime: true } };
});
on('POST', '/reports/:id/retry', (q, b, [id]) => reasonCheck(b) || { job: { ...(jobs.find((x) => x.id === id) || {}), status: 'queued' } });
on('POST', '/reports/:id/regenerate', (q, b, [id]) => reasonCheck(b) || { job: { ...(jobs.find((x) => x.id === id) || {}), status: 'queued' } });
on('POST', '/reports/:id/cancel', (q, b, [id]) => reasonCheck(b) || { job: { ...(jobs.find((x) => x.id === id) || {}), status: 'cancelled' } });
on('GET', '/reports/:id/content', () => ({ sections: [{ title: 'Where you meet', body: 'Sample text. Your Moons sit in the same element, which the report would explain using the exact degrees.' }, { title: 'Where you differ', body: 'Sample text for layout checking only.' }] }));

on('GET', '/support/diagnose/:uid', (q, b, [uid]) => {
  const u = users.find((x) => x.uid === uid) || users[0];
  return {
    checks: [
      { question: 'Why didn’t Pro activate?', verdict: 'problem', explanation: 'RevenueCat shows an active yearly subscription, but the app flag isPro is false. The webhook for this purchase arrived before the user record existed.', evidence: ['RevenueCat INITIAL_PURCHASE · orbitara_pro_yearly · 26 h ago', 'users/{uid}.isPro = false', 'Fix: Users → Resync'] },
      { question: 'Was the report delivered?', verdict: 'ok', explanation: 'The compatibility report was generated in 31.2 s and the delivery push was sent.', evidence: ['Job rj_3f9a… delivered'] },
      { question: 'Are notifications reaching the device?', verdict: 'unknown', explanation: 'Sends succeeded, but delivery receipts are not connected, so delivery cannot be confirmed.', evidence: ['Last send: morning template, 5 h ago'] },
      { question: 'Can the user sign in?', verdict: u.status === 'blocked' ? 'problem' : 'ok', explanation: u.status === 'blocked' ? 'The account is blocked by an admin.' : 'Account active, last sign-in 2 h ago with Google.', evidence: [] },
    ],
    timeline: timeline(u),
  };
});

on('GET', '/security/admins', () => ({ items: admins, roles: ROLES, permissions: PERMISSIONS }));
on('POST', '/security/admins', (q, b) => { const r = reasonCheck(b) || needsRecent(); if (r) return r; const role = ROLES.find((x) => x.key === b.role) || ROLES[2]; admins.push({ email: b.email, role: role.key, roleLabel: role.label, active: true, addedBy: 'binod@example.com', addedAt: new Date().toISOString(), lastLoginAt: null }); return { ok: true }; });
on('POST', '/security/admins/:email/deactivate', (q, b, [email]) => { const r = reasonCheck(b); if (r) return r; const a = admins.find((x) => x.email === decodeURIComponent(email)); if (a) a.active = false; return { ok: true }; });
on('GET', '/security/audit', (q) => paginate(audit.filter((e) => (!q.actor || e.actorEmail.includes(q.actor)) && (!q.action || e.action.includes(q.action)) && (!q.target || e.target.includes(q.target))), q));
on('GET', '/security/sessions', () => ({ items: [
  { email: 'binod@example.com', uid: 'own1', ip: '103.21.58.12', userAgent: audit[0].userAgent, startedAt: iso(42 * MIN), lastSeenAt: iso(0), current: true },
  { email: 'binod@example.com', uid: 'own1', ip: '49.36.120.8', userAgent: 'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/129.0 Mobile Safari/537.36', startedAt: iso(20 * HOUR), lastSeenAt: iso(3 * HOUR), current: false },
  { email: 'support.lead@example.com', uid: 'sup1', ip: '122.171.4.90', userAgent: 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/129.0 Safari/537.36', startedAt: iso(5 * HOUR), lastSeenAt: iso(14 * MIN), current: false },
] }));
on('POST', '/security/sessions/:uid/revoke', (q, b) => reasonCheck(b) || { ok: true });
on('GET', '/security/keys', () => ({ items: [
  { name: 'REVENUECAT_SECRET', purpose: 'RevenueCat REST API', configured: true, lastRotatedAt: iso(94 * DAY), rotationDueAt: iso(4 * DAY) },
  { name: 'REVENUECAT_WEBHOOK_AUTH', purpose: 'Webhook authorization header', configured: true, lastRotatedAt: iso(40 * DAY), rotationDueAt: iso(-50 * DAY) },
  { name: 'ANTHROPIC_API_KEY', purpose: 'Primary AI provider', configured: true, lastRotatedAt: iso(21 * DAY), rotationDueAt: iso(-69 * DAY) },
  { name: 'GEMINI_API_KEY', purpose: 'Fallback AI provider', configured: true, lastRotatedAt: null, rotationDueAt: null },
  { name: 'ASTRO_PROVIDER_KEY', purpose: 'Cross-check ephemeris provider', configured: false, lastRotatedAt: null, rotationDueAt: null },
] }));
on('POST', '/security/keys/:name/rotated', (q, b) => reasonCheck(b) || { ok: true });
on('GET', '/security/settings', () => ({ mfaRequired: false, sessionHours: 12, rateLimits: { adminRequestsPer15Min: 1500, userAskPerDay: 20 } }));

on('GET', '/data/collections', () => ({ items: [['users', 'Users', 18602], ['profiles', 'Birth profiles', 15544], ['reports', 'Report jobs', 4120], ['purchases', 'Payment events', 6233], ['subscriptions', 'Subscriptions', 2495], ['notifications', 'Notification deliveries', null], ['ai_jobs', 'AI calls (30 d)', 48812], ['content', 'Content', 15]].map(([key, label, count]) => ({ key, label, count })) }));
on('GET', '/data/:key', (q, b, [key]) => paginate(key === 'users' ? users.map((u) => ({ id: u.uid, country: u.country, platform: u.platform, appVersion: u.appVersion, signupAt: u.signupAt, status: u.status })) : jobs.map((j) => ({ id: j.id, type: j.type, status: j.status, createdAt: j.createdAt, paid: j.paid, costUsd: j.costUsd })), q));
on('POST', '/data/purge-deleted-users', (q, b) => reasonCheck(b) || needsRecent() || { purged: 0 });

on('GET', '/content', (q) => ({ items: contentItems.filter((c) => (!q.type || c.type === q.type) && (!q.status || c.status === q.status) && (!q.q || c.title.toLowerCase().includes(String(q.q).toLowerCase()))) }));
on('GET', '/content/:id', (q, b, [id]) => { const c = contentItems.find((x) => x.id === id); if (!c) return { status: 404, body: { error: 'Not found' } }; return { ...c, versions: Array.from({ length: c.version }, (_, i) => ({ version: c.version - i, at: iso((i + 1) * 20 * HOUR), by: i % 2 ? 'editor@example.com' : 'binod@example.com' })) }; });
on('GET', '/content/:id/preview', (q, b, [id]) => { const c = contentItems.find((x) => x.id === id) || contentItems[0]; return { rendered: { title: c.title, body: c.body, data: c.data } }; });
on('POST', '/content', (q, b) => { const c = { ...b, id: `c_${hex(10)}`, status: 'draft', version: 1, updatedAt: new Date().toISOString(), updatedBy: 'binod@example.com' }; contentItems.unshift(c); return c; });
on('PUT', '/content/:id', (q, b, [id]) => { const c = contentItems.find((x) => x.id === id); Object.assign(c, b, { version: (c.version || 0) + 1, updatedAt: new Date().toISOString() }); return c; });
for (const act of ['publish', 'schedule', 'archive', 'unpublish']) {
  on('POST', `/content/:id/${act}`, (q, b, [id]) => { const c = contentItems.find((x) => x.id === id); c.status = { publish: 'published', schedule: 'scheduled', archive: 'archived', unpublish: 'draft' }[act]; if (b.publishAt) c.publishAt = b.publishAt; return c; });
}

on('GET', '/notifications/templates', () => ({ items: templates }));
on('POST', '/notifications/templates', (q, b) => { const t = { ...b, id: `tpl_${b.key}`, updatedAt: new Date().toISOString() }; templates.push(t); return t; });
on('PUT', '/notifications/templates/:id', (q, b, [id]) => { const t = templates.find((x) => x.id === id); Object.assign(t, b, { updatedAt: new Date().toISOString() }); return t; });
on('GET', '/notifications/campaigns', () => ({ items: campaigns }));
on('POST', '/notifications/campaigns', (q, b) => { const c = { ...b, id: `cmp_${hex(6)}`, status: 'draft', stats: { targeted: 0, sent: 0, delivered: 0, opened: 0, clicked: 0, converted: 0 } }; campaigns.unshift(c); return c; });
on('PUT', '/notifications/campaigns/:id', (q, b, [id]) => { const c = campaigns.find((x) => x.id === id); Object.assign(c, b); return c; });
on('POST', '/notifications/audience/preview', (q, b) => {
  const a = (b && b.audience) || {};
  const base = { all: 18602, inactive_days: Math.round(18602 * Math.min(0.6, (a.inactiveDays || 14) / 40)), viewed_compat_no_purchase: 2140, profile_no_chart: 1310, free_users: 17318, pro_users: 1284, paywall_no_purchase: 5880 }[a.preset || 'all'] || 0;
  const n = Math.round(base * (a.country === 'IN' ? 0.68 : a.country ? 0.07 : 1));
  return { count: a.limit ? Math.min(a.limit, n) : n, sample: users.slice(0, 3).map((u) => ({ uid: u.uid, country: u.country, lastActiveAt: u.lastActiveAt })) };
});
for (const act of ['send', 'pause', 'cancel']) {
  on('POST', `/notifications/campaigns/:id/${act}`, (q, b, [id]) => { const r = reasonCheck(b); if (r) return r; const c = campaigns.find((x) => x.id === id); if (c) c.status = { send: c.schedule && c.schedule.type !== 'now' ? 'scheduled' : 'sending', pause: 'paused', cancel: 'cancelled' }[act]; return { status: c && c.status, targeted: 2140 }; });
}
on('POST', '/notifications/test', () => ({ ok: true }));
on('GET', '/notifications/analytics', () => ({ totals: { sent: 41280, delivered: null, opened: 5120, clicked: 3610, converted: 214 }, byTemplate: templates.slice(0, 6).map((t, i) => ({ key: t.key, name: t.key, sent: 12000 - i * 1700, delivered: null, opened: 1500 - i * 190, clicked: 1100 - i * 150, converted: 60 - i * 8 })), byCampaign: campaigns.filter((c) => c.stats.sent).map((c) => ({ name: c.name, ...c.stats })) }));

on('GET', '/paywall', () => ({ placements, experiments, defaults: {} }));
on('PUT', '/paywall/placements/:p', (q, b, [p]) => { const r = reasonCheck(b); if (r) return r; const { reason, ...rest } = b; placements[p] = rest; return rest; });
on('POST', '/paywall/experiments', (q, b) => { const r = reasonCheck(b); if (r) return r; const e = { id: `exp_${hex(5)}`, name: b.name, placement: b.placement, status: 'draft', variants: b.variants, startedAt: null, stoppedAt: null }; experiments.unshift(e); return e; });
on('POST', '/paywall/experiments/:id/start', (q, b, [id]) => { const r = reasonCheck(b); if (r) return r; const e = experiments.find((x) => x.id === id); e.status = 'running'; e.startedAt = new Date().toISOString(); return e; });
on('POST', '/paywall/experiments/:id/stop', (q, b, [id]) => { const r = reasonCheck(b); if (r) return r; const e = experiments.find((x) => x.id === id); e.status = 'stopped'; e.stoppedAt = new Date().toISOString(); return e; });
on('GET', '/paywall/experiments/:id/results', (q, b, [id]) => (id === 'exp_1'
  ? { variants: [{ id: 'A', views: 3120, purchases: 128, conversion: 0.041, revenueUsd: 3102.4 }, { id: 'B', views: 3088, purchases: 151, conversion: 0.0489, revenueUsd: 3655.1 }], winner: 'B', confidence: 0.91 }
  : { variants: [{ id: 'A', views: 5400, purchases: 240, conversion: 0.0444, revenueUsd: 6120 }, { id: 'B', views: 5390, purchases: 262, conversion: 0.0486, revenueUsd: 4980 }], winner: 'A', confidence: 0.97 }));

on('GET', '/flags', () => ({ items: flags }));
on('PUT', '/flags/:key', (q, b, [key]) => { const r = reasonCheck(b); if (r) return r; const f = flags.find((x) => x.key === key); Object.assign(f, { enabled: b.enabled, rollout: b.rollout, updatedAt: new Date().toISOString(), updatedBy: 'binod@example.com' }); return f; });
on('POST', '/flags', (q, b) => { const r = reasonCheck(b); if (r) return r; const f = { key: b.key, label: b.label, description: b.description, enabled: false, rollout: 0, updatedAt: new Date().toISOString(), updatedBy: 'binod@example.com' }; flags.push(f); return f; });

on('GET', '/config', () => config);
on('PUT', '/config', (q, b) => { const r = reasonCheck(b); if (r) return r; const { reason, ...rest } = b; Object.assign(config, rest); return config; });

on('GET', '/engine', () => ({ zodiac: 'sidereal', ayanamsa: 'Lahiri (Chitrapaksha)', houseSystem: 'Whole sign', ephemeris: 'Swiss Ephemeris (Moshier fallback)', calculationVersion: 'calc-2026.09.2', timezoneDb: 'IANA 2025b', provider: 'Independent engine + external provider cross-check', notes: 'Positions to arc-second resolution. Rahu uses the mean node.' }));
on('GET', '/engine/tests', () => ({ items: engineTests }));
on('POST', '/engine/tests', (q, b) => { const t = { id: hex(6), ...b, lastRun: null }; engineTests.push(t); return t; });
on('POST', '/engine/run', (q, b) => {
  const bodies = ['Sun', 'Moon', 'Mercury', 'Venus', 'Mars', 'Jupiter', 'Saturn', 'Rahu', 'Ketu', 'Ascendant'];
  const s = String(b.birth && b.birth.date).split('-').reduce((a, x) => a + Number(x), 0);
  const placements = [];
  const comparison = bodies.map((body, i) => {
    const sign = SIGNS[(s + i * 5) % 12];
    const provider = body === 'Ketu' && b.birth.date === '2001-03-25' ? SIGNS[(s + i * 5 + 1) % 12] : sign;
    const deg = ((s * 7 + i * 13) % 300) / 10;
    placements.push({ body, sign, degree: deg, house: ((i * 3 + s) % 12) + 1, nakshatra: ['Ashwini', 'Rohini', 'Pushya', 'Magha', 'Swati', 'Mula', 'Shravana', 'Revati'][(s + i) % 8], source: 'independent' });
    const expected = b.expected && b.expected[body];
    return { body, expected: expected || null, independent: sign, provider, match: expected ? expected === sign && provider === sign : provider === sign };
  });
  return { placements, ascendant: { sign: comparison[9].independent, degree: 12.4 }, houses: [], aspects: [], transits: [], comparison, passed: comparison.every((c) => c.match) };
});

/* ------------------------------------------------------------------ entry */

export async function mockHandler(method, path, query, body) {
  await new Promise((r) => setTimeout(r, 120 + Math.random() * 260));
  for (const r of R) {
    if (r.method !== method) continue;
    const mm = path.match(r.re);
    if (!mm) continue;
    const out = r.fn(query || {}, body || {}, mm.slice(1).map(decodeURIComponent));
    if (out && typeof out.status === 'number' && out.body !== undefined) return JSON.parse(JSON.stringify(out));
    return { status: 200, body: JSON.parse(JSON.stringify(out)) };
  }
  return { status: 404, body: { error: `Sample mode has no data for ${method} ${path}` } };
}
