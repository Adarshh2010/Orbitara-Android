/**
 * Orbitara Control Center — application shell.
 *
 * Boot: config -> Google sign-in -> GET /me -> session ping -> shell + router.
 * Mock mode (?mock=1) skips Firebase entirely and serves js/mock.js data under a banner.
 */

import { h, icon, brandMark, replace, clear, btn, openModal, toast, initials, errorState, skeletonLines } from './ui.js';
import { api, configureApi, ApiError } from './api.js';
import * as auth from './auth.js';
import { NAV, matchRoute, parseHash, navigate, setQuery } from './router.js';
import { rethemeCharts, destroyDetachedCharts } from './charts.js';

const params = new URLSearchParams(location.search);
const MOCK = params.get('mock') === '1';
const root = document.getElementById('root');

const state = {
  me: null,
  user: null,
  cleanups: [],
  shell: null,
};

export function can(perm) {
  return !!(state.me && state.me.permissions && state.me.permissions.includes(perm));
}

/* ------------------------------------------------------------------ theme */

function currentTheme() { return document.documentElement.getAttribute('data-theme') || 'light'; }
function setTheme(t) {
  document.documentElement.setAttribute('data-theme', t);
  try { localStorage.setItem('orb-admin-theme', t); } catch (_) {}
  rethemeCharts();
  document.querySelectorAll('[data-theme-toggle]').forEach((b) => {
    replace(b, icon(t === 'dark' ? 'sun' : 'moon'));
    b.setAttribute('aria-label', t === 'dark' ? 'Switch to light theme' : 'Switch to dark theme');
    b.title = b.getAttribute('aria-label');
  });
}
function themeToggle() {
  const t = currentTheme();
  const b = h('button', { class: 'btn ghost icon-only', type: 'button', 'data-theme-toggle': '', 'aria-label': t === 'dark' ? 'Switch to light theme' : 'Switch to dark theme', title: t === 'dark' ? 'Switch to light theme' : 'Switch to dark theme', onClick: () => setTheme(currentTheme() === 'dark' ? 'light' : 'dark') }, icon(t === 'dark' ? 'sun' : 'moon'));
  return b;
}
if (window.matchMedia) {
  window.matchMedia('(prefers-color-scheme: dark)').addEventListener('change', (e) => {
    let saved = null;
    try { saved = localStorage.getItem('orb-admin-theme'); } catch (_) {}
    if (!saved) { document.documentElement.setAttribute('data-theme', e.matches ? 'dark' : 'light'); rethemeCharts(); }
  });
}

/* ------------------------------------------------------------------ gate screens */

function googleG() {
  const ns = 'http://www.w3.org/2000/svg';
  const svg = document.createElementNS(ns, 'svg');
  svg.setAttribute('viewBox', '0 0 48 48'); svg.setAttribute('width', '18'); svg.setAttribute('height', '18'); svg.setAttribute('aria-hidden', 'true');
  // Google's own G, unaltered (Sign in with Google branding guidelines).
  const paths = [
    ['#EA4335', 'M24 9.5c3.54 0 6.71 1.22 9.21 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5z'],
    ['#4285F4', 'M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.26 5.48-4.78 7.18l7.73 6c4.51-4.18 7.09-10.36 7.09-17.65z'],
    ['#FBBC05', 'M10.53 28.59c-.48-1.45-.76-2.99-.76-4.59s.27-3.14.76-4.59l-7.98-6.19C.92 16.46 0 20.12 0 24c0 3.88.92 7.54 2.56 10.78l7.97-6.19z'],
    ['#34A853', 'M24 48c6.48 0 11.93-2.13 15.89-5.81l-7.73-6c-2.15 1.45-4.92 2.3-8.16 2.3-6.26 0-11.57-4.22-13.47-9.91l-7.98 6.19C6.51 42.62 14.62 48 24 48z'],
  ];
  for (const [fill, d] of paths) { const p = document.createElementNS(ns, 'path'); p.setAttribute('fill', fill); p.setAttribute('d', d); svg.appendChild(p); }
  return svg;
}

function brandBlock() {
  return h('div', { class: 'brand' }, brandMark(), h('div', null, h('span', { class: 'brand-name' }, 'Orbitara'), h('span', { class: 'brand-sub' }, 'Control Center')));
}

function gate(...children) {
  replace(root, h('main', { class: 'gate', id: 'main' }, h('div', { class: 'gate-card' }, brandBlock(), ...children)), h('div', { style: { position: 'fixed', top: '14px', right: '14px' } }, themeToggle()));
}

