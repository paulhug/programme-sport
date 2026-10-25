# Reçu Grokbot — LOT 1 (L-CL-34) — croquis profil

- **Branche :** `grokbot/croquis-20261025` (base `cac04f188ecbc147ce056854a79a90d9773a9875`)
- **Date :** 2026-10-25 (Europe/Paris)
- **Agent :** Grokbot (Oki)
- **Périmètre :** ressources `exercise-visual-2027` + tests `src/test` + `docs/evidence/grokbot/` uniquement. Aucun Kotlin moteur, pas d'APK, pas de secret.

## Admis (postures rédigées + verrou de rendu)

| id | Rendu | Notes |
|----|-------|-------|
| `combat_shadow` | [rendus](L-CL-34/rendus/combat_shadow/) · [clair/sombre](L-CL-34/rendus-themes/combat_shadow/) | Garde → direct bras proche, sans contact. Checks outil OK. |
| `swim_freestyle` | [rendus](L-CL-34/rendus/swim_freestyle/) · [clair/sombre](L-CL-34/rendus-themes/swim_freestyle/) | Crawl de profil en suspension (pas d'eau). Respiration latérale non illustrée. Checks outil OK. |

- Admission : `exercise-visual-2027/src/main/resources/illustration-admissions-lcl34.json`
- Chaîne SHA-256 ← lcl33 : `3ba9f830890f6b73f83c99d12ec16de10e21f4595f422da91aa32ae7e2863f75`
- Verrou : `exercise-visual-2027/src/test/resources/authored-render-lock-lcl34.json` (2 postures, 8 images, thème clair)
- `unillustrated-exercises-2027.json` : entrées retirées (entries vide)

## Refusés (essai réel avec rendu joint)

| id | Rendu d'essai | Cause |
|----|---------------|-------|
| `side_plank` | [essais/rendus/side_plank](L-CL-34/essais/rendus/side_plank/) | Le corps reste face au spectateur (planche frontale penchée), pas un flanc empilé. CONTACT_GAP avant-bras, PENETRATION. Trompeur. |
| `cable_crunch` | [essais/rendus/cable_crunch](L-CL-34/essais/rendus/cable_crunch/) | Tronc mono-angle → flexion de hanche, pas enroulement de colonne. Contredit la consigne catalogue. CONTACT_GAP genoux. Trompeur. |

Les specs d'essai restent sous `L-CL-34/essais/` (pas dans `poses2027/`). Les déclarations NONE de `illustration-declarations-2027.json` sont inchangées pour ces deux.

## Relecture des 174 postures existantes (sans modification)

Examinées : 174 historiques + 2 nouvelles = 176 fichiers `poses2027/*.json`.

Signalements (aucune posture modifiée) :

1. **Famille inversée (attendu)** — `handstand`, `handstand_walk`, `hspu`, `pike_pushup`, `wall_walk`, `ghd_hip_extension` : tronc > 120° cohérent avec un corps renversé / extension extrême. Pas jugé faux sur le seul critère d'angle.
2. **`sumo_high_pull` frame 2** — `near.elbow = -118` avec `forearmOut` / `upperArmOut` : encodage atypique de la phase haute. À confirmer sur le rendu admis historique ; **non modifié**. Suspicion d'encodage, pas une preuve visuelle rejouée ici.

Aucune autre posture n'a été marquée fausse. Ce n'est **pas** une validation biomécanique professionnelle.

## Branchement Code requis (hors périmètre Grokbot)

Voir [NOTE-CODE-LCL34.md](NOTE-CODE-LCL34.md) :

1. `CHAINED_ADMISSIONS += "illustration-admissions-lcl34.json" to 2`
2. Autoriser l'admission d'ids absents du snapshot historique (ajouts catalogue)
3. Adapter `IllustrationCoverage2027.issues()` pour les AUTHORED hors snapshot

Sans cela, `effectiveEntries` n'inclut pas encore les deux ids ; les tests `src/test` passent en mode « pending L-CL-34 ».

## Tests réellement exécutés

```text
export JAVA_HOME=$HOME/tools/jdk21
ONLY=exercise-visual-2027 tools/v2/harness.sh test
```

- AuthoredPreviews : combat_shadow / swim_freestyle — 0 écart, checks OK
- AuthoredThemePreviews : LIGHT + DARK pour les deux admis
- Essais side_plank / cable_crunch : écarts bloquants → refus
- AuthoredRenderLock2027 : verrou lcl34 régénéré (8 images)
- Suite harness `exercise-visual-2027` : **OK (75 tests)** — `L-CL-34/harness-test-ok.txt`
- Aperçus trackés : `docs/contracts/previews/exercise-lcl34-*.png` (clair/sombre + refus)

Commande Gradle pour Codex après branchement Code :

```bash
./gradlew :exercise-visual-2027:test --dependency-verification=strict
```

## Fichiers touchés (lot 1)

- `poses2027/combat_shadow.json`, `poses2027/swim_freestyle.json`
- `illustration-admissions-lcl34.json`
- `unillustrated-exercises-2027.json` (vidé)
- `src/test/resources/authored-render-lock-lcl34.json`
- `src/test/kotlin/.../AuthoredRenderLock2027Test.kt`, `IllustrationCoverage2027Test.kt`, `IllustrationRegister2027Test.kt`, `AuthoredThemePreviews.kt`
- `docs/evidence/grokbot/croquis-20261025/**`

## Non faits

- LOT 2 (guides) et LOT 3 (vues face/dos) : suivants
- Galaxy physique : non testé
- Branchement moteur CHAINED_ADMISSIONS : à Code
