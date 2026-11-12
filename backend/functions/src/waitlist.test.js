const test = require('node:test');
const assert = require('node:assert/strict');
const crypto = require('node:crypto');
const http = require('node:http');

const { installFirestoreFake, freshRequire } = require('./services/testFirestore');

const SITE = 'https://myorbitara.app';

async function withServer(fn) {
  const fake = installFirestoreFake();
  const { createWaitlistApp } = freshRequire('../waitlist');
  const server = http.createServer(createWaitlistApp());
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const base = `http://127.0.0.1:${server.address().port}`;
  const post = async (body, origin = SITE) => {
    const res = await fetch(`${base}/waitlist`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', ...(origin ? { Origin: origin } : {}) },
      body: typeof body === 'string' ? body : JSON.stringify(body),
    });
    return { status: res.status, headers: res.headers, json: await res.json() };
  };
  try {
    await fn({ fake, post, base });
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
}

const docPath = (email) => `waitlist/${crypto.createHash('sha256').update(email).digest('hex')}`;

test('a sign-up from the site is stored once per address', async () => {
  await withServer(async ({ fake, post }) => {
    const first = await post({ email: '  Reader@Example.com ', platform: 'android' });
    assert.equal(first.status, 200);
    assert.deepEqual(first.json, { ok: true });
    assert.equal(first.headers.get('access-control-allow-origin'), SITE);

    const saved = fake.read(docPath('reader@example.com'));
    assert.equal(saved.email, 'reader@example.com');
    assert.equal(saved.platform, 'android');
    assert.equal(saved.source, 'website');

    const again = await post({ email: 'reader@example.com', platform: 'ios' });
    assert.equal(again.status, 200);
    assert.equal(fake.paths().filter((p) => p.startsWith('waitlist/')).length, 1);
    assert.equal(fake.read(docPath('reader@example.com')).platform, 'ios');
  });
});

test('bad input is refused with a sentence the site can show', async () => {
  await withServer(async ({ fake, post }) => {
    for (const [body, error] of [
      [{ platform: 'android' }, 'Please enter your email address.'],
      [{ email: 'not-an-email', platform: 'android' }, 'That email address doesn’t look right.'],
      [{ email: `${'a'.repeat(250)}@x.co`, platform: 'android' }, 'That email address doesn’t look right.'],
      [{ email: 'reader@example.com' }, 'Choose Android or iPhone.'],
      [{ email: 'reader@example.com', platform: 'windows' }, 'Choose Android or iPhone.'],
    ]) {
      const res = await post(body);
      assert.equal(res.status, 400);
      assert.equal(res.json.error, error);
    }
    const malformed = await post('{"email":');
    assert.equal(malformed.status, 400);
    assert.equal(fake.paths().length, 0);
  });
});

test('the hidden field answers ok and stores nothing', async () => {
  await withServer(async ({ fake, post }) => {
    const res = await post({ email: 'bot@example.com', platform: 'android', company: 'Acme' });
    assert.equal(res.status, 200);
    assert.equal(fake.paths().length, 0);
  });
});

test('other websites cannot post to the list', async () => {
  await withServer(async ({ fake, post }) => {
    const res = await post({ email: 'reader@example.com', platform: 'android' }, 'https://evil.example');
    assert.equal(res.status, 403);
    assert.equal(res.headers.get('access-control-allow-origin'), null);
    // Localhost is only allowed under the emulator.
    const local = await post({ email: 'reader@example.com', platform: 'android' }, 'http://localhost:4321');
    assert.equal(local.status, 403);
    assert.equal(fake.paths().length, 0);
  });
});

test('a burst from one address is rate limited', async () => {
  await withServer(async ({ post }) => {
    let last;
    for (let i = 0; i < 9; i += 1) last = await post({ email: `r${i}@example.com`, platform: 'android' });
    assert.equal(last.status, 429);
  });
});
