/* Orbitara — orbitara.app
 * Everything here is either the app's own component, ported, or real astronomy.
 */
(function () {
  'use strict';

  // ------------------------------------------------------------------
  // Links. Paste the channel links here when they're ready.
  // ------------------------------------------------------------------
  const LINKS = {
    invest: 'mailto:support@myorbitara.app?subject=Orbitara%20Investor%20Deck%20%26%20Partnership',
    support: 'mailto:support@myorbitara.app',
  };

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
    ['Your chart', 'Cast from your exact birth time and place.', [
      ['Daily reading', 'Every morning', sunKey, 'Written each day from the real sky and your chart, with what to lean into and what to let go of.'],
      ['Birth chart', 'Your Vedic kundali', 'orion', 'Every planet and house, explained in plain words, with a beautiful PDF to keep.'],
      ['Your 2027', 'The year ahead', 'argo', 'A written forecast of your coming year, month by month, from the transits that will actually touch your chart.'],
    ]],
    ['Love', 'Two charts, read together.', [
      ['Compatibility', 'Two charts, not two signs', 'cassiopeia', 'A full reading of how you and someone else fit: the ease, the friction, and what to do with both.'],
      ['Your person', 'The one on your mind', 'dove', 'Keep them close in the app, and every love question you ask reads both of your charts.'],
      ['Orbitara Astrologer', 'Ask anything', 'cygnus', 'Love, work, money, health. Ask in your own words and get an answer that names where it comes from.'],
    ]],
    ['Readings', 'Cards, palms and numbers, for when you want a different angle.', [
      ['Tarot', 'Draw a card', 'draco', 'One card for today, or a full spread when something needs more light.'],
      ['Palm reading', 'Scan your hand', 'hercules', 'Hold your palm to the camera and read the lines you were born with.'],
      ['Numerology', 'Life path', 'unicorn', 'Your life path and soul urge numbers, and what they ask of you.', true],
    ]],
    ['Orbitara Wellness', 'Quiet places to rest your mind. No charts, no predictions.', [
      ['Orba', 'A 60-second reset', 'dolphin', 'Breathe with a slow light under a real night sky. One minute, and your shoulders come down.'],
      ['Sound', 'Calm frequencies', 'lyra', 'Tones from 396 to 963 Hz for sleep, focus and quiet, made in our own studio.'],
      ['Journal', 'Write it down', 'pegasus', 'A private page for the day. Your streak keeps the habit going.'],
    ]],
  ];
  live('features').innerHTML = GROUPS.map(([title, sub, tiles]) => `
    <div class="group">
      <div class="group-head" data-reveal>
        <h3 class="group-title">${title}</h3>
        <p class="group-sub">${sub}</p>
      </div>
      <div class="tiles">
        ${tiles.map(([t, s, key, d, pro], i) => `
          <article class="tile" style="--i:${i}">
            <div class="tile-art" style="-webkit-mask-image:url('assets/sky/${key}.webp');mask-image:url('assets/sky/${key}.webp')" aria-hidden="true"></div>
            <h4 class="tile-title">${t}</h4>
            <p class="tile-sub">${s}${pro ? '<span class="tag">Pro</span>' : ''}</p>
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
  // Links.
  // ------------------------------------------------------------------
  $$('[data-link]').forEach((a) => {
    const url = LINKS[a.dataset.link];
    if (url) {
      a.href = url;
      if (/^https?:/.test(url)) a.target = '_blank';
    } else {
      a.addEventListener('click', (ev) => {
        ev.preventDefault();
        const note = live('beta-note');
        note.textContent = 'The channel opens in a few days. Check back here soon, we’ll be waiting for you.';
        note.setAttribute('role', 'status');
      });
    }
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

  // ------------------------------------------------------------------
  // Modal Dialogs & Web3Forms
  // ------------------------------------------------------------------
  function openDialog(id) {
    const dialog = document.getElementById(id);
    if (!dialog) return;
    document.body.classList.add('modal-open');
    if (typeof dialog.showModal === 'function') {
      dialog.showModal();
    } else {
      dialog.setAttribute('open', '');
    }
  }

  function closeDialog(dialog) {
    if (!dialog) return;
    if (typeof dialog.close === 'function') {
      dialog.close();
    } else {
      dialog.removeAttribute('open');
    }
    document.body.classList.remove('modal-open');
  }

  // Open triggers
  $$('[data-open-dialog]').forEach((btn) => {
    btn.addEventListener('click', (ev) => {
      ev.preventDefault();
      const targetId = btn.getAttribute('data-open-dialog');
      openDialog(targetId);
    });
  });

  // Close triggers
  $$('[data-close-dialog]').forEach((btn) => {
    btn.addEventListener('click', () => {
      closeDialog(btn.closest('dialog'));
    });
  });

  // Native and light dismiss for all dialogs
  $$('.orb-dialog').forEach((dialog) => {
    dialog.addEventListener('close', () => {
      document.body.classList.remove('modal-open');
    });
    dialog.addEventListener('cancel', () => {
      document.body.classList.remove('modal-open');
    });
    // Fallback for browsers without native <dialog closedby="any">
    if (!('closedBy' in HTMLDialogElement.prototype)) {
      dialog.addEventListener('click', (event) => {
        if (event.target !== dialog) return;
        const rect = dialog.getBoundingClientRect();
        const isContent = (
          rect.top <= event.clientY && event.clientY <= rect.bottom &&
          rect.left <= event.clientX && event.clientX <= rect.right
        );
        if (!isContent) {
          closeDialog(dialog);
        }
      });
    }
  });

  // ------------------------------------------------------------------
  // Investor Form Controls ($ vs INR, Chips, Web3Forms submission)
  // ------------------------------------------------------------------
  const investCurrencyToggle = $$('.orb-curr-toggle-btn');
  const investAmountUnit = $('#invest-amount-unit');
  const investAmountPrefix = $('#invest-amount-prefix');
  const investAmountInput = $('#invest-amount');
  const investChipContainer = $('#invest-amount-chips');

  const AMOUNT_PRESETS = {
    '$': [
      { label: '$10,000', val: '10,000' },
      { label: '$25,000', val: '25,000' },
      { label: '$50,000', val: '50,000' },
      { label: '$100,000+', val: '100,000+' },
    ],
    '₹': [
      { label: '₹10 Lakh', val: '10,00,000' },
      { label: '₹25 Lakh', val: '25,00,000' },
      { label: '₹50 Lakh', val: '50,00,000' },
      { label: '₹1 Crore+', val: '1,00,00,000+' },
    ]
  };

  function updateCurrencyUnit(unit) {
    if (investAmountUnit) investAmountUnit.value = unit;
    if (investAmountPrefix) investAmountPrefix.textContent = unit;
    investCurrencyToggle.forEach((b) => {
      const active = b.dataset.unit === unit;
      b.classList.toggle('is-active', active);
      b.setAttribute('aria-pressed', String(active));
    });
    if (investChipContainer) {
      const presets = AMOUNT_PRESETS[unit] || AMOUNT_PRESETS['$'];
      investChipContainer.innerHTML = '';
      presets.forEach((p, idx) => {
        const chip = document.createElement('button');
        chip.type = 'button';
        chip.className = `orb-chip${idx === 1 ? ' is-active' : ''}`;
        chip.dataset.val = p.val;
        chip.textContent = p.label;
        chip.addEventListener('click', () => {
          if (investAmountInput) investAmountInput.value = p.val;
          $$('.orb-chip', investChipContainer).forEach((c) => c.classList.remove('is-active'));
          chip.classList.add('is-active');
        });
        investChipContainer.appendChild(chip);
      });
    }
  }

  investCurrencyToggle.forEach((btn) => {
    btn.addEventListener('click', () => {
      updateCurrencyUnit(btn.dataset.unit);
    });
  });

  // Initial chip click handlers
  if (investChipContainer) {
    $$('.orb-chip', investChipContainer).forEach((chip) => {
      chip.addEventListener('click', () => {
        if (investAmountInput) investAmountInput.value = chip.dataset.val;
        $$('.orb-chip', investChipContainer).forEach((c) => c.classList.remove('is-active'));
        chip.classList.add('is-active');
      });
    });
  }

  // Generic Web3Forms Submitter
  function setupWeb3Form(formId, bodyContainerId, successContainerId, submitBtnId) {
    const form = document.getElementById(formId);
    const bodyBox = document.getElementById(bodyContainerId);
    const successBox = document.getElementById(successContainerId);
    const btn = document.getElementById(submitBtnId);
    if (!form) return;

    form.addEventListener('submit', async (ev) => {
      ev.preventDefault();
      if (!form.reportValidity()) return;

      if (btn) {
        btn.classList.add('is-loading');
        btn.disabled = true;
      }

      const formData = new FormData(form);

      try {
        const response = await fetch('https://api.web3forms.com/submit', {
          method: 'POST',
          body: formData,
          headers: {
            'Accept': 'application/json'
          }
        });
        const result = await response.json();

        if (response.status === 200 && result.success) {
          if (bodyBox) bodyBox.style.display = 'none';
          if (successBox) successBox.hidden = false;
          form.reset();
        } else {
          alert(result.message || 'Submission could not be completed. Please write directly to support@myorbitara.app.');
        }
      } catch (err) {
        console.error('Web3Forms Error:', err);
        alert('Network connection interrupted. Please try again or email support@myorbitara.app.');
      } finally {
        if (btn) {
          btn.classList.remove('is-loading');
          btn.disabled = false;
        }
      }
    });
  }

  setupWeb3Form('invest-form', 'invest-form-container', 'invest-success', 'invest-submit-btn');
  setupWeb3Form('beta-form', 'beta-form-container', 'beta-success', 'beta-submit-btn');

  // ------------------------------------------------------------------
  // Mobile Dock Active Indicator
  // ------------------------------------------------------------------
  const dockSections = ['now', 'today', 'features'];
  const dockMap = {};
  dockSections.forEach((id) => {
    const el = document.getElementById(id);
    const item = $(`[data-dock="${id}"]`);
    if (el && item) dockMap[id] = { el, item };
  });

  function updateMobileDock() {
    const scrollMid = window.scrollY + window.innerHeight * 0.35;
    let currentId = null;
    dockSections.forEach((id) => {
      const entry = dockMap[id];
      if (entry && entry.el.offsetTop <= scrollMid) {
        currentId = id;
      }
    });
    dockSections.forEach((id) => {
      const entry = dockMap[id];
      if (entry) {
        entry.item.classList.toggle('is-active', id === currentId);
      }
    });
  }
  window.addEventListener('scroll', updateMobileDock, { passive: true });

  // ------------------------------------------------------------------
  // Mobile Navigation Drawer
  // ------------------------------------------------------------------
  const hamburger = $('#nav-hamburger');
  const drawer = $('#mobile-nav-drawer');
  const overlay = $('#mobile-nav-overlay');

  function toggleDrawer(open) {
    const isOpen = typeof open === 'boolean' ? open : !drawer.classList.contains('is-open');
    hamburger.classList.toggle('is-open', isOpen);
    hamburger.setAttribute('aria-expanded', String(isOpen));
    drawer.classList.toggle('is-open', isOpen);
    drawer.setAttribute('aria-hidden', String(!isOpen));
    overlay.classList.toggle('is-open', isOpen);
    overlay.setAttribute('aria-hidden', String(!isOpen));
    document.body.classList.toggle('drawer-open', isOpen);
  }

  if (hamburger) {
    hamburger.addEventListener('click', () => toggleDrawer());
  }
  if (overlay) {
    overlay.addEventListener('click', () => toggleDrawer(false));
  }
  // Close drawer when a link inside is tapped
  if (drawer) {
    $$('a, button[data-open-dialog]', drawer).forEach((link) => {
      link.addEventListener('click', () => {
        toggleDrawer(false);
      });
    });
  }
  // Close drawer on Escape
  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape' && drawer && drawer.classList.contains('is-open')) {
      toggleDrawer(false);
      hamburger.focus();
    }
  });

  // ------------------------------------------------------------------
  // Inline Form Validation
  // ------------------------------------------------------------------
  const VALIDATORS = {
    name: { msg: 'Please enter your name.', test: (v) => v.trim().length >= 2 },
    investor_name: { msg: 'Please enter the investor name or entity.', test: (v) => v.trim().length >= 2 },
    phone_number: { msg: 'Please enter a valid phone number.', test: (v) => /^\+?[\d\s\-().]{7,}$/.test(v.trim()) },
    email: { msg: 'Please enter a valid email address.', test: (v) => !v.trim() || /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(v.trim()) },
    reason: { msg: 'Tell us a bit about what excites you.', test: (v) => v.trim().length >= 10 },
    amount: { msg: 'Please enter an investment amount.', test: (v) => v.trim().length >= 1 },
  };

  function validateField(input) {
    const name = input.name;
    const rule = VALIDATORS[name];
    if (!rule) return true;
    const val = input.value;
    const field = input.closest('.orb-field');
    const errEl = field ? field.querySelector('.orb-field-error') : null;
    const valid = rule.test(val);

    input.classList.toggle('is-invalid', !valid);
    input.classList.toggle('is-valid', valid && val.trim().length > 0);
    if (errEl) {
      errEl.textContent = valid ? '' : rule.msg;
      errEl.classList.toggle('is-visible', !valid);
    }
    return valid;
  }

  function clearFieldError(input) {
    input.classList.remove('is-invalid');
    const field = input.closest('.orb-field');
    const errEl = field ? field.querySelector('.orb-field-error') : null;
    if (errEl) {
      errEl.classList.remove('is-visible');
    }
  }

  // Attach blur validation and input clearing to all form fields
  $$('.orb-form .orb-input, .orb-form .orb-textarea').forEach((input) => {
    input.addEventListener('blur', () => {
      if (input.value.trim()) validateField(input);
    });
    input.addEventListener('input', () => {
      if (input.classList.contains('is-invalid')) {
        clearFieldError(input);
      }
      // Mark valid on the fly for filled fields
      const rule = VALIDATORS[input.name];
      if (rule && input.value.trim() && rule.test(input.value)) {
        input.classList.add('is-valid');
      } else {
        input.classList.remove('is-valid');
      }
    });
  });

  // Override form submit to run validation first
  $$('.orb-form').forEach((form) => {
    const originalHandler = form._orbSubmit;
    form.addEventListener('submit', (ev) => {
      const inputs = $$('.orb-input[required], .orb-textarea[required]', form);
      let allValid = true;
      let firstInvalid = null;
      inputs.forEach((input) => {
        if (!validateField(input)) {
          allValid = false;
          if (!firstInvalid) firstInvalid = input;
        }
      });
      if (!allValid) {
        ev.preventDefault();
        ev.stopImmediatePropagation();
        if (firstInvalid) firstInvalid.focus();
      }
    }, true); // capture phase, runs before Web3Forms handler
  });

})();

