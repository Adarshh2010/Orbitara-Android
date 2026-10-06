/**
 * Side effects of app analytics events for the Control Center (called by POST /events after
 * the events are stored; src/telemetry/events.js):
 *  - paywall_viewed / purchase with props.experimentId + props.variantId → experiment counters
 *  - notification_received / notification_opened with props.campaignId → delivery analytics
 *  - purchase within 7 days of opening a campaign push → that campaign's conversion
 * Never throws: analytics side effects must not fail the request.
 */

const { getFirestore } = require('firebase-admin/firestore');
const paywallService = require('../services/paywallService');
const notificationService = require('../services/notificationService');

const CONVERSION_WINDOW_MS = 7 * 24 * 3600 * 1000;

function amountOf(props) {
  for (const k of ['amountUsd', 'priceUsd', 'revenueUsd']) {
    const n = Number(props && props[k]);
    if (Number.isFinite(n) && n > 0) return n;
  }
  return 0;
}

async function onAppEvents(uid, events) {
  if (!uid || !Array.isArray(events)) return;
  try {
    let purchased = false;
    for (const e of events) {
      const props = (e && e.props) || {};
      const name = e && e.name;
      if ((name === 'paywall_viewed' || name === 'purchase') && props.experimentId && props.variantId) {
        await paywallService.recordExperimentEvent(String(props.experimentId), String(props.variantId),
          name, name === 'purchase' ? amountOf(props) : 0, { uid });
      }
      if ((name === 'notification_received' || name === 'notification_opened') && typeof props.campaignId === 'string') {
        const changed = await notificationService.recordNotificationEvent(uid, props.campaignId, name);
        if (changed && name === 'notification_opened') {
          await getFirestore().collection('users').doc(uid)
            .set({ lastOpenedCampaign: { id: props.campaignId, atMs: Date.now() } }, { merge: true });
        }
      }
      if (name === 'purchase') purchased = true;
    }
    if (purchased) {
      const snap = await getFirestore().collection('users').doc(uid).get();
      const last = snap.exists ? snap.data().lastOpenedCampaign : null;
      if (last && typeof last.id === 'string' && Date.now() - Number(last.atMs) <= CONVERSION_WINDOW_MS) {
        await notificationService.recordNotificationEvent(uid, last.id, 'converted');
      }
    }
  } catch (error) {
    console.error('Control Center event hooks failed:', error.message);
  }
}

module.exports = { onAppEvents };
