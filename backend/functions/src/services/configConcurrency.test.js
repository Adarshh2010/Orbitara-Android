const test = require('node:test');
const assert = require('node:assert/strict');
const { installFirestoreFake, freshRequire } = require('./testFirestore');

test('1000 configuration readers share one read per config and admin reads remain fresh', async () => {
  const fake = installFirestoreFake({ 'remote_config/app': { supportEmail: 'first@example.com' } });
  const db = fake.module.getFirestore();
  const originalCollection = db.collection.bind(db);
  let reads = 0;
  db.collection = (name) => {
    const col = originalCollection(name);
    if (name !== 'remote_config') return col;
    const originalDoc = col.doc.bind(col);
    col.doc = (key) => {
      const ref = originalDoc(key);
      const originalGet = ref.get.bind(ref);
      ref.get = async () => { reads++; await new Promise(setImmediate); return originalGet(); };
      return ref;
    };
    return col;
  };
  const services = [freshRequire('./appConfigService'), freshRequire('./flagService'), freshRequire('./paywallService')];
  const load = () => Promise.all([services[0].loadAppConfig(), services[1].loadFlags(), services[2].loadPaywall()]);
  const results = await Promise.all(Array.from({ length: 1000 }, load));
  assert.equal(reads, 3);
  assert.ok(results.every((r) => r[0].supportEmail === 'first@example.com'));
  await db.collection('remote_config').doc('app').set({ supportEmail: 'changed@example.com' });
  assert.equal((await services[0].loadAppConfig({ fresh: true })).supportEmail, 'changed@example.com');
  services[0].clearAppConfigCache();
  assert.equal((await services[0].loadAppConfig()).supportEmail, 'changed@example.com');
});
