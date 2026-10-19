#!/usr/bin/env node
// Rend en PNG tous les SVG d'un dossier (récursivement), dans une seule session du Chromium préinstallé.
// Aucune requête réseau : seuls les fichiers locaux sont chargés.
//   node tools/v2/render_svgs.js <dossier> [largeur] [hauteur]
const fs = require('fs');
const path = require('path');
let chromium;
try { ({ chromium } = require('playwright')); }
catch (e) { ({ chromium } = require(path.join(process.env.NODE_GLOBAL || '/opt/node22/lib/node_modules', 'playwright'))); }

function walk(dir, out = []) {
  for (const f of fs.readdirSync(dir)) {
    const p = path.join(dir, f);
    if (fs.statSync(p).isDirectory()) walk(p, out); else if (p.endsWith('.svg')) out.push(p);
  }
  return out;
}

(async () => {
  const [root] = process.argv.slice(2);
  if (!root) { console.error('usage: render_svgs.js <dossier>'); process.exit(2); }
  const files = walk(path.resolve(root));
  const browser = await chromium.launch();
  const page = await browser.newPage({ deviceScaleFactor: 1 });
  await page.route('**/*', r => r.request().url().startsWith('file:') ? r.continue() : r.abort());
  for (const f of files) {
    const svg = fs.readFileSync(f, 'utf8');
    const w = parseInt((svg.match(/width="(\d+)"/) || [0, 640])[1], 10);
    const h = parseInt((svg.match(/height="(\d+)"/) || [0, 480])[1], 10);
    await page.setViewportSize({ width: w, height: h });
    await page.goto('file://' + f);
    await page.screenshot({ path: f.replace(/\.svg$/, '.png') });
  }
  await browser.close();
  console.log(`${files.length} PNG`);
})().catch(e => { console.error(e); process.exit(1); });
