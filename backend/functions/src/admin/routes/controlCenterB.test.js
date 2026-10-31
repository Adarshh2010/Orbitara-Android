/**
 * Control Center B: config, flags, paywall/experiments, content, notifications, engine,
 * and the public /app-config and /content/published endpoints.
 */

const test = require('node:test');
const assert = require('node:assert/strict');
const { OWNER, boot, account, adminDoc } = require('./a2TestHarness');

const EDITOR = 'editor@example.com';
const ANALYST = 'analyst@example.com';

function as(app, email) {
  const token = `admin:${email}`;
  return {
    get: (route) => app.call('GET', `/admin${route}`, { token }),
    post: (route, body = {}) => app.call('POST', `/admin${route}`, { token, body }),
    put: (route, body = {}) => app.call('PUT', `/admin${route}`, { token, body }),
  };
}

/** Stub firebase-admin/messaging; `fail` maps token → error code. */
function stubMessaging({ fail = {} } = {}) {
  const calls = [];
  const id = require.resolve('firebase-admin/messaging');
  require.cache[id] = {
    id, filename: id, loaded: true, children: [], paths: [],
    exports: {
      getMessaging: () => ({
        sendEachForMulticast: async (msg) => {
          calls.push(msg);
          return {
            responses: msg.tokens.map((t) => (fail[t]
              ? { success: false, error: { code: fail[t] } }
              : { success: true, messageId: `m_${t}` })),
          };
        },
      }),
    },
  };
  return calls;
}

const REASON = { reason: 'testing the control center' };

// ------------------------------------------------------------------ permissions

test('content_editor can write content but not flags, config or engine tests; analyst cannot write content', async () => {
  const app = await boot({ ...adminDoc(EDITOR, 'content_editor'), ...adminDoc(ANALYST, 'analyst') });
  try {
    const ed = as(app, EDITOR);
    assert.equal((await ed.get('/flags')).status, 200);
    const f = await ed.put('/flags/tarot', { enabled: false, ...REASON });
    assert.equal(f.status, 403);
    assert.deepEqual(f.body.missing, ['flags.write']);
    assert.equal((await ed.put('/config', { supportEmail: 'a@b.co', ...REASON })).status, 403);
    assert.equal((await ed.post('/engine/run', { birth: {} })).status, 403);
    const c = await ed.post('/content', { type: 'article', title: 'Hello', body: 'World' });
    assert.equal(c.status, 201);
    assert.equal((await ed.post(`/content/${c.body.id}/publish`)).status, 200);

    const an = as(app, ANALYST);
    assert.equal((await an.post('/content', { type: 'article', title: 'x' })).status, 403);
    assert.equal((await an.get('/engine')).status, 200);
    assert.equal((await an.get('/paywall')).status, 200);
    assert.equal((await an.put('/paywall/placements/pro', { headline: 'x', ...REASON })).status, 403);
  } finally {
    await app.close();
  }
});

// ------------------------------------------------------------------ flags

test('flag bucketing is deterministic and tracks the rollout percentage', () => {
  const flagService = require('../../services/flagService');
  const flag = { key: 'sound', enabled: true, rollout: 30 };
  let on = 0;
  for (let i = 0; i < 10000; i += 1) {
    const uid = `user_${i}`;
    const a = flagService.evaluate(flag, uid);
    assert.equal(a, flagService.evaluate(flag, uid)); // stable
    if (a) on += 1;
  }
  assert.ok(on > 2700 && on < 3300, `30% rollout gave ${on / 100}%`);
  // A user in a 30% rollout stays in when it widens to 60%.
  for (let i = 0; i < 200; i += 1) {
    const uid = `user_${i}`;
    if (flagService.evaluate(flag, uid)) assert.equal(flagService.evaluate({ ...flag, rollout: 60 }, uid), true);
  }
  assert.equal(flagService.evaluate({ ...flag, rollout: 100 }, null), true);
  assert.equal(flagService.evaluate({ ...flag, rollout: 50 }, null), false);
  assert.equal(flagService.evaluate({ ...flag, enabled: false, rollout: 100 }, 'u'), false);
  // Different keys bucket differently.
  const diff = Array.from({ length: 100 }, (_, i) => flagService.bucketOf(`u${i}`, 'a') !== flagService.bucketOf(`u${i}`, 'b'));
  assert.ok(diff.filter(Boolean).length > 80);
});

