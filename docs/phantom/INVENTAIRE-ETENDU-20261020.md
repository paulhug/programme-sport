> Actualisation PHANTOM-02 : PHANTOM-01 est désormais qualifiée sur hôte au SHA `2e9f824f40a000e06498dca86501eaa338a64b19` (3577 tests, run39406331180). Les réserves CI du relevé63 ci-dessous sont historiques. Les écarts réellement constatés, leurs raccords et les niveaux de preuve actuels sont dans [PHANTOM-02](PHANTOM-02.md). Les [propositions F7–F11](PROPOSITIONS-PHANTOM-02.md) restent non adoptées.

# Inventaire étendu — PHANTOM, checkpoint63

Base de lecture Android : `dd72176364d17ecb5ac2438422274d48cdbc50b7`. Le checkpoint63 ajoute le raccord CV-JOURNAL-10/11 ; il ne qualifie pas Android. Les états ci-dessous complètent `PERIMETRE-20261020.md` et les 72 décisions, sans remplacer leurs preuves par un verdict global.

## Écarts refermés depuis le relevé63 — réception PHANTOM-02

Cette table actualise les sous-capacités vérifiées ; les seize lignes historiques plus bas conservent leur date de lecture. Leurs anciennes mentions « non qualifié » ne décrivent plus le socle courant.

| Sous-capacité | État actuel vérifiable | Réserve restante |
|---|---|---|
| Choix/reprise de séance et restauration depuis Profil | PHANTOM-01 reçue sur2e9f824f, run39406331180, 3577 tests hôtes ; checkpoints65–67 | ART de restauration SAF et Galaxy distincts |
| Titres adaptés, sources d’allure, HYROX, prescriptions au bilan | A au niveau ciblé hôte sur9a953512, run39427981177, classes SessionPresentationContinuity/SessionChange/PhantomSessionJourney | Gate complet du lot corrigé à recevoir ; aucun chronométrage physique déduit |
| Consignes kettlebell/haltères et fente | A hôte, EquipmentPedagogyReceptionTest2/2 sur9a953512 | Admissions et figures inchangées ; revue physique séparée |
| Carte vérifiée, couverture partielle, retour après modification | A hôte, OfflineMapJourney/OfflineCoveragePresentation/OutdoorOfflineCoverage verts sur9a953512 | Téléchargement réel long, mode avion, GPU et terrain restent G |
| Séance/notification/recréation native | A ART surf0b0ac95 et4cece225, test de séance réussi dans les deux recettes | Recherche/recréation1/2 au second passage ; diagnostic74, pas de qualification native générale |
| Nouvelles capacités visibles F7–F11 | F : études de réutilisation et coût dans PROPOSITIONS-PHANTOM-02.md | Aucun code ni adoption ; ne pas les compter comme fonctions livrées |

Le gate73 s’est arrêté sur un golden historique (2345/2346), avant app-ui complète. Le correctif75 est uniquement dans le sérialiseur de test et ses contre-épreuves ; les snapshots restent inchangés. **Gate76 reçu :3588/3588 surd02e6d0b,572 classes,1391 app-ui ; natif74 partiel avec un verrou SQLite et diagnostic77 sans exécution associée au relevé78.** Suivre [PHANTOM-02](PHANTOM-02.md) et HANDOFF pour son reçu, pas les suites historiques ci-dessous. Les 186 branches recensées ne sont toujours pas présentées comme186 branches entièrement auditées.

## Sources et méthode

Le relevé `INVENTAIRE-SOURCES-20261020.json` contient **186 branches et 58 PR fermées** du produit, avec leurs SHA. Les deux pages de branches ont été parcourues ; la seconde contient 86 éléments. Les PR fermées du laboratoire renvoient une liste vide. Ce recensement de références n'est pas une inspection exhaustive de tout leur code.

Documents effectivement lus : inventaire des **16 familles** sur `coordination` à `433c5dbd6563495739628779f2509d6db6914648` (`docs/INVENTAIRE-FONCTIONNEL-EXPERIENCE-2027.md`), ancien `handoff/grok/HANDOFF.md` à `84bd0f0b94f46d9de7a6953c2035f13852140c13`, contrat `SPORT-CANONICAL-RECEPTION.md` du laboratoire #35 à `612d9d57bc7242ac9e3e1e731d1e1bae290ee224`, issue #2, HANDOFF produit, contrats Experience et registre CV. Claude est toujours à `dabe4ec655cea975d9e5e496c67b638244375ab7`. Les cases vides de l'inventaire historique ne sont pas des preuves d'absence du produit.

