const { FieldPath } = require('firebase-admin/firestore');

class AdminDataError extends Error {}

/** Read every matching document with a stable cursor; never silently cap account totals. */
async function* documentPages(query, pageSize = 200, idDirection = 'asc') {
  let last;
  for (;;) {
    let next = query.orderBy(FieldPath.documentId(), idDirection).limit(pageSize);
    if (last) next = next.startAfter(last);
    const page = await next.get();
    if (!page.size) return;
    yield page.docs;
    if (page.size < pageSize) return;
    last = page.docs.at(-1);
  }
}

async function allDocuments(query, { idDirection = 'asc' } = {}) {
  const docs = [];
  for await (const page of documentPages(query, 200, idDirection)) docs.push(...page);
  return { docs, size: docs.length, empty: docs.length === 0 };
}

async function requiredRead(label, read) {
  try { return await read(); }
  catch (error) {
    if (error instanceof AdminDataError || error.code === 'admin_input') throw error;
    console.warn(`[admin-read] ${label} unavailable`, error.code || 'unknown');
    throw new AdminDataError(`${label} could not be loaded. No complete result is available; please retry.`);
  }
}

module.exports = { AdminDataError, allDocuments, documentPages, requiredRead };
