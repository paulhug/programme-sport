# Checkpoint L-CL-20 — Accueil Santé réel de la bêta 0.46 (14 octobre 2026)

## Mission et périmètre

Compléter le diagnostic existant avec l'accueil Santé réel, photographié après vidage du cache. La restauration de
navigation est traitée côté Android et sort de ce périmètre. Corriger ce qui relève du code Claude (`HealthHome.kt`,
`Health2027.kt`) ; aucun lecteur, connecteur ni stockage n'est modifié.

## Photos examinées et limites

- 8 photos de l'accueil (tête, brief, groupes Cœur, Mouvement, Corps, Récupération, Nutrition, « Ce qui manque »,
  « Explorer », bas de page) et 1 photo du détail SpO₂.
- Photos de biais : les textes ont été lus quand ils étaient lisibles.
- Aucune photo n'est versionnée (données de santé).

## Réel ↔ cible

[DIAGNOSTIC-BETA-046-REEL §5 ter](../../design/DIAGNOSTIC-BETA-046-REEL.md) : H1 à H11.

## Travail produit (implémentation Experience ; pas d'intégration Android)

| Correctif | Fichier |
| --- | --- |
| H1 tête qui nomme l'attente de lecture ; note de lecture en tête des manques | `experience-2027/…/health/HealthHome.kt` |
| H2 silences en jours, source non répétée ; quatre lignes puis dépliable | `HealthHome.kt`, `app-ui/…/Health2027.kt` |
| H3 valeur la plus récente toutes sources confondues ; silence calculé depuis elle | `HealthHome.kt` |
| H4 FC détaillée : dernière journée mesurée | `Health2027.kt` |
| H5 chiffres en police de l'application (tabulaires) | `Health2027.kt` |

## Tests exécutés

| Contrôle | Niveau | Résultat |
| --- | --- | --- |
| `HealthEngineTest.theLatestValueWinsTheReadCauseComesFirstAndSilencesAreInDays` (cas de la photo) et toute la suite Santé `:experience-2027` | JVM | 23 / 23 (HealthEngine), Santé verte |
| `HealthHistory2027JourneyTest` | Robolectric SDK 34 | 4 / 4 |
| `Health2027JourneyTest` | — | **non exécuté** : il est dans `samsungTest`, compilé seulement avec le SDK Samsung, absent de cet environnement |
| Non-régression Robolectric `*2027*`, `*Today*`, `*Sync*`, `*Capacit*`, `*Observation*` | Robolectric SDK 34 | 159 cas, 37 ignorés, 2 en échec : voir les deux lignes suivantes |
| `ProductChartGapsTest` | Robolectric | en échec ; **préexistant** (même échec sur la base `d843a02`, lots L-CL-18 et L-CL-19) |
| `Movement3D2027JourneyTest` | Robolectric | 1 cas en échec dans le lot (accès concurrent à `SnapshotStateObserver`) ; **seul : 8 / 8, deux passages**. Code 3D non touché |
| `harness.sh test` (`CLEAN=1`) | JVM | 383 / 383 |
| Banc desktop `compose-check.sh journeys` (`desk/Render.kt` rend `Health2027`) | desktop | 60 / 60 |
| Galaxy, police Samsung, TalkBack | — | **non exécuté** : une revue desktop n'est pas une validation Android |

## Branches de Cursor relues (sans fusion)

- `cursor/ux-beta-046-cl19-bf5f` (`a5a76cb`) reprend les cinq points CL-19 (`b6767f6`) : Cursor les a admis.
- `cursor/health-sync-dates-bf5f` (`940679b`) sépare lecture aboutie, tentative et confirmation, dans le sens du
  contrat S2.
- `8ea55f0` ne dit le journal fait que sur une confirmation enregistrée.
- Ces commits touchent `HealthSync.kt` et les écrans de sources, pas `HealthHome.kt`. CL-21 ne modifie ni
  `HealthSync.kt` ni ces écrans : aucun recouvrement.

## Restes et dépendances

- H6 à H11 : lot suivant (Claude).
- Raccord `syncGlance` (N3) : Cursor.
