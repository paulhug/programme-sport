# L-CL-24 — Atelier d'illustration : 44 démonstrations rédigées admises

- Identifiant : L-CL-24
- Date : 2026-10-18
- Agent : Claude
- Familles : pédagogie (démonstrations d'exercice 2027 : figures rédigées, matériel, vignettes)
- Fonctionnalité ou anomalie : 120 exercices n'avaient aucune démonstration fidèle après la revue 0.47.
  - **Atelier** : postures rédigées en angles articulaires, matériel et supports réutilisables (barres, haltères,
    kettlebell, bancs, caisses, barre fixe, anneaux, barres parallèles ; kit machines : assise, coussin, rouleau,
    poulie), familles de postures, 262 consignes rendues mesurables, loupe de prise, loupe d'appui vue de dessus,
    fantôme en aplat ou choisi par étape.
  - **Relecture** : deux relecteurs indépendants (entraîneur, dessinateur anatomiste), puis un contradicteur sur chaque
    verdict favorable. Admission seulement avec deux verdicts favorables au même tour et aucune réfutation.
  - **Résultat** : 44 exercices admis (32 au premier tour, 8 au deuxième, 4 au troisième). Registre : **80**
    `AUTHORED` (36 avant), 5 `GUIDE`, 40 `LEGACY`, **76** `NONE` (120 avant).
  - **Verrou de rendu** : chaque image admise (331) doit se rendre exactement comme relue (`AuthoredRenderLock2027Test`).
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52
- SHA : 0cbe3338919956a701578fea3e5f07c14a7035e1 (inscrit dans HANDOFF.md en 0870381a)
- PR : https://github.com/paulhug/programme-sport/pull/8 (brouillon ; son HEAD avance, ne pas la prendre entière)
- Dépendances : L-CL-23 `1f8eab6a` (ancêtre)
- Planche de contrôle : https://claude.ai/artifact/57rK7DxSaPrzX8tceQ8R7E (privée au propriétaire tant qu'il ne la
  partage pas)

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `docs/cursor/HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md` §6 | **contrat d'intégration pour Work** : fichiers, raccord, tests, contrôle Galaxy, limites |
| `docs/evidence/claude-l-cl-24/README.md`, `reviews/`, `guides.json` | checkpoint, chiffres, verdicts de chaque tour |
| `docs/design/ATELIER-ILLUSTRATIONS-2027.md` | mode d'emploi de l'atelier (format des postures, matériel, contrôles) |
| `exercise-visual-2027/…/AuthoredPose2027.kt`, `AuthoredWorld2027.kt`, `AuthoredChecks2027.kt` | postures rédigées, résolveur, matériel et supports, contrôles |
| `exercise-visual-2027/…/EquipmentKit2027.kt`, `MachineKit2027.kt`, `GripInset2027.kt`, `StanceInset2027.kt` | matériel, machines, loupes |
| `exercise-visual-2027/…/FigureScene2027.kt`, `FigurePainter.kt`, `ProfileRig.kt`, `rig3d/ProfileProjection.kt`, `rig3d/Rig3D.kt`, `ExerciseMotions.kt` | scène, profondeur, raccourcis hors du plan |
| `exercise-visual-2027/src/main/resources/poses2027/*.json`, `illustration-review-2027.json` | **données Claude** : 80 postures, registre |
| `exercise-visual-2027/src/test/…/AuthoredRenderLock2027Test.kt`, `src/test/resources/authored-render-lock.json` | verrou de rendu |
| `app-ui/…/CatalogueSketches.kt` | textes d'étapes corrigés |
| `tools/v2/illustration_register.py`, `tools/v2/atelier/*` | registre, aperçus et planches de relecture |
| `docs/contracts/CLAUDE-WORK-RELAYS.md` | relais **CW-PEDAGOGY-006** |

Aucune donnée personnelle ni capture n'est versionnée ; les images sont synthétiques. Aucun moteur, aucune persistance,
aucune donnée Santé ; `SessionReducer` et `ActivityFacts` inchangés ; `base-fr.json` inchangé. Aucune APK.

## Tests

| Test | Exécuté | Résultat |
| --- | --- | --- |
| `harness.sh test`, module `exercise-visual-2027` (dont `AuthoredRenderLock2027Test`, `AuthoredPose2027Test`, `IllustrationRegister2027Test`) | JVM | 64 / 64 |
| Garde-fou : chaque image déjà relue rendue avec l'outil final | JVM | 525 SVG, 0 écart |
| `ExerciseIllustration2027JourneyTest`, `ExerciseSheet2027JourneyTest`, `ExerciseExplorer2027Test`, `Pedagogy2027JourneyTest` | Robolectric | 21 / 21 |
| `IllustrationAudit2027Capture` (44 exercices admis) | Robolectric | rendus natifs conformes aux images relues |
| Galaxy, TalkBack | non | non exécuté |

## Trois versions

- Dernière livrée : 0cbe3338919956a701578fea3e5f07c14a7035e1
- Dernière auditée : aucune
- Intégrée : aucune

## Statut d'audit

non audité (revue visuelle contradictoire ; aucune validation biomécanique professionnelle)

## Prochaine action

- **Action** : Work reporte le lot selon [HANDOFF-CLAUDE-ILLUSTRATIONS-V2 §6](../../../docs/cursor/HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md)
  (CW-PEDAGOGY-006), sans modifier le registre, les postures ni le verrou.
  - Il adapte les tests Work qui prennent comme exemple « sans démonstration » un exercice devenu `AUTHORED`.
  - Il rejoue les tests listés.
  - Il contrôle sur Galaxy les exercices du §6.5 avant d'annoncer l'intégration.
  - Aucune APK utilisateur pour l'instant.
- **Responsable** : Work.
- **Suites Claude** : environ 65 exercices en relecture ou en production (lots 2 à 4). Ils seront livrés par lots admis
  dans le même format, sans attendre la fin de l'atelier.

## Instruction d'intégration

[HANDOFF-CLAUDE-ILLUSTRATIONS-V2 §6](../../../docs/cursor/HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md).
