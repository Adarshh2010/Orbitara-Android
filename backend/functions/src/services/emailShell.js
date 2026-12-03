/**
 * The frame every Orbitara email except "Your week" is set in: the gold wordmark, an optional
 * sign plate, a title, a letter, one button and a quiet footer. Same palette, faces, dark mode
 * and phone rules as the weekly email (weeklyEmailService.js), so they read as one family.
 *
 * Tables and inline styles only, so it holds in Gmail, Apple Mail and Outlook.
 */
const ASSETS = () => (process.env.EMAIL_ASSET_URL || 'https://myorbitara.app/assets/email').replace(/\/+$/, '');

const SERIF = "Newsreader,Georgia,'Noto Serif',serif";
const DISPLAY = "'Cormorant Garamond',Cormorant,Georgia,'Noto Serif',serif";
const INK = '#1C1917';
const SOFT = '#57534E';
const GOLD = '#9A7B38';
const RULE = '#E7E5E4';
const PAPER = '#FFFFFF';

const T1 = `font-family:${DISPLAY};font-weight:500;font-size:38px;line-height:44px;color:${INK}`;
const T2 = `font-family:${DISPLAY};font-weight:500;font-size:26px;line-height:32px;color:${INK}`;
const T3 = `font-family:${SERIF};font-size:18px;line-height:28px;color:${INK}`;
const T4 = `font-family:${SERIF};font-style:italic;font-size:15px;line-height:24px;color:${SOFT}`;

const SITE = () => (process.env.PUBLIC_SITE_URL || 'https://myorbitara.app').replace(/\/+$/, '');

/**
 * The one link every email button uses: the website's page opens the app at [to], or sends the
 * reader to their own store when it is not installed (website/open/app.html).
 */
const openLink = (to) => `${SITE()}/open/app${to ? `?to=${to}` : ''}`;

/** The app icon and the official store badges, at the foot of every email. */
function storeFooter() {
  const badge = (file, width, label) => `<a href="${openLink()}" style="display:inline-block;margin:10px 6px 0;text-decoration:none"><img src="${ASSETS()}/${file}" width="${width}" height="40" alt="${label}" style="display:block;width:${width}px;height:40px;border:0"></a>`;
  return `<tr><td align="center" style="padding:44px 0 0;text-align:center">
<div class="ob-rule" style="height:1px;background:${RULE};line-height:1px;font-size:0">&nbsp;</div>
<a href="${openLink()}" style="text-decoration:none"><img src="${ASSETS()}/app-icon.png" width="56" height="56" alt="Open Orbitara" style="display:block;margin:28px auto 0;width:56px;height:56px;border:0;border-radius:13px"></a>
<div style="${T3};padding-top:12px">Orbitara on your phone</div>
<div style="padding-top:6px">${badge('badge-app-store.png', 120, 'Download on the App Store')}${badge('badge-google-play.png', 134, 'Get it on Google Play')}</div>
</td></tr>`;
}

const TROPICAL = [
  ['Capricorn', 1, 19], ['Aquarius', 2, 18], ['Pisces', 3, 20], ['Aries', 4, 19], ['Taurus', 5, 20], ['Gemini', 6, 20],
  ['Cancer', 7, 22], ['Leo', 8, 22], ['Virgo', 9, 22], ['Libra', 10, 22], ['Scorpio', 11, 21], ['Sagittarius', 12, 21],
];
const SIGN_EMOJI = { Aries: '♈', Taurus: '♉', Gemini: '♊', Cancer: '♋', Leo: '♌', Virgo: '♍', Libra: '♎', Scorpio: '♏', Sagittarius: '♐', Capricorn: '♑', Aquarius: '♒', Pisces: '♓' };
const MONTH_NAMES = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'];

/**
 * The Western (tropical) Sun sign people know themselves by, from a birth date {m, d}: the one
 * for "Something for Pisces". The sidereal sign the houses use can differ, so it is only a label.
 */
function westernSign(bd) {
  if (!bd) return null;
  const [name, , last] = TROPICAL[bd.m - 1];
  return bd.d <= last ? name : TROPICAL[bd.m % 12][0];
}

const ELEMENT = { Aries: 'fire', Leo: 'fire', Sagittarius: 'fire', Taurus: 'earth', Virgo: 'earth', Capricorn: 'earth',
  Gemini: 'air', Libra: 'air', Aquarius: 'air', Cancer: 'water', Scorpio: 'water', Pisces: 'water' };
const ELEMENT_EMOJI = { fire: '🔥', earth: '🌿', air: '🌬️', water: '🌊' };

/**
 * Every way an email can speak to one reader, most personal first: "Adarsh, ", "Pisces ♓, this
 * one is for you: ", "For the March-born: ", "Leo rising ⬆️, ", "Water signs 🌊, ". [ctx] holds
 * what is known: name, western (Sun sign), month, rising (sign name), and the week's Moon visit.
 * Senders rotate through these week by week, so the same reader is never greeted the same way
 * twice in a row and no one is greeted with something we do not know about them.
 */
function addresses({ name, western, month, rising, moonInSun } = {}) {
  const out = [];
  if (name) out.push(`${name}, `);
  if (western) out.push(`${western} ${signEmoji(western)}, this one is for you: `);
  if (month) out.push(`For the ${month}-born: `);
  if (rising) out.push(`${rising} rising ⬆️, `);
  if (western) out.push(`${ELEMENT[western][0].toUpperCase()}${ELEMENT[western].slice(1)} signs ${ELEMENT_EMOJI[ELEMENT[western]]}, `);
  return out.length ? out : [''];
}

