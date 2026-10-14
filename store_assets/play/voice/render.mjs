// Renders the voice store art from voice_screenshot.html with one headless Chrome:
//   orbitara_voice_play_2160x3840.png  the Play Store screenshot (still, 2x)
//   orbitara_voice_loop_1080x1920.mp4  a 7 s seamless loop (captured at 2x, downscaled)
//
//   node store_assets/play/voice/render.mjs            both
//   node store_assets/play/voice/render.mjs --still    the PNG only
//
// Needs Google Chrome and ffmpeg (libx264). Node 22+ (built-in WebSocket).

import { spawn, execFileSync } from 'node:child_process';
import { mkdtempSync, mkdirSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const HERE = dirname(fileURLToPath(import.meta.url));
const PAGE = pathToFileURL(join(HERE, 'voice_screenshot.html')).href;
const CHROME = process.env.CHROME || '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome';
const PORT = 9333;
const FPS = 30;
const LOOP_S = 7;
const stillOnly = process.argv.includes('--still');

const profile = mkdtempSync(join(tmpdir(), 'orbitara-render-'));
const chrome = spawn(CHROME, [
  '--headless=new', '--disable-gpu', '--hide-scrollbars', '--mute-audio',
  `--remote-debugging-port=${PORT}`, `--user-data-dir=${profile}`,
  '--window-size=1080,1920', '--force-device-scale-factor=2', 'about:blank',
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
const shot = async (file) => {
  const { data } = await send('Page.captureScreenshot', { format: 'png', captureBeyondViewport: false });
  writeFileSync(file, Buffer.from(data, 'base64'));
};

try {
  await send('Page.enable');
  await send('Emulation.setDeviceMetricsOverride', { width: 1080, height: 1920, deviceScaleFactor: 2, mobile: false });
  await send('Page.navigate', { url: PAGE });
  await sleep(800);
  await evaluate('document.fonts.ready.then(() => new Promise(r => setTimeout(r, 400)))');
  const fonts = await evaluate("[...document.fonts].filter(f => f.status === 'loaded').map(f => f.family + ' ' + f.style + ' ' + f.weight).join(', ')");
  console.log('fonts:', fonts.result.value);

  // The still: the page with no ?t renders the Play frame.
  const still = join(HERE, 'orbitara_voice_play_2160x3840.png');
  await shot(still);
  // Play wants a 24-bit image with no alpha.
  execFileSync('magick', [still, '-background', '#07070B', '-alpha', 'remove', '-alpha', 'off', still]);
  console.log('still:', still);

  if (!stillOnly) {
    const frames = join(profile, 'frames');
    mkdirSync(frames);
    const total = FPS * LOOP_S;
    for (let f = 0; f < total; f++) {
      const t = f / FPS;
      await evaluate(`new Promise(r => { frame(${t}); requestAnimationFrame(() => requestAnimationFrame(() => r(true))); })`);
      await shot(join(frames, `${String(f).padStart(4, '0')}.png`));
      if (f % 30 === 0) console.log(`frame ${f}/${total}`);
    }
    const out = join(HERE, 'orbitara_voice_loop_1080x1920.mp4');
    execFileSync('ffmpeg', [
      '-y', '-loglevel', 'error', '-framerate', String(FPS), '-i', join(frames, '%04d.png'),
      '-vf', 'scale=1080:1920:flags=lanczos,format=yuv420p',
      '-c:v', 'libx264', '-preset', 'slow', '-crf', '12', '-tune', 'animation',
      '-movflags', '+faststart', out,
    ]);
    console.log('video:', out);
  }
} finally {
  ws.close();
  chrome.kill();
  await sleep(300);
  rmSync(profile, { recursive: true, force: true });
}
