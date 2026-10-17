# L-CL-22 — Retour Galaxy 0.47.0 : illustrations admises par revue, Outdoor « la carte d'abord »

- Identifiant : L-CL-22
- Date : 2026-10-17
- Agent : Claude
- Familles : pédagogie (fiche et vignettes d'exercice, toutes les surfaces) ; Outdoor (accueil carte)
- Fonctionnalité ou anomalie : retour Galaxy 0.47.0 (8 photos).
  - **Illustrations** : les figures converties enseignaient des gestes faux (genoux inversés, course dessinée en
    marche, vues de face dessinées de profil).
    - Revue visuelle des 201 exercices, étape par étape : un relecteur par exercice ; un contradicteur sur chaque
      verdict favorable.
    - 36 postures rédigées en angles articulaires, admises par deux relecteurs indépendants.
    - Registre : 36 `AUTHORED`, 2 `GUIDE`, 41 `LEGACY`, 122 `NONE`.
    - Un exercice `NONE` ne montre aucune image : étapes écrites, « Démonstration retirée », vignette neutre.
    - La conversion automatique n'est plus montrée.
    - Processus de validation et planche de contrôle publiés.
  - **Outdoor** : `OutdoorMap2027`.
    - La carte nue occupe l'écran.
    - Disposition mesurée, sans recouvrement, de 320 × 640 au paysage et de 100 % à 200 % de texte.
    - Panneau à la demande ; phrases qui décrivaient l'interface supprimées.
  - **Fiche** : lisible à 360 dp × 200 % (aucun mot coupé, étapes dans l'écran).
  - **Kit** : v2.5 (CL-23).
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52
- SHA : f4f9141e1a6b48c9640565e972f3aeddc73a4db5 (inscrit dans HANDOFF.md en 37b7d509)
- PR : https://github.com/paulhug/programme-sport/pull/8 (brouillon ; son HEAD avance, ne pas la prendre entière)
- Dépendances : L-CL-21 `acc0df0e` (ancêtre)
- Planche de contrôle : https://claude.ai/artifact/57rK7DxSaPrzX8tceQ8R7E (privée au propriétaire tant qu'il ne la
  partage pas)

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `docs/design/DIAGNOSTIC-BETA-047-REEL.md` | constat, causes, réponses, chiffres, ce qui reste |
| `docs/design/INVENTAIRE-ILLUSTRATIONS-047.md` | verdict et défauts de chaque exercice tel que livré en 0.47, et ce qui est montré désormais |
| `docs/design/ILLUSTRATIONS-2027-VALIDATION.md` | rédiger, contrôler (grille Départ / Geste / Retour), admettre |
| `docs/cursor/HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md` | fichiers à reprendre, ce que l'intégrateur ne modifie pas, tests, contrôle Galaxy |
| `docs/cursor/HANDOFF-CLAUDE-OUTDOOR-V2.md` | paramètres, inventaire de chaque élément de 0.47, états et retour, critères d'acceptation |
| `docs/design/DESIGN-UX-HANDOFF-2027.md` v2.5 | règles CL-23 |
| `docs/evidence/claude-l-cl-22/README.md` | checkpoint |
| `exercise-visual-2027/…/AuthoredPose2027.kt`, `FigureScene2027.kt`, `IllustrationReview2027.kt`, `SketchRig2027.kt` | postures rédigées, scène, registre |
| `exercise-visual-2027/src/main/resources/illustration-review-2027.json`, `poses2027/*.json` (36) | **données Claude** : registre et postures admises |
| `app-ui/…/ExerciseIllustration2027.kt`, `ExerciseDetails.kt`, `SketchFigure2027.kt` | ce que la fiche et les vignettes montrent |
| `app-ui/…/OutdoorMap2027.kt`, `OutdoorShell2027.kt`, `SportIcons.kt` | Outdoor « la carte d'abord » |
| `tools/v2/illustration_register.py`, `tools/v2/illustration_sheets.py`, `tools/v2/render_svgs.js` | outils de revue (registre, planches, rendus) |
| Tests : `AuthoredPose2027Test`, `IllustrationRegister2027Test`, `AuthoredPreviews` ; `ExerciseIllustration2027JourneyTest`, `IllustrationAudit2027Capture`, `ExperienceCaptures2027Test`, `OutdoorMap2027JourneyTest`, `OutdoorMap2027Capture`, `OutdoorMap2027Demo`, `VisualComponentsTest`, `UiJourneyTest` | preuves ; `SketchFigure2027JourneyTest` supprimé |

Aucune donnée personnelle ni capture n'est versionnée ; les images de la planche sont synthétiques. Aucun moteur,
aucune persistance, aucune donnée Santé ; `SessionReducer` et `ActivityFacts` inchangés.

## Tests

| Test | Exécuté | Résultat |
| --- | --- | --- |
| `harness.sh test` (`CLEAN=1`), dont `exercise-visual-2027` 63 | JVM | 396 / 396 |
| `ExerciseIllustration2027JourneyTest`, dont 360 dp × 200 % | Robolectric SDK 34 | 6 / 6 |
| `IllustrationAudit2027Capture` (201 exercices), `ExperienceCaptures2027Test` (5 fiches) | Robolectric | verts ; captures relues |
| `OutdoorMap2027JourneyTest` (matrice 6 × 3 × 4), `OutdoorShell2027JourneyTest` | Robolectric | 9 / 9, 4 / 4 |
| Non-régression (359 cas) | Robolectric | 15 cas en échec au premier passage : 4 dus au lot (2 tests, dont un sur 3 SDK), corrigés ; 8 préexistants (rouges sur `520f1c3b`) ; 3 verts seuls sur la base et sur le lot (ordre ou charge) |
| Banc desktop `journeys` | banc desktop | 63 / 63 |
| Galaxy, TalkBack | non | non exécuté |

## Trois versions

- Dernière livrée : f4f9141e1a6b48c9640565e972f3aeddc73a4db5
- Dernière auditée : aucune
- Intégrée : aucune

## Statut d'audit

non audité

## Prochaine action

- Action : Mistral Audit qualifie. Cursor reporte les deux contrats, sans modifier le registre ni les postures, puis
  compare sur Galaxy chaque figure admise à la planche de contrôle avant d'annoncer l'intégration terminée.
- Responsable : Mistral Audit, Cursor.
- Suites Claude : corriger les guides `pullup`, `back_squat`, `deadlift` et les faire relire ; relecture professionnelle
  des figures admises ; illustrations avec matériel.

## Instruction d'intégration

Aucune tant que le lot n'est pas qualifié. Ensuite :
- `docs/cursor/HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md` §3 ;
- `docs/cursor/HANDOFF-CLAUDE-OUTDOOR-V2.md` §3.
