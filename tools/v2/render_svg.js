#!/usr/bin/env node
// Rend un ou plusieurs fichiers SVG/HTML en PNG avec le Chromium préinstallé (Playwright global).
// Outil de vérification visuelle des sous-systèmes V2 : il ne fait aucune requête réseau
// (le contenu est chargé depuis le disque, les requêtes externes sont bloquées).
//   node tools/v2/render_svg.js entree.svg sortie.png [largeur] [hauteur]
const path = require('path');
let chromium;
try { ({ chromium } = require('playwright')); }
catch (e) { ({ chromium } = require(path.join(process.env.NODE_GLOBAL || '/opt/node22/lib/node_modules', 'playwright'))); }

(async () => {
  const [input, output, w, h] = process.argv.slice(2);
  if (!input || !output) { console.error('usage: render_svg.js in.svg out.png [w] [h]'); process.exit(2); }
  const width = parseInt(w || '800', 10), height = parseInt(h || '1000', 10);
  const browser = await chromium.launch();
  const page = await browser.newPage({ viewport: { width, height }, deviceScaleFactor: 1 });
  await page.route('**/*', r => r.request().url().startsWith('file:') ? r.continue() : r.abort());
  await page.goto('file://' + path.resolve(input));
  await page.screenshot({ path: output, fullPage: false });
  await browser.close();
})().catch(e => { console.error(e); process.exit(1); });