test('flags: defaults, update with history + audit, add, validation, public /app-config booleans', async () => {
  const app = await boot(account('u1'));
  try {
    const owner = as(app, OWNER);
    const list = await owner.get('/flags');
    assert.equal(list.status, 200);
    const byKey = Object.fromEntries(list.body.items.map((f) => [f.key, f]));
    for (const k of ['palmistry', 'forecast2027', 'sound', 'orba', 'journal', 'tarot', 'compatibility']) {
      assert.equal(byKey[k].enabled, true);
      assert.equal(byKey[k].rollout, 100);
    }
    assert.equal(byKey.new_ai_model.enabled, false);
    assert.equal(byKey.new_ai_model.rollout, 0);

    assert.equal((await owner.put('/flags/tarot', { enabled: false })).status, 400); // no reason
    assert.equal((await owner.put('/flags/tarot', { rollout: 101, ...REASON })).status, 400);
    assert.equal((await owner.put('/flags/nope', { enabled: true, ...REASON })).status, 404);
    const upd = await owner.put('/flags/tarot', { enabled: false, ...REASON });
    assert.equal(upd.status, 200);
    assert.equal(upd.body.enabled, false);
    assert.ok(app.fake.paths().some((p) => p.startsWith('remote_config/flags/history/')) === false); // first write: no prior version
    await owner.put('/flags/tarot', { enabled: true, rollout: 0, ...REASON });
    assert.ok(app.fake.paths().some((p) => p.startsWith('remote_config/flags/history/')));
    assert.ok(app.auditActions().includes('flags.update'));

    assert.equal((await owner.post('/flags', { key: 'Bad Key', label: 'x' })).status, 400);
    const add = await owner.post('/flags', { key: 'moon_rituals', label: 'Moon rituals', enabled: true, rollout: 100 });
    assert.equal(add.status, 201);
    assert.equal((await owner.post('/flags', { key: 'moon_rituals', label: 'again' })).status, 409);

    const pub = await app.call('GET', '/app-config');
    assert.equal(pub.status, 200);
    assert.equal(pub.body.flags.tarot, false);
    assert.equal(pub.body.flags.moon_rituals, true);
    assert.equal(pub.body.flags.palmistry, true);
    assert.equal(pub.body.flags.new_ai_model, false);
  } finally {
    await app.close();
  }
});

test('new_ai_model flag swaps only the top-tier model, only when NEW_AI_MODEL is set', async () => {
  const app = await boot({ 'remote_config/flags': { flags: { new_ai_model: { enabled: true, rollout: 100 } } } });
  try {
    const pricing = require('../../pricing');
    const aiService = require('../../services/aiService');
    delete process.env.NEW_AI_MODEL;
    assert.equal(await aiService.applyModelFlag(pricing.DEEP_MODEL, 'u1'), pricing.DEEP_MODEL);
    process.env.NEW_AI_MODEL = 'vendor/new-model';
    assert.equal(await aiService.applyModelFlag(pricing.DEEP_MODEL, 'u1', 'deep'), 'vendor/new-model');
    // Deep and normal answers share a model now; only a Deep Reading is swapped.
    assert.equal(await aiService.applyModelFlag(pricing.STANDARD_MODEL, 'u1', 'standard'), pricing.STANDARD_MODEL);
    assert.equal(await aiService.applyModelFlag(pricing.DEEP_MODEL, null), pricing.DEEP_MODEL);
  } finally {
    delete process.env.NEW_AI_MODEL;
    await app.close();
  }
});

// ------------------------------------------------------------------ app config

test('config: validation, maintenance + announcement, history, public cache headers', async () => {
  const app = await boot();
  try {
    const owner = as(app, OWNER);
    const def = await owner.get('/config');
    assert.equal(def.status, 200);
    assert.equal(def.body.supportEmail, 'support@orbitara.app');
    assert.equal(def.body.privacyUrl, null);
    assert.equal(def.body.notificationDefaults.morningTime, '08:00');

    const bad = await owner.put('/config', {
      minSupportedVersionCode: -1, supportEmail: 'nope', privacyUrl: 'http://x.com',
      maintenance: { enabled: true }, notificationDefaults: { morningTime: '25:00' }, extra: 1, ...REASON,
    });
    assert.equal(bad.status, 400);
    assert.ok(bad.body.problems.length >= 5, JSON.stringify(bad.body.problems));

    const ok = await owner.put('/config', {
      minSupportedVersionCode: 40, latestVersionCode: 52,
      maintenance: { enabled: true, message: 'Back in ten minutes.' },
      announcement: { enabled: true, title: 'New', body: 'Tarot is here', link: 'orbitara://tarot', level: 'info' },
      privacyUrl: 'https://orbitara.app/privacy', ...REASON,
    });
    assert.equal(ok.status, 200, JSON.stringify(ok.body));
    assert.equal(ok.body.minSupportedVersionCode, 40);
    await owner.put('/config', { minSupportedVersionCode: 41, ...REASON });
    assert.ok(app.fake.exists('remote_config/app/history/000001'));
    assert.equal((await owner.put('/config', { minSupportedVersionCode: 60, ...REASON })).status, 400); // above latest

    const anon = await app.call('GET', '/app-config');
    assert.equal(anon.body.maintenance.enabled, true);
    assert.equal(anon.body.minSupportedVersionCode, 41);
    assert.equal(anon.body.announcement.title, 'New');
    assert.match(anon.raw, /privacyUrl/);
    const authed = await app.call('GET', '/app-config', { token: 'uid:u1' });
    assert.equal(authed.status, 200);
  } finally {
    await app.close();
  }
});

