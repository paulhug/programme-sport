# Reçu L-CL-43 — Mouvement et biomécanique 3D

**Date (Europe/Paris) :** 2026-10-27 03:43 CET  
**Branche :** `grokbot/lcl43-biomecanique-3d-20261027`  
**Base :** `2d1fe01a` = HEAD PR #178 (`grokbot/lcl42-quatre-guides-20261027`)  
**Issue :** #174 / mission L-CL-43 (biomécanique)

## Tests Gradle (décompte exact)

Commande :

```bash
export JAVA_HOME=$HOME/tools/jdk21 SPORT_TEST_JAVA_HOME=$HOME/tools/jdk21
./gradlew :exercise-visual-2027:test --dependency-verification=strict
```

Résultat **effectif** lu dans `exercise-visual-2027/build/test-results/test/TEST-*.xml` :

| | |
|--|--|
| **TOTAL** | **135** |
| **OK** | **133** |
| **SKIP** | **1** |
| **FAIL** | **1** |

Échec unique : `FaultStudyTest#everyDrawableGuideErrorIsAFaultOfTheRigWithTheGuideWords` — compte des fautes **guides admis** (`Motions3D.ALL`) `expected 20 was 23`. **Préexistant** (hors candidats L-CL-42/43 ; ne touche pas `CANDIDATES`). Non modifié ici.

Sous-suites L-CL-43 / liées : Lcl43GuidesTest 4/4, Lcl42GuidesTest 5/5, Lcl37GuideMotionsTest 9/9, CandidateGuides3DTest 8/8, Lcl41MachineGuidesTest 3/3.

## Statut par guide

| id | Statut | Changement L-CL-43 | Blocages restants |
|----|--------|--------------------|-------------------|
| `dead_hang` | candidate_3d | Inchangé (déjà OK) | Admission Codex |
| `farmer` | candidate_3d | **Marche réelle** (alternance appuis, transfert bassin, heel-rise trail, charges liées) | Cycle bouclé (phase 1 ≡ 0) ; admission Codex |
| `bulgarian_split` | candidate_3d | **3D fidèle** : pied avant au sol, dorsum arrière sur banc, genou arrière plié, multi-vues | Admission Codex |
| `db_step_up` | candidate_3d | **Step-up réel** : drive sur box, trail sol→swing→box, montée bassin, haltères tenus | Admission Codex |

`LCL42_STUDIES` / `LCL42_2D` = vides. Pas de promotion `Guides.IDS` / `ALL`.

## Preuves

- `apres/` — planches 3D 5 phases × 4 vues, clair/sombre  
- `avant/` — baseline L-CL-42 (farmer/dead_hang statues / absents bulgare·step 3D)  
- `faults/` — correct vs faute clair/sombre  
- `rendus-themes/` — strips 2D phases  
- `comparisons/` — avant/après quand baseline présente  

Images examinées (PNG) : marche farmer lisible en profil/face ; bulgare contact banc + descente ; step-up transfert sur box.

## Non-régression

- 7 guides admis : non modifiés (empreintes / ALL)  
- 6 candidats Claude Code (#162) : toujours dans CANDIDATES, CandidateGuides3DTest vert  
- 2 machines L-CL-41 : Lcl41MachineGuidesTest 3/3  

PR #178 / #173 / #163 / #162 **non écrites**.

SYNTHESIS_UNREVIEWED.
