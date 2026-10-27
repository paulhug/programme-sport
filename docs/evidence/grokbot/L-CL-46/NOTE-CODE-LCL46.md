# Note code — L-CL-46 finition / réception

**Branche** : `grokbot/lcl46-finition-reception-20261027`  
**Base** : `f9532df4` (#197 L-CL-45)  
**SYNTHESIS_UNREVIEWED** — aucune promotion `Guides.IDS` / `Motions3D.ALL` / `ExerciseMotions.ALL`.

## Corrections effectuées

1. **`Burpee.solve()`** (`Lcl44GuideMotions.kt`) — timeline alignée sur `guides/burpee.json` :
   - `0.75` = pieds ramenés (`squatHands`), plus la planche.
2. **`Burpee.squatHands()`** — géométrie un peu plus basse / pied avancé (compromis cheville ≤ 45°).
3. **`Burpee3D.frameFrom()`** (`Lcl44Motions3D.kt`) — `tuckedFeet` seulement si `base.tucked` (planche/pompe) ;
   l'accroupi mains au sol utilise `standingFeet` + contacts pied (plus de forçage planche).
4. **Tests** `Lcl46GuidesTest` — inventaire 18 candidats hors IDS ; assertion pieds ramenés ≠ planche ;
   invariants priorité 9 aux phases guide.
5. **Preuves** `Lcl46EvidenceDump` + PNG examinés sous `docs/evidence/grokbot/L-CL-46/`.

## Non modifié (volontairement)

- Farmer, bulgare, step-up, box_jump, bear, hanging_knee, sled_push/pull : PNG satisfaisants → pas de rewrite.
- Registres officiels, FaultStudyTest assertion `20`, UX Claude, APK, CatalogueSketches, FrontRig/Solve3 core.

## Primitives réutilisées

FootSupport / contacts L-CL-43–44, SledKit2027 / pushElbow L-CL-45 — inchangés hors burpee 3D foot mode.

## Cherry-pick Codex suggéré

1. Diff burpee 2D/3D + tests Lcl46  
2. Docs `docs/evidence/grokbot/L-CL-46/` (INVENTAIRE, PACK, FAULTSTUDY, RECU)  
3. Admission **séparée** après revue : déplacer ids retenus vers ALL + IDS + CHOICES  

