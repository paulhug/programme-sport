# FaultStudyTest — diagnostic L-CL-46

**Test** : `FaultStudyTest.everyDrawableGuideErrorIsAFaultOfTheRigWithTheGuideWords`  
**Échec reproduit** : `expected:<20> but was:<23>` (ligne `assertEquals(20, count)`)  
**Second test** de la classe (`whatChangesIsMeasuredWhereTheGuidePointsAndBoundsCrossedAreSaid`) : **OK**.

## Périmètre du test

Le compteur ne parcourt que `Motions3D.ALL` (7 guides **admis** : bench, pullup, back_squat, pushup, deadlift, bar_row, bar_rdl).  
**Les 18 candidats L-CL-37→45 n'entrent pas dans ce total.**

## Décompte réel (simulation `Faults3.of`)

| id | fautes dessinables | origine |
|----|-------------------:|---------|
| bench | 6 | 5 sagittales + ELBOWS_FLARED |
| pullup | 4 | 3 sagittales + GRIP_TOO_WIDE |
| back_squat | 3 | 2 sagittales + KNEES_IN |
| pushup | 4 | 3 sagittales + ELBOWS_FLARED |
| deadlift | 3 | 3 sagittales |
| bar_row | 1 | ROUNDED_BACK (`Lcl37GuideMotions`) |
| bar_rdl | 2 | ROUNDED_BACK + BAR_AWAY_FROM_LEGS |
| **Total** | **23** | |

Commentaire historique du test : « 16 postures de profil + 4 que seule la 3D dessine = 20 ».  
Réalité actuelle : **19 sagittales + 4 only3D = 23**.

## Qualification

**Attente périmée**, pas un défaut de gréement ni des guides candidats.

Lorsque `bar_row` / `bar_rdl` ont été admis dans `Motions3D.ALL` / `Guides.IDS` avec des `sagittalFault` dessinables, le compteur est passé de 20 → 23. Les assertions qualitatives (mots du guide, mesures, bornes) restent pertinentes et le second test de la classe passe.

## Décision L-CL-46

- **Ne pas** modifier `assertEquals(20, count)` ici (interdit de « greenwash » / masquer par réduction d'assertions dans ce lot de finition).
- Documenter pour Codex/Work : à l'admission suivante des registres, **mettre à jour le commentaire et le compteur** vers 23 (ou remplacer par un compte dérivé de `Faults3` sans constante magique).
- FAIL historique **conservé** et rapporté dans le reçu.

SYNTHESIS_UNREVIEWED.
