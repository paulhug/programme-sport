# L-CL-46 — Reçu Grokbot (finition & réception candidats)

**Branche** : `grokbot/lcl46-finition-reception-20261027`  
**Base** : `f9532df4` = HEAD [#197](https://github.com/paulhug/programme-sport/pull/197) (L-CL-45)  
**Mission** : qualifier le catalogue candidat L-CL-40→45 ; corriger uniquement les défauts démontrables ; préparer la réception Codex.  
**Provenance** : SYNTHESIS_UNREVIEWED — **aucune** admission registres.

## Tests (XML exact)

`./gradlew :exercise-visual-2027:test --dependency-verification=strict` (JDK21)

**TOTAL=156 · OK=154 · SKIP=1 · FAIL=1**

- FAIL historique inchangé : `FaultStudyTest.everyDrawableGuideErrorIsAFaultOfTheRigWithTheGuideWords` (`expected:20 was:23`) — voir `FAULTSTUDY.md`
- SKIP inchangé (préexistant)
- +4 tests L-CL-46 (`Lcl46GuidesTest` ×3 + `Lcl46EvidenceDump` ×1)

## Inventaire (propositions)

| Catégorie | N |
|-----------|--:|
| A prêt pour revue d'admission | **11** |
| B correction nécessaire | **0** (burpee corrigé) |
| C différer / réserve | **7** |

Détail : `INVENTAIRE.md`. Pack Codex : `pack/TABLEAU-RECEPTION.md`. FaultStudy : `FAULTSTUDY.md`.

## Corrections effectuées

1. **burpee** — `solve()` : phase `0.75` = pieds ramenés (aligné `ph-in` du JSON) ; avant = encore planche sur planche 0.75.  
2. **burpee** — `Burpee3D` : `tuckedFeet` uniquement si `base.tucked` (plus de confusion accroupi/planche).  
3. **squatHands** — léger ajustement géométrie (compromis cheville).  
4. Docs inventaire + pack réception + diagnostic FaultStudy (attente périmée 20→23).

## Non retouché (PNG satisfaisants)

farmer, bulgarian_split, db_step_up, box_jump, bear_crawl, hanging_knee, sled_push, sled_pull, leg_press, lat_pulldown, dead_hang (réserve documentée).

## Preuves examinées

- `avant/burpee-light-lcl44.png` — 0.75 encore planche  
- `apres/burpee-light.png` — 0.75 pieds ramenés (c=2), 1.0 vol c=0  
- `rendus-themes/burpee-light/phase-0.75.png` — accroupi mains au sol  
- `apres/{farmer,bulgarian_split,db_step_up,box_jump,bear_crawl,hanging_knee,sled_push,sled_pull,leg_press,lat_pulldown,dead_hang}-light.png` — re-générés pour revue, sans changement code hors burpee  

## FaultStudyTest

`expected:20 was:23` — **attente périmée** (bar_row + bar_rdl sagittales depuis admission L-CL-37). Non greenwashé. Voir `FAULTSTUDY.md`.

## Non-régression

- [#197](https://github.com/paulhug/programme-sport/pull/197) et antérieurs intacts (branche isolée).  
- Pas de touch `Guides.IDS` / `Motions3D.ALL` / `ExerciseMotions.ALL`.

SYNTHESIS_UNREVIEWED.
