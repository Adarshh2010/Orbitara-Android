const { FieldValue } = require('firebase-admin/firestore');
const A = require('./audience');
const { dateId, dayStartMs, DAY_MS } = require('./util');

function plan({ user, context, events, firsts, signupMs, newCohort, now }) {
  const dimensions = A.snapshot(context, user);
  const daily = new Map();
  const row = (day) => {
    const id = `${day}_${A.key(dimensions)}`;
    if (!daily.has(id)) daily.set(id, { day, dateMs: dayStartMs(day), dimensions, funnel: {}, readings: {} });
    return daily.get(id);
  };
  // Accumulate ordinary counts before converting them to sentinels. Several events in one
  // batch may share a reading kind or day; one sentinel per field must contain their sum.
  const count = (node, field) => { node[field] = (node[field] || 0) + 1; };
  for (const f of firsts) count(row(dateId(f.atMs)).funnel, f.step);
  for (const e of events) {
    if (!['reading_started', 'reading_completed', 'reading_feedback'].includes(e.name)) continue;
    const readings = row(dateId(e.atMs)).readings;
    const kind = readings[e.props.reading_kind] ||= {};
    count(kind, e.name === 'reading_started' ? 'started' : e.name === 'reading_completed' ? 'completed' : e.props.helpful ? 'helpful' : 'notHelpful');
  }
  for (const r of daily.values()) {
    r.funnel = Object.fromEntries(Object.entries(r.funnel).map(([k, n]) => [k, FieldValue.increment(n)]));
    r.readings = Object.fromEntries(Object.entries(r.readings).map(([k, counts]) => [k, Object.fromEntries(Object.entries(counts).map(([measure, n]) => [measure, FieldValue.increment(n)]))]));
    if (!Object.keys(r.funnel).length) delete r.funnel;
    if (!Object.keys(r.readings).length) delete r.readings;
  }
  const cohortAudience = newCohort ? dimensions : user.cohortAudience ? A.snapshot(user.cohortAudience) : null;
  const cohorts = [];
  if (cohortAudience && (newCohort || user.cohortCounted === true)) {
    const day = dateId(signupMs);
    const patch = { day, dateMs: dayStartMs(day), dimensions: cohortAudience };
    if (newCohort) patch.size = FieldValue.increment(1);
    const today = dateId(now);
    const offset = Math.round((dayStartMs(today) - dayStartMs(day)) / DAY_MS);
    if (!user.activeDays?.[today] && [1, 3, 7, 30].includes(offset)) patch[`d${offset}`] = FieldValue.increment(1);
    if (newCohort || Object.keys(patch).some((k) => /^d\d+$/.test(k))) cohorts.push([`${day}_${A.key(cohortAudience)}`, patch]);
  }
  return { daily: [...daily], cohorts, ...(newCohort ? { cohortAudience } : {}) };
}
module.exports = { plan };
