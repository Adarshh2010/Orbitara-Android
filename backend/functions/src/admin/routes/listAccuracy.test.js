const test = require('node:test');
const assert = require('node:assert/strict');
const { OWNER, boot, account } = require('./a2TestHarness');

test('content search and pages reach beyond 2,000 records in a stable newest-first order', async (t) => {
  const seed = {};
  for (let i = 0; i < 2055; i++) seed[`content/c${String(i).padStart(4, '0')}`] = {
    title: i === 2054 ? 'Beyond the old cutoff' : `Entry ${i}`, tags: [], type: 'article', status: 'draft', updatedAtMs: 1000 + i,
  };
  const app = await boot(seed); t.after(app.close);
  const found = await app.owner.get('/content?q=Beyond');
  assert.equal(found.status, 200);
  assert.equal(found.body.total, 1);
  assert.equal(found.body.items[0].id, 'c2054');
  let cursor; const ids = [];
  do {
    const page = await app.owner.get(`/content?limit=100${cursor ? `&cursor=${encodeURIComponent(cursor)}` : ''}`);
    assert.equal(page.status, 200);
    assert.equal(page.body.total, 2055);
    assert.equal(page.body.truncated, false);
    ids.push(...page.body.items.map((i) => i.id)); cursor = page.body.nextCursor;
  } while (cursor);
  assert.equal(ids.length, 2055);
  assert.equal(new Set(ids).size, 2055);
  assert.equal(ids[0], 'c2054');
  assert.equal(ids.at(-1), 'c0000');
});

test('templates, campaigns and version histories include every stored page', async (t) => {
  const journalKey = 'a'.repeat(64);
  const seed = { ...account('reader'), 'content/item': { title: 'History', type: 'article', status: 'draft' } };
  for (let i = 0; i < 625; i++) {
    seed[`notification_templates/t${String(i).padStart(4, '0')}`] = { key: `fixture_${i}`, title: 'Title', body: 'Body' };
    seed[`content/item/versions/${i}`] = { version: i + 1, atMs: 1000 + i, by: 'fixture' };
    seed[`users/reader/journal/${journalKey}/versions/r${String(i).padStart(4, '0')}`] = { updatedAt: new Date(1000 + i), origin: 'app' };
  }
  for (let i = 0; i < 1125; i++) seed[`notification_campaigns/c${String(i).padStart(4, '0')}`] = { name: 'Campaign', status: 'draft', createdAtMs: 1000 + i };
  const app = await boot(seed); t.after(app.close);
  const templates = await app.owner.get('/notifications/templates');
  assert.equal(templates.status, 200);
  assert.equal(templates.body.total, 625, 'Existing authored templates are preserved; defaults seed only an empty collection');
  const campaigns = await app.owner.get('/notifications/campaigns?limit=100');
  assert.equal(campaigns.body.total, 1125);
  assert.equal(campaigns.body.items[0].id, 'c1124');
  assert.equal(campaigns.body.truncated, false);
  const content = await app.owner.get('/content/item');
  assert.equal(content.status, 200);
  assert.equal(content.body.versions.length, 625);
  assert.equal(content.body.versions[0].version, 625);
  const journal = await app.owner.get(`/users/reader/journal/${journalKey}/versions`);
  assert.equal(journal.status, 200);
  assert.equal(journal.body.items.length, 625);
  assert.equal(journal.body.items[0].revisionId, 'r0624');
});

