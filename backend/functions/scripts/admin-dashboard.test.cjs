/** Browser integration against the actual admin UI and actual Express admin handlers.
 * Firebase Auth/Firestore and outbound providers are isolated fixtures, never production.
 * Uses installed Chrome; no Android emulator or live-user writes. */
const test = require('node:test');
const assert = require('node:assert/strict');
const path = require('node:path');
const fs = require('node:fs');
const express = require('express');
const { chromium } = require('playwright');
const { boot, account, adminDoc, installFetch, jsonResponse, OWNER } = require('../src/admin/routes/a2TestHarness');

test('Control Center browser audit', { timeout: 180000 }, async (t) => {
  const outbound = installFetch({ 'https://status.openai.com/': async () => jsonResponse(200, { status: { indicator: 'none', description: 'Operational (test fixture)' } }) });
  const now = Date.now();
  const logId = 'a'.repeat(64);
  const reportId = 'b'.repeat(28);
  const harness = await boot({
    ...account('qa_reader', { name: 'QA Reader', country: 'IN', signupAt: new Date(now), lastActiveAt: new Date(now) }),
    ...adminDoc('qa_analyst@example.com', 'analyst'),
    [`ask_logs/${logId}`]: { uid: 'qa_reader', atMs: now, question: 'When will my next job begin?', answer: 'A genuine stored test response.',
      status: 'completed', plan: 'free', language: 'English', depth: 'standard', inputTokens: 1000, outputTokens: 200,
      costUsd: .0041, costSource: 'openrouter', chargedQuestions: 1, refundedQuestions: 0,
      calls: [{ model: 'openai/gpt-4o-mini', generationId: 'gen-qa123', costUsd: .0041, costSource: 'openrouter', inputTokens: 1000, outputTokens: 200 }] },
    [`ask_log_daily/${new Date(now).toISOString().slice(0, 10)}`]: { questions: 1, completed: 1, failed: 0, chargedQuestions: 1, reportedCostUsd: .0041, estimatedCostUsd: 0, unknownCosts: 0, inputTokens: 1000, outputTokens: 200 },
    'notification_campaigns/qa_campaign': { name: 'Zero-send campaign fixture', status: 'sent', s_targeted: 78, s_noToken: 54, s_skippedQuietHours: 24 },
    'remote_config/paywall': { experiments: { exp_browser: { id: 'exp_browser', name: 'Recorded behavior fixture', status: 'stopped', placement: 'pro',
      variants: [{ id: 'A', weight: 1 }, { id: 'B', weight: 1 }] } } },
    'paywall_experiment_stats/exp_browser': { measurementStartedAtMs: now, v_A_reportedViews: 100, v_A_reportedPurchasers: 10,
      v_B_reportedViews: 100, v_B_reportedPurchasers: 25, v_A_views: 200, v_A_purchases: 30, v_A_revenueUsd: 999 },
    [`report_jobs/${reportId}`]: { id: reportId, uid: 'qa_reader', type: 'compatibility', status: 'generated', createdAtMs: now, attempts: 1,
      request: { route: '/compatibility-report', reportId: 'qa_pair', mode: 'preview', subject: { userName: 'QA Reader', partnerName: 'Fixture Partner', userSign: 'Leo', partnerSign: 'Cancer', overall: 70 } } },
    'users/qa_reader/compatibilityReports/qa_pair': { previewText: 'Old report fixture' },
    'analytics_meta/segments': { enabledAtMs: now - 40 * 86400000 },
    [`analytics_segments/${new Date(now).toISOString().slice(0, 10)}_android`]: { dateMs: Date.parse(new Date(now).toISOString().slice(0, 10)), dimensions: { country: 'IN', platform: 'android', appVersion: '3.0', source: 'play_store' }, funnel: { first_open: 2, ask: 1 }, readings: { chart: { started: 2, helpful: 1 } } },
    [`analytics_segments/${new Date(now).toISOString().slice(0, 10)}_ios`]: { dateMs: Date.parse(new Date(now).toISOString().slice(0, 10)), dimensions: { country: 'IN', platform: 'ios', appVersion: '3.0', source: 'play_store' }, funnel: { first_open: 5 }, readings: { chart: { started: 5 } } },
    ...Object.fromEntries(Array.from({ length: 55 }, (_, i) => [`content/fixture_${String(i).padStart(3, '0')}`, {
      title: `Library fixture ${String(i).padStart(3, '0')}`, type: 'article', status: 'draft', tags: [], updatedAtMs: now - i * 1000,
    }])),
    'payment_events/unknown_product_price': { uid: 'fixture_other', productId: 'fixture_unknown_product', atMs: now - 1000,
      type: 'NON_RENEWING_PURCHASE', status: 'completed', amountUsd: null, environment: 'PRODUCTION' },
  });
  const host = express();
  host.use(express.json());
  host.use('/api/admin', async (req, res) => {
    const result = await harness.call(req.method, `/admin${req.url}`, { token: String(req.headers.authorization || '').replace(/^Bearer /, ''),
      body: ['POST', 'PUT', 'DELETE'].includes(req.method) ? req.body : undefined, appCheck: null });
    res.status(result.status).json(result.body);
  });
  host.use(express.static(path.resolve(__dirname, '../../website')));
  const server = await new Promise((resolve) => { const s = host.listen(0, '127.0.0.1', () => resolve(s)); });
  const base = `http://127.0.0.1:${server.address().port}`;
  const chrome = process.env.ADMIN_TEST_CHROME || '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome';
  const browser = await chromium.launch({ headless: true, ...(fs.existsSync(chrome) ? { executablePath: chrome } : {}) });
  t.after(async () => { await browser.close(); await new Promise((r) => server.close(r)); await harness.close(); outbound.restore(); });
  const page = await browser.newPage();
  page.setDefaultTimeout(10000);
  const errors = [];
  page.on('pageerror', (error) => errors.push(error.message));
  await page.route('https://fonts.googleapis.com/**', (route) => route.abort());
  await page.route('https://fonts.gstatic.com/**', (route) => route.abort());
  await page.route('**/admin/js/auth.js', (route) => route.fulfill({ contentType: 'application/javascript', body: `
    export class ConfigMissingError extends Error {}
    export async function initAuth() {}
    export function onUser(cb) { cb({email:${JSON.stringify(OWNER)}}); }
    export async function getToken() { return 'admin:${OWNER}'; }
    export async function reauth() { return true; }
    export async function signIn() {}
    export async function signOut() {}
    export function friendlyAuthError(e) { return e.message; }
  ` }));
  async function visit(route) {
    await page.goto(`${base}/admin/#${route}`);
    await page.waitForSelector('#main h1');
    await page.waitForFunction(() => !document.querySelector('#main [aria-busy="true"]'));
    assert.equal(await page.locator('#main .error-state').count(), 0, `${route}: ${await page.locator('#main').innerText()}`);
  }

  await t.test('every page and list tab loads using actual handlers', async () => {
    const routes = ['/home', '/revenue', '/realtime', '/users', '/users/qa_reader', '/support', '/support/qa_reader',
      '/payments', '/payments?tab=subscriptions', '/payments?tab=products', '/payments?tab=refunds', '/payments?tab=failed',
      '/paywalls', '/paywalls?tab=experiments', '/reports', '/reports/health', '/content', '/content/new',
      '/notifications', '/notifications?tab=templates', '/notifications?tab=analytics', '/flags', '/config',
      '/analytics', '/ai', '/ask-logs', '/engine', '/system', '/security', '/security?tab=audit', '/security?tab=sessions', '/security?tab=keys', '/data'];
    for (const route of routes) await visit(route);
    assert.deepEqual(errors, []);
  });

  await t.test('Ask log opens the stored question and returned answer with price and token data', async () => {
    await visit('/ask-logs');
    assert.ok((await page.locator('#main').innerText()).includes('$0.004100'));
    await page.getByRole('link', { name: /Read question and answer/ }).click();
    await page.getByText('A genuine stored test response.', { exact: true }).waitFor();
    assert.ok((await page.locator('.drawer').innerText()).includes('1,000'));
    assert.ok(harness.auditActions().includes('ai.logs.read'));
    await page.getByRole('button', { name: 'Close', exact: true }).last().click();
  });

  await t.test('invalid HTML from a backend cannot masquerade as empty successful data', async () => {
    await page.route('**/api/admin/ai/logs/pricing', (route) => route.fulfill({ status: 200, contentType: 'text/html', body: '<html>Hosting fallback</html>' }));
    try {
      const result = await page.evaluate(async () => {
        const { api } = await import('/admin/js/api.js');
        try { await api.get('/ai/logs/pricing'); return { succeeded: true }; }
        catch (error) { return { status: error.status, message: error.message }; }
      });
      assert.equal(result.status, 502);
      assert.match(result.message, /invalid response/);
    } finally { await page.unroute('**/api/admin/ai/logs/pricing'); }
  });

  await t.test('notification details expose the real 54-no-token / 24-quiet outcome without sending again', async () => {
    await visit('/notifications');
    await page.getByRole('link', { name: 'View delivery details for Zero-send campaign fixture', exact: true }).click();
    await page.getByText('No registered push token', { exact: true }).waitFor();
    const text = await page.locator('.drawer').innerText();
    assert.match(text, /Not sent/);
    assert.match(text, /54/);
    assert.match(text, /24/);
    assert.match(text, /do not send later automatically/);
    assert.equal(harness.fake.paths().some((p) => p.startsWith('notification_deliveries/')), false);
    await page.getByRole('button', { name: 'Close', exact: true }).last().click();
  });

  await t.test('a slow older filter response never overwrites the latest selection', async () => {
    await visit('/home');
    const actual = await page.evaluate(async () => {
      const { load, h } = await import('/admin/js/ui.js');
      const container = h('div'); document.body.append(container);
      let old; let latest;
      load(container, () => new Promise((r) => { old = r; }), (v) => h('span', null, v));
      load(container, () => new Promise((r) => { latest = r; }), (v) => h('span', null, v));
      latest('Latest selection'); await new Promise((r) => setTimeout(r, 0));
      old('Stale selection'); await new Promise((r) => setTimeout(r, 0));
      const text = container.textContent; container.remove(); return text;
    });
    assert.equal(actual, 'Latest selection');
  });

  await t.test('a flag is created through the real form, reason confirmation, server, and audit log', async () => {
    await visit('/flags');
    await page.getByRole('button', { name: 'Add flag', exact: true }).click();
    await page.getByLabel('Key', { exact: true }).fill('qa_browser_flag');
    await page.getByLabel('Label', { exact: true }).fill('Browser test flag');
    await page.getByLabel('Reason (recorded in the audit log)').fill('Isolated browser verification');
    await page.getByRole('dialog').getByRole('button', { name: 'Add flag', exact: true }).click();
    await page.getByText('Browser test flag', { exact: true }).waitFor();
    assert.ok(harness.auditActions().some((action) => action.startsWith('flags.')));
  });

  await t.test('notification drafts preserve the real instant and test-send deep link', async () => {
    await visit('/notifications');
    await page.getByRole('button', { name: 'New campaign', exact: true }).click();
    await page.getByLabel('Campaign name', { exact: true }).fill('Browser schedule fixture');
    await page.getByLabel('Title', { exact: true }).fill('Fixture notification');
    await page.getByLabel('Body', { exact: true }).fill('A test fixture, never sent to customers.');
    await page.getByLabel('Deep link', { exact: true }).fill('orbitara://journal');
    await page.getByRole('button', { name: 'Once', exact: true }).click();
    const chosenTime = await page.evaluate(() => {
      const d = new Date(Date.now() + 86400000); d.setHours(12, 34, 0, 0);
      const pad = (v) => String(v).padStart(2, '0');
      return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T12:34`;
    });
    await page.getByLabel('Send at (your local time)', { exact: true }).fill(chosenTime);
    assert.equal(await page.getByLabel('Timezone', { exact: true }).isVisible(), false);
    let testPayload;
    await page.route('**/api/admin/notifications/test', async (route) => {
      testPayload = route.request().postDataJSON();
      await route.continue();
    });
    await page.getByRole('button', { name: 'Test send to me', exact: true }).click();
    await page.getByRole('dialog').getByRole('button', { name: 'Send test', exact: true }).click();
    await page.getByText(/No app install signed in with your email has a push token yet/).waitFor();
    assert.equal(testPayload.deepLink, 'orbitara://journal');
    await page.getByRole('button', { name: 'Cancel', exact: true }).last().click();
    await page.getByRole('button', { name: 'Save draft', exact: true }).click();
    await page.getByRole('link', { name: 'View delivery details for Browser schedule fixture', exact: true }).waitFor();
    const draft = harness.fake.paths().filter((p) => p.startsWith('notification_campaigns/')).map((p) => harness.fake.read(p)).find((d) => d.name === 'Browser schedule fixture');
    assert.equal(draft.status, 'draft');
    assert.equal(draft.schedule.timezone, 'UTC');
    assert.equal(draft.schedule.at, await page.evaluate((value) => new Date(value).toISOString(), chosenTime));
    assert.equal(harness.fake.paths().some((p) => p.startsWith('notification_deliveries/')), false);
  });

  await t.test('report regeneration runs through the real confirmation and replaces stored content', async () => {
    await visit(`/reports?job=${reportId}`);
    await page.getByRole('button', { name: 'Regenerate', exact: true }).click();
    await page.getByLabel('Reason (recorded in the audit log)').fill('Repairing the fixture report');
    await page.getByRole('button', { name: 'Regenerate', exact: true }).last().click();
    await page.getByText(/Generated on the server/).waitFor();
    assert.match(harness.fake.read('users/qa_reader/compatibilityReports/qa_pair').previewText, /^Reading #/);
    assert.ok(harness.auditActions().includes('reports.regenerate'));
    await page.getByRole('button', { name: 'Close', exact: true }).last().click();
  });

  await t.test('content is created, published, and unpublished through its actual controls', async () => {
    await visit('/content/new');
    await page.getByLabel('Title', { exact: true }).fill('Browser content fixture');
    await page.getByLabel('Body', { exact: true }).fill('A stored fixture article.');
    await page.getByRole('button', { name: 'Create draft', exact: true }).click();
    await page.getByRole('button', { name: 'Publish', exact: true }).waitFor();
    await page.getByRole('button', { name: 'Publish', exact: true }).click();
    await page.getByRole('dialog').getByRole('button', { name: 'Publish', exact: true }).click();
    await page.getByRole('button', { name: 'Unpublish', exact: true }).waitFor();
    const path = harness.fake.paths().find((p) => p.startsWith('content/') && harness.fake.read(p).title === 'Browser content fixture');
    assert.ok(path);
    assert.equal(harness.fake.read(path).status, 'published');
    await page.getByRole('button', { name: 'Update published content', exact: true }).waitFor();
    assert.equal(await page.getByRole('button', { name: 'Save draft', exact: true }).count(), 0);
    await page.getByLabel('Body', { exact: true }).fill('An updated published fixture article.');
    await page.getByRole('button', { name: 'Update published content', exact: true }).click();
    await page.getByText('Published content updated', { exact: true }).waitFor();
    assert.equal(harness.fake.read(path).status, 'published');
    assert.equal(harness.fake.read(path).body, 'An updated published fixture article.');
    await page.getByRole('button', { name: 'Unpublish', exact: true }).click();
    await page.getByRole('dialog').getByRole('button', { name: 'Unpublish', exact: true }).click();
    await page.getByRole('button', { name: 'Publish', exact: true }).waitFor();
    assert.equal(harness.fake.read(path).status, 'draft');
  });

  await t.test('configuration saves and user blocking really affects app access', async () => {
    await visit('/config');
    await page.getByLabel('Support email', { exact: true }).fill('support-fixture@example.com');
    await page.getByRole('button', { name: 'Save configuration', exact: true }).click();
    await page.getByLabel('Reason (recorded in the audit log)').fill('Verify configuration persistence');
    await page.getByRole('dialog').getByRole('button', { name: 'Save', exact: true }).click();
    await page.getByText('Configuration saved', { exact: true }).waitFor();
    const config = await harness.owner.get('/config');
    assert.equal(config.body.supportEmail, 'support-fixture@example.com');
    await visit('/users/qa_reader');
    await page.getByRole('button', { name: 'Block', exact: true }).click();
    await page.getByLabel('Reason (recorded in the audit log)').fill('Isolated access-control fixture');
    await page.getByRole('dialog').getByRole('button', { name: 'Block user', exact: true }).click();
    await page.getByRole('button', { name: 'Unblock', exact: true }).waitFor();
    assert.equal(harness.fake.read('users/qa_reader').status, 'blocked');
    const denied = await harness.call('POST', '/ask', { token: 'uid:qa_reader', body: { prompt: 'Fixture', metered: true, requestId: '11111111-1111-4111-8111-111111111111' } });
    assert.equal(denied.status, 403);
    await page.getByRole('button', { name: 'Unblock', exact: true }).click();
    await page.getByLabel('Reason (recorded in the audit log)').fill('Restore fixture access');
    await page.getByRole('button', { name: 'Unblock', exact: true }).last().click();
    await page.getByRole('button', { name: 'Block', exact: true }).waitFor();
    assert.equal(harness.fake.read('users/qa_reader').status, 'active');
  });

  await t.test('account export downloads every page including nested versions and explicitly selected private data', async () => {
    for (let i = 0; i < 125; i++) await harness.fake.db.doc(`users/qa_reader/ledger/export_${i}`).set({ amount: 1, reason: 'FIXTURE' });
    await harness.fake.db.doc('users/qa_reader/backups/latest').set({ profile_birthDate: '1990-08-01' });
    await harness.fake.db.doc('users/qa_reader/journal/missing/versions/old/chunks/0').set({ text: 'A preserved journal version' });
    await visit('/users/qa_reader');
    await page.getByRole('button', { name: 'Export data', exact: true }).click();
    assert.equal(await page.getByLabel('Include private Ask questions and answers', { exact: true }).isChecked(), true);
    await page.getByLabel('Reason (recorded in the audit log)').fill('Isolated account access request');
    const downloadPromise = page.waitForEvent('download');
    await page.getByRole('button', { name: 'Export', exact: true }).click();
    const download = await downloadPromise;
    const exported = JSON.parse(fs.readFileSync(await download.path(), 'utf8'));
    assert.equal(exported.complete, true);
    assert.equal(exported.scope.includeBirthData, true);
    assert.equal(exported.scope.includeAskData, true);
    assert.equal(exported.records.filter((r) => r.path.startsWith('users/qa_reader/ledger/export_')).length, 125);
    assert.ok(exported.records.some((r) => r.path.endsWith('/versions/old/chunks/0')));
    assert.ok(exported.records.some((r) => r.data.question === 'When will my next job begin?'));
    assert.ok(harness.auditActions().includes('users.export.page'));
  });

  await t.test('a failed export page never downloads an incomplete file', async () => {
    await visit('/users/qa_reader');
    let requests = 0; let downloads = 0;
    const onDownload = () => { downloads++; };
    page.on('download', onDownload);
    const handler = async (route) => {
      requests++;
      if (requests === 2) await route.fulfill({ status: 503, contentType: 'application/json', body: JSON.stringify({ error: 'Fixture page unavailable. Retry the export.' }) });
      else await route.continue();
    };
    await page.route('**/api/admin/users/qa_reader/export', handler);
    try {
      await page.getByRole('button', { name: 'Export data', exact: true }).click();
      await page.getByLabel('Reason (recorded in the audit log)').fill('Verify interrupted export handling');
      await page.getByRole('button', { name: 'Export', exact: true }).click();
      await page.getByText('Fixture page unavailable. Retry the export.', { exact: true }).waitFor();
      assert.equal(requests, 2);
      assert.equal(downloads, 0);
      await page.getByRole('button', { name: 'Cancel', exact: true }).last().click();
    } finally { await page.unroute('**/api/admin/users/qa_reader/export', handler); page.off('download', onDownload); }
  });

  await t.test('support labels inconclusive checks without a false clean bill of health', async () => {
    await visit('/support/qa_reader');
    const text = await page.locator('#main').innerText();
    assert.match(text, /inconclusive/);
    assert.ok(!text.includes('No problems found'));
  });

  await t.test('combined analytics filters survive delayed choices and apply to every panel', async () => {
    const requests = [];
    const capture = (request) => { if (request.url().includes('/api/admin/analytics/')) requests.push(new URL(request.url())); };
    page.on('request', capture);
    const delay = async (route) => { await new Promise((r) => setTimeout(r, 250)); await route.continue(); };
    await page.route('**/api/admin/analytics/dimensions', delay);
    try {
      await visit('/analytics?country=IN&platform=android&appVersion=3.0');
      assert.equal(await page.getByLabel('Country', { exact: true }).inputValue(), 'IN');
      assert.equal(await page.getByRole('combobox', { name: 'Platform', exact: true }).inputValue(), 'android');
      const card = page.locator('section.card').filter({ has: page.getByRole('heading', { name: 'Reading experience', exact: true }) });
      await card.getByRole('cell', { name: 'Chart', exact: true }).waitFor();
      const chart = card.getByRole('row').filter({ has: page.getByRole('cell', { name: 'Chart', exact: true }) });
      assert.equal(await chart.getByRole('cell').nth(1).innerText(), '2');
      for (const endpoint of ['readings', 'funnel', 'retention', 'revenue', 'breakdown']) {
        assert.ok(requests.some((url) => url.pathname.endsWith(`/analytics/${endpoint}`) && url.searchParams.get('country') === 'IN' && url.searchParams.get('platform') === 'android' && url.searchParams.get('appVersion') === '3.0'), endpoint);
      }
    } finally { await page.unroute('**/api/admin/analytics/dimensions', delay); page.off('request', capture); }
  });

  await t.test('experiment results separate reported behavior from confirmed revenue and legacy amounts', async () => {
    await visit('/paywalls?tab=experiments');
    const row = page.getByRole('row').filter({ hasText: 'Recorded behavior fixture' });
    assert.equal(await row.getByRole('button', { name: 'Start', exact: true }).count(), 0);
    assert.match(await row.innerText(), /A 50% · B 50%/);
    await row.getByRole('button', { name: 'Results', exact: true }).click();
    const modal = page.getByRole('dialog');
    await modal.getByText('Verified revenue', { exact: true }).waitFor();
    assert.equal(await modal.getByRole('cell', { name: 'Unavailable', exact: true }).count(), 2);
    assert.match(await modal.innerText(), /not verified store charges/);
    assert.match(await modal.innerText(), /Earlier unvalidated app events/);
    assert.match(await modal.innerText(), /Unverified app amount \(USD\)/);
    assert.match(await modal.innerText(), /Adjusted p =/);
    assert.ok(!(await modal.innerText()).includes('confidence'));
    await modal.getByRole('button', { name: 'Close', exact: true }).click();
  });

  await t.test('content pagination reaches older records and search resets to the first matching page', async () => {
    await visit('/content');
    await page.getByRole('button', { name: 'Next', exact: true }).click();
    await page.getByRole('cell', { name: 'Library fixture 054', exact: true }).waitFor();
    await page.getByLabel('Search content', { exact: true }).fill('Library fixture 001');
    await page.getByRole('cell', { name: 'Library fixture 001', exact: true }).waitFor();
    assert.equal(await page.getByRole('button', { name: 'Previous', exact: true }).isDisabled(), true);
    assert.equal(await page.getByRole('button', { name: 'Next', exact: true }).isDisabled(), true);
  });

  await t.test('products display missing receipt prices as unknown with a known subtotal', async () => {
    await visit('/payments?tab=products');
    const row = page.getByRole('row').filter({ has: page.getByRole('cell', { name: /^fixture_unknown_product/ }) });
    await row.waitFor();
    assert.match(await row.innerText(), /1 missing price\(s\)/);
    assert.match(await row.innerText(), /Known subtotal:/);
    assert.match(await page.locator('#main').innerText(), /before store fees and taxes/);
  });

  await t.test('unavailable settings show a retryable error without an editable defaults form', async () => {
    const handler = (route) => route.fulfill({ status: 503, contentType: 'application/json', body: JSON.stringify({ error: 'Current app settings could not be loaded. Please retry before editing.' }) });
    await page.route('**/api/admin/config', handler);
    try {
      await page.goto(`${base}/admin/#/config`);
      await page.getByText('Current app settings could not be loaded. Please retry before editing.', { exact: true }).waitFor();
      assert.equal(await page.getByLabel('Support email', { exact: true }).count(), 0);
      await page.getByRole('button', { name: 'Try again', exact: true }).waitFor();
    } finally { await page.unroute('**/api/admin/config', handler); }
    await page.getByRole('button', { name: 'Try again', exact: true }).click();
    await page.getByLabel('Support email', { exact: true }).waitFor();
  });

  await t.test('the dashboard remains reachable on phone and tablet widths', async () => {
    for (const width of [320, 768, 1440]) {
      await page.setViewportSize({ width, height: 900 });
      await visit('/ask-logs');
      assert.equal(await page.locator('#main h1').innerText(), 'Ask logs & costs');
      const dimensions = await page.evaluate(() => ({ width: innerWidth, scroll: document.documentElement.scrollWidth }));
      assert.ok(dimensions.scroll <= dimensions.width + 1, `Document overflows at ${width}px: ${JSON.stringify(dimensions)}`);
    }
    const output = path.resolve(__dirname, '../../../build/admin-dashboard-audit');
    fs.mkdirSync(output, { recursive: true });
    await page.screenshot({ path: path.join(output, 'ask-logs-desktop.png'), fullPage: true });
    await visit('/notifications');
    await page.getByRole('link', { name: 'View delivery details for Zero-send campaign fixture', exact: true }).click();
    await page.getByText('No registered push token', { exact: true }).waitFor();
    await page.screenshot({ path: path.join(output, 'notification-delivery-details.png'), fullPage: true });
  });
});
