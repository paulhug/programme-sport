# Note Code / Codex — branchement L-CL-36

**Ressources Grokbot** sur `grokbot/croquis-20261025` (après merge du moteur `claude/assistant-figures-20261025` @ `1b3df148`).
**Moteur lot B** : commit `77db4312` (vues face/dos/flanc, tronc courbé) — déjà sur la branche Code ; Grokbot ne le modifie pas.

Fichier d'admission : `exercise-visual-2027/src/main/resources/illustration-admissions-lcl36.json`
(empreinte chaînée à lcl34 : `de3136146cbbb25775af91907de54b7d6980cfe165a26ae19154cb469897a7cf`).

## Nouveaux exercices illustrés (9)

`arm_circle`, `reverse_fly`, `side_plank`, `cat_cow`, `cable_crunch`, `lateral_raise`, `cossack`, `lateral_lunge`, `wall_slide`

## LEGACY remplacés (4)

`lateral_raise`, `cossack`, `lateral_lunge`, `wall_slide`

## Restants sans figure fidèle (13)

Voir `RECU-LCL36.md` et `illustration-declarations-2027.json` : `hip90`, `arnold_press`, `cable_fly`, `cable_lateral`, `pec_deck`, `reverse_pec_deck`, `hip_abduction`, `hip_adduction`, `db_fly`, `pallof`, `woodchop`, `thoracic`, `turkish_getup`.

## À brancher (hors périmètre Grokbot — ne pas coder ici)

1. **IllustrationReview2027.kt — CHAINED_ADMISSIONS**

```kotlin
"illustration-admissions-lcl34.json" to 2,   // si pas déjà fait
"illustration-admissions-lcl36.json" to 9,
```

2. Gardes ids hors snapshot / coverage : mêmes points que `NOTE-CODE-LCL34.md` (étendre aux 9 ids L-CL-36 + 2 L-CL-34).

3. **Guides.IDS / GuideThumbnails** : toujours ouverts (`NOTE-CODE-LCL35.md`) — 10 guides L-CL-35.

4. Matériel face (si produit le décide) : haltères, câbles, banc, machines — pour débloquer arnold_press, cable_*, pec_deck, hip_abd/add, db_fly, pallof.

5. Vue de dessus / vues par étape : thoracic, turkish_getup, woodchop ; placement assis multi-appuis pour hip90.

## Extension moteur utile (sans second moteur)

- `AuthoredPose2027.change()` : ajouter `shoulderAbduction`, `hipAbduction`, `shoulderRotation`, `hipRotation`, `trunkSide` pour que le test « deux images différentes » voie les gestes face sans delta elbow artificiel.
- Matériel face / vue dessus : voir refusés ci-dessus.

## Tests

```bash
export JAVA_HOME=$HOME/tools/jdk21 SPORT_TEST_JAVA_HOME=$HOME/tools/jdk21
ONLY=exercise-visual-2027 tools/v2/harness.sh test
# ou :
./gradlew :exercise-visual-2027:test --dependency-verification=strict
```

- Résultat Grokbot (avant branchement) : **OK (86 tests)** harness V2 JDK21.

Avant branchement : verrous lcl34/lcl36 vérifiés à part ; ids hors `effectiveEntries` (mode pending, comme L-CL-34).