test('app-config: Cache-Control is public only without a valid token', async () => {
  const app = await boot();
  try {
    const { createApp } = require('../../app');
    const http = require('node:http');
    const server = http.createServer(createApp());
    await new Promise((r) => server.listen(0, '127.0.0.1', r));
    const get = (headers) => new Promise((resolve) => {
      http.get({ host: '127.0.0.1', port: server.address().port, path: '/app-config', headers }, (res) => {
        res.resume();
        res.on('end', () => resolve(res.headers));
      });
    });
    assert.equal((await get({}))['cache-control'], 'public, max-age=60');
    assert.equal((await get({ authorization: 'Bearer uid:u9' }))['cache-control'], 'private, no-store');
    await new Promise((r) => server.close(r));
  } finally {
    await app.close();
  }
});

// ------------------------------------------------------------------ paywall

test('experiment assignment is deterministic and follows the weights', () => {
  const ps = require('../../services/paywallService');
  const exp = { id: 'exp_abc', variants: [{ id: 'A', weight: 1 }, { id: 'B', weight: 3 }] };
  const counts = { A: 0, B: 0 };
  for (let i = 0; i < 8000; i += 1) {
    const v = ps.assignVariant(`uid_${i}`, exp);
    assert.equal(v, ps.assignVariant(`uid_${i}`, exp));
    counts[v] += 1;
  }
  const shareB = counts.B / 8000;
  assert.ok(shareB > 0.72 && shareB < 0.78, `B share ${shareB}`);
  assert.equal(ps.assignVariant(null, exp), null);
});

test('two-proportion z-test matches a textbook value', () => {
  const ps = require('../../services/paywallService');
  // 200/1000 vs 250/1000: z ≈ 2.68, p ≈ 0.0074.
  const r = ps.twoProportionZTest(200, 1000, 250, 1000);
  assert.ok(Math.abs(r.z - 2.68) < 0.01, String(r.z));
  assert.ok(Math.abs(r.pValue - 0.0074) < 0.0005, String(r.pValue));
  assert.ok(Math.abs(ps.normalCdf(1.96) - 0.975) < 1e-4);
  assert.equal(ps.twoProportionZTest(0, 0, 1, 10), null);
});

test('paywall: placements, experiment lifecycle, app-config variant, results from events', async () => {
  const app = await boot();
  try {
    const owner = as(app, OWNER);
    const pw = await owner.get('/paywall');
    assert.equal(pw.body.placements.pro.headline, null);
    assert.deepEqual(Object.keys(pw.body.placements).sort(), ['ask', 'compatibility', 'forecast2027', 'natal', 'pro', 'tarot']);

    assert.equal((await owner.put('/paywall/placements/pro', { benefits: Array(7).fill('x'), ...REASON })).status, 400);
    assert.equal((await owner.put('/paywall/placements/pro', { priceDisplay: 'yearly', ...REASON })).status, 400);
    const put = await owner.put('/paywall/placements/pro', { headline: 'See your whole year', benefits: ['Up to 10 personal questions a day'], priceDisplay: 'per_week', ...REASON });
    assert.equal(put.status, 200);
    assert.equal(put.body.headline, 'See your whole year');

    const bad = await owner.post('/paywall/experiments', { name: 'x', placement: 'pro', variants: [{ id: 'A', weight: 1 }], ...REASON });
    assert.equal(bad.status, 400);
    const exp = await owner.post('/paywall/experiments', {
      name: 'Headline test', placement: 'pro',
      variants: [{ id: 'A', weight: 1, overrides: {} }, { id: 'B', weight: 1, overrides: { headline: 'Know what is coming' } }],
      ...REASON,
    });
    assert.equal(exp.status, 201);
    assert.match(exp.body.id, /^exp_[a-z]+$/);
    const id = exp.body.id;
    assert.equal((await owner.post(`/paywall/experiments/${id}/stop`, REASON)).status, 409);
    assert.equal((await owner.post(`/paywall/experiments/${id}/start`, REASON)).status, 200);
    assert.equal((await owner.put(`/paywall/experiments/${id}`, { variants: [], ...REASON })).status, 409);

    const cfg = await app.call('GET', '/app-config', { token: 'uid:u42' });
    const variant = cfg.body.experimentAssignments[id];
    assert.ok(['A', 'B'].includes(variant));
    assert.equal(cfg.body.paywall.pro.variantId, variant);
    assert.equal(cfg.body.paywall.pro.headline, variant === 'B' ? 'Know what is coming' : 'See your whole year');
    const anon = await app.call('GET', '/app-config');
    assert.deepEqual(anon.body.experimentAssignments, {});
    assert.equal(anon.body.paywall.pro.headline, 'See your whole year');

    // Real assignment determines the two arms; arbitrary client variant IDs are rejected.
    const ps = require('../../services/paywallService');
    const users = { A: [], B: [] };
    for (let i = 0; users.A.length < 100 || users.B.length < 100; i += 1) {
      const uid = `experiment_reader_${i}`;
      const assigned = ps.assignVariant(uid, exp.body);
      if (users[assigned].length >= 100) continue;
      users[assigned].push(uid);
      assert.equal(await ps.recordExperimentEvent(id, assigned, 'paywall_viewed', 0, { uid }), true);
    }
    assert.equal(await ps.recordExperimentEvent(id, 'A', 'paywall_viewed', 0, { uid: users.A[0] }), false);
    for (const uid of users.A.slice(0, 10)) await ps.recordExperimentEvent(id, 'A', 'purchase', 4.99, { uid });
    for (const uid of users.B.slice(0, 25)) await ps.recordExperimentEvent(id, 'B', 'purchase', 4.99, { uid });
    assert.equal(await ps.recordExperimentEvent('bad id!', 'A', 'purchase'), false);

    const results = await owner.get(`/paywall/experiments/${id}/results`);
    assert.equal(results.status, 200);
    const [a, b] = results.body.variants;
    assert.equal(a.views, 100);
    assert.equal(b.purchases, 25);
    assert.equal(b.conversion, 0.25);
    assert.equal(b.revenueUsd, null);
    assert.equal(b.vsControl.significant, true);
    assert.ok(b.vsControl.adjustedPValue < 0.01);
    assert.equal(results.body.leadingVariant, 'B');
    assert.equal(results.body.winner, null);
    assert.equal(results.body.confidence, null);
  } finally {
    await app.close();
  }
});

