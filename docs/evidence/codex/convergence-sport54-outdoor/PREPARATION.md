# Préparation de convergence Sport 48–54 / Outdoor Android

**Réception actualisée : lire [ADDENDUM-LCL25.md](ADDENDUM-LCL25.md). Sport #22 et L-CL-25 remplacent les anciennes cibles de livraison ci-dessous ; l’état initial reste conservé comme preuve de reprise.**

18 octobre 2026. **PRÉPARATION DOCUMENTAIRE — NON INTÉGRÉE — PAS UNE QUALIFICATION PRODUIT.** Aucun moteur, modèle, adaptateur ou écran Android modifié. Claude conserve la direction Experience. Grok Bot conserve exclusivement Outdoor Android tant que #102 n'est pas livrée et qualifiée.

## État réellement vérifié et verrou de réception

| Référence | HEAD observé | Conclusion |
|---|---|---|
| Produit #99 Codex | `22b3f3ab9fe45b0ef941572e1017f4748850c5ef` | Livraison existante, ne pas recommencer |
| Fondation Work #95 | `f7602b1ae0a0705beafe95e2b8e7e75894ad93c7` | Base de #99 ; aucune écriture Work |
| Qualification #101 | `ec3874e8ca1f0604510d9bf2ae1d41c6ee25a203` | Inclut le correctif de test `53a675ec3a1965d5b4a8db0ad4a1d1dabf2cd2f1` |
| Outdoor Android #102 | `16adbffde51693e8258f76574eb0b6566e06a36a` | **Brouillon en cours**, livraison non acquise |
| Laboratoire Mistral #19 | `72880c98f989f38824181bbd22156ea4944ea302` | Code Sport 48–54 au `9e6cd3e251eca0aef041715dbb5a6edd2c38390e` ; seul HANDOFF change ensuite |
| Laboratoire Grok #21 | `381f4a59e342632b384e4ce37445b735ade4ab74` | G52–G55 ; intégration réservée à Grok Bot #102 |

Les deux comparaisons GitHub établissent les ascendances suivantes : #101 est descendant direct de #99, base commune exacte `22b3f3ab…` ; #102 est descendant de #101, base commune exacte `ec3874e8…`. #102 contient donc déjà le correctif de test, GK-I-01/02, L-CL-24 et la déclaration sans image de `swim_freestyle`. Ne pas les cherry-picker à nouveau lors de la réception.

Le checkpoint #102 au HEAD observé décrit : 52 tests du module `outdoor-follow`, 8 tests Android ciblés exécutés sur `9c2d25af…`, des modifications voix/instrumentation encore non commitées, une non-régression en cours et quatre échecs non attribués. Ce n'est pas une livraison qualifiée. Aucun test physique ou émulateur de cette branche n'y est acquis. Les permissions nouvelles et les constructions APK mentionnées dans son plan ne deviennent pas autorisées par ce document.

**Réception obligatoire avant tout port Android Codex :** vérifier les nouveaux HEAD, le checkpoint final, les SHA des exécutions, les anomalies résolues/acceptées explicitement et l'absence de travaux Outdoor non publiés nécessaires. Créer alors une branche de convergence propre depuis le HEAD réellement livré et qualifié ; vérifier encore `compare(#99, reçu)` et `compare(#101, reçu)`. Cette branche documentaire n'est pas la future branche de convergence.

## Sources lues et limites des preuves

AGENTS, PROJECT-LAWS, HANDOFF, DECISIONS, KNOWN_ISSUES du socle produit ; les instructions récentes du propriétaire priment les anciennes attributions Work. Contrats Mistral : `docs/contracts/SPORT-INTEGRATION-GUIDE.md`, SPORT52-CONTRIBUTION, SPORT53-PLANNING, SPORT54-BATTERIE au SHA de code ci-dessus ; source `SportDirector.kt`, `Engine.kt`, `SportIntegrationReadinessTest.kt` réellement lue. Inventaire/checkpoint Android Grok lus au SHA #102 observé.

Le reçu #101 distingue exactement : sur `22b3f3ab…`, c1 54/54, c2 9/9, c3 5/5, c4 compilation seulement, c5 54/55 ; après le correctif de test `53a675ec…`, c5 entier 55/55. Les c1–c4 n'ont pas été rejoués après ce changement exclusivement de test. Total rapporté : 123 JVM/Robolectric, 7 Python ; pas une campagne unique exécutée sur le HEAD documentaire `ec3874e8…`. Instrumentation compilée, non rejouée ; aucune preuve Galaxy.

Les 1532 JVM et 17 Robolectric annoncés par Mistral sont des preuves du laboratoire, pas de leur futur raccord au produit. Aucun test métier n'a été exécuté par Codex dans cette préparation. Aucun nouvel essai Maven ni installation n'est nécessaire pour lire ces sources.

