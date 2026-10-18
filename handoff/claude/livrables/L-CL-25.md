# L-CL-25 — Planning sportif vivant, guidage Outdoor actif, 54 démonstrations de plus

- Identifiant : L-CL-25
- Date : 2026-10-18
- Agent : Claude
- Familles : Experience (planning, Outdoor), pédagogie (démonstrations d'exercice)
- Fonctionnalité :
  - **Planning sportif vivant** (Sport 53, Mistral) : agenda de 14 jours par jour. Il distingue trois natures : « Prévu » (contour), « Proposée par le Coach » (pointillé, « Pourquoi ce créneau ? » dépliable) et « Fait » (fond plein, durée mesurée). Cours annulé barré avec « Rétablir », cours déplacé au nouveau moment, séances non placées dites. Feuille d'un cours : « Ce jour-là seulement » / « Tous les cours ». Ajout d'un cours ou d'une activité avec validation, reçus avec « Annuler », section « Cette semaine » et ligne d'Aujourd'hui.
  - **Guidage Outdoor actif** (G53, Grok) : la carte reste au centre. Un bandeau haut porte la manœuvre et la phrase G53 telle quelle, un bouton voix et « Ensuite ». Une bande basse porte la progression, le reste et l'arrivée avec sa source. États dédiés : en attente du tracé, position imprécise sans flèche, hors tracé en couleur d'alerte, pause avec « Reprendre », signal perdu, arrivée. Feuille « Annonces » (voix, vibrations, son hors tracé, virages, étapes). « Arrêter le guidage » est distinct de « Terminer la sortie ».
  - **Démonstrations** : 54 exercices de plus admis. Registre : **134** `AUTHORED`, 5 `GUIDE`, **21** `LEGACY`, **41** `NONE` (120 avant L-CL-24). Machines guidées au niveau 1 (décision du propriétaire).
  - **Revue de l'intégration Codex (PR #99)** : durées et natures de voie dites en clair (`ActivityDurations`, `GroundNature`). Relais CW-CODEX-001 à 003.
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52
- SHA : abb08de0 (code : planning `bc2e7372`, guidage `a399af62`, démonstrations `aa84c9a5`, revue PR #99 `b3669de3`)
- PR : https://github.com/paulhug/programme-sport/pull/8 (brouillon ; son HEAD avance, ne pas la prendre entière)
- Dépendances : L-CL-24 `0cbe3338` (ancêtre) ; moteurs Sport 53 `57d183a5` et G53 `f2ab1733` (`programme-sport-lab`, PR #17 et #18), à intégrer par Codex

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `docs/contracts/PLANNING-GUIDANCE-EXPERIENCE-20261018.md` | décisions (§A planning, §B guidage) et ce qui est livré (§C) |
| `experience-2027/…/planning/*`, `app-ui/…/Planning2027.kt` | planning : modèle, mots, intentions, formulaires ; écrans, feuilles, hôte de prototype |
| `experience-2027/…/outdoor/OutdoorGuidanceSession.kt`, `OutdoorGuidanceDemo.kt`, `app-ui/…/OutdoorGuidance2027.kt` | guidage : session, états, préférences, canaux ; bandes, commandes, feuille, hôte de prototype |
| `experience-2027/…/journal/ActivityDurations.kt`, `…/outdoor/GroundNature.kt` | mots des durées et des natures de voie (revue PR #99) |
| `exercise-visual-2027/…` (atelier), `poses2027/*.json`, `illustration-review-2027.json`, `authored-render-lock.json` | démonstrations, registre, verrou |
| `docs/cursor/HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md` §6 et §7, `docs/evidence/claude-l-cl-24/` | contrat d'intégration des démonstrations, preuves |
| `docs/contracts/CLAUDE-WORK-RELAYS.md` | CW-PLANNING-001, CW-GUIDANCE-001, CW-CODEX-001 à 003, CW-PEDAGOGY-007 |

Aucune persistance, aucun service, aucune permission : les écritures sont des intentions que Codex traduit. Aucun moteur réécrit ; `SessionReducer` et `ActivityFacts` inchangés. Aucune APK.

## Tests

| Test | Exécuté | Résultat |
| --- | --- | --- |
| Module `experience-2027` (dont `PlanningAgendaTest`, `PlanningFormTest`, `OutdoorGuidanceSessionTest`, `GroundNatureTest`) | JVM | 241 / 241 |
| Module `exercise-visual-2027` (dont `AuthoredRenderLock2027Test`, `IllustrationRegister2027Test`) | JVM | 64 / 64 |
| Garde-fou : images déjà relues | JVM | 542 SVG, 0 écart |
| `Planning2027JourneyTest`, `OutdoorGuidance2027JourneyTest` (captures 411 dp et 360 dp × 200 %) | Robolectric | 7 / 7, 7 / 7 |
| `ExerciseIllustration2027JourneyTest`, `ExerciseSheet2027JourneyTest` (134 postures) | Robolectric | 9 / 9 |
| Galaxy, TalkBack, voix réelle | non | non exécuté |

## Trois versions

- Dernière livrée : abb08de0
- Dernière auditée : aucune
- Intégrée : aucune

## Statut d'audit

non audité (revue visuelle contradictoire pour les démonstrations ; prototypes d'interface non validés sur appareil)

## Prochaine action

- **Codex** :
  - CW-PLANNING-001 : intégrer Sport 53, construire `PlanningInput2027`, traduire `PlanningIntent`, brancher « Cette semaine » et la ligne d'Aujourd'hui.
  - CW-GUIDANCE-001 : intégrer G53, `GuidanceInput2027`, voix et vibreur depuis `CuePlayback2027`, carte native dans le slot.
  - CW-CODEX-001 à 003 sur la PR #99.
  - CW-PEDAGOGY-007 : reporter les démonstrations.
  - Aucune APK utilisateur.
- **Claude** : relire les parcours une fois raccordés (captures appareil) ; 4 refus repris et 5 machines guidées en cours.
