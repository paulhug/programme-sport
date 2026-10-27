# L-CL-45 — Reçu Grokbot (traîneau fidèle)

**Branche** : `grokbot/lcl45-sled-fideles-20261027`  
**Base** : `a0681ccd` = HEAD [#188](https://github.com/paulhug/programme-sport/pull/188) (L-CL-44)  
**Mission** : GitHub #192  
**Provenance** : SYNTHESIS_UNREVIEWED — candidats uniquement (pas d'admission registres).

## Tests (XML exact)

`./gradlew :exercise-visual-2027:test --dependency-verification=strict` (JDK21)

**TOTAL=152 · OK=150 · SKIP=1 · FAIL=1**

- FAIL historique inchangé : `FaultStudyTest.everyDrawableGuideErrorIsAFaultOfTheRigWithTheGuideWords`
- SKIP inchangé (préexistant)
- +8 tests L-CL-45 (`Lcl45GuidesTest` ×7 + `Lcl45EvidenceDump` ×1)

## Guides candidats

| id | statut | notes |
|----|--------|-------|
| `sled_push` | **candidate_3d** | Kit traîneau réel (châssis + montants + charge) ; bras quasi tendus sur poignées ; pas overhead ; traîneau avance avec le corps ; appuis alternés |
| `sled_pull` | **candidate_3d** | Variante **corde hand-over-hand** (catalogue) ; ≠ marche arrière aux poignées ; ≠ tirage vertical ; mou derrière ; traîneau devant le corps |

## Primitives partagées (Lot F)

- `SledKit2027` : châssis, skis, montants push, attache + polyline corde pull
- `pushElbow` : IK coude sous la droite épaule–poignet (≠ `hangElbow` overhead = rejet L-CL-44)
- Réutilisation L-CL-43/44 : `FootSupport` / `ankleOnFlat` / `ankleFromBall` / contacts phase-dépendants / gait farmer

## Lot E — Finition L-CL-44

Examen PNG `docs/evidence/grokbot/L-CL-44/apres/{burpee,box_jump,bear_crawl,hanging_knee}-light.png` : **aucun défaut manifeste justifiant une retouche code**. Aucune modification des quatre guides L-CL-44.

## Preuves examinées (PNG)

### Avant / rejet L-CL-44
- `avant/sled_push-rejected-lcl44-light.png` — bras overhead, prop type table, locomotion non lisible (confirmé user)
- `skipped-lcl44-ref/` — copie des planches rejetées

### Après L-CL-45
- `apres/sled_push-light.png` — profil/face/3-quarts/dessus × phases 0…1 ; montants + charge ; lean ~48° ; mains aux poignées ; pas alternés ; OK c=5–6
- `apres/sled_pull-light.png` — corde hitch→mains→mou ; genoux souples ; hand-over-hand ; OK c=6
- `rendus-themes/sled_push-light/phase-*.png` — 2D pédagogique clair
- `rendus-themes/sled_pull-light/phase-*.png` — traîneau devant, corde lisible, mou derrière
- `faults/*/light/*-fault.png` — ROUNDED_BACK / TORSO_COLLAPSE dessinables et distincts

## Limites honnêtes

- Charge (kg) : **prescription uniquement** — jamais inventée dans le croquis
- Traction : une seule variante enseignée (corde) ; marche arrière aux poignées nommée en `ALTERNATIVE` sans fusion de postures
- Cycle pull : déplacement du traîneau discret sur un cycle hand-over-hand (SLED_TRAVEL) — la progression se lit surtout 2D / noseX
- Pas de promotion `Guides.IDS` / `Motions3D.ALL` / admissions Android

## Non-régression

- [#188](https://github.com/paulhug/programme-sport/pull/188) et antérieurs intacts (branche isolée)
- FaultStudyTest laissé tel quel
