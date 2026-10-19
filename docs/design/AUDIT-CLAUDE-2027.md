# Dossier d'audit — contributions Claude à Experience 2027

Destinataire : **Mistral Audit**. Objet : soumettre les contributions de Claude au même niveau d'exigence technique que
celles de Mistral Lab et Grok. Claude reste responsable de leurs corrections ; l'autorité esthétique n'est pas
soumise à l'audit (§2).

## 1. Référence figée

- Dépôt `paulhug/programme-sport`, branche `claude/youthful-faraday-jfif52`.
- **Révision d'audit : `936ed4d3defa03ab4842c8cc1e94452191944396`** (la révision qui introduit ce fichier ; aussi inscrite dans [README](README.md) et sur
  l'issue #7). Claude ne la modifie pas : toute correction ou suite arrive sur une révision postérieure, avec
  l'identifiant de l'écart qu'elle traite.
- Kit de référence à cette révision : **v1.2** ([DESIGN-UX-HANDOFF-2027](DESIGN-UX-HANDOFF-2027.md), §18).
- Version intégrée par Cursor : `cursor/android-convergence-2027` (`cd806d6` au moment du gel). Pour un même fichier,
  **le design de référence est celui de la branche Claude** ; **le comportement Android** (cycle de vie, runtime de
  séance, lecteurs Santé de Work U) est celui de la branche Cursor. Les écarts connus entre les deux sont listés §5.

## 2. Classement des remarques (à appliquer par l'audit)

| Catégorie | Exemples | Qui tranche | Qui corrige |
| --- | --- | --- | --- |
| **Défaut technique** | crash, état perdu, donnée fausse ou inventée, contrat de données invalide, test faux ou non rejouable, accessibilité technique (rôle, nom, ordre TalkBack, cible < 48 dp, texte coupé, contraste sous le seuil publié) | Mistral Audit | Claude (ses fichiers) |
| **Non-conformité objective** | écart vérifiable avec une règle **écrite** du kit ou d'un contrat 2027 (jeton, composant recréé, état manquant, formateur contourné) | Mistral Audit constate ; si la règle est ambiguë ou contredite par le code, **Claude la clarifie** | Claude (code ou règle) |
| **Question esthétique** | composition, équilibre, hiérarchie, animation, élégance, choix ergonomique discutable | **Claude** | Claude |

Une remarque esthétique formulée par l'audit est la bienvenue : elle est inscrite dans
[REVUE-ESTHETIQUE-2027](REVUE-ESTHETIQUE-2027.md) avec la décision de Claude, sans bloquer la qualification.

## 3. Périmètre

### 3.1 Design system et kit

| Élément | Fichiers |
| --- | --- |
| Kit et décisions | `docs/design/` : `README.md`, `DESIGN-UX-HANDOFF-2027.md` (v1.2), `ARBITRAGES-UX-2027.md`, `REVUE-ESTHETIQUE-2027.md`, ce dossier |
| Direction | `docs/EXPERIENCE-2027.md`, `docs/VISUAL-DIRECTION-2027.md`, `docs/contracts/DATAVIZ-TRUTH-2027.md` |
| Jetons | `adaptive/SportColors.kt`, `adaptive/DesignSystem.kt` (`SportType`, `Spacing`, `SportShapes`, `Metric`, `Overline`, `SectionHeader`), teintes de domaine (kit §2) |
| Composants partagés 2027 | `LargeText2027.kt` (`LabelAndTrailing`, `ActionPair`, `FitText`, `largeText`), `States2027.kt` (`Reading2027`, `Unavailable2027`, `depthTransition`), `SignatureV2.kt` (navigation, mouvement, haptique), `ForegroundAnimation.kt` |

`adaptive/` = `app-ui/src/main/kotlin/com/programmesport/adaptive/`.

### 3.2 Écrans et scènes (par univers)