## Ports nécessaires, sans réécriture du domaine

| Capacité | Produit observé | Raccord après réception qualifiée |
|---|---|---|
| Sport 52 | `Engine.contribution` utilise déjà `ActiveDuration.admissibleSeconds` mais transforme un rejet en durée zéro | Porter sélectivement la contribution prudente RPE de Sport 52, avec ses contre-épreuves. Conserver les filtres de provenance/revue et les séries réalisées. Ne jamais convertir un rejet en référence de performance |
| Sport 53 | Pas de `SportEngagement`, `SportPlanner` ou `Settings.timeZoneId` dans le socle lu | Importer les objets et le planner existants, ajouter les écritures validées au journal existant, lecture dans Snapshot, formulaire d'engagements et agenda dans les accès Sport/Coach existants |
| Sport 54 | `benchmark` et `test` existent déjà, `BenchmarkRun`/réducteur font autorité | Importer le moteur de batterie ; édition et reprise de batterie reliées au vrai parcours de test et aux résultats canoniques, sans seconde exécution du même protocole |
| Façade Sport | `CoachScreen` et `AppModel.start/deferCoach` appellent directement `Coach.build` | Un adaptateur de lecture autour de `SportDirector.overview` et `conversationTurn`, un état cohérent alimenté par Snapshot ; aucun deuxième Coach ou programme par objectif |
| G52–G55 | En cours d'intégration par Grok Bot #102 | Recevoir son module/runtime/panneau et ses preuves, sans les recréer ; vérifier seulement le raccord au journal et à Sport |
| Santé et journal | `Repository.saveActivity`, `ActivityFusion`, `OutdoorActivityLink`, Snapshot et import Santé existent | Préserver les identités, sources brutes, arbitrages, tombstones et consentements ; recalculer depuis le canonique après correction/réimport, pas depuis une copie parallèle |
| Illustrations | 201 entrées L-CL-24 + déclaration séparée de crawl | Ne modifier aucun verdict ni pose ; conserver contrôles de répartition, empreintes et couverture du catalogue |

Fichiers à examiner lors du port : `domain-model/Model.kt` (ajouts finaux optionnels uniquement, constructeurs Work préservés), `engine-core/{SportDirector,SportPlanner,AssessmentBatteryEngine,Engine,Journal}.kt`, `data-local/LocalStore.kt`, `app-ui/.../{AppModel,CoachScreen,CoachCyclePanels}.kt` et les hôtes benchmark/session existants. La fermeture des dépendances Mistral doit être calculée à partir des références réellement utilisées ; `BrickPrograms` est absent du socle lu, ne pas réimplémenter ses enchaînements. Aucun import global du Model ou du Coach de laboratoire : leurs divergences Work restent à examiner.

### Contrats de stockage proposés — non implémentés

1. Les engagements sont des entités métier du journal chiffré existant, avec identité stable, révisions, statut et exceptions datées. Aucun événement `activity` n'est écrit lors de la déclaration d'un cours. Types de récurrence, jours ISO, zone IANA, durée, validité et déplacements sont validés avant append, export et restauration. Les noms définitifs des nouveaux kinds seront fixés au port.
2. `Journal.kinds` énumère les types autorisés et ne contient pas encore engagements/batteries. Étendre ensemble validation, lecture Snapshot, intégrité des références, suppression, export/import, restauration et tests du journal. Ne pas écrire d'abord un kind rejeté par le validateur ; ne pas contourner ce dernier.
3. Une batterie conserve sa prescription, son ordre et ses cibles personnelles. Les résultats restent des `TestResult` canoniques. Une association batterie/épreuve/identifiant du test permet de fournir au moteur son `BatteryResult` sans stocker une seconde vérité de performance. Une correction ou suppression du test doit être reflétée au bilan ; une association manquante n'est pas remplacée par zéro. Examiner l'opération atomique existante de fin de benchmark avant d'ajouter un lien.
4. Sauvegarde/restauration : conserver les anciens champs absents et les anciennes données lisibles ; tester nouveaux kinds et références dans le format existant, sans supposer que changer la version de base est requis. Un échec d'intégrité doit refuser le lot sans écriture partielle. Pas de migration destructive ni de version applicative changée.
5. Le fuseau du planning est explicite : conserver le null historique UTC, proposer celui de l'appareil pour une configuration nouvelle sans réinterpréter silencieusement les données anciennes. Fuseau du club et fuseau des fenêtres utilisateur sont distincts ; tester changement d'heure et déplacements.

### Contrat d'orchestration proposé — non implémenté

`SportDirector` délègue déjà Coach, planner, séance à la demande, conversation et batteries. L'adaptateur Android doit construire un seul instantané cohérent (journal visible, tous objectifs actifs, réglages, douleurs, matériel, engagements, résultats) et un instant horodaté injecté. Calcul hors du fil principal, résultat publié seulement si la révision est toujours courante. Recalcul après fin/correction/suppression d'activité, import, changement d'objectif, douleur, disponibilité, engagement ou résultat de batterie.