A : accessible, avec preuve nommée sur son SHA ; B : partiellement utilisable ou réception encore à qualifier ; C : code laboratoire non reçu ; D : décision approuvée sans développement correspondant ; E : ancienne idée non adoptée ou explicitement exclue ; F : nouvelle proposition non adoptée ; G : dépendance externe/matérielle. « Présent » décrit la lecture du code, pas une exécution de l'écran.

## Vérification des familles, au-delà de la première sélection

Les chemins `adaptive/`, `core/`, `experience/` désignent respectivement `app-ui/src/main/kotlin/com/programmesport/adaptive/`, `engine-core/src/main/kotlin/com/programmesport/`, `experience-2027/src/main/kotlin/com/programmesport/experience/`. Les noms de tests sont des classes existantes, **pas des tests exécutés pendant cet audit**.

| Famille historique | Parcours et code vérifiés | État réel et suite |
|---|---|---|
| 1. Coach multi-objectifs | `adaptive/CoachScreen.kt` appelle `SportDirector.overview` ; `core/Coach.kt` assemble course, force, récupération, HYROX, grip et enchaînements. `GoalProgramsScreen` ouvre la feuille de route du programme et ses objectifs canoniques. Tests `GoalProgramComposerJourneyTest`, `CoachJourneyTest`. | A sur base Oki144 ; B pour PHANTOM-01. Ne pas recréer un Coach ni traiter les anciens programmes comme un port manquant. |
| 2. Course et tests | `RunningProgramsScreen`, `RunningGoalsScreen`, `RunningGoalRealizedRuns`, `BenchmarkScreens`, `core/RunTrainingZones.kt`. | A/B. Course réelle distincte de test standardisé ; Cooper ne prescrit toujours aucune zone. L'estimation laboratoire n'est pas un raccord à activer contre cette décision. |
| 3. Force, poids du corps, préhension | `ExerciseGoalForm`, `LiveSessionEditor`, `Screens.kt` montrent charge, RIR et blocs ; `Coach.kt` appelle réellement `GripPrograms.build`. | A/B. La préhension n'est pas seulement une classe oubliée. La première prise de repères reste reliée à Programmes. Recette physique des charges/conventions encore G. |
| 4. HYROX | `Coach.kt` appelle `HyroxPrograms.build` ; `SessionOnDemand.kt` réutilise `HyroxPrograms.explain`. `HyroxChain` appartient au moteur canonique. Tests `HyroxProgramsTest`, `SessionSwitchTypedJourneyTest`. | A/B. Moteur et choix de séance présents ; garder confirmation et revalidation. Pas de second moteur de stations. Le chronométrage physique des transitions ne découle pas de la présence de ces classes. |
| 5. Multisport et longue distance | `Coach.kt` appelle `BrickPrograms.build` et `LongDistanceCalibration.calibrate` ; `MultisportOnDemand` ; tests `Multisport49HostTest`, `Multisport49JourneyTest`. | A/B. Enchaînements et calibrage existent. Cela ne prouve pas une recette Ironman physique, ni une mesure automatique de nage. Pas de réimport global du laboratoire. |
| 6. Outdoor | `RoutePlanner`, `OfflineMapPanel`, `OutdoorRecordingRuntime`, `OutdoorGuidanceLive2027` ; tests `OutdoorStagesJourneyTest`, `OutdoorRecordingOpenJourneyTest`. | A/B/G. Préparation, GPX multipartie, guidage et GPS uniques déjà reçus. CV-OUTDOOR-15 reste à vérifier au niveau des mots et de la couverture réelle ; fournisseur/réseau/terrain distincts du code. |
| 7. Récupération | `core/Coach.kt` appelle `CoachRecovery.review`, bloque le travail difficile et expose `recovery` ; `CoachScreen.kt` affiche ces lignes. | A/B. Ce n'est pas un moteur laboratoire isolé. Ne pas inventer sommeil, douleur ou état clinique. La valeur physiologique et le confort d'usage exigent une recette distincte. |
| 8. Santé et capteurs | `HealthHistoryHost2027`, `HealthPendingImport`, `HealthAutoPreferences`, registre v2 et reçus de canal. | A/B/G. Santé déjà reliée à la base canonique. SDK Samsung officiel et appareil restent bloquants ; montres/capteurs cités sous réserve d'API ne deviennent pas une fonction Bluetooth adoptée par déduction. |
| 9. Séance en cours | `LiveSessionEditor`, `LiveSessionBar2027`, Main et service existants ; `LiveSessionNavigationStateTest`, tests Activity natifs. | A/B. Édition des étapes futures, résultats conservés, repos et reprise existent. PHANTOM-01 est écrit, non qualifié. Recréation native corrigée mais pas encore reçue sur ART. |
| 10. Planning et clubs | `SportPlanningBinding`, `Planning2027`, `SportPlanningScreen` ; tests `PlanningCivilCorrectionJourneyTest`, `PlanningUndoReceiptJourneyTest`, `PlanningGoalsTyped2027JourneyTest`. | A/B. Budgets, occurrences, refus, correction d'heure et Undo déjà reçus. Les mentions historiques jour/semaine/mois ne prouvent pas à elles seules l'adoption d'un nouvel agenda mensuel autonome. |
| 11. Navigation et accessibilité | `MainActivity`, destinations produit, scènes 2027 ; recherche et parcours natifs existants. | A/B/G. Les hubs, recherche et retour sont présents ; 200 %, TalkBack et Galaxy restent à recevoir par parcours. Pas de nouvelle direction artistique. |
| 12. Pédagogie | `ExerciseDetails`, `ExerciseSheet2027`, `ExerciseIllustration2027`, `ExerciseExplorer2027`. | A/B. Les démonstrations admises restent gelées ; le crawl sans admission ne devient pas illustré. Les derniers détails des guides se vérifient dans CV-GUIDES, sans relancer l'atelier. |
| 13. Journal, analyses, exports | `ActivityFormCorrection`, `ProgressUniverse`, `OutdoorJournal`, `LocalStore`, `OutdoorTraceBackup`. | A/B. Analyses et corrections existent. **D constaté au départ pour le reçu typé et l'entrée Profil de CV-JOURNAL-10 ; développé dans ce checkpoint, désormais B jusqu'à réception Android.** Aucun journal supplémentaire. |
| 14. Culture et citations | `EditorialLibrary2027`, `ClaudeEditorialBinding`, `TodayEditorial`, migrations et favoris ; tests `EditorialPersistenceTest`, `EditorialExportRelayTest`. | A/B pour corpus Android ; C/E pour moteur aléatoire éditorial externe. Son existence ne l'autorise ni à remplacer la sélection durable ni à importer des contenus sans provenance/droits. |
| 15. Sécurité et sauvegardes | `EncryptedBackup`, `EncryptedOutingPersistence`, transactions de `LocalStore` ; tests `OutdoorRestorePublicationTest`, `OutdoorTraceBackupTest`. | A/B/G. Garanties déjà développées ; le présent lot change le résultat de présentation, pas crypto/format. SEC-O2 reste un arbitrage explicite, pas une migration à improviser. |
| 16. Intégration et matériel | workflows stricts, reçus hôtes/natifs, `AssistantRuntimeEvidence`, SDK conditionnels. | G. Aucun résultat PHANTOM-01 Android ; check-run inaccessible via connecteur. Samsung, poids IA et Galaxy ne sont pas remplacés par un mock ou un reçu hôte. |