| Univers | Écrans (`adaptive/`) | Scènes pures (`experience-2027/…/experience/`) | Contrat | Suites JVM | Parcours Compose (banc) |
| --- | --- | --- | --- | --- | --- |
| Aujourd'hui | `Today2027`, `TodayModules2027` | `today/` (5) | TODAY-2027 | `TodayComposerTest`, `TodayInteractionTest` | rendu `TodayRender` |
| Entraînement | `TrainingHome2027`, `TrainingPages2027`, `Training2027`, `Training2027Host`, `SessionScore2027`, `LiveSessionBar2027` | `training/` (9) | TRAINING-2027 | `TrainingEngineTest`, `SessionScoreTest`, `LivePresenceTest` | `Training2027JourneyTest`, `SessionScore2027JourneyTest` |
| Programmes | `Programs2027`, `Programs2027Host` | `programs/`, `engines/` | PROGRAMS-2027, ENGINES-FOR-EXPERIENCE-2027 | `ProgramsHubTest`, `DecisionExplainerTest`, `TrajectoryExplainerTest` | rendus `TrainingRender` |
| Progrès | `Progress2027`, `ProgressRhythm2027` | `progress/` (3) | PROGRESS-2027 | `ProgressUniverseTest`, `ProgressRhythmTest` | `Progress2027JourneyTest`, `ProgressRhythm2027JourneyTest` |
| Santé | `Health2027`, `HealthCharts2027`, `HealthReading2027`, `HealthHistory2027`, `HealthSync2027`, `HealthBrief2027` | `health/` (11), `chart/` | HEALTH-2027, DATAVIZ-TRUTH-2027 | `HealthEngineTest`, `HealthUniverseTest`, `HealthHistoryTest`, `HealthSyncTest`, `HealthBriefTest` | `Health2027JourneyTest`, `HealthHistory2027JourneyTest`, `HealthSync2027JourneyTest` |
| Outdoor | `OutdoorRoute2027`, `OutdoorReadings2027` | `outdoor/` (5) | OUTDOOR-2027 | `OutdoorRouteTest`, `OutdoorReliefTest`, `OutdoorConfidenceTest`, `OutdoorPreparationTest`, `OutdoorOutingTest` | `OutdoorRoute2027JourneyTest` |
| Assistant | `AssistantReadiness2027` | `assistant/` (4) | ASSISTANT-2027, ASSISTANT-RESUME-2027 | `AssistantExperienceTest`, `AssistantReadinessTest`, `AssistantResumeTest`, `TimeGapsTest` | rendu `AssistantRender` |
| Recherche | `GlobalSearch2027` | `search/` | SEARCH-2027 | `GlobalSearchTest` | `GlobalSearch2027JourneyTest` |
| Pédagogie | `ExerciseSheet2027`, `ExerciseExplorer2027`, `Movement3D2027`, `GuideThumbnail2027`, `Pedagogy2027` | `pedagogy/` (7) | PEDAGOGY-2027, EXERCISE-VISUALS-2027, ANATOMY-VISUAL-2027 | `PedagogyTest`, `Family12Test` | `ExerciseSheet2027JourneyTest`, `Movement3D2027JourneyTest`, `Pedagogy2027JourneyTest` |
| Culture | `EditorialLibrary2027` | module `editorial-2027` | EDITORIAL-2027 | suites `editorial-2027` | — |

Modules sans écran écrits par Claude (cycle V2, hors Experience) : `anatomy-v2`, `exercise-visual-2027`,
`exercise-media-v2`, `map-v2`, `navigation-v2`, `route-export-v2`, `route-safety-v2`, `media-factory-v2`. Contenu :
lexique `tools/glossary.py` → `content/…/base-fr.json` (+ empreinte). Banc : `tools/v2/harness.sh`,
`tools/v2/compose-check/` (stubs, rendus `desk/`).

## 4. Preuves à la révision d'audit

| Niveau | Commande | Résultat |
| --- | --- | --- |
| JVM, dix modules V2 | `tools/v2/harness.sh test` | **341 / 341** (dont `experience-2027` 158) |
| Banc desktop, compilation des écrans | `tools/v2/compose-check/compose-check.sh types` | OK |
| Banc desktop, hôtes simulés | `compose-check.sh types-host` | OK |
| Banc desktop, parcours Compose | `compose-check.sh journeys` | **45 / 45** |
| Rendus relus | `RENDER_MAIN=demo2027.<X>RenderKt compose-check.sh render <dir> [dark]` (+ `DESK_WIDTH_DP=360 DESK_FONT_SCALE=2`) | Entraînement (21 vues), Aujourd'hui, Pédagogie : clair et sombre à cette révision ; 360 dp × 200 % au passage précédent |
| Base Cursor `cd806d6` (worktree détaché, banc de la référence) | mêmes commandes | `types` OK ; parcours 45 / 46 ; un parcours Robolectric écarté et nommé (voir §5, CL-08) |
| **Non exécuté** | Gradle Android, Robolectric, ART, émulateur, Galaxy, TalkBack réel | aucune affirmation Android |

