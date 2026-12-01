/*
 * Orbitara — the sky, calculated in the browser.
 *
 * Planets: Keplerian elements and rates from NASA JPL, "Approximate Positions of the
 * Planets" (E. M. Standish, Table 1, valid 1800–2050). Geocentric ecliptic longitude
 * from the heliocentric positions of the planet and the Earth–Moon barycentre.
 * Moon: the principal periodic terms of Meeus, Astronomical Algorithms ch. 47.
 * Longitudes are tropical (Western), referred to the mean equinox of date.
 * No network, no guessing: every figure on the page comes from here.
 */
(function (root) {
  'use strict';
  const D2R = Math.PI / 180;
  const norm = (d) => ((d % 360) + 360) % 360;
  const sin = (d) => Math.sin(d * D2R);
  const cos = (d) => Math.cos(d * D2R);

  function julianDay(date) { return date.getTime() / 86400000 + 2440587.5; }

  // [a, e, I, L, varpi, Omega] and their rates per Julian century.
  const EL = {
    Mercury: [[0.38709927, 0.20563593, 7.00497902, 252.25032350, 77.45779628, 48.33076593],
              [0.00000037, 0.00001906, -0.00594749, 149472.67411175, 0.16047689, -0.12534081]],
    Venus:   [[0.72333566, 0.00677672, 3.39467605, 181.97909950, 131.60246718, 76.67984255],
              [0.00000390, -0.00004107, -0.00078890, 58517.81538729, 0.00268329, -0.27769418]],
    Earth:   [[1.00000261, 0.01671123, -0.00001531, 100.46457166, 102.93768193, 0.0],
              [0.00000562, -0.00004392, -0.01294668, 35999.37244981, 0.32327364, 0.0]],
    Mars:    [[1.52371034, 0.09339410, 1.84969142, -4.55343205, -23.94362959, 49.55953891],
              [0.00001847, 0.00007882, -0.00813131, 19140.30268499, 0.44441088, -0.29257343]],
    Jupiter: [[5.20288700, 0.04838624, 1.30439695, 34.39644051, 14.72847983, 100.47390909],
              [-0.00011607, -0.00013253, -0.00183714, 3034.74612775, 0.21252668, 0.20469106]],
    Saturn:  [[9.53667594, 0.05386179, 2.48599187, 49.95424423, 92.59887831, 113.66242448],
              [-0.00125060, -0.00050991, 0.00193609, 1222.49362201, -0.41897216, -0.28867794]],
    Uranus:  [[19.18916464, 0.04725744, 0.77263783, 313.23810451, 170.95427630, 74.01692503],
              [-0.00196176, -0.00004397, -0.00242939, 428.48202785, 0.40805281, 0.04240589]],
    Neptune: [[30.06992276, 0.00859048, 1.77004347, -55.12002969, 44.96476227, 131.78422574],
              [0.00026291, 0.00005105, 0.00035372, 218.45945325, -0.32241464, -0.00508664]],
  };

  function helio(name, T) {
    const [e0, r] = EL[name];
    const a = e0[0] + r[0] * T, e = e0[1] + r[1] * T, I = e0[2] + r[2] * T;
    const L = e0[3] + r[3] * T, w = e0[4] + r[4] * T, O = e0[5] + r[5] * T;
    const omega = w - O;
    const M = norm(L - w);
    // Kepler's equation, in degrees.
    const eD = e / D2R;
    let E = M + eD * sin(M);
    for (let i = 0; i < 12; i++) {
      const dE = (M - (E - eD * sin(E))) / (1 - e * cos(E));
      E += dE;
      if (Math.abs(dE) < 1e-8) break;
    }
    const xp = a * (cos(E) - e);
    const yp = a * Math.sqrt(1 - e * e) * sin(E);
    const x = (cos(omega) * cos(O) - sin(omega) * sin(O) * cos(I)) * xp + (-sin(omega) * cos(O) - cos(omega) * sin(O) * cos(I)) * yp;
    const y = (cos(omega) * sin(O) + sin(omega) * cos(O) * cos(I)) * xp + (-sin(omega) * sin(O) + cos(omega) * cos(O) * cos(I)) * yp;
    const z = (sin(omega) * sin(I)) * xp + (cos(omega) * sin(I)) * yp;
    return [x, y, z];
  }

  // J2000 ecliptic longitude → mean equinox of date (general precession).
  const precess = (lon, T) => norm(lon + 1.396971 * T + 0.0003086 * T * T);

  function planetLon(name, jd) {
    const T = (jd - 2451545.0) / 36525;
    const p = helio(name, T), E = helio('Earth', T);
    return precess(Math.atan2(p[1] - E[1], p[0] - E[0]) / D2R, T);
  }

  function sunLon(jd) {
    const T = (jd - 2451545.0) / 36525;
    const E = helio('Earth', T);
    return precess(Math.atan2(-E[1], -E[0]) / D2R, T);
  }

  // Meeus ch. 47, the terms larger than ~0.005 deg. [D, M, M', F, coefficient ×1e-6 deg]
  const MOON_L = [
    [0,0,1,0,6288774],[2,0,-1,0,1274027],[2,0,0,0,658314],[0,0,2,0,213618],[0,1,0,0,-185116],
    [0,0,0,2,-114332],[2,0,-2,0,58793],[2,-1,-1,0,57066],[2,0,1,0,53322],[2,-1,0,0,45758],
    [0,1,-1,0,-40923],[1,0,0,0,-34720],[0,1,1,0,-30383],[2,0,0,-2,15327],[0,0,1,2,-12528],
    [0,0,1,-2,10980],[4,0,-1,0,10675],[0,0,3,0,10034],[4,0,-2,0,8548],[2,1,-1,0,-7888],
    [2,1,0,0,-6766],[1,0,-1,0,-5163],[1,1,0,0,4987],[2,-1,1,0,4036],[2,0,2,0,3994],
    [4,0,0,0,3861],[2,0,-3,0,3665],[0,1,-2,0,-2689],[2,0,-1,2,-2602],[2,-1,-2,0,2390],
    [1,0,1,0,-2348],[2,-2,0,0,2236],[0,1,2,0,-2120],[0,2,0,0,-2069],[2,-2,-1,0,2048],
    [2,0,1,-2,-1773],[2,0,0,2,-1595],[4,-1,-1,0,1215],[0,0,2,2,-1110],[3,0,-1,0,-892],
    [2,1,1,0,-810],[4,-1,-2,0,759],[0,2,-1,0,-713],[2,2,-1,0,-700],[2,1,-2,0,691],
    [2,-1,0,-2,596],[4,0,1,0,549],[0,0,4,0,537],[4,-1,0,0,520],[1,0,-2,0,-487],
  ];

  function moonLon(jd) {
    const T = (jd - 2451545.0) / 36525;
    const Lp = norm(218.3164477 + 481267.88123421 * T - 0.0015786 * T * T);
    const D = norm(297.8501921 + 445267.1114034 * T - 0.0018819 * T * T);
    const M = norm(357.5291092 + 35999.0502909 * T - 0.0001536 * T * T);
    const Mp = norm(134.9633964 + 477198.8675055 * T + 0.0087414 * T * T);
    const F = norm(93.2720950 + 483202.0175233 * T - 0.0036539 * T * T);
    const Ecc = 1 - 0.002516 * T - 0.0000074 * T * T;
    const A1 = norm(119.75 + 131.849 * T), A2 = norm(53.09 + 479264.290 * T);
    let s = 0;
    for (const [d, m, mp, f, c] of MOON_L) {
      let term = c * sin(d * D + m * M + mp * Mp + f * F);
      if (Math.abs(m) === 1) term *= Ecc; else if (Math.abs(m) === 2) term *= Ecc * Ecc;
      s += term;
    }
    s += 3958 * sin(A1) + 1962 * sin(Lp - F) + 318 * sin(A2);
    return norm(Lp + s / 1e6);
  }

  const SIGNS = ['Aries','Taurus','Gemini','Cancer','Leo','Virgo','Libra','Scorpio','Sagittarius','Capricorn','Aquarius','Pisces'];
  const RULERS = { Aries:'Mars', Taurus:'Venus', Gemini:'Mercury', Cancer:'Moon', Leo:'Sun', Virgo:'Mercury', Libra:'Venus', Scorpio:'Pluto', Sagittarius:'Jupiter', Capricorn:'Saturn', Aquarius:'Uranus', Pisces:'Neptune' };
  const ELEMENT = { Aries:'fire', Leo:'fire', Sagittarius:'fire', Taurus:'earth', Virgo:'earth', Capricorn:'earth', Gemini:'air', Libra:'air', Aquarius:'air', Cancer:'water', Scorpio:'water', Pisces:'water' };

  function lonOf(name, jd) {
    if (name === 'Sun') return sunLon(jd);
    if (name === 'Moon') return moonLon(jd);
    return planetLon(name, jd);
  }

  function place(lon) {
    const i = Math.floor(norm(lon) / 30);
    const inSign = norm(lon) - i * 30;
    return { lon: norm(lon), sign: SIGNS[i], index: i, deg: Math.floor(inSign), min: Math.floor((inSign % 1) * 60) };
  }

  function bodies(date) {
    const jd = julianDay(date || new Date());
    const out = [];
    for (const n of ['Sun','Moon','Mercury','Venus','Mars','Jupiter','Saturn','Uranus','Neptune']) {
      const lon = lonOf(n, jd);
      let retro = false;
      if (n !== 'Sun' && n !== 'Moon') {
        let d = lonOf(n, jd + 0.5) - lonOf(n, jd - 0.5);
        if (d > 180) d -= 360; if (d < -180) d += 360;
        retro = d < 0;
      }
      out.push(Object.assign({ name: n, retro }, place(lon)));
    }
    return out;
  }

  function moonPhase(date) {
    const jd = julianDay(date || new Date());
    const elong = norm(moonLon(jd) - sunLon(jd));
    const illum = (1 - cos(elong)) / 2;
    const waxing = elong < 180;
    let name;
    if (elong < 6 || elong > 354) name = 'New Moon';
    else if (elong < 84) name = 'Waxing Crescent';
    else if (elong < 96) name = 'First Quarter';
    else if (elong < 174) name = 'Waxing Gibbous';
    else if (elong < 186) name = 'Full Moon';
    else if (elong < 264) name = 'Waning Gibbous';
    else if (elong < 276) name = 'Last Quarter';
    else name = 'Waning Crescent';
    return { elongation: elong, illumination: illum, waxing, name };
  }

  // Next time the Sun–Moon elongation reaches `target` degrees (0 new, 180 full).
  function nextPhase(date, target) {
    let jd = julianDay(date || new Date());
    const el = (j) => norm(moonLon(j) - sunLon(j));
    let gap = norm(target - el(jd));
    if (gap < 0.5) gap += 360;
    jd += gap / 12.19;
    for (let i = 0; i < 8; i++) {
      let d = norm(target - el(jd)); if (d > 180) d -= 360;
      jd += d / 12.19;
      if (Math.abs(d) < 1e-4) break;
    }
    return new Date((jd - 2440587.5) * 86400000);
  }

  function sunSignOn(date) { return place(sunLon(julianDay(date || new Date()))).sign; }

  /**
   * The sign rising on the eastern horizon (the Ascendant) at a place and moment.
   * Sidereal time from the IAU 1982 GMST expression (Meeus ch. 12); mean obliquity of J2000.
   * Every sign rises once a day, so this changes roughly every two hours.
   */
  function risingSign(date, latDeg, lonDeg) {
    const jd = julianDay(date || new Date());
    const T = (jd - 2451545) / 36525;
    const gmst = norm(280.46061837 + 360.98564736629 * (jd - 2451545) + 0.000387933 * T * T);
    const ramc = norm(gmst + lonDeg);
    const eps = 23.4393;
    const asc = Math.atan2(cos(ramc), -(sin(ramc) * cos(eps) + Math.tan(latDeg * D2R) * sin(eps))) / D2R;
    return place(asc).sign;
  }

  root.OrbAstro = { bodies, moonPhase, nextPhase, sunSignOn, risingSign, place, lonOf, julianDay, SIGNS, RULERS, ELEMENT };
})(typeof window !== 'undefined' ? window : globalThis);
