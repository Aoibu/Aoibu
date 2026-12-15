// يصوّر صور النشر لمسابقة التصويت من promo/vote.html
// التشغيل: npx playwright (أو أي Chromium) — node scripts/render-promo.js <رابط الموقع المحلي> <مجلد الحفظ>
// مثال: python3 -m http.server 8000  ثم  node scripts/render-promo.js http://127.0.0.1:8000/ out/
const { chromium } = require('playwright');
const path = require('path');
const fs = require('fs');

const BASE = process.argv[2] || 'http://127.0.0.1:8000/';
const OUT = process.argv[3] || 'promo/out';
const JOBS = [
  // [layout, width, height, scale, file]
  ['post', 1080, 1440, 2, 'vote-post-3x4.png'],
  ['post2', 1080, 1440, 2, 'vote-post2-3x4.png'],
  ['banner', 2257, 784, 1, 'vote-banner.png'],
  ['og', 1200, 630, 1, 'vote-og.png'],
];

(async () => {
  fs.mkdirSync(OUT, { recursive: true });
  const browser = await chromium.launch();
  for (const [layout, w, h, scale, file] of JOBS) {
    const page = await browser.newPage({ viewport: { width: w, height: h }, deviceScaleFactor: scale });
    await page.goto(new URL(`promo/vote.html?layout=${layout}`, BASE).href, { waitUntil: 'networkidle' });
    await page.waitForSelector('body[data-ready="1"]', { timeout: 30000 });
    await page.waitForTimeout(400);
    await page.screenshot({ path: path.join(OUT, file) });
    console.log('✓', file, `${w * scale}x${h * scale}`);
    await page.close();
  }
  await browser.close();
})();
