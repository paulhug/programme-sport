# Note Code / Codex — L-CL-40 (correction des 4 non qualifiées)

**Branche Grokbot :** `grokbot/lcl40-quatre-corrections-20261026` (issue de `d6ef82ac` / L-CL-38).  
**PR source L-CL-38 (#154) :** ne pas modifier.  
**Issue :** #158.

Ne pas merger vers `main` / ux-refonte / Claude·Codex·Code·Grok sans cherry-pick sélectif.

## Périmètre

Uniquement les 4 postures à lecture incertaine de L-CL-38 :
`hip90`, `thoracic`, `turkish_getup`, `db_fly`.

Les 9 postures Codex #155 (`arnold_press` … `woodchop`) : **inchangées**.  
Guides admis / L-CL-37 3D / machines : **non touchés**.  
Pas de promotion Guides.IDS / CHAINED_ADMISSIONS / verrous officiels de convergence au-delà de la mise à jour des **signatures** des 4 ids dans `authored-render-lock-lcl38.json` (le lot reste 13 ; Codex admet).

## Corrections

| id | Défaut L-CL-38 | Correction L-CL-40 | Statut proposé |
|---|---|---|---|
| `hip90` | Bras/tronc libres → geste de bras ; bascule hanches peu lisible | yaw 12° ; épaules verrouillées ; hipHorizontal/hipRotation seuls changent ; fantômes centre puis opposé | **Prêt revue Codex** |
| `thoracic` | Vue top seule → silhouette « assise » | Image 0 **flanc** (décubitus, genoux empilés) puis image 1 **top** (ouverture thorax + bras) | **Prêt revue Codex** (top ouvert : ambiguïté résiduelle possible) |
| `turkish_getup` | Étape 0 top lisible comme debout ; transitions sautées | 5 étapes : **flanc** couché → avant-bras → main → genou → debout ; haltère signalée (≠ KB) | **Prêt revue Codex** (5 < 6 étapes catalogue : glissement jambe non dessiné) |
| `db_fly` | Top seule + écart banc | Image 0 **flanc** (banc/profondeur) puis top ouvert/fermé + fantômes | **Prêt revue Codex** |

## Preuves

`docs/evidence/grokbot/croquis-20261025/L-CL-40/` :
- `rendus/` + `rendus-themes/` (clair/sombre)
- `avant/` (copie L-CL-38)
- `comparisons/*-avant-apres.png` + `hip90-refus/` (essais refusés)

## Tests

- `Lcl40ReceptionTest` (contacts, vues, matériel, lock SVG thèmes)
- `Lcl38ReceptionTest` pointe les 4 corrigées vers L-CL-40 thèmes
- `authored-render-lock-lcl40.json` + signatures des 4 mises à jour dans `authored-render-lock-lcl38.json`

## Relais Code (si besoin)

Aucun scénario minimal bloquant nouveau : les 4 passent à 0 écart moteur.  
Limites rappelées (contrat) : kettlebell overhead absente → haltère TGU ; vue de dessus parfois ambiguë (thoracic open).

SYNTHESIS_UNREVIEWED.