/** The address for this week: rotates through [addresses] by week number. */
function addressFor(ctx, date = new Date()) {
  const list = addresses(ctx);
  return list[Math.floor(date.getTime() / (7 * 86400000)) % list.length];
}

function signEmoji(name) { return SIGN_EMOJI[name] || '✨'; }
function monthName(bd) { return bd ? MONTH_NAMES[bd.m - 1] : null; }

function escapeHtml(s) {
  return String(s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]);
}

/** A paragraph of the letter. Pass trusted HTML (already escaped). */
function p(html, bottom = 20) {
  return `<p style="margin:0 0 ${bottom}px;${T3}">${html}</p>`;
}

/** A small section: a rule, a title, then its content. */
function section(title, html) {
  return `<tr><td style="padding:40px 0 0">
<div class="ob-rule" style="height:1px;background:${RULE};line-height:1px;font-size:0">&nbsp;</div>
<div style="${T2};padding:24px 0 16px">${title}</div>
${html}
</td></tr>`;
}

/** A list of dated lines: { when, title, body }. */
function datedList(items) {
  return items.map((it, i) => `<div style="padding:${i ? 16 : 0}px 0 0">
<div style="${T4}">${escapeHtml(it.when)}</div>
<div style="${T3};font-weight:500">${it.emoji ? `${it.emoji}&ensp;` : ''}${escapeHtml(it.title)}</div>
${it.body ? `<div style="${T3};color:${SOFT}">${escapeHtml(it.body)}</div>` : ''}
</div>`).join('');
}

/**
 * The whole email. [plate] is a sign name ("Leo") or null; [paragraphs] and [sections] are HTML;
 * [cta] is { label, href } or null; [footer] is the small print (already escaped HTML).
 */
function render({ preheader, plate, plateCaption, title, paragraphs, sections = [], cta, signoff, footer }) {
  return `<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<meta name="color-scheme" content="light dark"><meta name="supported-color-schemes" content="light dark">
<link href="https://fonts.googleapis.com/css2?family=Cormorant+Garamond:wght@500&family=Newsreader:ital,opsz,wght@0,6..72,400;0,6..72,500;1,6..72,400&display=swap" rel="stylesheet">
<style>
  body, table, td, div, p, a { -webkit-text-size-adjust:100%; word-break:break-word; }
  @media (max-width:480px) {
    .ob-pad { padding:32px 18px 48px !important; }
    .ob-t1 { font-size:32px !important; line-height:38px !important; }
  }
  @media (prefers-color-scheme: dark) {
    body, .ob-page { background:#121212 !important; }
    .ob-page td, .ob-page div, .ob-page p, .ob-page span, .ob-page i { color:#ECE7DE !important; }
    .ob-page .ob-rule { background:#34312C !important; }
    .ob-page .ob-btn { background:#ECE7DE !important; }
    .ob-page .ob-btn a { color:#121212 !important; }
    .ob-page a { color:#ECE7DE !important; }
  }
</style>
<title>${escapeHtml(title)}</title></head>
<body class="ob-page" style="margin:0;padding:0;background:${PAPER}">
<div style="display:none;max-height:0;overflow:hidden;opacity:0">${escapeHtml(preheader)}</div>
<table role="presentation" width="100%" cellpadding="0" cellspacing="0" class="ob-page" style="background:${PAPER}"><tr><td align="center" class="ob-pad" style="padding:48px 20px 64px">
<table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="max-width:560px;text-align:left">

<tr><td align="center" style="text-align:center">
<img src="${ASSETS()}/wordmark.png" width="200" alt="ORBITARA" style="display:block;margin:0 auto;width:200px;max-width:70%;height:auto;border:0;${T2};letter-spacing:8px;color:${GOLD}">
<div class="ob-rule" style="height:1px;background:${INK};line-height:1px;font-size:0;margin-top:24px">&nbsp;</div>
${plate ? `<img src="${ASSETS()}/sign-${plate.toLowerCase()}.png" width="320" alt="${escapeHtml(plate)}, from Hevelius&rsquo;s star atlas" style="display:block;margin:36px auto 0;width:100%;max-width:320px;height:auto;border:0">
${plateCaption ? `<div style="${T4};padding-top:8px">${plateCaption}</div>` : ''}` : ''}
<div class="ob-t1" style="${T1};padding:32px 0 0">${title}</div>
</td></tr>

<tr><td style="padding:36px 0 0">${paragraphs.join('')}</td></tr>
${sections.join('')}

${cta ? `<tr><td style="padding:36px 0 0">
<table role="presentation" cellpadding="0" cellspacing="0"><tr><td class="ob-btn" style="background:${INK}">
<a href="${cta.href}" style="display:block;padding:16px 32px;font-family:${SERIF};font-size:16px;line-height:24px;color:${PAPER};text-decoration:none">${escapeHtml(cta.label)}</a>
</td></tr></table>
</td></tr>` : ''}

<tr><td style="padding:40px 0 0">${p(signoff || 'With love,', 0)}${p('<i>The Orbitara team</i>', 0)}</td></tr>

${storeFooter()}

<tr><td style="padding:32px 0 0">
<div style="${T4};font-size:13px;line-height:20px;padding-top:8px;text-align:center">${footer}</div>
</td></tr>

</table></td></tr></table></body></html>`;
}

module.exports = {
  SITE, openLink, addresses, addressFor, storeFooter, westernSign, signEmoji, monthName, render, p, section, datedList, escapeHtml, T3, T4, INK, SOFT, GOLD };
