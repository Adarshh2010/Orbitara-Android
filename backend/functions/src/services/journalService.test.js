const test = require('node:test');
const assert = require('node:assert/strict');
const { boot, account, adminDoc } = require('../admin/routes/a2TestHarness');
const UID = 'journal_reader';
const entry = (id, content = 'Words that must survive') => ({ id, dateIso: '2026-10-27T00:30:00', content, moodName: 'CALM', astrologicalContext: 'A private prompt' });
const service = () => require('./journalService');

test('a journal larger than the legacy limit preserves every entry, including an individually oversized entry', async (t) => {
  const api = await boot(account(UID)); t.after(api.close);
  const entries = [entry('first', 'a'.repeat(800000)), entry('second', '🌙'.repeat(300000)), entry('third')];
  await service().ingestLegacy(UID, null, JSON.stringify(entries));
  const listed = await service().list(UID);
  assert.equal(listed.items.length, 3);
  for (const expected of entries) {
    let payload = ''; let chunk = 0;
    do {
      const page = await service().read(UID, service().hash(expected.id), { chunk });
      payload += page.payload; chunk = page.nextChunk;
    } while (chunk !== null);
    assert.deepEqual(JSON.parse(payload), [expected]);
    assert.equal(service().hash(payload), service().hash(JSON.stringify([expected])));
  }
});

test('duplicate triggers are idempotent and delayed legacy writes cannot replace newer words', async (t) => {
  const api = await boot(account(UID)); t.after(api.close);
  const older = JSON.stringify([entry('one', 'First version')]);
  const newer = JSON.stringify([entry('one', 'Second version')]);
  await service().ingestLegacy(UID, null, newer, { sourceAtMs: 200 });
  await service().ingestLegacy(UID, null, older, { sourceAtMs: 100 });
  await service().ingestLegacy(UID, null, newer, { sourceAtMs: 200 });
  const key = service().hash('one');
  assert.equal(JSON.parse((await service().read(UID, key)).payload)[0].content, 'Second version');
  assert.equal((await service().versions(UID, key)).items.length, 2);
});

test('returning to earlier words is a new revision rather than a duplicate upload', async (t) => {
  const api = await boot(account(UID)); t.after(api.close);
  const original = JSON.stringify([entry('one', 'Original')]);
  const changed = JSON.stringify([entry('one', 'Changed')]);
  await service().ingestLegacy(UID, null, original, { sourceAtMs: 100 });
  await service().ingestLegacy(UID, original, changed, { sourceAtMs: 200 });
  await service().ingestLegacy(UID, changed, original, { sourceAtMs: 300 });
  assert.equal(JSON.parse((await service().read(UID, service().hash('one'))).payload)[0].content, 'Original');
  assert.equal((await service().versions(UID, service().hash('one'))).items.length, 3);
});

test('a stale legacy backup cannot resurrect a deleted canonical entry', async (t) => {
  const api = await boot(account(UID)); t.after(api.close);
  const json = JSON.stringify([entry('one')]);
  await service().ingestLegacy(UID, null, json, { sourceAtMs: 100 });
  const ref = api.fake.db.doc(`users/${UID}/journal/${service().hash('one')}`);
  const tombstone = { ...api.fake.read(ref.path), revisionId: 'app_delete', origin: 'app', deleted: true, chunkCount: 0, payloadHash: service().hash('') };
  await ref.collection('versions').doc('app_delete').set(tombstone);
  await ref.set(tombstone);
  await service().ingestLegacy(UID, null, JSON.stringify([entry('one', 'Stale edit')]), { sourceAtMs: 150 });
  const latest = await service().read(UID, service().hash('one'));
  assert.equal(latest.deleted, true);
  assert.equal((await service().versions(UID, service().hash('one'))).items.length, 3);
});

