# Note Code / Codex — L-CL-42 (quatre guides opérationnels)

**Branche Grokbot :** `grokbot/lcl42-quatre-guides-20261027` (issue de `c04e908c` / PR #173).  
**Ne pas** modifier les branches de PR #173, #163, #162, #154.  
**Issue :** #174.

Ne pas merger vers `main` / ux-refonte / Claude·Codex·Code·Grok sans cherry-pick sélectif.

## Périmètre

Guides pédagogiques exploitables pour :
`dead_hang`, `farmer`, `bulgarian_split`, `db_step_up`.

Fondation : `poses2027/{id}.json` déjà présents.  
Pas de promotion `Guides.IDS` / `ExerciseMotions.ALL` / `Motions3D.ALL`.

## Changements

| Chemin | Rôle |
|--------|------|
| `guides/{dead_hang,farmer,bulgarian_split,db_step_up}.json` | Setup / cues / phases / errors + `check` (≥3) + fautes dessinables distinctes |
| `Lcl42GuideMotions.kt` | `DeadHang`, `Farmer`, `BulgarianSplit`, `DbStepUp` (2D) |
| `rig3d/Lcl42Motions3D.kt` | `DeadHang3D`, `Farmer3D` (tenue debout), `BulgarianSplit3D`/`DbStepUp3D` (études) |
| `ExerciseMotions.kt` | `CANDIDATES` += DeadHang, Farmer ; `LCL42_2D` = BulgarianSplit, DbStepUp |
| `rig3d/Motions3D.kt` | `CANDIDATES` += DeadHang3D, Farmer3D ; `LCL42_STUDIES` = BulgarianSplit3D, DbStepUp3D |
| `GuideThumbnails.kt` | `CANDIDATE_CHOICES` pour les 4 |
| `Lcl42GuidesTest.kt` (+ probe / sheets / faults / apres3D) | Audit checks + fautes + hors IDS |
| `Lcl37GuideMotionsTest.kt` | IDs candidats étendus (`dead_hang`, `farmer`) |
| `docs/evidence/grokbot/L-CL-42/` | Clair/sombre, fautes, avant authored, après 2D/3D, comparisons |

## Tableau statut (individuel)

| id | Statut | 2D | 3D | Notes |
|----|--------|----|----|-------|
| `dead_hang` | candidate_3d | oui | CANDIDATES (invariants OK) | BW ; épaules actives ; hors ALL/IDS |
| `farmer` | candidate_3d | oui (pas illustratif, **pas une marche**) | CANDIDATES — **standing hold only** | kg/main prescrits ; marche continue = primitive manquante (ne pas simuler) |
| `bulgarian_split` | candidate_2d | oui | LCL42_STUDIES / blocked_by_engine | Appui arrière élevé + contacts banc absents du moteur |
| `db_step_up` | candidate_2d | oui | LCL42_STUDIES / blocked_by_engine | Contacts box + limites cheville–genou ; charge kg/main si prescrite |

Aucun `admission_ready`.

## Primitives manquantes (honnêtes)

1. **Marche farmer** : cycle de pas avec contacts sol alternés fidèles — non représenté ; 3D = posture de port debout.  
2. **Box / banc élevés** (step-up, bulgare) : contacts et géométrie d'appui arrière non inventés ; 3D reste étude.  
3. Admission publique : déplacer vers `ALL` + `Guides.IDS` + `CHOICES` — **pas** fait ici.

## Ordre cherry-pick Codex

1. Guides JSON (4) + `Lcl42GuideMotions` / `Lcl42Motions3D`  
2. Enregistrements `ExerciseMotions` / `Motions3D` / `GuideThumbnails` (CANDIDATES / LCL42_*)  
3. Tests `Lcl42GuidesTest` + ajustement Lcl37  
4. Preuves `docs/evidence/grokbot/L-CL-42/`  
5. **Admission** après revue démos — pas ici  

## Tests

```bash
export JAVA_HOME=$HOME/tools/jdk21 SPORT_TEST_JAVA_HOME=$HOME/tools/jdk21 ANDROID_HOME=$HOME/android-sdk
./gradlew :exercise-visual-2027:test --dependency-verification=strict
```

Exécuté 2026-10-27 (Europe/Paris) : Lcl42 6/6, Lcl37 9/9, CandidateGuides3D 8/8 ; suite module 129 OK + 1 skip + 1 échec préexistant FaultStudyTest (hors périmètre).

SYNTHESIS_UNREVIEWED.