`AppModel.start` et `deferCoach` revalident actuellement les candidats depuis Coach/Engine : brancher la façade d'affichage seule laisserait les propositions du planner impossibles à démarrer ou permettrait une proposition périmée. Étendre la validation de démarrage sur la source réelle de proposition et la révision courante, en conservant les gardes d'inventaire, d'allure et de douleur. Les modifications passent par les ajustements sûrs existants ; une suggestion recalculée ne modifie jamais une séance déjà réalisée. Plusieurs objectifs contribuent à une trajectoire, pas à plusieurs programmes concurrents.

Affichage candidat à la revue Claude : agenda avec cours, exceptions et propositions expliquées ; procédure/bilan par épreuve ; raison de l'adaptation de la prochaine séance ; charge et incertitudes dites. Aucun nouvel univers visuel, aucun menu arbitrairement restructuré. Pas de Google/Samsung Calendar.

## Défauts et interactions déjà identifiés statiquement

- `EngineTest.contentIntegrityAndCompleteness` exige littéralement **201 exercices** alors que le catalogue courant et sa couverture explicite comptent **202**. Incohérence statique certaine ; le résultat d'exécution/base reste à confirmer par Grok. Après réception, conserver un vrai test d'intégrité du catalogue et la distinction snapshot/catalogue, plutôt que supprimer le test.
- `EnduranceProgressTest.knownDistanceRemainsAValidDistanceRecordWhenDurationIsUnknown` exige qu'une distance connue reste un record de distance sans inventer d'allure. Le garde global ajouté dans `EnduranceProgress.point` retourne toutes les mesures nulles dès qu'ActiveDuration rejette l'absence totale de durée. Cela confond validité de la distance et admissibilité de l'allure. Correction recommandée après réception : dissocier les métriques manquantes des rejets explicites (trous, pauses course sans mesure, incohérence) tout en maintenant les exclusions Outdoor/non vérifiées ; garder la contre-épreuve existante. Aucun patch concurrent appliqué pendant l'enquête Grok.
- `Snapshot.input` exclut déjà les traces Outdoor à relire. Le repli RPE Sport 52 ne doit pas réintroduire une trace non qualifiée comme performance vérifiée ; expliciter la fatigue incertaine, conserver l'exclusion de continuité et comparer les faits admissibles. Tester séparément le rejet du moteur et la frontière d'entrée Android.
- Les échecs `CapacitiesJourneyTest.unfinishedFuture…` et `HealthMappingTest.manifestDeclares…` signalés par #102 restent sans attribution démontrée dans le checkpoint lu. Aucune assertion affaiblie, permission ajoutée ou cause attribuée à Grok par cette préparation.

## Six chaînes de qualification à raccorder au vrai produit

| Chaîne et vraie frontière | Scénario reproductible | Garanties / contre-épreuves |
|---|---|---|
| 1 — Snapshot → SportDirector → démarrage → réducteur de séance → Repository → recalcul | Objectifs course/tractions/grip simultanés ; références et matériel synthétiques admissibles ; proposition complète ; réalisation partielle puis fin ; réouverture du dépôt ; nouvelle proposition | Une trajectoire ; échauffement/travail/retour, charge/convention, repos, tempo/RIR selon prescription ; chaque étape de course a son allure sourcée ; un seul réalisé ; adaptation fondée sur les nouveaux faits. Sans référence VMA : limitation expliquée, aucune cible transformée en allure |
| 2 — Formulaire engagements → journal → planner → séance réelle | Deux clubs Paris mardi/jeudi, déplacement daté du jeudi, fenêtre utilisateur bornée ; suspension/annulation et relance froide ; cas de changement d'heure | Cours ≠ activité ; aucune fatigue créée ; pas de chevauchement ni dépassement de fenêtre ; raisons des écarts ; aucune dette ni semaine imposée ; réglages historiques non réinterprétés |
| 3 — Batterie → BenchmarkPlanning/Run/Reducer → test canonique → bilan | Luc Léger/tractions/gainage, préparation et effort maximal précédant seulement l'épreuve suivante ; interruption après des résultats partiels ; reprise après réouverture ; correction d'un résultat puis comparaison ultérieure | Non effectué ≠ zéro/échec ; lien unique par tentative ; provenance/conditions/protocole conservés ; récupération déclarée ≠ preuve de repos ; comparaison même protocole ; aucun score global ; protocole inconnu et douleur refusés |
| 4 — Guidage #102 → même acquisition GPS → trace → journal → façade | Reprendre les fixtures de Grok : sortie préparée, fixes synthétiques admissibles, pause/reprise/fin, confirmation puis réouverture/réconfirmation et réimport lié | Aucun second GPS ni journal ; distance de guidage ≠ distance enregistrée ; actif ≠ écoulé ; interruptions conservées ; un seul canonique et lien source ; recalcul sportif sans VMA inventée ; sauvegarde chiffrée/absence de permission/GK-I-01/02 conservées |
| 5 — Catalogue/parcours → fiche réelle | Exercice authored admis, exercice historique NONE et crawl déclaré sans image ; tailles de texte existantes ; retour au parcours | 44 admissions/63 empreintes intactes ; aucune 3D/animation sur non-admis ; texte de la fiche sélectionné dans sa section pour éviter la duplication pédagogique corrigée par 53a675ec ; consignes toujours accessibles |
| 6 — Santé/Outdoor → import → fusion/correction → journal → Sport | Données incomplètes, deux réimports, correction manuelle dont null explicite, import tardif et suppression source ; export/restauration sur fixture dédiée | Identité/source/domaines conservés, pas de doublon ni remplissage d'un null corrigé ; chronologie sur date réelle ; historique dédupliqué ; lacune ≠ zéro ; référence sportive jamais fabriquée |