function showSetupScreen(reason) {
  gate(
    h('h1', null, 'One-time setup needed'),
    h('p', null, 'The Control Center reads its Firebase settings from this site, and they are not available yet', reason ? ` (${reason})` : '', '. Register a Web app once:'),
    h('ol', null,
      h('li', null, 'Open Firebase console → Project settings → General.'),
      h('li', null, 'Under “Your apps”, choose Add app → Web. A name such as “Control Center” is fine; hosting setup can be skipped.'),
      h('li', null, 'In Authentication → Sign-in method, enable Google.'),
      h('li', null, 'Redeploy hosting: ', h('code', null, 'firebase deploy --only hosting'), '.')),
    h('div', { class: 'actions' }, btn('Check again', { kind: 'primary', icon: 'rotate-cw', onClick: () => location.reload() })),
    h('p', { class: 'gate-foot' }, 'Settings are served by Firebase Hosting at /__/firebase/init.json. No keys are stored in this code.'),
  );
}

function showSignIn(message) {
  const err = h('div', { class: 'notice bad mt-2', role: 'alert', hidden: !message }, icon('circle-alert'), h('div', null, message || ''));
  const b = h('button', { class: 'btn primary', type: 'button', style: { width: '100%', height: '40px' } }, googleG(), h('span', null, 'Continue with Google'));
  b.addEventListener('click', async () => {
    b.disabled = true;
    err.hidden = true;
    try { await auth.signIn(); } catch (e) {
      replace(err, icon('circle-alert'), h('div', null, auth.friendlyAuthError(e)));
      err.hidden = false;
    } finally { b.disabled = false; }
  });
  gate(
    h('h1', null, 'Sign in'),
    h('p', null, 'Use the Google account your Orbitara owner added as an admin.'),
    err,
    h('div', { class: 'actions' }, b),
    h('p', { class: 'gate-foot' }, 'Every action in the Control Center is recorded in the audit log with your account, IP address and device.'),
  );
}

function showNoAccess(email, message) {
  gate(
    h('h1', null, 'This Google account doesn’t have access'),
    h('p', null, h('strong', null, email || 'This account'), ' is signed in, but it is not an active admin. Ask the owner to add it under Security → Admins.'),
    message ? h('p', { class: 'muted small mt-1' }, message) : null,
    h('div', { class: 'actions' },
      btn('Sign out', { icon: 'log-out', onClick: async () => { await auth.signOut(); } }),
      btn('Try again', { icon: 'rotate-cw', onClick: () => location.reload() })),
  );
}

function showFatal(err) {
  gate(h('h1', null, 'Control Center could not start'), errorState(err, () => location.reload()));
}

/* ------------------------------------------------------------------ reauth */

function promptReauth(message) {
  return new Promise((resolve) => {
    let ok = false;
    const err = h('div', { class: 'notice bad', hidden: true, role: 'alert' });
    const go = h('button', { class: 'btn primary', type: 'button' }, googleG(), h('span', null, 'Confirm with Google'));
    const m = openModal({
      title: 'Confirm it’s you',
      iconName: 'shield-check',
      tone: 'accent',
      body: [h('p', null, message || 'This action needs a recent sign-in.'), h('p', { class: 'small muted' }, 'A Google window will open. The action continues automatically afterwards.'), err],
      footer: [h('button', { class: 'btn', type: 'button', onClick: () => m.close() }, 'Cancel'), go],
      onClose: () => resolve(ok),
    });
    go.addEventListener('click', async () => {
      go.disabled = true;
      try {
        if (MOCK) await new Promise((r) => setTimeout(r, 300));
        else { await auth.reauth(); await auth.getToken(true); }
        ok = true;
        m.close();
      } catch (e) {
        replace(err, icon('circle-alert'), h('div', null, auth.friendlyAuthError(e)));
        err.hidden = false;
        go.disabled = false;
      }
    });
  });
}

/* ------------------------------------------------------------------ shell */

