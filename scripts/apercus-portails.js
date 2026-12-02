// Vignettes des modèles de portail (assets de l'application).
// 1. PORTAL_DUMP=/tmp/portails gradle :core:test --tests '*PortalCatalogTest*'   (pages d'exemple)
// 2. node scripts/apercus-portails.js /tmp/portails /tmp/vignettes                (captures PNG)
// 3. python3 scripts/apercus-portails.py /tmp/vignettes app/src/main/assets/portails (WebP)
const { chromium } = require('playwright');
const fs = require('fs');
const path = require('path');
const [dir, out] = process.argv.slice(2);
(async () => {
  fs.mkdirSync(out, { recursive: true });
  const b = await chromium.launch();
  const ctx = await b.newContext({ viewport: { width: 390, height: 740 }, deviceScaleFactor: 1.25, locale: 'fr-FR' });
  const p = await ctx.newPage();
  for (const f of fs.readdirSync(dir).filter(x => x.endsWith('--login.html')).sort()) {
    await p.goto('file://' + path.join(dir, f));
    await p.waitForTimeout(1200);
    await p.screenshot({ path: path.join(out, f.replace('--login.html', '.png')) });
  }
  await b.close();
})();