La qualification Oki144 concerne `57316d6220ae565f99b860b64b6275d28b142c26` (compilation, 2112 JVM et 1375 app-ui). Elle ne qualifie ni `dd721763` ni le checkpoint63. Les preuves par classe du registre CV restent les références pour les acquis ; aucune ligne de cette table ne certifie toute une famille.

## Historique : ne pas fabriquer de chantiers

- PR9 `49b50bb7…`, fermée **sans fusion**, est explicitement abandonnée dans le HANDOFF Grok ; PR10 `c25aff04…` et les raccords ultérieurs la remplacent. Son ancien défaut ne doit pas être réintroduit ou compté comme livraison manquante.
- PR54 (éditorial), 58 (audio), 59/60 (GPX/Outdoor), 65 (confirmations), 72 (UX), 76 (caméra), 77 (restauration), 79/80 (admissions/séance), 84/87 (libre/historique) et 90/94 (convergence/attentes) sont historiquement fusionnées. Leur statut sert à orienter la lecture ; les chemins ci-dessus confirment des raccords actuels, sans prétendre que chaque ancienne ligne est inchangée.
- `SportFacts` est **explicitement non candidat canonique** dans #35 : E, pas C à importer. Les politiques Android de faits vérifiés, continuité et Léger/Cooper restent plus strictes que certaines versions du laboratoire.
- L-GK07 est une note de rôles ; une branche de passation n'est pas une fonctionnalité. Les nombreuses branches de qualification du relevé ne créent aucun travail produit supplémentaire.
- YouTube Music et observation céleste/gyroscope dans l'issue #2 sont des exemples de pistes : **E, non adoptées**. Le calendrier de l'issue ne remplace pas la décision normative du 20 octobre.
- Il reste à examiner individuellement certains détails des anciennes branches. Aucun D supplémentaire n'est affirmé sur la seule absence d'un résultat de recherche ou sur une case vide du document historique.

