/**
 * Firebase Auth (Google popup only).
 *
 * Config comes from Firebase Hosting's reserved URL /__/firebase/init.json, so no project
 * keys live in this code. The SDK is loaded from gstatic only when it is needed.
 */

const SDK = 'https://www.gstatic.com/firebasejs/10.12.2';

export class ConfigMissingError extends Error {}

let fb = null;   // { auth, GoogleAuthProvider, signInWithPopup, reauthenticateWithPopup, signOut, onAuthStateChanged }

export async function loadFirebaseConfig() {
  let res;
  try {
    res = await fetch('/__/firebase/init.json', { cache: 'no-store' });
  } catch (_) {
    throw new ConfigMissingError('network');
  }
  if (!res.ok) throw new ConfigMissingError(String(res.status));
  let config;
  try { config = await res.json(); } catch (_) { throw new ConfigMissingError('invalid'); }
  if (!config || !config.apiKey || !config.authDomain) throw new ConfigMissingError('incomplete');
  return config;
}

export async function initAuth() {
  const config = await loadFirebaseConfig();
  const [{ initializeApp }, authMod] = await Promise.all([
    import(`${SDK}/firebase-app.js`),
    import(`${SDK}/firebase-auth.js`),
  ]);
  const app = initializeApp(config);
  const auth = authMod.getAuth(app);
  await authMod.setPersistence(auth, authMod.browserSessionPersistence).catch(() => {});
  fb = { auth, ...authMod };
  return fb;
}

function provider() {
  const p = new fb.GoogleAuthProvider();
  p.setCustomParameters({ prompt: 'select_account' });
  return p;
}

export function onUser(cb) {
  return fb.onAuthStateChanged(fb.auth, cb);
}

export async function signIn() {
  return fb.signInWithPopup(fb.auth, provider());
}

export async function reauth() {
  const user = fb.auth.currentUser;
  if (!user) return signIn();
  const p = new fb.GoogleAuthProvider();
  p.setCustomParameters({ login_hint: user.email || '' });
  return fb.reauthenticateWithPopup(user, p);
}

export async function signOut() {
  if (fb) await fb.signOut(fb.auth);
}

export async function getToken(force = false) {
  const user = fb && fb.auth.currentUser;
  if (!user) return null;
  return user.getIdToken(force);
}

export function currentUser() {
  return fb && fb.auth.currentUser;
}

export function friendlyAuthError(err) {
  const code = (err && err.code) || '';
  if (code.includes('popup-closed') || code.includes('cancelled-popup')) return 'The sign-in window was closed before finishing.';
  if (code.includes('popup-blocked')) return 'The browser blocked the sign-in window. Allow pop-ups for this site and try again.';
  if (code.includes('unauthorized-domain')) return 'This domain is not authorised for sign-in. Add it in Firebase console → Authentication → Settings → Authorised domains.';
  if (code.includes('operation-not-allowed')) return 'Google sign-in is not enabled. Turn it on in Firebase console → Authentication → Sign-in method.';
  if (code.includes('network')) return 'Network error during sign-in.';
  if (code.includes('user-mismatch')) return 'Please confirm with the same Google account you are signed in with.';
  return (err && err.message) || 'Sign-in failed.';
}