test('POST /events feeds only an actual running experiment and assigned variant', async () => {
  const experiment = { id: 'exp_abcdef', status: 'running', placement: 'pro', variants: [{ id: 'A', weight: 1 }, { id: 'B', weight: 1 }] };
  const app = await boot({ ...account('u7'), 'remote_config/paywall': { experiments: { exp_abcdef: experiment } } });
  try {
    const variantId = require('../../services/paywallService').assignVariant('u7', experiment);
    const r = await app.call('POST', '/events', {
      token: 'uid:u7',
      body: { events: [{ name: 'paywall_viewed', at: Date.now(), props: { experimentId: 'exp_abcdef', variantId } }], context: {} },
    });
    assert.equal(r.status, 200, JSON.stringify(r.body));
    const stats = app.fake.read('paywall_experiment_stats/exp_abcdef');
    assert.equal(stats && stats[`v_${variantId}_reportedViews`], 1);
  } finally {
    await app.close();
  }
});

// ------------------------------------------------------------------ content

test('content lifecycle: validation, versions, publish/schedule/archive/unpublish, public feed, scheduler', async () => {
  const app = await boot();
  try {
    const owner = as(app, OWNER);
    assert.equal((await owner.post('/content', { type: 'nope', title: 'x' })).status, 400);
    assert.equal((await owner.post('/content', { type: 'article', title: '' })).status, 400);
    assert.equal((await owner.post('/content', { type: 'article', title: 'x', body: 'y'.repeat(20001) })).status, 400);
    assert.equal((await owner.post('/content', { type: 'article', title: 'x', data: { big: 'z'.repeat(21000) } })).status, 400);
    assert.equal((await owner.post('/content', { type: 'article', title: 'x', status: 'published' })).status, 400);

    const c = await owner.post('/content', { type: 'daily_card', title: 'The Star', body: 'Hope returns.', tags: ['Tarot'], locale: 'en' });
    assert.equal(c.status, 201);
    assert.equal(c.body.status, 'draft');
    assert.deepEqual(c.body.tags, ['tarot']);
    const id = c.body.id;

    assert.equal((await app.call('GET', '/content/published?type=daily_card')).body.items.length, 0);
    assert.equal((await owner.post(`/content/${id}/unpublish`)).status, 409);
    assert.equal((await owner.post(`/content/${id}/publish`)).body.status, 'published');
    const feed = await app.call('GET', '/content/published?type=daily_card');
    assert.equal(feed.body.items.length, 1);
    assert.equal(feed.body.items[0].updatedBy, undefined);
    assert.equal((await app.call('GET', '/content/published?type=bogus')).status, 400);

    await owner.put(`/content/${id}`, { body: 'Hope returns, quietly.' });
    const detail = await owner.get(`/content/${id}`);
    assert.equal(detail.body.version, 3);
    assert.deepEqual(detail.body.versions.map((v) => v.version), [3, 2, 1]);
    const preview = await owner.get(`/content/${id}/preview`);
    assert.equal(preview.body.rendered.body, 'Hope returns, quietly.');

    assert.equal((await owner.post(`/content/${id}/schedule`, { publishAt: new Date(Date.now() + 3600e3).toISOString() })).status, 409);
    assert.equal((await owner.post(`/content/${id}/unpublish`)).body.status, 'draft');
    assert.equal((await owner.post(`/content/${id}/schedule`, { publishAt: '2020-01-01T00:00:00Z' })).status, 400);
    const sch = await owner.post(`/content/${id}/schedule`, { publishAt: new Date(Date.now() + 3600e3).toISOString() });
    assert.equal(sch.body.status, 'scheduled');

    const contentService = require('../../services/contentService');
    assert.equal(await contentService.publishDueContent(Date.now()), 0);
    assert.equal(await contentService.publishDueContent(Date.now() + 2 * 3600e3), 1);
    assert.equal((await owner.get(`/content/${id}`)).body.status, 'published');
    assert.equal((await owner.post(`/content/${id}/archive`)).body.status, 'archived');

    const list = await owner.get('/content?status=archived&q=star');
    assert.equal(list.body.total, 1);
  } finally {
    await app.close();
  }
});

