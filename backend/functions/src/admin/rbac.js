/**
 * Roles and permissions for the Orbitara Control Center.
 *
 * The owner is fixed by email (ADMIN_OWNER_EMAIL, default below) and can never be demoted
 * or removed from the dashboard. Every other admin is a document in `admin_users/{email}`
 * that only the owner can create, change or deactivate.
 *
 * Permissions are deliberately fine-grained so a role can be narrowed without code changes
 * to the routes: a route asks for a permission, never for a role.
 */

const DEFAULT_OWNER_EMAIL = 'admin@example.com';

function ownerEmail() {
  const fromEnv = String(process.env.ADMIN_OWNER_EMAIL || '').trim().toLowerCase();
  return fromEnv || DEFAULT_OWNER_EMAIL;
}

const PERMISSIONS = Object.freeze([
  'dashboard.read',
  'analytics.read',
  'users.read',
  'users.pii',        // reveal birth date/time/place (always audited, needs a reason)
  'users.block',
  'users.delete',
  'users.export',
  'payments.read',
  'payments.manage',  // verify / resync entitlements
  'payments.grant',   // manual grant with reason + expiry (audited)
  'reports.read',
  'reports.manage',   // retry / regenerate / cancel
  'ai.read',
  'ai.logs.read',     // private Ask questions and responses; not granted to analysts or support
  'engine.read',
  'engine.test',
  'content.read',
  'content.write',
  'content.publish',
  'notifications.read',
  'notifications.write',
  'notifications.send',
  'paywall.read',
  'paywall.write',
  'flags.read',
  'flags.write',
  'config.read',
  'config.write',
  'support.read',
  'system.read',
  'security.read',
  'security.manage',  // admins, roles, sessions, secret rotation records
  'audit.read',
  'data.manage',
]);

const ALL = new Set(PERMISSIONS);

const ROLES = Object.freeze({
  owner: {
    label: 'Owner',
    permissions: [...PERMISSIONS],
  },
  super_admin: {
    label: 'Super Admin',
    permissions: PERMISSIONS.filter((p) => p !== 'security.manage'),
  },
  support: {
    label: 'Support',
    permissions: [
      'dashboard.read', 'users.read', 'users.block', 'payments.read', 'payments.manage',
      'reports.read', 'reports.manage', 'support.read', 'notifications.read', 'system.read',
    ],
  },
  content_editor: {
    label: 'Content Editor',
    permissions: [
      'dashboard.read', 'content.read', 'content.write', 'content.publish',
      'notifications.read', 'notifications.write', 'paywall.read', 'flags.read', 'config.read',
    ],
  },
  analyst: {
    label: 'Analyst',
    permissions: [
      'dashboard.read', 'analytics.read', 'payments.read', 'reports.read', 'ai.read',
      'engine.read', 'notifications.read', 'paywall.read', 'flags.read', 'system.read',
    ],
  },
});

function isRole(role) {
  return Object.prototype.hasOwnProperty.call(ROLES, role);
}

/** Permissions for a role, optionally narrowed (never widened) by a per-admin list. */
function permissionsFor(role, narrowTo) {
  if (!isRole(role)) return [];
  const base = ROLES[role].permissions;
  if (role === 'owner' || !Array.isArray(narrowTo) || !narrowTo.length) return [...base];
  return base.filter((p) => narrowTo.includes(p));
}

module.exports = { PERMISSIONS, ALL, ROLES, isRole, permissionsFor, ownerEmail, DEFAULT_OWNER_EMAIL };