Réutiliser avant d'ajouter : `SportIntegrationReadinessTest`, `ContributionCoherenceTest`, `SportPlannerTest`, `AssessmentBatteryTest` du laboratoire ; `CoachCycleJourneyTest`, `CoachJourneyTest`, `OnDemandJournalStartTest`, `BenchmarkJourneyTest`, `RunningBenchmarkJourneyTest`, `OutdoorJournalJourneyTest`, `OutdoorJournalUiTest`, `ExerciseIllustration2027JourneyTest`, `HealthPortableRecoveryTest` du produit ; puis les suites guidage de #102. Les tests Android d'intégration restent nécessaires : les tests de façade du laboratoire ne prouvent pas persistance, navigation, démarrage ou restauration produit.

Exécution future : d'abord compilation stricte et suites ciblées touchées, puis ces six chaînes et les régressions transversales ; pas de campagne générale répétée ni de `assemble` automatique. Un reçu doit distinguer SHA source exact, JVM, Robolectric, compilation androidTest, instrumentation exécutée et Galaxy. Conserver les journaux techniques non sensibles ; pas de coordonnées ou données de santé dans les preuves publiées.

## Réception Experience et recette Galaxy future

Relais à Claude : parcours fonctionnels réellement branchés, raisons et inconnues affichables, sections d'engagement et de batterie, possibilité de réutiliser/restyler les adaptateurs ; aucune admission graphique nouvelle. Les présentations provisoires restent candidates, pas des décisions Experience acquises.

Après autorisation spécifique d'une future grosse bêta, regrouper la recette Galaxy en quatre parcours : (1) objectifs multiples/séance/club/recalcul ; (2) batterie interrompue/reprise et comparaison ; (3) sortie préparée/hors ligne/guidage/pause/fin/journal ; (4) Santé/corrections/restauration et fiches avec/sans image. Observer lisibilité/gestes, voix disponible ou raison d'absence, haptique effectivement possible, cycle de vie et confidentialité. Compilation verte ≠ bêta prête. Aucune nouvelle APK utilisateur ou signature autorisée par cette préparation.

## Checkpoint de ce lot

Produit : cette préparation et un relevé des références, publiés sur branche documentaire Codex distincte. Développé : **aucun code de production ou test Kotlin** ; scénarios et contrats candidats seulement. Tests métier compilés/exécutés ici : **aucun**. Vérifications effectuées : lecture des sources/contrats et reçus aux SHA fixés, comparaisons d'ascendance GitHub, vérification que le seul commit Mistral après la livraison de code modifie HANDOFF, comparaison des garde-fous aux tests existants. Vérification finale des HEAD avant publication consignée dans `references.json` ; leur évolution ne vaut pas livraison.

Bloquant réel : la livraison et la qualification finales de #102, explicitement demandées avant convergence. Les accès Maven de l'ancien environnement ne sont pas retentés. Le statut ouvert/draft seul ne suffit pas à conclure : le checkpoint explicite « en cours » et les travaux non publiés ont aussi été vérifiés. Une réception partielle ne doit pas être présentée comme livraison complète.

Prochaine action : recevoir le checkpoint final et le SHA qualifié de #102 ; vérifier nouveaux commits et ancêtres ; créer la branche propre depuis ce SHA ; porter sélectivement Sport 52–54 et SportDirector, puis prouver les six chaînes. Dépendance : Grok Bot pour #102 et la qualification croisée ; Mistral pour les capacités déjà livrées, sans lui refaire son moteur. Aucun travail demandé au propriétaire en dehors d'une future décision réservée ou de l'autorisation de bêta.