// ------------------------------------------------------------------ notifications

const DAY = 24 * 3600 * 1000;

function audienceSeed() {
  const now = Date.now();
  return {
    'users/a1': { isPremium: false, lastActiveAt: new Date(now - 20 * DAY), country: 'IN', fcmToken: 'tok_a1', funnel: { compatibility: 1 } },
    'users/a2': { isPremium: true, lastActiveAt: new Date(now - 1 * DAY), country: 'IN', fcmToken: 'tok_a2', funnel: { compatibility: 1, purchase: 2 } },
    'users/a3': { isPremium: false, lastActiveAt: new Date(now - 40 * DAY), country: 'US', fcmToken: 'tok_a3', funnel: { birth_profile: 1 } },
    'users/a4': { isPremium: false, country: 'US', funnel: { birth_profile: 1, chart_viewed: 2, paywall_viewed: 3 } },
    'users/a5': { isPremium: false, status: 'blocked', fcmToken: 'tok_a5', funnel: { paywall_viewed: 1 } },
  };
}

test('audience presets select the right users (pure predicate)', () => {
  const ns = require('../../services/notificationService');
  const users = audienceSeed();
  const pick = (aud) => Object.entries(users)
    .filter(([, u]) => ns.isReachableAccount(u) && ns.matchesAudience(u, aud))
    .map(([p]) => p.split('/')[1]).sort();
  assert.deepEqual(pick({ preset: 'all' }), ['a1', 'a2', 'a3', 'a4']);
  assert.deepEqual(pick({ preset: 'inactive_days', inactiveDays: 14 }), ['a1', 'a3']);
  assert.deepEqual(pick({ preset: 'viewed_compat_no_purchase' }), ['a1']);
  assert.deepEqual(pick({ preset: 'profile_no_chart' }), ['a3']);
  assert.deepEqual(pick({ preset: 'free_users' }), ['a1', 'a3', 'a4']);
  assert.deepEqual(pick({ preset: 'pro_users' }), ['a2']);
  assert.deepEqual(pick({ preset: 'paywall_no_purchase' }), ['a4']);
  assert.deepEqual(pick({ preset: 'all', country: 'US' }), ['a3', 'a4']);
});

test('quiet hours use the user offset, falling back to the documented default', () => {
  const ns = require('../../services/notificationService');
  const at = Date.parse('2026-10-05T17:00:00Z'); // 22:30 in India, 17:00 UTC
  assert.equal(ns.isQuietHoursFor({ tzOffsetMinutes: 330 }, at), true);
  assert.equal(ns.isQuietHoursFor({ tzOffsetMinutes: 0 }, at), false);
  assert.equal(ns.isQuietHoursFor({}, at), false); // unknown → UTC
  process.env.NOTIF_DEFAULT_TZ_OFFSET_MINUTES = '330';
  try {
    assert.equal(ns.isQuietHoursFor({}, at), true);
  } finally {
    delete process.env.NOTIF_DEFAULT_TZ_OFFSET_MINUTES;
  }
  assert.equal(ns.inWindow(23 * 60, 22 * 60, 8 * 60), true);
  assert.equal(ns.inWindow(7 * 60 + 59, 22 * 60, 8 * 60), true);
  assert.equal(ns.inWindow(8 * 60, 22 * 60, 8 * 60), false);
});

test('Apple alert payloads preserve every authored campaign and fit the APNs payload budget', async () => {
  const app = await boot();
  try {
    const ns = require('../../services/notificationService');
    const cases = ns.DEFAULT_TEMPLATES.map((t) => ({ ...t, id: `fixture_${t.key}`, templateKey: t.key }));
    cases.push({ id: 'c'.repeat(80), title: '漢'.repeat(65), body: '字'.repeat(240), deepLink: `orbitara://ask?q=${'a'.repeat(280)}` });
    for (const campaign of cases) {
      const message = ns.buildMessage(campaign);
      assert.equal(message.notification, undefined, 'Android keeps its client-side data pipeline');
      assert.deepEqual(message.apns.payload.aps.alert, { title: message.data.title, body: message.data.body });
      assert.ok(Buffer.byteLength(JSON.stringify({ ...message.data, ...message.apns.payload })) < 3500,
        'Leave space inside the 4 KB APNs payload limit for FCM metadata');
    }
  } finally { await app.close(); }
});

