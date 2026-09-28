// Renders each campaign HTML frame to an opaque PNG at 1440x2560.
const { chromium } = require('playwright');
const path = require('path');
const fs = require('fs');

(async () => {
  const order = JSON.parse(fs.readFileSync(path.join(__dirname, 'order.json')));
  const out = process.argv[2];
  fs.mkdirSync(out, { recursive: true });
  const browser = await chromium.launch({ args: ['--allow-file-access-from-files', '--font-render-hinting=none'] });
  const page = await browser.newPage({ viewport: { width: 1440, height: 2560 }, deviceScaleFactor: 1 });
  for (const f of order) {
    await page.goto('file://' + f);
    await page.evaluate(() => document.fonts.ready);
    await page.waitForTimeout(300);
    const name = path.basename(f, '.html') + '.png';
    await page.screenshot({ path: path.join(out, name), omitBackground: false });
    console.log(name);
  }
  await browser.close();
})();