## Nouvelles propositions candidates : approfondissement, aucun code produit ajouté

F1/F2/F3 restent en attente. F1 doit préserver le jeton de revalidation et le retour à l'intention ; un simple état « prérequis satisfaits » ne peut autoriser le départ. F2 doit comparer deux projections de la **même révision**, invalider l'aperçu si le journal change et ne jamais persister une simulation. F3 doit distinguer fraîcheur GPS, carte rendue et position réelle : aucun diagnostic de décalage matériel à partir du seul émulateur. Ces trois invariants deviennent des critères de prototype, pas des décisions acquises.

**F4 — Pédagogie : répétition à blanc d'une consigne.** Avant une séance nouvelle, relire une étape et sa démonstration admise sans démarrer de séance ni chronomètre. Valeur : comprendre le geste avant d'avoir les mains occupées. Réutiliser `ExerciseDetails` et l'étape déjà prescrite ; un état de navigation temporaire suffirait. Coût faible/moyen, pas réseau ni permission. Risque : confusion avec une série effectuée ; contre-épreuve indispensable : aucun `SetResult`, aucune activité et aucun progrès après fermeture/recréation. Alternative : améliorer le lien actuel vers la fiche. **À arbitrer : la fiche existe déjà ; la nouveauté est un mode explicitement sans enregistrement, pas une nouvelle bibliothèque.**

**F5 — Course : comparaison de deux courses réellement comparables.** La série `realized:run` existe ; proposition distincte : choisir deux entrées et expliquer pourquoi leur comparaison est admise ou refusée (distance, durée active, pauses, provenance). Réutiliser `RunningGoalRealizedRuns` et les mêmes critères, sans score de performance estimé ni segment GPS reconstitué. Coût moyen ; calcul local borné à deux faits, pas de nouvelle base. Risques : météo/terrain inconnus et assimilation d'une durée écoulée à du continu. Contre-épreuves : course interrompue, correction ultérieure, suppression de l'une des entrées, distance manquante. Alternative : liens actuels vers les deux fiches. **Non adopté ; aucune mesure de gain physique ne serait revendiquée.**

**F6 — Santé : expliquer un désaccord entre deux sources à une date choisie.** Montrer les valeurs et provenances déjà conservées, l'intervalle lu et la règle canonique retenue, sans diagnostic médical ni fusion supplémentaire. Réutiliser l'archive v2 et les reçus de canal ; aucune nouvelle lecture réseau automatique. Coût moyen/fort selon les index disponibles ; examen de l'exposition actuelle nécessaire avant prototype pour éviter de refaire l'écran des sources. Risques : unités/périodes différentes, données sensibles, faux arbitrage de fiabilité. Contre-épreuves : unités incompatibles, trou non lu, révision retenue, révocation. Alternative : accès direct au détail de provenance existant. **Proposition à instruire, pas dépendance de la bêta.**

## Ordre de poursuite

1. Recevoir PHANTOM-01 et le seul lot63 sur un SHA figé : compilation stricte puis ciblés listés au checkpoint. Pas empiler un troisième lot de code avant cette réception.
2. Obtenir le texte exact de l'annotation GitHub par un accès autorisé ; sans lui, cause inconnue et aucun redéclenchement identique.
3. Continuer la lecture des écarts CV-OUTDOOR-15 et CV-GUIDES avant de décider un prochain raccord ; ne pas confondre défaut de texte et absence du moteur.
4. Préparer recette ART de restauration SAF/annulation/recréation et reprendre les deux scénarios Activity existants. Galaxy/Samsung/IA restent des interventions extérieures distinctes.
