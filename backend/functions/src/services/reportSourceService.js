/** Validated report inputs for genuine support retries, isolated from job summaries.
 * Server-only, expires after 30 days, deleted with the account, never returned by admin reads. */
const { getFirestore } = require('firebase-admin/firestore');
const { jobIdFor } = require('./reportJobService');
const RETENTION_MS = 30 * 86400000;
const TYPES = { natal: 'natal', year2027: 'forecast2027', compatibility: 'compatibility' };
function sourceId(uid, kind, reportId) { return jobIdFor(TYPES[kind], uid, `writing:${reportId}`); }
async function save({ uid, kind, version, reportId, facts }) {
  const id = sourceId(uid, kind, reportId);
  await getFirestore().collection('report_sources').doc(id).set({ uid, kind, version, reportId, facts, expireAt: new Date(Date.now() + RETENTION_MS) });
  return id;
}
async function load(job) {
  const snap = await getFirestore().collection('report_sources').doc(job.id).get();
  if (!snap.exists) return null;
  const d = snap.data();
  const expiry = typeof d.expireAt?.toMillis === 'function' ? d.expireAt.toMillis() : new Date(d.expireAt).getTime();
  if (!Number.isFinite(expiry) || expiry <= Date.now() || d.uid !== job.uid || `writing:${d.reportId}` !== job.reportId
    || !TYPES[d.kind] || TYPES[d.kind] !== job.type || sourceId(d.uid, d.kind, d.reportId) !== job.id) return null;
  return d;
}
module.exports = { save, load, sourceId, RETENTION_MS };