test('FCM sends in chunks of 500 and reports per-token results', async () => {
  const app = await boot();
  try {
    const calls = stubMessaging({ fail: { t_7: 'messaging/registration-token-not-registered' } });
    const ns = require('../../services/notificationService');
    const tokens = Array.from({ length: 1201 }, (_, i) => `t_${i}`);
    const earliestExpiry = Math.floor(Date.now() / 1000) + 24 * 3600;
    const results = await ns.sendToTokens(tokens, ns.buildMessage({ id: 'c1', title: 'Hi', body: 'There', templateKey: 'tarot' }));
    assert.deepEqual(calls.map((c) => c.tokens.length), [500, 500, 201]);
    assert.equal(results.length, 1201);
    assert.equal(results.filter((r) => !r.ok).length, 1);
    assert.equal(calls[0].data.type, 'campaign');
    assert.equal(calls[0].data.category, 'TAROT');
    assert.equal(calls[0].data.deep_link, 'orbitara://home');
    assert.equal(calls[0].notification, undefined); // data-only
    assert.equal(calls[0].android.priority, 'high');
    assert.equal(calls[0].apns.headers['apns-push-type'], 'alert');
    assert.equal(calls[0].apns.headers['apns-priority'], '10');
    const expiry = Number(calls[0].apns.headers['apns-expiration']);
    assert.ok(expiry >= earliestExpiry && expiry <= Math.floor(Date.now() / 1000) + 24 * 3600);
    assert.deepEqual(calls[0].apns.payload.aps.alert, { title: 'Hi', body: 'There' });
    assert.equal(calls[0].apns.payload.aps.sound, 'default');
    assert.equal(calls[0].android.collapseKey, 'campaign_c1');
  } finally {
    await app.close();
  }
});

test('campaigns: templates seed, preview, send respects cap/quiet hours, clears bad tokens, analytics', async () => {
  const now = Date.now();
  // Offset (whole hours) that makes "now" fall at localHour for that user.
  const offsetFor = (localHour) => {
    const m = (((localHour - new Date(now).getUTCHours()) * 60) % 1440 + 1440) % 1440;
    return m > 840 ? m - 1440 : m;
  };
  const app = await boot({
    'users/n1': { isPremium: false, fcmToken: 'tok_n1', tzOffsetMinutes: offsetFor(12) },
    'users/n2': { isPremium: false, fcmToken: 'tok_n2', tzOffsetMinutes: offsetFor(3) },
    'users/n3': { isPremium: false, fcmToken: 'tok_bad', tzOffsetMinutes: 0, lastCampaignAtMs: 0 },
    'users/n4': { isPremium: false, fcmToken: 'tok_n4', lastCampaignAtMs: now - 3600e3 },
    'users/n5': { isPremium: false },
    'users/n6': { isPremium: true, fcmToken: 'tok_n6' },
  });
  try {
    const calls = stubMessaging({ fail: { tok_bad: 'messaging/registration-token-not-registered' } });
    const owner = as(app, OWNER);
    const tpls = await owner.get('/notifications/templates');
    assert.equal(tpls.body.items.length, 10);
    assert.ok(tpls.body.items.every((t) => !/\bAI\b/.test(`${t.title} ${t.body}`)));

    const prev = await owner.post('/notifications/audience/preview', { audience: { preset: 'free_users' } });
    assert.equal(prev.status, 200);
    assert.equal(prev.body.count, 5);
    assert.ok(prev.body.sample.every((s) => Object.keys(s).sort().join() === 'country,lastActiveAt,uid'));
    assert.equal((await owner.post('/notifications/audience/preview', { audience: { preset: 'inactive_days' } })).status, 400);

    assert.equal((await owner.post('/notifications/campaigns', { name: 'x', audience: { preset: 'bogus' } })).status, 400);
    const c = await owner.post('/notifications/campaigns', {
      name: 'Tarot nudge', templateId: 'tpl_tarot', audience: { preset: 'free_users' }, schedule: { type: 'now' },
    });
    assert.equal(c.status, 201, JSON.stringify(c.body));
    assert.match(c.body.id, /^cmp_[a-z]+$/);
    assert.equal((await owner.post(`/notifications/campaigns/${c.body.id}/send`, {})).status, 400); // reason
    const sent = await owner.post(`/notifications/campaigns/${c.body.id}/send`, REASON);
    assert.equal(sent.status, 200, JSON.stringify(sent.body));
    assert.equal(sent.body.status, 'sent');

    const ns = require('../../services/notificationService');
    const n3Quiet = ns.isQuietHoursFor({ tzOffsetMinutes: 0 }, Date.now());
    const sentTokens = calls.flatMap((m) => m.tokens).sort();
    const expected = ['tok_n1', ...(n3Quiet ? [] : ['tok_bad'])].sort();
    assert.deepEqual(sentTokens, expected);
    const s = sent.body.stats;
    assert.equal(s.targeted, 5);
    assert.equal(s.noToken, 1);
    assert.equal(s.skippedFrequencyCap, 1);
    assert.equal(s.skippedQuietHours, n3Quiet ? 2 : 1);
    assert.equal(calls[0].data.title, 'Your card is waiting');
    if (!n3Quiet) {
      assert.equal(app.fake.read('users/n3').fcmToken, undefined); // invalid token cleared
      assert.equal(app.fake.read(`notification_deliveries/${c.body.id}__n3`).status, 'failed');
    }
    const d1 = app.fake.read(`notification_deliveries/${c.body.id}__n1`);
    assert.equal(d1.status, 'sent');
    assert.ok(app.fake.read('users/n1').lastCampaignAtMs > 0);

    // Sending again is refused; events update analytics once.
    assert.equal((await owner.post(`/notifications/campaigns/${c.body.id}/send`, REASON)).status, 409);
    assert.equal(await ns.recordNotificationEvent('n1', c.body.id, 'notification_received'), true);
    assert.equal(await ns.recordNotificationEvent('n1', c.body.id, 'notification_received'), false);
    assert.equal(await ns.recordNotificationEvent('n1', c.body.id, 'converted'), false); // not opened yet
    assert.equal(await ns.recordNotificationEvent('n1', c.body.id, 'notification_opened'), true);
    assert.equal(await ns.recordNotificationEvent('n1', c.body.id, 'purchase'), true);
    assert.equal(await ns.recordNotificationEvent('nobody', c.body.id, 'opened'), false);

    const an = await owner.get('/notifications/analytics?range=7d');
    assert.equal(an.status, 200);
    assert.equal(an.body.totals.sent, 1);
    assert.equal(an.body.totals.delivered, 1);
    assert.equal(an.body.totals.opened, 1);
    assert.equal(an.body.totals.converted, 1);
    assert.equal(an.body.byCampaign[0].name, 'Tarot nudge');
    const camp = (await owner.get('/notifications/campaigns')).body.items[0];
    assert.equal(camp.stats.opened, 1);
  } finally {
    await app.close();
  }
});

