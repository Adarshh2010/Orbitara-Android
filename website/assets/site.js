/* Orbitara — orbitara.app
 * Everything here is either the app's own component, ported, or real astronomy.
 */
(function () {
  'use strict';

  // ------------------------------------------------------------------
  // The site's two lists (backend/functions/src/waitlist.js).
  // ------------------------------------------------------------------
  const LOCAL = /^(localhost|127\.0\.0\.1)$/.test(location.hostname);
  const WAITLIST_URL = LOCAL
    ? 'http://localhost:5001/astrocat-22bb8/us-central1/waitlist' // Functions emulator
    : 'https://us-central1-astrocat-22bb8.cloudfunctions.net/waitlist';

  const A = window.OrbAstro;
  const root = document.documentElement;
  const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  const $ = (s, el = document) => el.querySelector(s);
  const $$ = (s, el = document) => Array.from(el.querySelectorAll(s));
  const live = (k) => $(`[data-live="${k}"]`);
  const clamp01 = (v) => Math.max(0, Math.min(1, v));
  const easeOut = (t) => { // cubic-bezier(.22,1,.36,1), close enough
    t = clamp01(t); return 1 - Math.pow(1 - t, 3.2);
  };

  // ------------------------------------------------------------------
  // Theme: the visitor's clock decides, a tap overrides until the next dawn or dusk.
  // ------------------------------------------------------------------
  const Theme = {
    auto() { const h = new Date().getHours(); return h >= 6 && h < 18 ? 'light' : 'dark'; },
    nextBoundary() {
      const d = new Date(), h = d.getHours(), n = new Date(d);
      n.setMinutes(0, 0, 0);
      if (h < 6) n.setHours(6); else if (h < 18) n.setHours(18); else { n.setDate(n.getDate() + 1); n.setHours(6); }
      return n.getTime();
    },
    get() { return root.getAttribute('data-theme') === 'light' ? 'light' : 'dark'; },
    set(t, byUser) {
      if (t === this.get()) return;
      root.setAttribute('data-theme', t);
      if (byUser) {
        try { localStorage.setItem('orb-theme', JSON.stringify({ theme: t, until: this.nextBoundary() })); } catch (e) {}
      }
      syncSwitches();
      document.dispatchEvent(new CustomEvent('orb:theme'));
    },
    tick() {
      let manual = false;
      try { const s = JSON.parse(localStorage.getItem('orb-theme') || 'null'); manual = !!(s && s.until > Date.now()); } catch (e) {}
      if (!manual) this.set(this.auto(), false);
    },
  };
  function syncSwitches() {
    const dark = Theme.get() === 'dark';
    $$('.celestial').forEach((b) => {
      b.setAttribute('aria-checked', String(dark));
      b.setAttribute('aria-label', dark ? 'Night mode. Switch to day' : 'Day mode. Switch to night');
    });
  }
  $$('.celestial').forEach((b) => b.addEventListener('click', () => Theme.set(Theme.get() === 'dark' ? 'light' : 'dark', true)));
  syncSwitches();
  setInterval(() => Theme.tick(), 60 * 1000);

  // ------------------------------------------------------------------
  // Sign data (tropical dates, as in the app's Explore).
  // ------------------------------------------------------------------
  const SIGN_INFO = {
    Aries: ['Mar 21 – Apr 19', 'Fire', 'Cardinal', 'Mars'],
    Taurus: ['Apr 20 – May 20', 'Earth', 'Fixed', 'Venus'],
    Gemini: ['May 21 – Jun 20', 'Air', 'Mutable', 'Mercury'],
    Cancer: ['Jun 21 – Jul 22', 'Water', 'Cardinal', 'Moon'],
    Leo: ['Jul 23 – Aug 22', 'Fire', 'Fixed', 'Sun'],
    Virgo: ['Aug 23 – Sep 22', 'Earth', 'Mutable', 'Mercury'],
    Libra: ['Sep 23 – Oct 22', 'Air', 'Cardinal', 'Venus'],
    Scorpio: ['Oct 23 – Nov 21', 'Water', 'Fixed', 'Mars'],
    Sagittarius: ['Nov 22 – Dec 21', 'Fire', 'Mutable', 'Jupiter'],
    Capricorn: ['Dec 22 – Jan 19', 'Earth', 'Cardinal', 'Saturn'],
    Aquarius: ['Jan 20 – Feb 18', 'Air', 'Fixed', 'Uranus'],
    Pisces: ['Feb 19 – Mar 20', 'Water', 'Mutable', 'Neptune'],
  };
  // The app's element washes (HomeBackdrop.elementWash): [day, night].
  const WASH = {
    Fire: ['rgba(226,180,154,.32)', 'rgba(122,59,36,.30)'],
    Earth: ['rgba(201,210,180,.32)', 'rgba(63,74,44,.30)'],
    Air: ['rgba(191,204,221,.32)', 'rgba(44,59,85,.30)'],
    Water: ['rgba(185,208,207,.32)', 'rgba(30,65,70,.30)'],
  };

  // ------------------------------------------------------------------
  // EngravedSky, ported from ui/components/sky/EngravedSky.kt.
  // Hevelius's plate, its real stars (Yale Bright Star Catalogue), traced once, turning
  // about two degrees a minute around a point far above the screen. Nothing twinkles.
  // ------------------------------------------------------------------
  const PLACEMENT = {
    'header-end': { wf: 0.80, ax: 1, ox: 0.14, tf: 0, top: 30 },
    'center': { wf: 0.86, ax: 0.5, ox: 0, tf: 0.24, top: 0 },
    'low': { wf: 0.90, ax: 0.5, ox: 0.06, tf: 0.48, top: 0 },
    'side-end': { wf: 0.50, ax: 1, ox: 0.08, tf: 0.1, top: 0 },
  };
  const plateCache = new Map();
  function loadPlate(key) {
    if (!plateCache.has(key)) {
      plateCache.set(key, new Promise((res) => {
        const img = new Image();
        img.decoding = 'async';
        img.onload = () => res(img);
        img.onerror = () => res(null);
        img.src = `assets/sky/${key}.webp`;
      }));
    }
    return plateCache.get(key);
  }

  class Sky {
    constructor(canvas, opts) {
      this.c = canvas;
      this.ctx = canvas.getContext('2d');
      this.o = Object.assign({ intensity: 1, parallax: null, maxPlate: Infinity, topExtra: 0 }, opts);
      this.reveal = reduceMotion ? 1 : 0;
      this.revealStart = null;
      this.visible = false;
      this.t0 = performance.now();
      this.tinted = null;
      this.setPlate(this.o.plate);
      new ResizeObserver(() => this.resize()).observe(canvas);
      new IntersectionObserver((es) => {
        this.visible = es[0].isIntersecting;
        if (this.visible && this.revealStart === null && !reduceMotion) this.revealStart = performance.now();
        if (this.visible) this.loop();
      }, { rootMargin: '120px' }).observe(canvas);
      document.addEventListener('orb:theme', () => { this.tinted = null; this.draw(); });
    }
    setPlate(key) {
      this.key = key;
      this.chart = window.ORB_SKY && window.ORB_SKY[key];
      this.img = null; this.tinted = null;
      loadPlate(key).then((img) => { if (this.key === key) { this.img = img; this.tinted = null; this.draw(); } });
      this.draw();
    }
    retrace() { if (!reduceMotion) { this.reveal = 0; this.revealStart = performance.now(); this.loop(); } }
    resize() {
      const r = this.c.getBoundingClientRect();
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      this.w = r.width; this.h = r.height; this.dpr = dpr;
      this.c.width = Math.round(r.width * dpr); this.c.height = Math.round(r.height * dpr);
      this.draw();
    }
    ink() { return getComputedStyle(root).getPropertyValue('--ink').trim() || '#EDE3D0'; }
    tint(ink, pw, ph) {
      const k = `${ink}|${Math.round(pw)}`;
      if (this.tinted && this.tinted.k === k) return this.tinted.c;
      const off = document.createElement('canvas');
      off.width = Math.max(1, Math.round(pw)); off.height = Math.max(1, Math.round(ph));
      const x = off.getContext('2d');
      x.drawImage(this.img, 0, 0, off.width, off.height);
      x.globalCompositeOperation = 'source-in';
      x.fillStyle = ink; x.fillRect(0, 0, off.width, off.height);
      this.tinted = { k, c: off };
      return off;
    }
    loop() {
      if (this.raf) return;
      const step = (now) => {
        this.raf = null;
        if (this.revealStart !== null) this.reveal = clamp01((now - this.revealStart) / 2800);
        this.draw(now);
        if (this.visible && !reduceMotion) this.raf = requestAnimationFrame(step);
      };
      this.raf = requestAnimationFrame(step);
    }
    draw(now) {
      const { ctx, chart } = this;
      if (!this.w || !chart) return;
      const dark = Theme.get() === 'dark';
      const ink = this.ink();
      const dpr = this.dpr, W = this.w, H = this.h;
      ctx.setTransform(1, 0, 0, 1, 0, 0);
      ctx.clearRect(0, 0, this.c.width, this.c.height);
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);

      // Parallax and fade, as on Home: a third of the page speed, gone by ~620px.
      let alpha = 1, ty = 0;
      if (this.o.parallax) { const s = this.o.parallax(); ty = -s * 0.33; alpha = clamp01(1 - s / 620); }
      if (alpha <= 0) return;
      ctx.globalAlpha = 1;

      // The slow turn: ±1 degree over a minute, pivot far above and to the left.
      const t = reduceMotion ? 0.5 : (((now || performance.now()) - this.t0) / 60000) % 2;
      const pp = t < 1 ? t : 2 - t;
      const swing = pp < 0.5 ? 2 * pp * pp : 1 - Math.pow(-2 * pp + 2, 2) / 2;
      const ang = (-1 + 2 * swing) * Math.PI / 180;
      ctx.translate(0, ty);
      ctx.translate(-0.4 * W, -0.9 * H); ctx.rotate(ang); ctx.translate(0.4 * W, 0.9 * H);

      const P = PLACEMENT[this.o.placement] || PLACEMENT['header-end'];
      const pw = Math.min(W * P.wf, this.o.maxPlate);
      const left = P.ax * (W - pw) + P.ox * pw;
      const top = P.tf * H + P.top + this.o.topExtra;
      const X = (u) => left + u * pw, Y = (v) => top + v * pw;
      const k = this.o.intensity, p = this.reveal;

      ctx.strokeStyle = ink; ctx.fillStyle = ink;

      // 1. The rest of the sky.
      const fieldA = (dark ? 0.15 : 0.13) * k * easeOut(p / 0.6) * alpha;
      if (fieldA > 0.001) {
        ctx.globalAlpha = fieldA; ctx.lineWidth = 0.7; ctx.beginPath();
        const l = chart.l;
        for (let i = 0; i < l.length; i += 4) { ctx.moveTo(X(l[i]), Y(l[i + 1])); ctx.lineTo(X(l[i + 2]), Y(l[i + 3])); }
        ctx.stroke();
      }

      // 2. The engraving.
      if (this.img) {
        const plateA = (dark ? 0.24 : 0.27) * k * easeOut((p - 0.35) / 0.65) * alpha;
        if (plateA > 0.001) {
          const ph = pw * this.img.height / this.img.width;
          ctx.globalAlpha = plateA;
          ctx.drawImage(this.tint(ink, pw * dpr, ph * dpr), left, top, pw, ph);
        }
      }

      // 3. The constellation's own lines, traced.
      const o = chart.p;
      if (!chart.lens) {
        chart.lens = []; chart.total = 0;
        for (let j = 0; j < o.length; j += 4) { const d = Math.max(1e-4, Math.hypot(o[j + 2] - o[j], o[j + 3] - o[j + 1])); chart.lens.push(d); chart.total += d; }
      }
      const traced = chart.total * easeOut(p / 0.7);
      ctx.globalAlpha = (dark ? 0.44 : 0.40) * k * alpha;
      ctx.lineWidth = 1.1; ctx.lineCap = 'round'; ctx.beginPath();
      let walked = 0;
      for (let j = 0; j < o.length && walked < traced; j += 4) {
        const len = chart.lens[j / 4], f = Math.min(1, (traced - walked) / len);
        const sx = X(o[j]), sy = Y(o[j + 1]), ex = X(o[j + 2]), ey = Y(o[j + 3]);
        ctx.moveTo(sx, sy); ctx.lineTo(sx + (ex - sx) * f, sy + (ey - sy) * f);
        walked += len;
      }
      ctx.stroke();

      // 4. Stars, brightest first.
      const s = chart.s;
      for (let n = 0; n < s.length; n += 3) {
        const m = s[n + 2];
        const appear = clamp01((p * 1.5 - (m + 1.5) / 7) * 3);
        if (appear <= 0) continue;
        const r = Math.max(0.55, (5.6 - m) * 0.42);
        ctx.globalAlpha = (0.30 + 0.45 * clamp01((5.2 - m) / 4)) * k * appear * alpha;
        ctx.beginPath(); ctx.arc(X(s[n]), Y(s[n + 1]), r, 0, Math.PI * 2); ctx.fill();
      }
      ctx.globalAlpha = 1;
    }
  }

  // ------------------------------------------------------------------
  // The live sky.
  // ------------------------------------------------------------------
  const now = new Date();
  const bodies = A.bodies(now);
  const byName = Object.fromEntries(bodies.map((b) => [b.name, b]));
  const sunSign = byName.Sun.sign;
  const moonSign = byName.Moon.sign;

  const longDate = (d) => d.toLocaleDateString('en-GB', { weekday: 'long', day: 'numeric', month: 'long' });
  live('date').textContent = `${longDate(now)} · Sun in ${sunSign} · Moon in ${moonSign}`;
  live('year').textContent = String(now.getFullYear());

  function renderBodies() {
    const list = A.bodies(new Date());
    live('bodies').innerHTML = list.map((b, i) => `
      <li style="--i:${i}">
        <span class="ephem-name">${b.name}</span>
        <span class="ephem-sign">${b.sign}</span>
        <span class="ephem-pos">${b.deg}° ${String(b.min).padStart(2, '0')}′</span>
        <span class="ephem-motion${b.retro ? ' is-retro' : ''}">${b.name === 'Sun' || b.name === 'Moon' ? 'Direct' : b.retro ? 'Retrograde' : 'Direct'}</span>
      </li>`).join('');
    const t = new Date();
    live('stamp').textContent = `Updated ${t.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })} your time`;
  }
  renderBodies();
  setInterval(renderBodies, 60 * 1000);

  // ------------------------------------------------------------------
  // Hero sky: this month's Sun sign, the element's wash, parallax.
  // ------------------------------------------------------------------
  const sunKey = sunSign.toLowerCase();
  const heroEl = $('.hero');
  function applyWash() {
    const el = SIGN_INFO[sunSign][1];
    heroEl.style.setProperty('--wash', WASH[el][Theme.get() === 'dark' ? 1 : 0]);
  }
  applyWash();
  document.addEventListener('orb:theme', applyWash);
  const heroSky = new Sky($('.sky--hero'), {
    plate: sunKey, placement: 'header-end', maxPlate: 880, topExtra: 50,
    parallax: () => Math.max(0, window.scrollY),
  });

  // ------------------------------------------------------------------
  // Today: the app's Home, built from the real Moon.
  // ------------------------------------------------------------------
  const READ = {
    0: ['A day that feels like yours.', 'The Moon is in {moon} today, your own sign. What you feel sits closer to the surface, and people can tell. Say the thing plainly; it will land better than you expect.', ['Say what you mean', 'Start the small thing', 'Rest when you’re full'], ['Waiting for permission', 'Over-explaining', 'Other people’s moods']],
    1: ['Your attention turns to what you have.', 'With the Moon in {moon}, the sign after yours, today leans practical: money, time, the things you keep. A quiet check-in now saves a loud one later.', ['Check one number', 'Tidy one corner', 'Keep a promise to yourself'], ['Impulse buys', 'Comparing', 'Rushing']],
    2: ['An easy day to reach out.', 'The Moon in {moon} sits at a friendly angle to your sign. Messages go through, and small talk turns real. If there’s someone you’ve been meaning to text, today is kind to it.', ['Send the message', 'Ask the question', 'Walk somewhere new'], ['Overthinking replies', 'Staying in your head', 'Guarding every word']],
    3: ['Go gently with the friction.', 'The Moon in {moon} squares your sign, so today can feel slightly against the grain. Nothing is wrong. It’s pressure asking you to adjust, so move a little slower than your first instinct.', ['One thing at a time', 'A pause before replying', 'Water, food, sleep'], ['Winning the argument', 'Doom-scrolling', 'Deciding while tired']],
    4: ['Things fall into place with less effort.', 'The Moon in {moon} makes an easy trine to your sign, and your mood and your energy are on the same side today. Use it on the thing you’ve been putting off; it’s lighter than it looked.', ['The task you’ve avoided', 'Saying yes to help', 'Making plans'], ['Second-guessing', 'Waiting for perfect', 'Doing it all alone']],
    5: ['Something small needs correcting.', 'The Moon in {moon} sits at an awkward angle to your sign, the kind that shows up as a slightly off day. Find the one thing that’s out of place and fix only that.', ['A small fix', 'Your routine', 'An early night'], ['Overhauling everything', 'Self-criticism', 'Big decisions']],
    6: ['Other people hold up a mirror.', 'The Moon is in {moon}, opposite your sign. Today happens in your relationships: what someone says may show you something about yourself. Listen all the way before you answer.', ['Listening', 'Meeting halfway', 'Honest questions'], ['Keeping score', 'Taking it personally', 'Having the last word']],
    7: ['Adjust, don’t overhaul.', 'The Moon in {moon} makes an uneasy angle to your sign. Plans may need a small change of shape. Bend a little and the day works; hold too tight and it drags.', ['Flexibility', 'A shorter list', 'Asking for time'], ['Rigid plans', 'Guilt', 'Saying yes to everything']],
    8: ['Things fall into place with less effort.', 'The Moon in {moon} makes an easy trine to your sign, and your mood and your energy are on the same side today. Use it on the thing you’ve been putting off; it’s lighter than it looked.', ['The task you’ve avoided', 'Saying yes to help', 'Making plans'], ['Second-guessing', 'Waiting for perfect', 'Doing it all alone']],
    9: ['Go gently with the friction.', 'The Moon in {moon} squares your sign, so today can feel slightly against the grain. Nothing is wrong. It’s pressure asking you to adjust, so move a little slower than your first instinct.', ['One thing at a time', 'A pause before replying', 'Water, food, sleep'], ['Winning the argument', 'Doom-scrolling', 'Deciding while tired']],
    10: ['An easy day to reach out.', 'The Moon in {moon} sits at a friendly angle to your sign. Messages go through, and small talk turns real. If there’s someone you’ve been meaning to text, today is kind to it.', ['Send the message', 'Ask the question', 'Walk somewhere new'], ['Overthinking replies', 'Staying in your head', 'Guarding every word']],
    11: ['A quieter day, and that’s fine.', 'The Moon in {moon}, the sign before yours, turns things inward. It’s a good day to finish rather than start, and to go to bed a little earlier than usual.', ['Finishing', 'Solitude', 'An early night'], ['Starting three new things', 'Explaining yourself', 'Screens at midnight']],
  };
  const phone = live('phone');
  const phoneSky = new Sky($('.sky--phone'), { plate: sunKey, placement: 'header-end', topExtra: 0 });
  let activeSign = sunSign;

  function greeting(h) { return h < 12 ? 'Good morning' : h < 17 ? 'Good afternoon' : 'Good evening'; }
  function rulerLine(sign) {
    const r = SIGN_INFO[sign][3];
    const b = byName[r];
    const who = r === 'Sun' ? 'The Sun, your ruler,' : r === 'Moon' ? 'The Moon, your ruler,' : sign === 'Scorpio' ? 'Mars, your traditional ruler,' : `${r}, your ruler,`;
    return `${who} is in ${b.sign} at ${b.deg}°${b.retro ? ', moving retrograde' : ''}.`;
  }
  function renderPhone(sign, animate) {
    const t = new Date();
    const apply = () => {
      const rel = (A.SIGNS.indexOf(moonSign) - A.SIGNS.indexOf(sign) + 12) % 12;
      const [head, body, lean, letgo] = READ[rel];
      live('p-date').textContent = t.toLocaleDateString('en-GB', { weekday: 'long', day: 'numeric', month: 'long' });
      live('p-greet').textContent = `${greeting(t.getHours())},`;
      live('p-tag').textContent = `Today · ${sign}`;
      live('p-day').textContent = t.toLocaleDateString('en-GB', { day: 'numeric', month: 'short' });
      live('p-head').textContent = head;
      live('p-body').textContent = body.replace('{moon}', moonSign);
      live('p-ruler').textContent = rulerLine(sign);
      live('p-lean').innerHTML = lean.map((x) => `<li>${x}</li>`).join('');
      live('p-let').innerHTML = letgo.map((x) => `<li>${x}</li>`).join('');
      const el = SIGN_INFO[sign][1];
      phone.style.setProperty('--wash', WASH[el][Theme.get() === 'dark' ? 1 : 0]);
    };
    if (animate && !reduceMotion) {
      phone.classList.add('is-swapping');
      setTimeout(() => { apply(); phone.classList.remove('is-swapping'); }, 260);
      phoneSky.setPlate(sign.toLowerCase()); phoneSky.retrace();
    } else apply();
  }
  document.addEventListener('orb:theme', () => {
    const el = SIGN_INFO[activeSign][1];
    phone.style.setProperty('--wash', WASH[el][Theme.get() === 'dark' ? 1 : 0]);
  });

  const chips = live('chips');
  chips.innerHTML = A.SIGNS.map((s) => `<button class="chip" type="button" role="radio" aria-checked="${s === sunSign}" data-sign="${s}">${s}</button>`).join('');
  function selectSign(s, fromBand) {
    if (s === activeSign) return;
    activeSign = s;
    $$('.chip', chips).forEach((c) => c.setAttribute('aria-checked', String(c.dataset.sign === s)));
    renderPhone(s, true);
    if (fromBand) document.getElementById('today').scrollIntoView({ behavior: reduceMotion ? 'auto' : 'smooth' });
  }
  chips.addEventListener('click', (e) => { const b = e.target.closest('.chip'); if (b) selectSign(b.dataset.sign); });
  chips.addEventListener('keydown', (e) => {
    if (!['ArrowRight', 'ArrowLeft'].includes(e.key)) return;
    const i = A.SIGNS.indexOf(activeSign) + (e.key === 'ArrowRight' ? 1 : -1);
    const s = A.SIGNS[(i + 12) % 12]; selectSign(s); $(`.chip[data-sign="${s}"]`, chips).focus();
  });
  renderPhone(sunSign, false);

  const clock = live('clock');
  const tickClock = () => { clock.textContent = new Date().toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' }).replace(/\s?[AP]M$/i, ''); };
  tickClock(); setInterval(tickClock, 15000);

  // Fit the phone to narrow screens without reflowing its contents.
  const stage = $('.phone-stage');
  function fitPhone() {
    const avail = stage.clientWidth;
    const s = Math.min(1, avail / 380);
    phone.style.transform = s < 1 ? `scale(${s})` : '';
    stage.style.height = s < 1 ? `${760 * s + 4}px` : '';
  }
  new ResizeObserver(fitPhone).observe(stage);

  // ------------------------------------------------------------------
  // The twelve signs, as in Explore. On wide screens the row slides as you scroll.
  // ------------------------------------------------------------------
  const band = live('signs');
  band.innerHTML = A.SIGNS.map((s) => {
    const [dates, el, mode, ruler] = SIGN_INFO[s];
    return `<button class="sign" type="button" data-sign="${s}" aria-label="${s}, ${dates}. Show today's reading">
      <div class="sign-art" style="-webkit-mask-image:url('assets/sky/${s.toLowerCase()}.webp');mask-image:url('assets/sky/${s.toLowerCase()}.webp')" aria-hidden="true"></div>
      <p class="sign-name">${s}</p>
      <p class="sign-dates">${dates}</p>
      <p class="sign-meta"><span>${el}</span>${mode} · ${ruler}</p>
    </button>`;
  }).join('');
  band.addEventListener('click', (e) => { const b = e.target.closest('.sign'); if (b) selectSign(b.dataset.sign, true); });

  const signsSec = $('.signs');
  const pinQuery = window.matchMedia('(min-width: 900px) and (prefers-reduced-motion: no-preference)');
  let pinOverflow = 0;
  function setupPin() {
    if (!pinQuery.matches) { signsSec.classList.remove('is-pinned'); band.style.transform = ''; signsSec.style.removeProperty('--pin-h'); return; }
    signsSec.classList.add('is-pinned');
    band.style.transform = '';
    pinOverflow = Math.max(0, band.scrollWidth - window.innerWidth + 40);
    signsSec.style.setProperty('--pin-h', `${window.innerHeight + pinOverflow}px`);
  }
  function updatePin() {
    if (!signsSec.classList.contains('is-pinned')) return;
    const r = signsSec.getBoundingClientRect();
    const span = signsSec.offsetHeight - window.innerHeight;
    const prog = span > 0 ? clamp01(-r.top / span) : 0;
    band.style.transform = `translate3d(${-prog * pinOverflow}px,0,0)`;
  }
  pinQuery.addEventListener('change', () => { setupPin(); updatePin(); });
  window.addEventListener('resize', () => { setupPin(); updatePin(); });
  setupPin();

  // ------------------------------------------------------------------
  // Features, as the Explore grid.
  // ------------------------------------------------------------------
  const GROUPS = [
    ['Your chart', [
      ['Daily reading', sunKey, 'Today\'s sky against your chart.'],
      ['Birth chart', 'orion', 'Vedic and Western placements, houses and planetary aspects.'],
      ['Your 2027', 'argo', 'Your year ahead, month by month.'],
    ]],
    ['Love', [
      ['Compatibility', 'cassiopeia', 'Two charts, read together.'],
      ['My person', 'dove', 'Every love question reads both charts.'],
      ['Orbitara Astrologer', 'cygnus', 'Ask a question and see the chart details behind your reading.'],
    ]],
    ['Readings', [
      ['Tarot', 'draco', 'One card for today, or a full spread.'],
      ['Palm reading', 'hercules', 'Read the lines on your hand.'],
      ['Numerology', 'unicorn', 'Your life path and soul urge numbers.', true],
    ]],
    ['Orbitara Wellness', [
      ['Orba', 'dolphin', 'A one-minute breathing reset.'],
      ['Sound', 'lyra', 'Calm tones for sleep and focus.'],
      ['Journal', 'pegasus', 'A private page for the day.'],
    ]],
  ];
  live('features').innerHTML = GROUPS.map(([title, tiles]) => `
    <div class="group">
      <div class="group-head" data-reveal>
        <h3 class="group-title">${title}</h3>
      </div>
      <div class="tiles">
        ${tiles.map(([t, key, d, pro], i) => `
          <article class="tile" style="--i:${i}">
            <div class="tile-art" style="-webkit-mask-image:url('assets/sky/${key}.webp');mask-image:url('assets/sky/${key}.webp')" aria-hidden="true"></div>
            <h4 class="tile-title">${t}${pro ? '<span class="tag">Pro</span>' : ''}</h4>
            <p class="tile-desc">${d}</p>
          </article>`).join('')}
      </div>
    </div>`).join('');

  // ------------------------------------------------------------------
  // Tonight's Moon: NASA's photograph with tonight's terminator.
  // ------------------------------------------------------------------
  const phase = A.moonPhase(now);
  const fmt = (d) => d.toLocaleDateString('en-GB', { weekday: 'short', day: 'numeric', month: 'long' });
  live('moon-name').textContent = phase.name;
  live('moon-illum').textContent = `${Math.round(phase.illumination * 100)}%`;
  live('moon-sign').textContent = `${moonSign} ${byName.Moon.deg}°`;
  live('moon-full').textContent = fmt(A.nextPhase(now, 180));
  live('moon-new').textContent = fmt(A.nextPhase(now, 0));

  const mc = live('moon-canvas');
  const moonImg = new Image();
  moonImg.src = 'assets/img/moon.webp';
  function drawMoon() {
    if (!moonImg.complete || !moonImg.naturalWidth) return;
    const ctx = mc.getContext('2d'), S = mc.width, r = S / 2 - 2, cx = S / 2, cy = S / 2;
    ctx.clearRect(0, 0, S, S);
    ctx.drawImage(moonImg, 0, 0, S, S);
    // The shadow: dark limb to terminator. Waxing is lit on the right (northern sky).
    const e = phase.elongation;
    const waxing = e < 180;
    const k = Math.cos((waxing ? e : 360 - e) * Math.PI / 180); // 1 new … -1 full
    ctx.save();
    ctx.translate(cx, cy);
    if (!waxing) ctx.scale(-1, 1);
    ctx.beginPath();
    ctx.arc(0, 0, r + 2, Math.PI / 2, Math.PI * 1.5, false); // left limb, bottom to top
    const steps = 64;
    for (let i = 0; i <= steps; i++) {
      const y = -r + (2 * r * i) / steps;
      const x = k * Math.sqrt(Math.max(0, r * r - y * y));
      ctx.lineTo(x, y);
    }
    ctx.closePath();
    ctx.filter = 'blur(3px)';
    ctx.globalCompositeOperation = 'source-atop';
    ctx.fillStyle = Theme.get() === 'dark' ? 'rgba(9,9,13,.93)' : 'rgba(24,22,20,.9)';
    ctx.fill();
    ctx.restore();
  }
  moonImg.onload = drawMoon;
  document.addEventListener('orb:theme', drawMoon);

  // ------------------------------------------------------------------
  // FAQ sky.
  // ------------------------------------------------------------------
  const wide = window.matchMedia('(min-width: 1000px)').matches;
  new Sky($('.sky--faq'), { plate: 'orion', placement: wide ? 'side-end' : 'low', intensity: wide ? 0.9 : 0.55, maxPlate: 640 });

  // ------------------------------------------------------------------
  // Your birth sky: a birth date becomes the Sun's sign on that day, drawn on Hevelius's plate
  // with its real stars, and the page then offers the whole chart in the app. Worked out here,
  // in the browser; the date is never sent. Before a date is entered the plate shows this
  // month's sign, so the frame is never empty.
  // ------------------------------------------------------------------
  const birthCanvas = $('.sky--birth');
  const birthSky = birthCanvas && new Sky(birthCanvas, { plate: sunKey, placement: 'center', intensity: 1.35, maxPlate: 620 });
  const birthForm = $('#birthsky-form');
  const birthDate = $('#birthsky-date');
  const birthNote = live('birthsky-note');
  const birthNoteHtml = birthNote ? birthNote.innerHTML : '';
  const birthResult = $('#birthsky-result');
  const ordinalDay = (d) => d + (d % 10 === 1 && d !== 11 ? 'st' : d % 10 === 2 && d !== 12 ? 'nd' : d % 10 === 3 && d !== 13 ? 'rd' : 'th');
  let birthElement = null;
  function paintBirthWash() {
    if (birthElement) $('.birthsky-frame').style.background = WASH[birthElement][Theme.get() === 'dark' ? 1 : 0];
  }
  document.addEventListener('orb:theme', paintBirthWash);
  function showPlate(sign, own) {
    live('birthsky-plate').textContent = own ? `${sign}, as Hevelius engraved it` : `${sign}, the Sun's sign this month`;
  }
  if (birthSky) {
    showPlate(sunSign, false);
    const today = new Date();
    birthDate.max = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, '0')}-${String(today.getDate()).padStart(2, '0')}`;
    birthForm.addEventListener('submit', (ev) => {
      ev.preventDefault();
      const v = birthDate.value;
      const fail = (text) => {
        birthNote.textContent = text; birthNote.classList.add('is-error');
        birthDate.setAttribute('aria-invalid', 'true'); birthDate.focus();
      };
      if (!/^\d{4}-\d{2}-\d{2}$/.test(v)) return fail('Please choose your birth date.');
      const [y, m, d] = v.split('-').map(Number);
      // Noon UT on the day: the Sun moves under a degree a day, so its sign is right for
      // everyone born that day except on the day it changes sign. The Moon is named as at noon.
      const noon = new Date(Date.UTC(y, m - 1, d, 12));
      if (y < 1900 || noon > new Date()) return fail('Please choose a date between 1900 and today.');
      birthNote.innerHTML = birthNoteHtml; birthNote.classList.remove('is-error');
      birthDate.setAttribute('aria-invalid', 'false');

      const jd = A.julianDay(noon);
      const sun = A.place(A.lonOf('Sun', jd));
      const moon = A.place(A.lonOf('Moon', jd));
      const element = SIGN_INFO[sun.sign][1];
      const month = noon.toLocaleString('en', { month: 'long', timeZone: 'UTC' });
      live('birthsky-headline').textContent = `On ${month} ${ordinalDay(d)}, ${y}, the Sun stood in ${sun.sign}.`;
      live('birthsky-sun').textContent = `${sun.sign} ${sun.deg}° ${String(sun.min).padStart(2, '0')}′`;
      live('birthsky-moon').textContent = moon.sign;
      live('birthsky-element').textContent = `${element} · ${SIGN_INFO[sun.sign][2]} · ruled by ${SIGN_INFO[sun.sign][3]}`;

      birthSky.setPlate(sun.sign.toLowerCase());
      birthSky.retrace();
      showPlate(sun.sign, true);
      birthElement = SIGN_INFO[sun.sign][1];
      paintBirthWash();
      const first = birthResult.hidden;
      birthResult.hidden = false;
      if (first) birthResult.focus({ preventScroll: true });
      // On a phone the plate sits under the form: bring it into view to watch it draw, with
      // the reading right below it.
      if (window.matchMedia('(max-width: 900px)').matches) {
        $('.birthsky-plate').scrollIntoView({ behavior: reduceMotion ? 'auto' : 'smooth', block: 'start' });
      }
    });
    birthDate.addEventListener('input', () => {
      if (birthNote.classList.contains('is-error')) { birthNote.innerHTML = birthNoteHtml; birthNote.classList.remove('is-error'); }
    });
  }

  // ------------------------------------------------------------------
  // Forms: the beta list and investor interest.
  // ------------------------------------------------------------------
  const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
  const PHONE_RE = /^\+?[\d\s\-().]{7,24}$/;

  /**
   * Sends `form` to `url` once `check` passes. `check` returns `[message, field]` for the
   * first problem, or nothing. Errors replace the note under the form; success hides the
   * form and the note and shows `done`.
   */
  function wireForm({ form, url, note, done, check, body, onDone }) {
    const noteHtml = note.innerHTML;
    const submit = $('button[type="submit"]', form);
    const label = submit.textContent;
    const fields = $$('input:not([tabindex="-1"])', form);
    const say = (text, field) => {
      if (text) note.textContent = text; else note.innerHTML = noteHtml;
      note.classList.toggle('is-error', Boolean(text));
      fields.forEach((f) => f.setAttribute('aria-invalid', String(f === field)));
    };
    fields.forEach((f) => f.addEventListener('input', () => {
      if (note.classList.contains('is-error')) say('');
    }));
    form.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      if (submit.disabled) return;
      const problem = check();
      if (problem) { say(problem[0], problem[1]); problem[1].focus(); return; }
      say('');
      submit.disabled = true;
      submit.textContent = 'Sending';
      try {
        const res = await fetch(url, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ ...body(), company: form.elements.company.value }),
        });
        const reply = await res.json().catch(() => ({}));
        if (!res.ok) throw new Error(reply.error || 'Something went wrong on our side. Please try again.');
        if (onDone) onDone();
        form.hidden = true;
        note.hidden = true;
        done.hidden = false;
        done.focus({ preventScroll: true });
      } catch (err) {
        say(err instanceof TypeError ? 'We couldn’t reach Orbitara. Check your connection and try again.' : err.message);
      } finally {
        submit.disabled = false;
        submit.textContent = label;
      }
    });
  }

  const betaForm = $('#beta-form');
  const betaEmail = $('#beta-email');
  // "Join the beta" in the nav and hero lands on the field, ready to type.
  $$('a[href="#beta"]').forEach((a) => a.addEventListener('click', () => {
    if (!betaForm.hidden) setTimeout(() => betaEmail.focus({ preventScroll: true }), reduceMotion ? 0 : 700);
  }));

  // ------------------------------------------------------------------
  // Pre-launch sheet: light-dismiss fallback and clean jump to early access.
  // ------------------------------------------------------------------
  const launchSheet = $('#launch-sheet');
  if (launchSheet) {
    if (!('closedBy' in HTMLDialogElement.prototype)) {
      const outside = (e) => {
        const r = launchSheet.getBoundingClientRect();
        return e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom;
      };
      let pressedOutside = false;
      launchSheet.addEventListener('pointerdown', (e) => { pressedOutside = outside(e); });
      launchSheet.addEventListener('pointerup', (e) => { if (pressedOutside && outside(e)) launchSheet.close(); });
    }
    launchSheet.addEventListener('close', () => { launchSheet.returnValue = ''; });
    const betaTrigger = $('[data-sheet-beta]', launchSheet);
    if (betaTrigger) {
      betaTrigger.addEventListener('click', () => {
        launchSheet.close();
        document.getElementById('beta')?.scrollIntoView({ behavior: reduceMotion ? 'auto' : 'smooth' });
        if (!betaForm.hidden) setTimeout(() => betaEmail.focus({ preventScroll: true }), reduceMotion ? 0 : 650);
      });
    }
  }
  wireForm({
    form: betaForm,
    url: WAITLIST_URL,
    note: live('beta-note'),
    done: $('#beta-done'),
    check: () => {
      const email = betaEmail.value.trim();
      if (!email) return ['Please enter your email address.', betaEmail];
      if (!EMAIL_RE.test(email)) return ['That email address doesn’t look right.', betaEmail];
      return null;
    },
    body: () => ({ email: betaEmail.value.trim(), platform: betaForm.elements.platform.value || 'android' }),
    onDone: () => { live('beta-email').textContent = betaEmail.value.trim(); },
  });

  const investName = $('#invest-name');
  const investContact = $('#invest-contact');
  wireForm({
    form: $('#invest-form'),
    url: `${WAITLIST_URL}/partners`,
    note: live('invest-note'),
    done: $('#invest-done'),
    check: () => {
      const contact = investContact.value.trim();
      if (!investName.value.trim()) return ['Please enter your name.', investName];
      if (!contact) return ['Please enter an email or phone number.', investContact];
      if (contact.includes('@') ? !EMAIL_RE.test(contact) : !PHONE_RE.test(contact) || contact.replace(/\D/g, '').length < 7) {
        return ['That doesn’t look like an email or phone number.', investContact];
      }
      return null;
    },
    body: () => ({ name: investName.value.trim(), contact: investContact.value.trim() }),
  });

  // The same list as the beta form, offered at the moment the reader has just seen their sky.
  const keepForm = $('#birthsky-keep');
  const keepEmail = $('#birthsky-email');
  if (keepForm) wireForm({
    form: keepForm,
    url: WAITLIST_URL,
    note: live('birthsky-keep-note'),
    done: $('#birthsky-done'),
    check: () => {
      const email = keepEmail.value.trim();
      if (!email) return ['Please enter your email address.', keepEmail];
      if (!EMAIL_RE.test(email)) return ['That email address doesn’t look right.', keepEmail];
      return null;
    },
    body: () => ({ email: keepEmail.value.trim(), platform: keepForm.elements.platform.value || 'android' }),
    onDone: () => { live('birthsky-email').textContent = keepEmail.value.trim(); },
  });

  // ------------------------------------------------------------------
  // Scroll: the ring turns, the nav settles, sections arrive.
  // ------------------------------------------------------------------
  const nav = $('.nav');
  const heroMark = $('.mark--hero');
  let ticking = false;
  function onScroll() {
    ticking = false;
    const y = window.scrollY;
    nav.classList.toggle('is-scrolled', y > 24);
    if (!reduceMotion) {
      // Saturn turns as you read: about a full revolution of the ring over the page.
      root.style.setProperty('--ring', `${-26 + y * 0.06}deg`);
      if (heroMark) heroMark.style.transform = `translate3d(0, ${y * 0.18}px, 0) scale(${1 - Math.min(y, 800) * 0.00018})`;
    }
    updatePin();
  }
  window.addEventListener('scroll', () => { if (!ticking) { ticking = true; requestAnimationFrame(onScroll); } }, { passive: true });
  onScroll();

  const io = new IntersectionObserver((entries) => {
    entries.forEach((en) => { if (en.isIntersecting) { en.target.classList.add('is-in'); io.unobserve(en.target); } });
  }, { threshold: 0.12, rootMargin: '0px 0px -6% 0px' });
  $$('[data-reveal], .tiles').forEach((el) => io.observe(el));

  // The night-sky film plays only while you can see it.
  const vid = $('.calm-video');
  if (vid) {
    if (reduceMotion) { vid.preload = 'metadata'; }
    else {
      new IntersectionObserver((es) => {
        if (es[0].isIntersecting) { vid.preload = 'auto'; vid.play().catch(() => {}); } else vid.pause();
      }, { threshold: 0.15 }).observe(vid);
    }
  }
})();