test('a warm config cache cannot disguise a failed admin read or authorize a write', async (t) => {
  const app = await boot({ 'remote_config/app': { supportEmail: 'actual@example.com' },
    'remote_config/flags': { flags: { tarot: { enabled: false, rollout: 0 } } },
    'remote_config/paywall': { placements: { pro: { headline: 'Actual headline' } } } }); t.after(app.close);
  for (const route of ['/config', '/flags', '/paywall']) assert.equal((await app.owner.get(route)).status, 200);
  const services = [require('../../services/appConfigService'), require('../../services/flagService'), require('../../services/paywallService')];
  const original = app.fake.db.collection.bind(app.fake.db);
  t.mock.method(app.fake.db, 'collection', (name) => {
    if (name === 'remote_config') throw new Error('Fixture settings outage');
    return original(name);
  });
  for (const route of ['/config', '/flags', '/paywall']) {
    const res = await app.owner.get(route);
    assert.equal(res.status, 503, res.raw);
    assert.equal(res.body.placements, undefined);
    assert.match(res.body.error, /could not be loaded/);
  }
  const write = await app.call('PUT', '/admin/config', { token: `admin:${OWNER}`, body: { supportEmail: 'changed@example.com', reason: 'Fixture write during outage' } });
  assert.equal(write.status, 503);
  assert.equal(app.fake.read('remote_config/app').supportEmail, 'actual@example.com');
  assert.equal((await services[0].loadAppConfig()).supportEmail, 'actual@example.com');
  assert.equal((await services[1].loadFlags()).tarot.enabled, false);
  assert.equal((await services[2].loadPaywall()).placements.pro.headline, 'Actual headline');
});

test('a config edit merges against the transaction read rather than an earlier snapshot', async (t) => {
  const app = await boot({ 'remote_config/app': { supportEmail: 'first@example.com', minSupportedVersionCode: 1, latestVersionCode: 2 } }); t.after(app.close);
  const original = app.fake.db.runTransaction.bind(app.fake.db);
  let changed = false;
  t.mock.method(app.fake.db, 'runTransaction', async (fn) => {
    if (!changed) {
      changed = true;
      await app.fake.db.doc('remote_config/app').set({ supportEmail: 'concurrent@example.com' }, { merge: true });
    }
    return original(fn);
  });
  const result = await app.call('PUT', '/admin/config', { token: `admin:${OWNER}`, body: { latestVersionCode: 3, reason: 'Fixture concurrent edit' } });
  assert.equal(result.status, 200);
  assert.equal(result.body.latestVersionCode, 3);
  assert.equal(result.body.supportEmail, 'concurrent@example.com');
  assert.equal(app.fake.read('remote_config/app').supportEmail, 'concurrent@example.com');
});

test('AI monitoring returns the latest failures in range and never hides unavailable auxiliary reads', async (t) => {
  const now = Date.now(); const seed = {};
  for (let i = 0; i < 125; i++) seed[`prompt_versions/v${i}`] = { firstSeenAtMs: now - i, feature: 'ask', version: String(i) };
  for (let i = 0; i < 30; i++) seed[`ai_calls/f${i}`] = { ok: false, atMs: now - i * 1000, feature: 'ask', error: `fixture_${i}` };
  seed['ai_calls/older'] = { ok: false, atMs: now - 40 * 86400000, error: 'outside_range' };
  const app = await boot(seed); t.after(app.close);
  const result = await app.owner.get('/ai?range=7d');
  assert.equal(result.status, 200);
  assert.equal(result.body.promptVersions.length, 125);
  assert.equal(result.body.recentFailures.length, 25);
  assert.equal(result.body.recentFailures[0].error, 'fixture_0');
  assert.ok(!result.body.recentFailures.some((f) => f.error === 'outside_range'));
  const original = app.fake.db.collection.bind(app.fake.db);
  for (const failed of ['ai_calls', 'prompt_versions']) {
    t.mock.method(app.fake.db, 'collection', (name) => { if (name === failed) throw new Error('Fixture query outage'); return original(name); });
    assert.equal((await app.owner.get('/ai?range=7d')).status, 503);
    t.mock.restoreAll();
  }
});