test('scheduled campaigns: once runs when due, daily user-time plans per offset, pause/cancel', async () => {
  const app = await boot({
    'users/s1': { isPremium: false, fcmToken: 'tok_s1', tzOffsetMinutes: 330 },
  });
  try {
    stubMessaging();
    const owner = as(app, OWNER);
    // Daily user-time inside quiet hours is refused.
    const quiet = await owner.post('/notifications/campaigns', { name: 'd', title: 't', body: 'b', schedule: { type: 'daily', time: '23:00', timezone: 'user' } });
    assert.equal(quiet.status, 400);

    const once = await owner.post('/notifications/campaigns', {
      name: 'Once', title: 'Hello', body: 'World', schedule: { type: 'once', at: new Date(Date.now() + 120e3).toISOString() },
    });
    assert.equal(once.status, 201, JSON.stringify(once.body));
    const sch = await owner.post(`/notifications/campaigns/${once.body.id}/send`, REASON);
    assert.equal(sch.body.status, 'scheduled');
    const ns = require('../../services/notificationService');
    let summary = await ns.dispatchDueCampaigns({ nowMs: Date.now() });
    assert.equal(summary.planned, 0);
    summary = await ns.dispatchDueCampaigns({ nowMs: Date.now() + 10 * 60e3 });
    assert.equal(summary.planned, 1);
    const after = app.fake.read(`notification_campaigns/${once.body.id}`);
    assert.equal(after.status, ns.isQuietHoursFor({ tzOffsetMinutes: 330 }, Date.now()) ? 'not_sent' : 'sent');
    assert.equal(after.s_targeted, 1);

    // dueOffsets: 09:00 local for IST (+330) is 03:30 UTC.
    const at = Date.parse('2026-10-05T03:30:00Z');
    const due = ns.dueOffsets('09:00', at - 5 * 60e3, at);
    assert.ok(due.some((d) => d.offset === 330 && d.localDate === '2026-10-05'));
    const plan = ns.planRuns({ status: 'scheduled', schedule: { type: 'daily', time: '09:00', timezone: 'user' }, dailyCursorMs: at - 5 * 60e3 }, at);
    assert.ok(plan.queue.some((q) => q.where && q.where[2] === 330));

    const c = await owner.post('/notifications/campaigns', { name: 'P', title: 't', body: 'b', schedule: { type: 'daily', time: '09:00', timezone: 'UTC' } });
    await owner.post(`/notifications/campaigns/${c.body.id}/send`, REASON);
    assert.equal((await owner.post(`/notifications/campaigns/${c.body.id}/pause`, REASON)).body.status, 'paused');
    assert.equal((await owner.post(`/notifications/campaigns/${c.body.id}/cancel`, REASON)).body.status, 'cancelled');
    assert.equal((await owner.post(`/notifications/campaigns/${c.body.id}/pause`, REASON)).status, 409);
  } finally {
    await app.close();
  }
});

test('test push goes only to the requesting admin\'s own devices', async () => {
  const app = await boot({ 'users/me': { email: OWNER, fcmToken: 'tok_owner' }, 'users/other': { email: 'x@y.com', fcmToken: 'tok_x' } });
  try {
    const calls = stubMessaging();
    const owner = as(app, OWNER);
    assert.equal((await owner.post('/notifications/test', { title: 'T', body: 'B', email: 'x@y.com' })).status, 403);
    const ok = await owner.post('/notifications/test', { title: 'T', body: 'B' });
    assert.equal(ok.status, 200, JSON.stringify(ok.body));
    assert.deepEqual(calls.flatMap((c) => c.tokens), ['tok_owner']);
  } finally {
    await app.close();
  }
});

// ------------------------------------------------------------------ engine

