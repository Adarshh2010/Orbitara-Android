/**
 * Hash router: #/path/:param?query. Pages are ES modules in js/pages/ exporting
 * render(ctx). ctx.onCleanup registers teardown (timers, listeners) for navigation away.
 */

export const NAV = [
  { group: 'Overview', items: [
    { path: '/home', label: 'Home', icon: 'house', perm: 'dashboard.read' },
    { path: '/revenue', label: 'Revenue', icon: 'circle-dollar-sign', perm: 'dashboard.read' },
    { path: '/realtime', label: 'Realtime', icon: 'activity', perm: 'dashboard.read' },
  ] },
  { group: 'Customers', items: [
    { path: '/users', label: 'Users', icon: 'users', perm: 'users.read' },
    { path: '/support', label: 'Support', icon: 'life-buoy', perm: 'support.read' },
  ] },
  { group: 'Money', items: [
    { path: '/payments', label: 'Payments', icon: 'credit-card', perm: 'payments.read' },
    { path: '/paywalls', label: 'Paywalls', icon: 'panels-top-left', perm: 'paywall.read' },
  ] },
  { group: 'Product', items: [
    { path: '/reports', label: 'Reports', icon: 'file-text', perm: 'reports.read' },
    { path: '/content', label: 'Content', icon: 'library', perm: 'content.read' },
    { path: '/notifications', label: 'Notifications', icon: 'bell', perm: 'notifications.read' },
    { path: '/flags', label: 'Feature flags', icon: 'toggle-right', perm: 'flags.read' },
    { path: '/config', label: 'App config', icon: 'sliders-horizontal', perm: 'config.read' },
  ] },
  { group: 'Insights', items: [
    { path: '/analytics', label: 'Analytics', icon: 'chart-column', perm: 'analytics.read' },
    { path: '/ai', label: 'AI monitoring', icon: 'cpu', perm: 'ai.read' },
    { path: '/ask-logs', label: 'Ask logs & costs', icon: 'messages-square', perm: 'ai.logs.read' },
    { path: '/engine', label: 'Astrology engine', icon: 'orbit', perm: 'engine.read' },
  ] },
  { group: 'Platform', items: [
    { path: '/system', label: 'System health', icon: 'server', perm: 'system.read' },
    { path: '/security', label: 'Security', icon: 'shield', perm: 'security.read' },
    { path: '/data', label: 'Data', icon: 'database', perm: 'data.manage' },
  ] },
];

export const ROUTES = [
  { pattern: '/home', page: 'home', title: 'Control Center', nav: '/home', perm: 'dashboard.read' },
  { pattern: '/revenue', page: 'revenue', title: 'Revenue', nav: '/revenue', perm: 'dashboard.read' },
  { pattern: '/realtime', page: 'realtime', title: 'Realtime', nav: '/realtime', perm: 'dashboard.read' },
  { pattern: '/users', page: 'users', title: 'Users', nav: '/users', perm: 'users.read' },
  { pattern: '/users/:uid', page: 'user', title: 'User', nav: '/users', perm: 'users.read', parent: ['Users', '#/users'] },
  { pattern: '/support', page: 'support', title: 'Support', nav: '/support', perm: 'support.read' },
  { pattern: '/support/:uid', page: 'support', title: 'Support', nav: '/support', perm: 'support.read', parent: ['Support', '#/support'] },
  { pattern: '/payments', page: 'payments', title: 'Payments', nav: '/payments', perm: 'payments.read' },
  { pattern: '/paywalls', page: 'paywalls', title: 'Paywalls', nav: '/paywalls', perm: 'paywall.read' },
  { pattern: '/reports', page: 'reports', title: 'Reports', nav: '/reports', perm: 'reports.read' },
  { pattern: '/reports/health', page: 'report-health', title: 'Report health', nav: '/reports', perm: 'reports.read', parent: ['Reports', '#/reports'] },
  { pattern: '/content', page: 'content', title: 'Content', nav: '/content', perm: 'content.read' },
  { pattern: '/content/:id', page: 'content-edit', title: 'Edit content', nav: '/content', perm: 'content.read', parent: ['Content', '#/content'] },
  { pattern: '/notifications', page: 'notifications', title: 'Notifications', nav: '/notifications', perm: 'notifications.read' },
  { pattern: '/flags', page: 'flags', title: 'Feature flags', nav: '/flags', perm: 'flags.read' },
  { pattern: '/config', page: 'config', title: 'App configuration', nav: '/config', perm: 'config.read' },
  { pattern: '/analytics', page: 'analytics', title: 'Analytics', nav: '/analytics', perm: 'analytics.read' },
  { pattern: '/ai', page: 'ai', title: 'AI monitoring', nav: '/ai', perm: 'ai.read' },
  { pattern: '/ask-logs', page: 'ask-logs', title: 'Ask logs & costs', nav: '/ask-logs', perm: 'ai.logs.read' },
  { pattern: '/engine', page: 'engine', title: 'Astrology engine', nav: '/engine', perm: 'engine.read' },
  { pattern: '/system', page: 'system', title: 'System health', nav: '/system', perm: 'system.read' },
  { pattern: '/security', page: 'security', title: 'Security', nav: '/security', perm: 'security.read' },
  { pattern: '/data', page: 'data', title: 'Data management', nav: '/data', perm: 'data.manage' },
];

export function parseHash(hash = location.hash) {
  const raw = hash.replace(/^#/, '') || '/home';
  const [pathPart, queryPart = ''] = raw.split('?');
  const path = pathPart.startsWith('/') ? pathPart : `/${pathPart}`;
  const query = Object.fromEntries(new URLSearchParams(queryPart));
  return { path: path.replace(/\/+$/, '') || '/home', query };
}

export function matchRoute(path) {
  const segs = path.split('/').filter(Boolean);
  // Exact (static) patterns win over param patterns.
  const sorted = [...ROUTES].sort((a, b) => (a.pattern.includes(':') ? 1 : 0) - (b.pattern.includes(':') ? 1 : 0));
  for (const r of sorted) {
    const ps = r.pattern.split('/').filter(Boolean);
    if (ps.length !== segs.length) continue;
    const params = {};
    let ok = true;
    for (let i = 0; i < ps.length; i += 1) {
      if (ps[i].startsWith(':')) params[ps[i].slice(1)] = decodeURIComponent(segs[i]);
      else if (ps[i] !== segs[i]) { ok = false; break; }
    }
    if (ok) return { route: r, params };
  }
  return null;
}

export function hrefFor(path, query) {
  const q = query ? new URLSearchParams(Object.entries(query).filter(([, v]) => v != null && v !== '')).toString() : '';
  return `#${path}${q ? `?${q}` : ''}`;
}

export function navigate(path, query) {
  location.hash = hrefFor(path, query);
}

/** Updates the query in the address bar without re-rendering the page. */
export function setQuery(query) {
  const { path } = parseHash();
  const merged = { ...parseHash().query, ...query };
  const url = `${location.pathname}${location.search}${hrefFor(path, merged)}`;
  history.replaceState(null, '', url);
}
