#!/usr/bin/env node
// Rendu d'essai d'un style avec MapLibre GL JS (même spécification de style que MapLibre Native) dans
// le Chromium préinstallé (WebGL logiciel). Le réseau est COUPÉ : seules les ressources locales du
// laboratoire se chargent ; les tuiles distantes échouent et restent absentes, ce qui est attendu.
// Ce rendu prouve la lisibilité du style et des données, PAS la performance d'un Galaxy.
//   node tools/v2/maplibre-lab/render.mjs style.json camera.json sortie.png [largeur] [hauteur]
import path from 'node:path';
import { readFileSync, statSync } from 'node:fs';
import http from 'node:http';
import { createRequire } from 'node:module';
const require = createRequire(import.meta.url);
let chromium;
try { ({ chromium } = require('playwright')); } catch { ({ chromium } = require(path.join(process.env.NODE_GLOBAL || '/opt/node22/lib/node_modules', 'playwright'))); }

const [styleFile, cameraFile, out, w = '540', h = '675'] = process.argv.slice(2);
const style = JSON.parse(readFileSync(styleFile, 'utf8'));
// Les tuiles distantes sont injoignables depuis ce laboratoire : on les retire du rendu d'essai (et on le
// dit) pour juger le dessin des couches vectorielles du projet. Le style validé reste, lui, complet.
const rasters = Object.entries(style.sources).filter(([, s]) => s.type === 'raster').map(([id]) => id);
rasters.forEach(id => delete style.sources[id]);
style.layers = style.layers.filter(l => !rasters.includes(l.source));
const camera = JSON.parse(readFileSync(cameraFile, 'utf8'));
// Les modules ES ne se chargent pas depuis file:// : petit serveur local, lecture seule, limité au laboratoire.
const root = path.dirname(new URL(import.meta.url).pathname);
const types = { '.html': 'text/html', '.mjs': 'text/javascript', '.js': 'text/javascript', '.css': 'text/css', '.map': 'application/json' };
const server = http.createServer((req, res) => {
  const file = path.normalize(path.join(root, decodeURIComponent(new URL(req.url, 'http://x').pathname)));
  if (!file.startsWith(root)) { res.writeHead(403); return res.end(); }
  try { statSync(file); res.writeHead(200, { 'content-type': types[path.extname(file)] || 'application/octet-stream' }); res.end(readFileSync(file)); }
  catch { res.writeHead(404); res.end(); }
});
await new Promise(r => server.listen(0, '127.0.0.1', r));
const origin = `http://127.0.0.1:${server.address().port}`;
const browser = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader'] });
const page = await browser.newPage({ viewport: { width: +w, height: +h }, deviceScaleFactor: 2 });
const blocked = []; const consoleLines = [];
page.on('console', m => consoleLines.push(m.type() + ': ' + m.text())); page.on('pageerror', e => consoleLines.push('pageerror: ' + e.message));
await page.route('**/*', r => { const u = r.request().url(); if (u.startsWith(origin) || u.startsWith('blob:') || u.startsWith('data:')) return r.continue(); blocked.push(u); return r.abort(); });
await page.addInitScript(([s, c]) => { window.__style = s; window.__camera = c; }, [style, camera]);
await page.goto(origin + '/render.html');
// « idle » n'arrive jamais si des tuiles distantes sont refusées et réessayées : on accepte aussi
// « load » suivi d'un court délai de rendu, et on rapporte ce qui a été obtenu.
const ok = await page.waitForFunction(() => window.__ready === true || (window.__loadMs !== undefined && performance.now() - window.__loadMs > 2500), null, { timeout: 90000 }).then(() => true, () => false);
if (!ok) { console.log(JSON.stringify(consoleLines.slice(0, 12))); console.log(JSON.stringify(await page.evaluate(() => ({ errors: window.__errors, load: window.__loadMs, webgl: !!document.createElement('canvas').getContext('webgl2') })))); }
const info = await page.evaluate(() => ({ load: window.__loadMs, idle: window.__idleMs, errors: window.__errors }));
await page.screenshot({ path: out });
await browser.close(); server.close();
console.log(JSON.stringify({ style: path.basename(styleFile), loadMs: Math.round(info.load), idleMs: info.idle === undefined ? null : Math.round(info.idle), idleReached: info.idle !== undefined, renderErrors: info.errors.filter(e => !/Failed to fetch|NetworkError|ERR_FAILED|AJAXError/i.test(e)), blockedRemoteRequests: blocked.length, rasterSourcesOmitted: rasters }));
