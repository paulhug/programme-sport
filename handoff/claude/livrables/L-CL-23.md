# L-CL-23 — Guides corrigés et admis par revue : tractions, squat arrière, soulevé de terre

- Identifiant : L-CL-23
- Date : 2026-10-17
- Agent : Claude
- Familles : pédagogie (guides d'exercice 2027 : étapes, erreurs dessinées, 3D, vignettes)
- Fonctionnalité ou anomalie : la revue 0.47 (L-CL-22) jugeait trois des cinq guides **trompeurs**. `pullup` et
  `back_squat` étaient retirés ; `deadlift` montrait son ancienne planche.
  - **Correction** des postures, des erreurs dessinées, de la 3D et du matériel :
    - tractions :
      - corps qui fait face à la barre murale ;
      - coudes sur le côté du buste, avant-bras proche de la verticale ;
      - visage qui dégage la barre sur toute la répétition ;
      - erreur « menton tendu » redessinée ;
    - squat arrière :
      - barre posée sur le dos sous C7 ;
      - rack à crochets en J et sécurités ;
      - « buste qui plonge » où les hanches montent d'abord ;
    - soulevé de terre :
      - ordre du geste partout ;
      - barre qui glisse contre les cuisses ;
      - erreurs montrées au moment où elles se produisent (champ `moment`).
  - **Relecture** : quatre tours, avec relecteurs indépendants et un contradicteur sur chaque verdict favorable. Les
    trois guides sont admis : deux verdicts MINOR au même tour, aucune réfutation.
  - **Registre** : 36 `AUTHORED`, **5** `GUIDE`, 40 `LEGACY`, **120** `NONE`.
  - **Fiche** :
    - la 3D et « guide complet » ne s'affichent que pour un guide admis (`shows3D`) ;
    - phases dans l'ordre du geste (frise, TalkBack, puces 3D).
  - **Kit** : v2.6 (CL-24).
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52
- SHA : 1f8eab6a8b451aded89feeec86b63abcd7f7a4f9 (inscrit dans HANDOFF.md en 6c92a791)
- PR : https://github.com/paulhug/programme-sport/pull/8 (brouillon ; son HEAD avance, ne pas la prendre entière)
- Dépendances : L-CL-22 `f4f9141e` (ancêtre)
- Planche de contrôle : https://claude.ai/artifact/57rK7DxSaPrzX8tceQ8R7E, version 2 (privée au propriétaire tant
  qu'il ne la partage pas)

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `docs/cursor/HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md` §5 | **contrat d'intégration pour Work** : fichiers, test Work `f1d8e327` à adapter, clé d'état sauvegardé, tests, contrôle Galaxy, limites |
| `docs/evidence/claude-l-cl-23/README.md`, `guides.json`, `reviews/` | checkpoint, décision par guide, verdicts de chaque tour |
| `docs/design/ILLUSTRATIONS-2027-VALIDATION.md` §3 bis | méthode pour corriger un guide |
| `docs/design/DIAGNOSTIC-BETA-047-REEL.md`, `INVENTAIRE-ILLUSTRATIONS-047.md`, `DESIGN-UX-HANDOFF-2027.md` v2.6, `README.md` | chiffres, inventaire régénéré, règles CL-24 |
| `exercise-visual-2027/…/ExerciseMotions.kt`, `Equipment2027.kt` (`squatRack`, `pullUpBar`), `ExerciseVisual2027.kt` | postures, matériel, ordre des étapes |
| `exercise-visual-2027/…/rig3d/Motions3D.kt`, `rig3d/Figure3D.kt` | 3D des tractions (prise, coudes, potence) |
| `exercise-visual-2027/…/guide/ExerciseGuide2027.kt`, `explorer/RepTimeline.kt`, `explorer/ExerciseExplorer.kt` | champ `moment` des erreurs |
| `exercise-visual-2027/src/main/resources/guides/deadlift.json`, `guides/pullup.json`, `illustration-review-2027.json` | **données Claude** : guides et registre |
| `app-ui/…/ExerciseIllustration2027.kt`, `ExerciseDetails.kt`, `Movement3D2027.kt` | 3D réservée aux guides admis, phases dans l'ordre du geste |
| `tools/v2/illustration_register.py` (`--guides`, `--lot`) | admission d'un guide corrigé seulement avec deux verdicts favorables |
| Tests : `GuidePreviews` (nouveau, outil de revue), `FaultStudyTest`, `ExerciseGuideTest`, `ExplorerPrototype`, `ExerciseIllustration2027JourneyTest`, `IllustrationAudit2027Capture` | preuves |

Aucune donnée personnelle ni capture n'est versionnée ; les images de la planche sont synthétiques. Aucun moteur, aucune
persistance, aucune donnée Santé ; `SessionReducer` et `ActivityFacts` inchangés. Aucune APK.

## Tests

| Test | Exécuté | Résultat |
| --- | --- | --- |
| `harness.sh test`, module `exercise-visual-2027` (dont `Rig3DTest`, `FaultStudyTest`, `ExerciseGuideTest`, `IllustrationRegister2027Test`) | JVM | 63 / 63 |
| Contrôles chiffrés des guides (barre / milieu du pied, contacts, menton, profondeur, talons) | JVM | dans leurs bornes |
| Sept parcours de la fiche, de la 3D, de l'explorateur et de la pédagogie | Robolectric SDK 34 | 34 / 34 |
| Non-régression large (192 cas) | Robolectric | 25 cas en échec au premier passage, aucun dû au lot : `UiJourneyTest` seul 19 sur le lot, tous rouges sur la base L-CL-22 `e99f13f2` (21) ; `PerformanceReviewJourneyTest` 8 / 8 seul (ordre ou charge) |
| `IllustrationAudit2027Capture` (cinq guides) | Robolectric | rendus natifs conformes aux aperçus relus |
| Galaxy, TalkBack | non | non exécuté |

## Trois versions

- Dernière livrée : 1f8eab6a8b451aded89feeec86b63abcd7f7a4f9
- Dernière auditée : aucune
- Intégrée : aucune

## Statut d'audit

non audité (revue visuelle contradictoire ; aucune validation biomécanique professionnelle)

## Prochaine action

- **Action** : Work reporte le lot selon [HANDOFF-CLAUDE-ILLUSTRATIONS-V2 §5](../../../docs/cursor/HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md),
  sans modifier le registre, les guides ni les postures.
  - Il adapte son test `aWithdrawnGuideCannotReappearThroughTheFullDetailOrThePrototypeEntry` (`f1d8e327`). Celui-ci
    suppose `pullup` retiré : il doit prendre un exercice encore `NONE`.
  - Il rejoue les tests listés.
  - Il compare sur Galaxy les étapes, les erreurs et la 3D des trois guides à la planche de contrôle avant d'annoncer
    l'intégration.
  - Aucune APK utilisateur pour l'instant.
- **Responsable** : Work.
- **Suites Claude (L-CL-24, atelier d'illustration)** :
  - membres « tendus » corrigés à la source (jeu de ≈ 6° commun au gréement), puis nouvelle relecture des cinq guides ;
  - matériel et familles paramétrées pour les exercices encore sans image.

## Instruction d'intégration

[HANDOFF-CLAUDE-ILLUSTRATIONS-V2 §5](../../../docs/cursor/HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md) ; la note de
reprise de Work (`work/substantial-convergence-20261017`) attend explicitement cette livraison finale.
