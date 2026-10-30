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
    [`report_jobs/${reportId}`]: { id: reportId, uid: 'qa_reader', type: 'compatibility', status: 'generated', createdAtMs: now, attempts: 1,
      request: { route: '/compatibility-report', reportId: 'qa_pair', mode: 'preview', subject: { userName: 'QA Reader', partnerName: 'Fixture Partner', userSign: 'Leo', partnerSign: 'Cancer', overall: 70 } } },
    'users/qa_reader/compatibilityReports/qa_pair': { previewText: 'Old report fixture' },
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
