# Checkpoint L-CL-22 — Retour Galaxy 0.47.0 : illustrations et Outdoor (17 octobre 2026)

## Mission et périmètre

- Retour du propriétaire sur la bêta Galaxy 0.47.0 (8 photos) : des figures d'exercice fausses, et un Outdoor où la
  carte n'est pas l'écran.
- **Illustrations** :
  - revoir chacun des 201 exercices ;
  - inventorier les démonstrations incorrectes, trompeuses ou invérifiables ;
  - remplacer ce qui peut l'être par une figure fidèle ;
  - retirer le reste ;
  - publier une planche de contrôle ;
  - fixer un processus de validation.
- **Outdoor** : la carte d'abord, sans recouvrement de commandes, panneau à la demande.
- **Hors périmètre** (non modifiés) :
  - moteurs (SPORT, GEO, Santé), persistance, `SessionReducer`, `ActivityFacts` ;
  - branches Cursor, Mistral, Grok et Samsung.
- **Revue** : visuelle (relecteurs et contradicteur), **pas une validation biomécanique professionnelle**.

## Travail produit (Experience, pas d'intégration Android)

| Domaine | Livré | Où |
| --- | --- | --- |
| Diagnostic | causes du retour 0.47 (conversion : genoux inversés, proportions, vue ignorée, planche « course » fausse) et réponses | [DIAGNOSTIC-BETA-047-REEL](../../design/DIAGNOSTIC-BETA-047-REEL.md) |
| Revue des 201 exercices | un relecteur par exercice ; un contradicteur sur chaque verdict favorable (99 entrées) | [INVENTAIRE-ILLUSTRATIONS-047](../../design/INVENTAIRE-ILLUSTRATIONS-047.md) |
| Postures rédigées | `AuthoredPose2027` (angles articulaires, limites refusées, appuis mesurés) ; 36 postures admises par deux relecteurs indépendants | `exercise-visual-2027/…/poses2027/` |
| Registre | 36 `AUTHORED`, 2 `GUIDE`, 41 `LEGACY`, 122 `NONE` ; raison, verdict et défauts 0.47 par exercice | `illustration-review-2027.json` |
| App | fiche et toutes les vignettes suivent le registre ; retrait honnête (étapes écrites, « Démonstration retirée », vignette neutre) ; la conversion n'est plus montrée | `ExerciseIllustration2027.kt`, `ExerciseDetails.kt` |
| Processus | rédiger, contrôler (grille Départ / Geste / Retour), admettre ; contrôle visuel Galaxy avant toute annonce d'intégration | [ILLUSTRATIONS-2027-VALIDATION](../../design/ILLUSTRATIONS-2027-VALIDATION.md) |
| Planche de contrôle | chaque étape avant / après pour les 201 exercices (rendu natif Robolectric) et les rendus Outdoor | <https://claude.ai/artifact/57rK7DxSaPrzX8tceQ8R7E> |
| Outdoor | `OutdoorMap2027` : carte nue plein écran, disposition mesurée, panneau à la demande | [HANDOFF-CLAUDE-OUTDOOR-V2](../../cursor/HANDOFF-CLAUDE-OUTDOOR-V2.md) |
| Contrats Cursor | fichiers, interdits, tests, contrôle Galaxy | [HANDOFF-CLAUDE-ILLUSTRATIONS-V2](../../cursor/HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md), [HANDOFF-CLAUDE-OUTDOOR-V2](../../cursor/HANDOFF-CLAUDE-OUTDOOR-V2.md) |
| Kit | v2.5, règles CL-23 | [DESIGN-UX-HANDOFF-2027](../../design/DESIGN-UX-HANDOFF-2027.md) |

### Défauts trouvés à la relecture des rendus réels, et corrigés

- Bassin coupé en haut de la pompe piquée : le cadre contient désormais le contour dessiné (`FigureScene2027`).
- `hollow_rock` :
  - les deux images différaient de 7° seulement ;
  - après élargissement, un relecteur a vu une bascule autour du bassin ;
  - corrigé puis admis au deuxième tour.
- Fiche à 360 dp × 200 % : « Animer les positio-ns », « Agrandi-r le croquis », étape « 3 · Retour » hors de l'écran.
  - Les étapes passent à la ligne.
  - Les boutons s'empilent quand un mot ne tient pas.
  - Un test Robolectric le vérifie.

## Tests exécutés

RÉSULTATS_TESTS

## Contrôles visuels

| Contrôle | Niveau | Résultat |
| --- | --- | --- |
| 36 figures admises, chaque étape (aperçus SVG) | relecture Claude | relues ; un défaut de cadrage corrigé |
| Rendu natif des figures (`authored-<i>.png`, `IllustrationAudit2027Capture`) | Robolectric | relu, conforme aux aperçus relus |
| Fiche : rédigée, planche, retirée ; 411 dp et 360 dp × 200 % ; clair et sombre | Robolectric (`ExperienceCaptures2027Test`) | relue ; trois défauts corrigés |
| Outdoor : arrivée claire et sombre, 320 dp × 200 %, GPS faible et avis, tracé (411 dp, 320 dp × 200 %), parcours, paysage | Robolectric (carte synthétique) | relus, aucun recouvrement |
| Galaxy, police Samsung, TalkBack parlé | — | **non exécuté** |

Captures et rendus non versionnés (données synthétiques ; régénérables par les tests cités).

## Branches relues (sans fusion)

- `cursor/usability-data-control-bf5f` (`8225d4e`, 17 octobre) : séance libre, annulation, choix d'objectif. Ne touche
  aucun fichier de ce lot (`Screens.kt` : deux lignes sans rapport).
- `cursor/search-route-back-bf5f` (`a54f857`) : retour d'un parcours ouvert depuis la recherche ; règle reprise dans le
  tableau des retours d'[HANDOFF-CLAUDE-OUTDOOR-V2 §3.4](../../cursor/HANDOFF-CLAUDE-OUTDOOR-V2.md).
- `cursor/health-freshness-oct5-bf5f` (`4ea29a5`) : Santé, sans rapport.

## Limites et suites

- Relecture biomécanique professionnelle des 36 figures : à demander.
- Guides `pullup`, `back_squat` (retirés) et `deadlift` (planche montrée) : à corriger puis relire.
- 122 exercices sans image : surtout du matériel (barre, haltères, machines, anneaux, poulies) que la figure rédigée
  ne dessine pas, ou des vues de face (fente latérale, gainage latéral, rotation du tronc).
- `leg_swing` : pas montrable de profil (appui latéral exigé) ; sans image.
- Défauts mineurs relevés sur certaines figures admises (pied stylisé en coin, appui sous les fessiers dans le hollow
  rock, mains un peu devant le pli de hanche dans la charnière) : n'apprennent rien de faux ; listés dans les verdicts.
- Galaxy :
  - captures de chaque figure admise comparées à la planche ;
  - captures Outdoor ;
  - TalkBack ;
  - coût de préparation d'une figure.