function buildShell() {
  const me = state.me;
  const navEl = h('nav', { class: 'nav', 'aria-label': 'Main' });
  for (const g of NAV) {
    const items = g.items.filter((it) => can(it.perm));
    if (!items.length) continue;
    navEl.appendChild(h('div', { class: 'nav-group' },
      h('div', { class: 'nav-label', id: `ng-${g.group}` }, g.group),
      h('ul', { role: 'list', style: { listStyle: 'none', margin: 0, padding: 0 }, 'aria-labelledby': `ng-${g.group}` },
        items.map((it) => h('li', null, h('a', { href: `#${it.path}`, 'data-nav': it.path }, icon(it.icon), h('span', null, it.label)))))));
  }

  const menu = h('div', { class: 'menu', hidden: true, role: 'menu' },
    h('div', { class: 'menu-head' }, h('div', { class: 'strong small ellipsis' }, me.email), h('div', { class: 'tiny muted' }, me.roleLabel || me.role, me.sessionStartedAt ? ` · signed in ${new Date(me.sessionStartedAt).toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' })}` : '')),
    can('security.read') ? h('a', { href: '#/security?tab=sessions', role: 'menuitem' }, icon('monitor-smartphone'), 'My sessions') : null,
    h('button', { type: 'button', role: 'menuitem', onClick: () => doSignOut() }, icon('log-out'), 'Sign out'));
  const whoBtn = h('button', { class: 'btn ghost', type: 'button', 'aria-haspopup': 'menu', 'aria-expanded': 'false', style: { width: '100%', height: '44px', justifyContent: 'flex-start', padding: '0 8px' } },
    h('div', { class: 'who' },
      h('span', { class: 'avatar' }, state.user && state.user.photoURL ? h('img', { src: state.user.photoURL, alt: '', referrerpolicy: 'no-referrer' }) : initials(me.name, me.email)),
      h('div', { class: 'who-text' }, h('div', { class: 'who-name' }, me.name || me.email), h('div', { class: 'who-role' }, me.roleLabel || me.role))),
    icon('chevrons-up-down', 'sm'));
  whoBtn.addEventListener('click', (e) => {
    e.stopPropagation();
    menu.hidden = !menu.hidden;
    whoBtn.setAttribute('aria-expanded', String(!menu.hidden));
  });
  document.addEventListener('click', (e) => { if (!menu.hidden && !menu.contains(e.target)) { menu.hidden = true; whoBtn.setAttribute('aria-expanded', 'false'); } });

  const sidebar = h('aside', { class: 'sidebar', id: 'sidebar', 'aria-label': 'Navigation' },
    h('div', { class: 'sidebar-head' }, h('a', { href: '#/home', class: 'brand', 'aria-label': 'Orbitara Control Center home' }, brandMark(), h('div', null, h('span', { class: 'brand-name' }, 'Orbitara'), h('span', { class: 'brand-sub' }, 'Control Center')))),
    navEl,
    h('div', { class: 'sidebar-foot' }, h('div', { class: 'menu-wrap' }, whoBtn, menu)));

  const scrim = h('div', { class: 'scrim', style: { zIndex: 55 } });
  const openNav = (open) => { sidebar.classList.toggle('open', open); scrim.classList.toggle('open', open); };
  scrim.addEventListener('click', () => openNav(false));
  navEl.addEventListener('click', (e) => { if (e.target.closest('a')) openNav(false); });

  const searchInput = h('input', { class: 'input', type: 'search', placeholder: 'Search users by email, name or ID', 'aria-label': 'Search users', 'aria-keyshortcuts': '/' });
  searchInput.addEventListener('keydown', (e) => {
    if (e.key === 'Enter' && searchInput.value.trim()) {
      navigate('/users', { q: searchInput.value.trim(), field: 'any' });
      searchInput.blur();
    }
    if (e.key === 'Escape') searchInput.blur();
  });
  const search = can('users.read') ? h('div', { class: 'global-search', role: 'search' }, icon('search', 'sm'), searchInput, h('kbd', { 'aria-hidden': 'true' }, '/')) : null;

  const crumbs = h('div', { class: 'crumbs' });
  const topbar = h('header', { class: 'topbar' },
    h('button', { class: 'btn ghost icon-only menu-btn', type: 'button', 'aria-label': 'Open navigation', 'aria-controls': 'sidebar', onClick: () => openNav(true) }, icon('menu')),
    crumbs,
    h('div', { class: 'topbar-spacer' }),
    search,
    themeToggle());

  const content = h('main', { class: 'content', id: 'main', tabindex: '-1' });
  const banner = MOCK ? h('div', { class: 'mock-banner', role: 'note' }, icon('flask-conical', 'sm'), h('span', null, 'Sample data — not live. '), h('a', { href: `${location.pathname}${location.hash}` }, 'Leave sample mode')) : null;
  document.body.classList.toggle('has-banner', MOCK);

  replace(root, banner, h('div', { class: 'shell' }, sidebar, h('div', { class: 'main' }, topbar, content)), scrim);

  // "/" focuses search from anywhere except text fields (bound once per page load).
  if (state.keysBound) { state.shell = { content, crumbs, navEl }; return; }
  state.keysBound = true;
  document.addEventListener('keydown', (e) => {
    if (e.key !== '/' || e.metaKey || e.ctrlKey || e.altKey) return;
    const t = e.target;
    if (t && (t.isContentEditable || /^(INPUT|TEXTAREA|SELECT)$/.test(t.tagName))) return;
    const pageSearch = document.querySelector('[data-page-search]');
    const target = pageSearch || document.querySelector('.global-search input');
    if (target && target.offsetParent !== null) { e.preventDefault(); target.focus(); target.select && target.select(); }
  });

  state.shell = { content, crumbs, navEl };
}

