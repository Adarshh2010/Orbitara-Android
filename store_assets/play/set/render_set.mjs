// Renders the eight Play Store frames from frame.html with one headless Chrome.
//
//   node store_assets/play/set/render_set.mjs [out dir]
//
// Default out dir: ~/Downloads/Orbitara Play Screenshots. Each frame is 2160 x 3840 (9:16,
// the largest Play accepts), 24-bit PNG without alpha. Also writes contact_sheet.png there.
// Needs Google Chrome and ImageMagick (`magick`). Node 22+ (built-in WebSocket).

import { spawn, execFileSync } from 'node:child_process';
import { mkdtempSync, mkdirSync, rmSync, writeFileSync } from 'node:fs';
import { homedir, tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const HERE = dirname(fileURLToPath(import.meta.url));
const OUT = process.argv[2] || join(homedir(), 'Downloads', 'Orbitara Play Screenshots');
const CHROME = process.env.CHROME || '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome';
const PORT = 9334;
const NAMES = ['intro', 'ask', 'voice', 'compatibility', 'mercury-retrograde', 'today', 'sound', 'birth-chart'];

mkdirSync(OUT, { recursive: true });
const profile = mkdtempSync(join(tmpdir(), 'orbitara-set-'));
const chrome = spawn(CHROME, [
  '--headless=new', '--disable-gpu', '--hide-scrollbars', '--mute-audio', '--allow-file-access-from-files',
  `--remote-debugging-port=${PORT}`, `--user-data-dir=${profile}`, '--window-size=1080,1920', 'about:blank',
], { stdio: 'ignore' });
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function pageSocket() {
  for (let i = 0; i < 50; i++) {
    try {
      const list = await (await fetch(`http://127.0.0.1:${PORT}/json/list`)).json();
      const page = list.find((t) => t.type === 'page');
      if (page) return page.webSocketDebuggerUrl;
    } catch { /* not up yet */ }
    await sleep(200);
  }
  throw new Error('Chrome did not start');
}

const ws = new WebSocket(await pageSocket());
await new Promise((r) => ws.addEventListener('open', r, { once: true }));
let nextId = 0;
const waiting = new Map();
ws.addEventListener('message', (e) => {
  const msg = JSON.parse(e.data);
  if (msg.id && waiting.has(msg.id)) {
    const { resolve, reject } = waiting.get(msg.id);
    waiting.delete(msg.id);
    msg.error ? reject(new Error(msg.error.message)) : resolve(msg.result);
  }
});
const send = (method, params = {}) => new Promise((resolve, reject) => {
  const id = ++nextId;
  waiting.set(id, { resolve, reject });
  ws.send(JSON.stringify({ id, method, params }));
});
const evaluate = (expression) => send('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true });

async function shoot(url, width, height, file) {
  await send('Emulation.setDeviceMetricsOverride', { width, height, deviceScaleFactor: 2, mobile: false });
  await send('Page.navigate', { url });
  await sleep(600);
  await evaluate('(window.ready || document.fonts.ready).then(() => new Promise(r => setTimeout(r, 500)))');
  const { data } = await send('Page.captureScreenshot', { format: 'png' });
  writeFileSync(file, Buffer.from(data, 'base64'));
  // Play: 24-bit, no alpha.
  execFileSync('magick', [file, '-background', '#0E0E11', '-alpha', 'remove', '-alpha', 'off', file]);
}

try {
  await send('Page.enable');

  // The voice sheet, as a 1080-wide phone capture at 2x, for frame 2.
  const voiceHtml = pathToFileURL(join(HERE, '..', 'voice', 'voice_screenshot.html')).href;
  await shoot(`${voiceHtml}?capture=1`, 1080, 2397, join(HERE, 'captures', 'voice.png'));
  console.log('voice capture done');

  const frames = [];
  for (let n = 1; n <= 8; n++) {
    const file = join(OUT, `${String(n).padStart(2, '0')}-${NAMES[n - 1]}.png`);
    await shoot(`${pathToFileURL(join(HERE, 'frame.html')).href}?n=${n}`, 1080, 1920, file);
    frames.push(file);
    console.log('frame', n, file);
  }

  execFileSync('magick', [
    ...frames.map((f) => ['(', f, '-resize', '360x', ')']).flat(),
    '-background', '#D8D1C4', '-splice', '18x0', '+append', '-gravity', 'east', '-splice', '18x0',
    '-gravity', 'north', '-splice', '0x18', '-gravity', 'south', '-splice', '0x18',
    join(OUT, 'contact_sheet.png'),
  ]);
  console.log('contact sheet done');
} finally {
  ws.close();
  chrome.kill();
  await sleep(300);
  rmSync(profile, { recursive: true, force: true });
}