test('a truncated legacy snapshot never deletes entries omitted by the old byte limit', async (t) => {
  const api = await boot(account(UID)); t.after(api.close);
  const older = JSON.stringify([entry('old'), entry('recent')]);
  await service().ingestLegacy(UID, null, older, { sourceAtMs: 100 });
  await service().ingestLegacy(UID, older, JSON.stringify([entry('recent')]), { sourceAtMs: 200 });
  const preserved = await service().read(UID, service().hash('old'));
  assert.equal(preserved.deleted, false);
  assert.equal(JSON.parse(preserved.payload)[0].id, 'old');
});

test('admin journal access uses normal user-page permission, needs no reveal prompt, and logs no journal words', async (t) => {
  const json = JSON.stringify([entry('one', '<script>private words</script>')]);
  const api = await boot({ ...account(UID), ...adminDoc('support@example.com', 'support'),
    [`users/${UID}/backups/latest`]: { journal: json } }); t.after(api.close);
  const list = await api.call('GET', `/admin/users/${UID}/journal`, { token: 'admin:support@example.com' });
  assert.equal(list.status, 200);
  assert.equal(list.body.items.length, 1);
  const read = await api.call('GET', `/admin/users/${UID}/journal/${list.body.items[0].key}`, { token: 'admin:support@example.com' });
  assert.equal(read.status, 200);
  assert.equal(JSON.parse(read.body.payload)[0].content, '<script>private words</script>');
  assert.equal(read.headers['cache-control'], 'no-store');
  assert.equal((await api.call('GET', `/admin/users/${UID}/journal`, { token: 'uid:another-user' })).status, 403);
  const audits = api.fake.paths().filter((p) => p.startsWith('admin_audit/')).map((p) => api.fake.read(p));
  assert.ok(!JSON.stringify(audits).includes('private words'));
  const exported = await api.owner.post(`/users/${UID}/export`, { reason: 'Requested account journal export' });
  assert.equal(exported.status, 200);
  assert.equal(exported.body.data.collections.journal[0].entries[0].content, '<script>private words</script>');
});

test('a malformed old backup does not hide healthy versioned entries in admin', async (t) => {
  const api = await boot({ ...account(UID), [`users/${UID}/backups/latest`]: { journal: '{bad' } }); t.after(api.close);
  await service().ingestLegacy(UID, null, JSON.stringify([entry('healthy')]));
  const response = await api.owner.get(`/users/${UID}/journal`);
  assert.equal(response.status, 200);
  assert.equal(response.body.items.length, 1);
  assert.ok(response.body.migrationWarning);
});

test('pagination does not lose entries and account erasure removes all journal versions and chunks', async (t) => {
  const api = await boot(account(UID)); t.after(api.close);
  await service().ingestLegacy(UID, null, JSON.stringify(Array.from({ length: 7 }, (_, i) => entry(String(i)))));
  const ids = []; let cursor = null;
  do {
    const page = await service().list(UID, { cursor, limit: 2 });
    ids.push(...page.items.map((e) => e.entryId)); cursor = page.nextCursor;
  } while (cursor);
  assert.equal(new Set(ids).size, 7);
  const erased = await api.call('DELETE', '/account-data', { token: `uid:${UID}` });
  assert.equal(erased.status, 200);
  assert.equal(api.fake.paths().filter((p) => p.startsWith(`users/${UID}`)).length, 0);
  await service().ingestLegacy(UID, null, JSON.stringify([entry('late')]));
  assert.equal(api.fake.paths().filter((p) => p.startsWith(`users/${UID}`)).length, 0);
});

test('malformed backups and missing chunks are errors, never successful empty journals', async (t) => {
  const api = await boot(account(UID)); t.after(api.close);
  await assert.rejects(service().ingestLegacy(UID, null, '{bad'));
  const json = JSON.stringify([entry('one')]);
  await service().ingestLegacy(UID, null, json);
  const row = (await service().list(UID)).items[0];
  await api.fake.db.collection('users').doc(UID).collection('journal').doc(row.key)
    .collection('versions').doc(row.revisionId).collection('chunks').doc('0').delete();
  await assert.rejects(service().read(UID, row.key), /incomplete/);
});
