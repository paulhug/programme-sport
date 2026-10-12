#!/usr/bin/env node
// Valide des styles MapLibre avec le validateur OFFICIEL (@maplibre/maplibre-gl-style-spec, version
// épinglée dans package.json). Sortie : une ligne par fichier, puis chaque erreur. Code 1 si une erreur.
//   node tools/v2/maplibre-lab/validate_style.mjs style1.json [style2.json …]
import { readFileSync } from 'node:fs';
import { validateStyleMin } from '@maplibre/maplibre-gl-style-spec';

let failed = 0;
for (const file of process.argv.slice(2)) {
  const style = JSON.parse(readFileSync(file, 'utf8'));
  const errors = validateStyleMin(style);
  console.log(`${errors.length === 0 ? 'VALIDE ' : 'INVALIDE'}  ${file}  (${style.layers?.length ?? 0} couches, ${Object.keys(style.sources ?? {}).length} sources)`);
  for (const e of errors) console.log(`    - ${e.message}`);
  if (errors.length) failed++;
}
process.exit(failed ? 1 : 0);
