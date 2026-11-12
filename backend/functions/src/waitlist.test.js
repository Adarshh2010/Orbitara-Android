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

async function postPartner(base, body, origin = SITE) {
  const res = await fetch(`${base}/waitlist/partners`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Origin: origin },
    body: JSON.stringify(body),
  });
  return { status: res.status, json: await res.json() };
}

test('investor interest keeps a name and an email or phone, once per contact', async () => {
  await withServer(async ({ fake, base }) => {
    const byEmail = await postPartner(base, { name: '  Ada   Lovelace ', contact: 'Ada@Example.com' });
    assert.equal(byEmail.status, 200);
    const saved = fake.read(docPath('ada@example.com').replace('waitlist/', 'partner_interest/'));
    assert.deepEqual([saved.name, saved.contact, saved.contactType, saved.source], ['Ada Lovelace', 'ada@example.com', 'email', 'website']);

    const byPhone = await postPartner(base, { name: 'Ravi', contact: '+44 (20) 7946-0958' });
    assert.equal(byPhone.status, 200);
    assert.equal(fake.read(docPath('+442079460958').replace('waitlist/', 'partner_interest/')).contactType, 'phone');

    await postPartner(base, { name: 'Ada L.', contact: 'ada@example.com' });
    assert.equal(fake.paths().filter((p) => p.startsWith('partner_interest/')).length, 2);
    assert.equal(fake.paths().filter((p) => p.startsWith('waitlist/')).length, 0);
  });
});

test('investor interest refuses missing or unreadable details', async () => {
  await withServer(async ({ fake, base }) => {
    for (const [body, error] of [
      [{ contact: 'ada@example.com' }, 'Please enter your name.'],
      [{ name: 'x'.repeat(121), contact: 'ada@example.com' }, 'That name is too long.'],
      [{ name: 'Ada' }, 'Please enter an email or phone number.'],
      [{ name: 'Ada', contact: 'ada@' }, 'That email address doesn’t look right.'],
      [{ name: 'Ada', contact: '12345' }, 'That doesn’t look like an email or phone number.'],
      [{ name: 'Ada', contact: 'call me maybe' }, 'That doesn’t look like an email or phone number.'],
    ]) {
      const res = await postPartner(base, body);
      assert.equal(res.status, 400);
      assert.equal(res.json.error, error);
    }
    assert.equal((await postPartner(base, { name: 'Ada', contact: 'ada@example.com' }, 'https://evil.example')).status, 403);
    assert.equal(fake.paths().length, 0);
  });
});

test('orbitara.app is someone else\'s site and cannot post', async () => {
  await withServer(async ({ fake, post }) => {
    for (const origin of ['https://orbitara.app', 'https://www.orbitara.app']) {
      assert.equal((await post({ email: 'reader@example.com', platform: 'android' }, origin)).status, 403);
    }
    assert.equal(fake.paths().length, 0);
  });
});