test('engine: Sun sign for a known date, Lahiri ≈ 24°, seed charts pass, ascendant sanity', () => {
  const e = require('../../services/engineService');
  const ay = e.lahiriAyanamsa(Date.parse('2026-01-01T00:00:00Z'));
  assert.ok(ay > 24.1 && ay < 24.3, String(ay));
  // 15 Aug 2026 noon UTC: tropical Sun ~142.6° (Leo); sidereal ~118.4° (Cancer).
  const trop = e.positionsAt(Date.parse('2026-08-15T12:00:00Z'), { zodiac: 'tropical' }).positions.find((p) => p.body === 'Sun');
  assert.ok(trop.lon > 142 && trop.lon < 143.3, String(trop.lon));
  const chart = e.computeChart({ date: '2026-08-15', time: '12:00', lat: 28.61, lon: 77.21, tzOffset: '+05:30' });
  assert.equal(chart.placements.find((p) => p.body === 'Sun').sign, 'Cancer');
  assert.equal(chart.houses.length, 12);
  assert.ok(chart.placements.every((p) => p.house >= 1 && p.house <= 12 && p.nakshatra));
  assert.ok(Math.abs(e.separation(chart.placements.find((p) => p.body === 'Rahu').longitude, chart.placements.find((p) => p.body === 'Ketu').longitude) - 180) < 1e-6);
  // Whole-sign: the ascendant's sign is house 1.
  assert.equal(chart.houses[0].sign, chart.ascendant.sign);
  // J2000 at Greenwich, tropical: textbook Sun 280.37°, Moon 223.32°.
  const j = e.positionsAt(Date.parse('2000-01-01T12:00:00Z'), { zodiac: 'tropical' }).positions;
  assert.ok(Math.abs(j.find((p) => p.body === 'Sun').lon - 280.37) < 0.05);
  assert.ok(Math.abs(j.find((p) => p.body === 'Moon').lon - 223.32) < 0.1);
  for (const t of e.SEED_TESTS) {
    const c = e.computeChart(t.birth);
    const r = e.compare(c, t.expected, []);
    assert.equal(r.passed, true, `${t.id}: ${JSON.stringify(r.comparison)}`);
  }
  assert.throws(() => e.parseBirth({ date: '2026-13-40', time: '25:00', lat: 100, lon: 0, tzOffset: 'x' }));
  assert.ok(e.computeChart({ date: '2000-01-01', time: '12:00', lat: 0, lon: 0, tzOffset: 0 }).aspects.every((a) => a.orb <= 8));
});

test('engine routes: info, seeded tests, run with provider not connected, provider comparison', async () => {
  delete process.env.ASTROLOGY_CLIENT_ID;
  delete process.env.ASTROLOGY_CLIENT_SECRET;
  const app = await boot();
  try {
    const owner = as(app, OWNER);
    const info = await owner.get('/engine');
    assert.equal(info.body.zodiac, 'sidereal');
    assert.equal(info.body.houseSystem, 'whole_sign');
    assert.match(info.body.ayanamsa, /Lahiri/);
    assert.ok(info.body.calculationVersion);
    const tests = await owner.get('/engine/tests');
    assert.equal(tests.body.items.length, 3);
    const run = await owner.post('/engine/run', { testId: 'seed_gandhi' });
    assert.equal(run.status, 200, JSON.stringify(run.body));
    assert.equal(run.body.passed, true);
    assert.equal(run.body.provider.status, 'not_connected');
    assert.ok(run.body.transits.length >= 9);
    assert.ok((await owner.get('/engine/tests')).body.items.find((t) => t.id === 'seed_gandhi').lastRun.passed);
    const wrong = await owner.post('/engine/run', { birth: { date: '2000-01-01', time: '12:00', lat: 51.48, lon: 0, tzOffset: 0 }, expected: { Sun: 'Leo' } });
    assert.equal(wrong.body.passed, false);
    assert.equal((await owner.post('/engine/run', { birth: { date: 'x' } })).status, 400);
    const saved = await owner.post('/engine/tests', { name: 'Mine', birth: { date: '1990-05-05', time: '06:30', lat: 19.07, lon: 72.88, tzOffset: '+05:30' }, expected: { Sun: 'Aries' } });
    assert.equal(saved.status, 201);
    assert.equal((await owner.post('/engine/tests', { name: 'Bad', birth: { date: '1990-05-05', time: '06:30', lat: 19, lon: 72, tzOffset: 330 }, expected: { Pluto: 'Leo' } })).status, 400);
  } finally {
    await app.close();
  }
});

test('engine: provider placements are parsed and compared within 1°', () => {
  const e = require('../../services/engineService');
  const birth = { date: '2000-01-01', time: '12:00', lat: 51.48, lon: 0, tzOffset: 0 };
  const chart = e.computeChart(birth);
  const sun = chart.placements.find((p) => p.body === 'Sun');
  const provider = e.parseProviderPlacements({ data: { planet_position: [
    { name: 'Sun', position: sun.signIndex + 1, degree: sun.degree + 0.3 },
    { name: 'Moon', longitude: chart.placements.find((p) => p.body === 'Moon').longitude + 2 },
  ] } });
  const r = e.compare(chart, {}, provider);
  assert.equal(r.comparison.find((c) => c.body === 'Sun').match, true);
  assert.equal(r.comparison.find((c) => c.body === 'Moon').match, false);
});