test('product totals use all receipts, exact date bounds and explicit unknown amounts', async (t) => {
  const atMs = Date.parse('2026-10-20T12:00:00Z'); const productId = 'orbitara_pro_monthly'; const seed = {};
  for (let i = 0; i < 5125; i++) seed[`payment_events/r${String(i).padStart(5, '0')}`] = { atMs, productId, type: 'CANCELLATION', status: 'refunded', amountUsd: -1 };
  seed['payment_events/buy'] = { atMs, productId, type: 'INITIAL_PURCHASE', status: 'completed', amountUsd: 10 };
  seed['payment_events/unknown'] = { atMs, productId, type: 'RENEWAL', status: 'renewal', amountUsd: null };
  seed['payment_events/sandbox'] = { atMs, productId, type: 'INITIAL_PURCHASE', status: 'completed', amountUsd: 999, environment: 'SANDBOX' };
  seed['payment_events/trial'] = { atMs, productId, type: 'INITIAL_PURCHASE', status: 'trial', amountUsd: 999, isTrial: true };
  seed['payment_events/outside'] = { atMs: atMs + 86400000, productId, type: 'RENEWAL', status: 'renewal', amountUsd: 888 };
  seed['revenue_daily/2026-10-20'] = { byProduct: { [productId]: { n: 99999, usd: 99999 } } };
  const app = await boot(seed); t.after(app.close);
  const result = await app.owner.get('/payments/products?from=2026-10-20&to=2026-10-20');
  assert.equal(result.status, 200);
  const row = result.body.items.find((p) => p.productId === productId);
  assert.equal(row.purchases, 2);
  assert.equal(row.refunds, 5125);
  assert.equal(row.refundsUsd, 5125);
  assert.equal(row.revenueUsd, null);
  assert.equal(row.knownGrossUsd, 10);
  assert.equal(row.unknownGrossPrices, 1);
  assert.equal(row.netUsd, null);
  const doc = require('../../services/paymentEventsService').buildEventDoc({ id: 'missing', price: null, price_in_purchased_currency: null });
  assert.equal(doc.amountUsd, null);
  assert.equal(doc.amount, null);
});

test('published content filtering reaches records beyond the former 300-record cutoff', async (t) => {
  const seed = {};
  for (let i = 0; i < 325; i++) seed[`content/p${String(i).padStart(4, '0')}`] = { type: 'article', status: 'published', title: `Entry ${i}`,
    locale: i === 324 ? 'hi' : 'en', publishedAtMs: 1000 + i };
  const app = await boot(seed); t.after(app.close);
  const result = await app.call('GET', '/content/published?type=article&locale=hi');
  assert.equal(result.status, 200);
  assert.equal(result.body.items.length, 1);
  assert.equal(result.body.items[0].id, 'p0324');
});

test('notification analytics reads every page in range and rejects a failed later page', async (t) => {
  const now = Date.now(); const seed = { 'notification_campaigns/campaign': { name: 'Recorded campaign' } };
  for (let i = 0; i < 625; i++) seed[`notification_deliveries/d${String(i).padStart(4, '0')}`] = {
    campaignId: 'campaign', status: 'sent', sentAtMs: now - 1000, delivered: true, opened: i < 100, converted: i < 10,
  };
  seed['notification_deliveries/future'] = { campaignId: 'campaign', status: 'sent', sentAtMs: now + 86400000 };
  const app = await boot(seed); t.after(app.close);
  const result = await app.owner.get('/notifications/analytics?range=7d');
  assert.equal(result.status, 200);
  assert.equal(result.body.totals.sent, 625);
  assert.equal(result.body.totals.opened, 100);
  assert.equal(result.body.totals.converted, 10);
  assert.equal(result.body.rates.conversionRate, 0.1);
  assert.equal(result.body.truncated, false);
  const original = app.fake.db.collection.bind(app.fake.db); let reads = 0;
  const wrap = (query) => new Proxy(query, { get(target, key) {
    if (key === 'get') return async () => { if (++reads === 2) throw new Error('Fixture later page unavailable'); return target.get(); };
    if (['where', 'orderBy', 'limit', 'startAfter'].includes(key)) return (...args) => wrap(target[key](...args));
    return target[key];
  } });
  t.mock.method(app.fake.db, 'collection', (name) => name === 'notification_deliveries' ? wrap(original(name)) : original(name));
  const failed = await app.owner.get('/notifications/analytics?range=7d');
  assert.equal(failed.status, 503);
  assert.equal(failed.body.totals, undefined);
});