function setCrumbs(route, title) {
  const c = state.shell.crumbs;
  clear(c);
  const group = NAV.find((g) => g.items.some((i) => i.path === route.nav));
  if (group) c.append(h('span', { class: 'crumb-parent' }, group.group), h('span', { class: 'sep', 'aria-hidden': 'true' }, '/'));
  if (route.parent) c.append(h('a', { href: route.parent[1], class: 'crumb-parent' }, route.parent[0]), h('span', { class: 'sep', 'aria-hidden': 'true' }, '/'));
  c.append(h('span', { class: 'here', 'aria-current': 'page' }, title || route.title));
  document.title = `${title || route.title} · Orbitara Control Center`;
}

async function renderRoute() {
  if (!state.shell) return;
  for (const fn of state.cleanups.splice(0)) { try { fn(); } catch (_) {} }
  document.querySelectorAll('.drawer, .modal-layer, body > .scrim').forEach((n) => n.remove());

  const { path, query } = parseHash();
  let match = matchRoute(path);
  if (!match) {
    const first = NAV.flatMap((g) => g.items).find((i) => can(i.perm));
    if (path === '/home' && first && first.path !== '/home') { navigate(first.path); return; }
    match = null;
  }
  const { content, navEl } = state.shell;
  navEl.querySelectorAll('a[data-nav]').forEach((a) => {
    if (match && a.dataset.nav === match.route.nav) a.setAttribute('aria-current', 'page'); else a.removeAttribute('aria-current');
  });

  if (!match) {
    replace(content, errorState(new ApiError('This page does not exist.', { status: 404 })));
    return;
  }
  const { route, params: routeParams } = match;
  setCrumbs(route);
  if (route.perm && !can(route.perm)) {
    const first = NAV.flatMap((g) => g.items).find((i) => can(i.perm));
    if (route.pattern === '/home' && first) { navigate(first.path); return; }
    replace(content, errorState(new ApiError(`Your role (${state.me.roleLabel}) does not include ${route.perm}.`, { status: 403 })));
    return;
  }

  replace(content, skeletonLines(6));
  let mod;
  try {
    mod = await import(`./pages/${route.page}.js`);
  } catch (err) {
    console.error(err);
    replace(content, errorState(new Error('This page failed to load. Refresh to try again.'), () => location.reload()));
    return;
  }
  if (parseHash().path !== path) return; // navigated away while loading
  clear(content);
  const ctx = {
    el: content,
    params: routeParams,
    query,
    me: state.me,
    can,
    api,
    navigate,
    setQuery,
    setTitle: (t) => setCrumbs(route, t),
    onCleanup: (fn) => state.cleanups.push(fn),
    mock: MOCK,
  };
  try {
    await mod.render(ctx);
  } catch (err) {
    console.error(err);
    replace(content, errorState(err, () => renderRoute()));
  }
  destroyDetachedCharts();
  content.scrollTop = 0;
  window.scrollTo(0, 0);
}

async function doSignOut() {
  if (MOCK) { toast('Sample mode: sign-out is simulated.', 'info'); return; }
  await auth.signOut();
}

/* ------------------------------------------------------------------ boot */

async function enterApp() {
  try {
    state.me = await api.get('/me');
  } catch (err) {
    if (err.status === 403) { showNoAccess(state.user && state.user.email, err.message); return; }
    if (err.status === 401) { showSignIn(err.message); return; }
    showFatal(err);
    return;
  }
  api.post('/security/session-ping', {}).catch(() => {});
  buildShell();
  if (!location.hash) history.replaceState(null, '', `${location.pathname}${location.search}#/home`);
  renderRoute();
}

async function boot() {
  window.addEventListener('hashchange', () => renderRoute());

  if (MOCK) {
    const { mockHandler } = await import('./mock.js');
    configureApi({ mock: mockHandler, onReauth: promptReauth });
    state.user = null;
    await enterApp();
    return;
  }

  try {
    await auth.initAuth();
  } catch (err) {
    if (err instanceof auth.ConfigMissingError) { showSetupScreen(err.message === '404' ? 'init.json returned 404' : ''); return; }
    showFatal(err);
    return;
  }

  configureApi({
    getToken: (force) => auth.getToken(force),
    onReauth: promptReauth,
    onSignedOut: (msg) => { toast(msg, 'bad'); auth.signOut(); },
  });

  let first = true;
  auth.onUser(async (user) => {
    state.user = user;
    if (!user) {
      state.me = null;
      state.shell = null;
      document.body.classList.remove('has-banner');
      showSignIn(first ? '' : 'You have been signed out.');
      first = false;
      return;
    }
    first = false;
    replace(root, h('div', { class: 'boot' }, h('div', null, brandMark('boot-mark'), h('p', null, 'Checking access…'))));
    await enterApp();
  });
}

boot().catch(showFatal);
