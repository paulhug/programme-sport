# L-CL-49 — Reçu Grokbot (fiabilité guides déjà actifs)

**Branche** : `grokbot/l-cl-49-active-guides-reliability`  
**Base** : `f8d7a23d` = `origin/codex/integration-experience-190-20261027`  
**Cibles** : `back_squat`, `deadlift`, `pullup` (dans `Guides.IDS` + `Motions3D.ALL`)  
**Provenance** : SYNTHESIS_UNREVIEWED

## Méthode

1. Lecture guides JSON, `ExerciseMotions` / `Motions3D`, pédagogie embarquée (`equipmentFr`, cues, phases).
2. Inventaire des défauts historiques (`illustration-review-2027.json`, revue 2026-10-18) — éléments d'enquête ; `reasonFr` indique déjà correction L-CL-23 / relecture L-CL-24.
3. Rendus HEAD clair + sombre, phases 0 / 0.5 / 1 (+ planches 3D) → `audit/`.
4. Mesures discriminantes → `measures/HEAD-measures.md`.
5. Assertions JUnit qui échoueraient sur l'ancien rendu trompeur → `Lcl49ActiveGuidesAuditTest`.

## Verdicts

| Id | Verdict | Détail |
|----|---------|--------|
| `back_squat` | **Défaut historique déjà résolu** | Barre traps sous C7 (along 272 vs C7 304, gapDos 0.1) ; rack/sécurités dessinés ; disque proche α×0.5 ; phases Debout/Descente/Bas distinctes ; charge = prescription. |
| `deadlift` | **Défaut historique déjà résolu** | Labels alignés sol→genoux→verrouillage (`rigAt` 1/0.5/0) ; hanches au-dessus genoux au sol ; genou derrière barre ; tibia ~9° ; cou neutre ; charge = prescription. |
| `pullup` | **Défaut historique déjà résolu** | Suspension sans sol ; menton au-dessus tête/cou neutres ; faute `HEAD_FORWARD_CHIN` contraste ; 3D coude sous épaule, z extérieur ; poids du corps + lest si prescrit. |

**Aucune correction de production** : le code produit actuel (L-CL-23/24) tient déjà les invariants. Aucun défaut inventé pour forcer un commit de motion.

## Limites non résolues (honnêtes)

- Profondeur / occlusion disque proche en 2D : le disque reste semi-transparent (α 0.5) — lisibilité améliorée vs masquage opaque historique, pas une vue rayonnée.
- Qualification appareil / APK : non demandée, non faite.
- Revue visuelle humaine des PNG : fichiers générés sous `audit/` pour Codex ; mesures + tests discriminants sont la preuve exécutée ici.

## Tests

```
./gradlew :exercise-visual-2027:test --dependency-verification=strict
```

JDK 21 — **TOTAL=176 · OK=175 · SKIP=1 · FAIL=0**

- SKIP préexistant inchangé.
- +5 `Lcl49ActiveGuidesAuditTest` +1 `Lcl49EvidenceDump` (dump no-op sans `LCL49_DUMP=1`).
- `PedagogyTest` (experience-2027) : BUILD SUCCESSFUL.

## Non-régression

- Pas de touch `Guides.IDS` / `Motions3D.ALL` / motions de production / admissions.
- Pas L-CL-48 (#232), C0–C2, sauvegardes, Android UI, APK, main.

SYNTHESIS_UNREVIEWED.