Le banc desktop compile Compose Multiplatform 1.7.3 contre des stubs Android minimaux : c'est une preuve de types et
de comportement Compose, **pas** une compilation Android.

## 5. Écarts auto-déclarés

| ID | Écart | Catégorie | État à la révision d'audit |
| --- | --- | --- | --- |
| CL-01 | Deux palettes de blocs : Aujourd'hui (teintes de domaine) et séance / aperçu / partition (`primary`, `tertiary`…). « Travail » changeait de couleur d'un écran à l'autre et concurrençait l'accent de l'action principale | non-conformité objective (kit §1.5, §2) | **corrigé** : une seule `blockColor` (`Training2027.kt:93`) ; clair échauffement `#C26A1A` et retour au calme `#6F8399` pour ≥ 3:1 |
| CL-02 | Règle d'élévation du kit (« seule la barre d'action ») contredite par la barre de reprise, le panneau de sortie Outdoor et la carte héros | règle ambiguë | **règle clarifiée** (kit §4) |
| CL-03 | Tailles du chiffre dominant (28 / 40 / 44 sp), axes 10 sp, glyphes 24 sp absents de la table typographique | règle incomplète | **règle complétée** (kit §3, « tailles d'instrument ») |
| CL-04 | Teintes `Dawn` et `familyColor` en code mais absentes des exceptions du kit | règle incomplète | **règle complétée** (kit §2) |
| CL-05 | Références `fichier:ligne` du kit décalées (`Today2027`, `LocalSportHaptics`) | documentation | **corrigé** |
| CL-06 | `TimeRing` privé, nécessaire au chrono du test de course (R4) | contrat | **exposé `internal`**, aucun changement visuel (arbitrage A3) |
| CL-07 | Contenus pédagogiques non relus par un professionnel ; seuils du parcours d'apprentissage sans mesure d'usage | limite déclarée | ouvert (dit à l'écran et dans PEDAGOGY-2027) |
| CL-08 | Banc sur la base Cursor : `Health2027JourneyTest.revisionExclusion…` dépend de l'index de révisions SQLCipher ; `ExerciseSheet2027JourneyTest` de Cursor charge le vrai pack | limite du banc | ouvert ; relève de Robolectric / ART |
| CL-09 | `GlossaryLinks` garde ses motifs par identifiant de terme pour la durée du processus : un pack rechargé avec un terme renommé sous le même identifiant garderait l'ancien motif | défaut technique potentiel (faible) | ouvert ; le pack est chargé une fois par processus |
| CL-10 | Écrans 2027 adaptés par Work sur la base Cursor (cycle de vie du minuteur, runtime de séance, objectifs actifs via `GoalPrograms`, lecteurs Santé) : ces adaptations ne sont pas sur la branche Claude | divergence connue | à auditer sur la branche Cursor ; correctifs Galaxy d'Aujourd'hui (`cba8d41`) déjà repris |
| CL-11 | (post-audit) Une étape de course, marche, cardio, mobilité ou récupération au poids du corps affichait « Poids du corps » comme charge (aperçu, séance, partition, bilan, fiche) : vrai mais inutile | mineur | **corrigé après la révision d'audit** : `Prescription.loadShown` / `loadLineFr`, `Prescriptions.loadLineFr` ; un lest se dit toujours, `loadFr` garde la valeur exacte ([HANDOFF post-audit](../cursor/HANDOFF-CLAUDE-POST-AUDIT.md#cl-11---poids-du-corps--retiré-là-où-il-napprend-rien)) |
| CL-12 | (post-audit, trouvé à la revue R10–R12, RV-14) `ListRow` du kit tronquait titre et sous-titre à deux lignes avec « … » : à 360 dp × 200 %, les écrans R10 / R12 de Grok perdaient « Canada · Même nom ailleurs » et « l'ancien fond, s'il existe, est conservé » | **bloquant** (un fait caché) | **corrigé après la révision d'audit** : `ListRow` ne tronque plus ; `DesignSystemJourneyTest` (échoue sur l'ancien composant, passe sur le nouveau) ([HANDOFF post-audit](../cursor/HANDOFF-CLAUDE-POST-AUDIT.md#cl-12--listrow-ne-cache-plus-un-fait-derrière---)) |
| CL-13 | (revue passage 3, R10–R12 assemblés) `ListRow` centrait icône et chevron sur toute la hauteur d'une ligne devenue haute à 200 % : l'icône s'éloignait du titre | `89524b4d` : centrage sur la tête de la ligne (titre + première ligne du sous-titre), deux lignes inchangées ; `DesignSystemJourneyTest` en échec avant, vert après | Mineur |
| CL-14 | (R21, inventaire sur installation vierge) Santé vide disait « Rien n'a encore été reçu » alors que l'accueil ne lit qu'environ 35 jours (faux pour une archive plus ancienne), et « depuis le 8 sept.. » (double point) | « Aucune mesure reçue depuis le 8 septembre. » (espace insécable), titre « Vos mesures apparaîtront ici », corps qui renvoie aux mesures plus anciennes ; `HealthEngineTest` | Mineur (vérité) |
| CL-15 | (Santé longitudinale, rendus synthétiques) historique : puce d'échelle qui suivait le fil d'Ariane ; refus « archive changée ou trop dense » sans geste qui aboutisse ; périodes incomplètes présentées entières ; graduations superposées à 200 % ; accueil, nuit et séance trop denses proposant un « Réessayer » voué à l'échec | `ResolutionChoice.selected`, `HistoryRead.TooDense` + repli, `partialFr`, `compareFr`, graduations sans chevauchement, `SanteDense` ; `HealthHistoryTest`, `HealthHistory2027JourneyTest` | Mineur à majeur (lisibilité, vérité) |
| CL-16 | (fidélité du journal, L-ML-09) Entraînement comptait une séance arrêtée sans série comme séance de la semaine ; « Arrêtée » pour partielle et abandon ; bilan ambigu ; nom de séance coupé ; filtres `COMPLETED` qui effaceraient une PARTIAL et `else -> "Annulée"` | `ActivityOutcome` (7 états par nom, sémantique d'`ActivityFacts`, mots du journal) ; compteurs sans fusion ; consommateurs Experience migrés ; `ActivityOutcomesTest`, `JournalFidelity2027JourneyTest` | Majeur (vérité des compteurs) |

## 6. Contradictions contractuelles connues

- **MA-2026-10-12-06** (famille 12, `TeachingEngine` ↔ PEDAGOGY-2027) : proposition de frontière
  [PEDAGOGY-2027 §12](../contracts/PEDAGOGY-2027.md). Le lab annonce en `c3a1217` le remplacement des compteurs
  `109` / `202` par des invariants structurels : à vérifier par l'audit.
- Règle « poids du corps » : `ExerciseFactsBuilder.resistance` (fondée sur `Equipment.kind`) contre
  `equipment.isEmpty()` côté lab ; une seule doit survivre (même section).
- Noms de fichiers des livraisons Mistral Lab ≠ registre UI de Cursor : question de registre, voir
  [ARBITRAGES-UX-2027](ARBITRAGES-UX-2027.md).

## 7. Points de contrôle suggérés à l'audit

1. Aucune valeur inventée à l'écran (allure, charge, durée, score, transition) ; absence ≠ zéro.
2. Formatage unique : `Prescriptions`, `HumanDuration` ; aucun formatage maison d'une prescription.
3. Nouveaux paramètres d'écran tous avec valeur par défaut ; aucun hôte cassé.
4. Accessibilité technique : titres `heading()`, lignes fusionnées, actions alternatives aux gestes, cibles ≥ 48 dp,
   texte à 200 % sans mot coupé (`FitText`, `LabelAndTrailing`).
5. États : `Reading2027` / `Unavailable2027` avec relance réelle, jamais `error` pour une attente échouée.
6. Tests rejouables avec les commandes du §4 ; aucun test qui compte un catalogue.

## 8. Engagements

Claude corrige ses propres fichiers sur une révision postérieure, en citant l'identifiant de l'audit ; clarifie toute
règle du kit jugée ambiguë ; répond aux remarques esthétiques dans la revue ; ne modifie ni les branches des autres
agents, ni la révision d'audit.
