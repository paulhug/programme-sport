# Reçu L-CL-44 — Exercices dynamiques complexes

**Date (Europe/Paris) :** 2026-10-27 11:25 CET  
**Branche :** `grokbot/lcl44-dynamiques-complexes-20261027`  
**Base :** `61e9d4e4` = HEAD PR #182 (`grokbot/lcl43-biomecanique-3d-20261027`)  
**Mission :** L-CL-44 (dynamiques complexes)

## Tests Gradle (décompte exact)

Commande :

```bash
export JAVA_HOME=$HOME/tools/jdk21
./gradlew :exercise-visual-2027:test --dependency-verification=strict
```

Résultat **effectif** lu dans `exercise-visual-2027/build/test-results/test/TEST-*.xml`  :

| | |
|--|--|
| **TOTAL** | **144** |
| **OK** | **142** |
| **SKIP** | **1** |
| **FAIL** | **1** |

Échec unique : `FaultStudyTest#everyDrawableGuideErrorIsAFaultOfTheRigWithTheGuideWords` — `expected:<20> but was:<23>`. **Préexistant** (guides admis / Motions3D.ALL). Non modifié ici.

Sous-suites L-CL-44 / liées : Lcl44GuidesTest vert, Lcl37GuideMotionsTest vert (liste candidats +4), CandidateGuides3DTest vert.

## Statut par guide

| id | Statut | Changement L-CL-44 | Blocages restants |
|----|--------|--------------------|-------------------|
| `burpee` | candidate_3d | Séquence debout→mains→planche→pompe→pieds→saut ; variante **pompe+saut** explicite ; contacts phase-dépendants (c=4 planche, c=0 vol) | Admission Codex |
| `box_jump` | candidate_3d | ≠ step-up : flexion, vol (c=0), réception/stabilisation sur box (c=4) ; contacts phase-gated | Admission Codex |
| `bear_crawl` | candidate_3d | Locomotion contralaterale, c=4, progression bassin ; mirrored=HIP seulement | Admission Codex |
| `hanging_knee` | candidate_3d | Suspension + montée genoux (≠ traction) ; c=2 barre ; faute KIPPING / HALF_REP | Admission Codex |
| `sled_push` | **non livré** | Ébauche 3D rejetée à l'examen PNG (bras au-dessus, locomotion non lisible) — voir `skipped/` + NOTE | Reporté |

Pas de promotion `Guides.IDS` / `Motions3D.ALL` / `ExerciseMotions.ALL`.

## Preuves examinées (PNG)

- `apres/burpee-light.png` — phases OK ; pompe basse + saut aérien c=0  
- `apres/box_jump-light.png` — charge c=4, vol c=0, réception/stabilisation sur box c=4  
- `apres/bear_crawl-light.png` — alternance contralaterale lisible profil/face/dessus  
- `apres/hanging_knee-light.png` — départ jambes bas, montée genoux, bras tendus  
- `faults/*` — paires ok/faute distinctes  
- `skipped/sled_push-*.png` — preuve du rejet (non candidat)

## Primitives

- Réutilisation L-CL-43 : `FootSupport` / `footOnSupport` / `footContactsIfPlanted` / `handsIfPlanted` / `toesIfPlanted` / `ankleOnFlat` / `ankleFromBall` / `solveSplitPose`
- L-CL-44 : contacts apparaître/disparaître (burpee/box vol) ; phase-gate box_jump ; mirrored sélectif bear ; suspension hanging_knee

## Non-régression

- PR #182 / #178 / #173 / #163 / #162 **non écrites** (branche isolée depuis #182).
- Candidats L-CL-43 farmer / bulgarian_split / db_step_up / dead_hang inchangés.

SYNTHESIS_UNREVIEWED.
