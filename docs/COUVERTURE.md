# Couverture cumulative — cycle méga-bêta en développement

> Cycle actif après le run49 : [matrice unique de la directive](samsung-health/MATRICE-DIRECTIVE-RUN49.md).
> Les éléments historiques ci-dessous décrivent l’existant ; ils ne constituent pas une validation
> Galaxy des nouveaux imports, corrections ou sauvegardes.


État du 19 septembre 2026 : la dernière livraison reste **0.31.0/code41**. Les sections historiques ci-dessous sont datées implicitement par leur version ; elles ne constituent pas une preuve pour le candidat courant. Les limites actuelles figurent dans `../KNOWN_ISSUES.md` et le SHA de reprise dans `../HANDOFF.md`.

## Extension actuelle, sans déclaration de livraison

| Domaine | Extension du cycle | Preuve / limite actuelle |
| --- | --- | --- |
| Programme multi-objectifs | Composition libre, rattachement, ordre, exceptions, brouillon, validation fixe ; création conversationnelle et pause de programme | Parcours natifs API 34/36 et tests transactionnels ; nouveaux outils conversationnels en gate |
| Orchestrateur local | Contrat JSON typé, contexte court, neuf compétences, navigation canonique, propositions confirmées | Quatre modèles comparés sur CPU ; sorties réelles rejouées ; essai téléphone ouvert |
| Mémoire | FTS4 du journal chiffré, métadonnées portables, dates/distances, anciens fils et pages de faits | Migration Room 18 et tests API 34/36 ; aucune rétention arbitraire ; recherche lexicale |
| Sécurité | Validation système indépendante pour actions sensibles ; pas d’outil réseau générique pour le LLM | Tests des permis, rejouabilité et expiration ; biométrie/Keystore physiques ouverts |
| Cloud facultatif | Réservations/plafond chiffrés durables, refus par défaut, consentement Santé séparé | Transport et activation utilisateur non livrés ; aucun coût engagé |
| UI | Niveaux de détail indépendants du moteur, accès Assistant, palette contrastée, formulaires et historique lisibles | Captures du compositeur relues ; tests UI ; polices/accessibilité téléphone ouvertes |
| Connaissances | 35 fiches versionnées avec sources, dates, licences, limites ; magasin signé/rollback | Bibliothèque embarquée ; canal distant et éditeur non configurés |
| Intégrations | Health Connect réel conservé ; import TCX, rapprochement idempotent et conflits explicites | Samsung direct/OAuth Strava externes non activés ; aucun connecteur fictif |
| Gros historiques | Projections ciblées, parcours et conversations paginés, recherche ancienne | Calcul sportif encore en mémoire ; performance matérielle non mesurée |
| Livraison | Aucun changement d’identité ni de certificat ; commits réguliers | Pas de nouvelle bêta avant gate exact et APK signé vérifié |

Aucun pourcentage de conformité n’est déduit du nombre de commits ou de tests. Les exigences V1 ouvertes ci-dessous ne sont pas annulées par ces extensions.

Référence de travail : cahier des charges **1.9.1**, lu intégralement avant le prompt de lancement, puis prompt lu intégralement. Cet inventaire ne remplace pas la matrice exhaustive des paragraphes de la V1. La hiérarchie du cahier des charges demeure applicable : les formulations anciennes supplantées ne sont pas réintroduites.

La première session de travail a été interrompue et ses fichiers locaux ont disparu avant sauvegarde. L’incrément ci-joint est la reconstruction sauvegardée. Les annexes ont été remises à disposition. Le cahier des charges et le prompt, précédemment lus, ont été récupérés en 0.4.3 et sont conservés sans modification dans `docs/specification`, avec leurs empreintes dans `SOURCES_FOURNIES.json`. La traçabilité exhaustive paragraphe par paragraphe reste une porte de validation de la V1.

## Fonctions réalisées et contrôles associés

| Exigence | Implémentation | Vérification |
| --- | --- | --- |
| Android natif, français, hors ligne | Compose, Room, 5 onglets, thème clair/sombre/système | Construction APK et parcours UI ; voir recette pour résultat réel |
| Modules séparés | 6 modules Gradle, moteur JVM sans dépendance Android | Compilation séparée et tests JVM |
| Historique vide sans invention | Aucun seed utilisateur automatique | `emptyJournalDoesNotInventPerformanceAndNavigationWorks` |
| Charges non ambiguës | Types BW / total barre / paire / machine / masse ajoutée / bande | `unknownTareIsNeverAFullBarLoad`, `catalogueRangeDoesNotCreateInventedIncrements` |
| Allures sur tous les blocs de course | Course filtrée si allure inconnue | `runNeedsAnExplicitPaceEvenDuringWarmup` |
| Échauffement, travail, retour au calme | Validateur de prescription et preview complète | `contentIntegrityAndCompleteness`, `incompletePrescriptionIsBlocked` |
| Quantités par côté | Champ explicite et garde dans le validateur | `unilateralQuantitiesMustBeExplicit` |
| Réalisé séparé des cibles | Formulaire vide, RIR réel facultatif | `actualRirIsNeverCopiedFromTheTarget`, parcours UI |
| Pas de validation par minuteur | Réducteur d’états pur | `timerCannotValidateAnything`, `fullSessionNeedsAnExplicitFinish` |
| Pause, occupation, retour, fin partielle | Actions idempotentes, transactions | `occupiedStepCanBeReturnedTo`, `earlyStopOnlyCountsValidatedSteps` |
| Reprise de séance | État Room et timer monotone / reboot | `serializedSessionResumesWithoutFabricatingResults`, `rebootUsesClampedWallFallback` |
| Stimulus du réalisé uniquement | Exclusion échauffement / cooldown ; prorata des cibles | `warmupDoesNotBuildStrength`, `oneRepetitionIsNotAWholePrescribedSet` |
| Référence exploitable avant une séance exigeante | Référence de travail principal sur le même exercice, sans douleur ni technique dégradée | Tests du moteur couvrant un échauffement seul et une référence d’un autre exercice |
| Décroissance continue | Horloge injectée et demi-vies | `coverageDecaysContinuouslyAcrossWeekBoundary` |
| Refus sans dette | Repos neutre, aucune écriture d’opportunité | `refusalDoesNotCreateDebtOrMutateInput`, `viewingDecisionsDoesNotCountOpportunities` |
| Spécificité de la course | Aucune conversion natation/vélo vers course spécifique | `swimmingNeverBecomesRunningSpecificity` |
| Recalcul 30 / 90 / 365 jours | Tri stable et idempotence | `replayIsOrderIndependentAcrossThirtyNinetyAnd365Days` |
| Douleurs et restrictions | Silhouette avant/arrière, liste zone/côté et suivi facultatif ; pause et filtrage | `redFlagBlocksEveryAlternative`, `aPainSignalPausesTheLiveSessionInTheSameTransaction` |
| Douleur résolue | Ne bloque plus la sélection | `resolvedPainDoesNotBlockForever` |
| Activités manuelles multisport | Sport, date/fuseau, durée, distance, RPE, charge portée | Validation formulaire ; inconnus conservés |
| Source et doublons | Identifiant de source ; proximité demande arbitrage | `sourceIdentifiersAreIdempotenceKeys`, test Room |
| Corrections non destructrices | Journal append-only + heads | `correctedActivityReplacesOldContribution` |
| Objectifs éditables | Cible, unité, priorité, échéance, référence et statuts | Validation de sauvegarde ; parcours à recetter sur téléphone |
| Mesures et BIA | Date/source, origine estimée distincte | `historicalWeightIsNotTodaysWeight` |
| Historique et courbes | 7/28/90/180/365 jours et totalité | Test graphique UI ; aucune imputation |
| Progression de charge conservatrice | Conseil et application dans une nouvelle proposition ; exercice/matériel/prescription comparables, incréments confirmés | `ExerciseProgressTest`, `PrescriptionPlanningTest`, `PlanningJourneyTest` |
| Projections prudente/centrale/favorable | Pentes robustes ; seuils d’abstention | Tests `projection…` |
| Sauvegarde complète / vérification / restauration | JSON versionné, transaction, CSV | `exportResetRestoreReplaysTheExactDatabase`, `failedRestoreLeavesTheDatabaseUntouched` |
| Cohérence des séances restaurées | Identifiants et doses contrôlés, temps non négatifs, compatibilité du pack pour une séance active | `malformedTimerCannotPassBackupInspection` ; garde de compatibilité dans le modèle d’interface |
| Migrations | Chaîne jusqu’au schéma 16 ; fixtures des schémas 3 à 15 | `UpgradeTest`, `LocalIntegrationTest` |
| Tests physiques internes | Quatorze parcours, préparation vérifiée, score séparé du travail, révisions et comparabilité explicite | `BenchmarkTest`, `RunningBenchmarkTest`, `BenchmarkIntegrationTest`, `BenchmarkJourneyTest`, `RunningBenchmarkJourneyTest` |
| Version et signature | Versions fixées, empreintes, identité debug séparée | Rapport de construction et signature APK |

## Compléments livrés en 0.4, cumulatifs avec 0.3

| Ajout | Comportement contrôlé |
| --- | --- |
| Carte | Onglet direct ; zoom continu à deux doigts, déplacement et boutons +/− |
| Activités | Course et marche avec allures séparées ; vélo avec vitesse et profil BRouter |
| Alternatives | Cinq orientations, correction de distance et suppression des doublons |
| IGN et GPX | Fonds et relief conservés ; import/export multi-segments sans activité inventée |
| Bibliothèque | 200 guides, chacun illustré ; matériel et prérequis explicites, recherche et filtres |
| Lexique | 104 termes, recherche sans accents, catégories, exemples et liens aller-retour |
| Croquis | Matériel, silhouettes contrastées, phases sélectionnables, animation et agrandissement |
| Corrections | Annulation de validation et remise au départ conservées avec audit |
| Mise à jour | Schémas 3, 4 et 5 vers 6 ; charge utile historique préservée |

## Compléments utilisateur du 15 septembre 2026

Ces ajouts sont cumulatifs avec le cahier des charges. Les fonctions du premier incrément restent applicables.

| Complément | Livré dans 0.4 | Limite / preuve |
| --- | --- | --- |
| Explications détaillées, échauffements inclus | Installation, 4–5 étapes, posture, respiration, comptage, erreurs et variantes des 200 fiches du pack | Catalogue des annexes encore partiel ; contrôle de complétude exécuté |
| Croquis / vidéos | 200 mouvements et variantes avec positions clés, animation et agrandissement | Pas de vidéo ni d’analyse automatique de posture ; rendus inspectés |
| Petit bouton distinct du nom | « Voir l’exercice en détail » dans l’aperçu, le guidage, la séance complète, les étapes suivantes et la bibliothèque | Le nom seul ne déclenche pas l’ouverture |
| Fiche dans Exercices et retour exact | Onglet Exercices, bouton de retour et retour Android ; état de lecture et saisie sauvegardables | Test d’un brouillon « 123 », de la position verticale et du retour à l’aperçu ; arrêt forcé du téléphone non recetté |
| Chronomètre en secondes avec conversion | Repos et exercices en durée, pause / reprise / remise au départ, extension du repos | 90 s, 240 s et longue durée couverts ; aucune validation automatique |
| Carte, distance / durée et plusieurs parcours | Départ manuel, IGN piéton / BRouter vélo, jusqu’à 5 boucles distinctes, durée liée à l’allure, écart à la cible | France ; nécessite réseau pour calculer ; ni distance exacte garantie ni GPS de navigation |
| Route, chemins et relief | Contraintes de réseau, part de chemins lorsqu’elle est connue, altitude et D+ estimés | Pas de garantie de surface, de pente idéale ni d’accès actuel |
| Fractionné / Luc Léger | Recherche ou sélection manuelle d’un terrain et trajet d’accès aller-retour | L’adéquation du terrain et les 20 m se vérifient sur place ; pas d’audio de protocole |
| Parcours prévus conservés | Journal `route`, sauvegarde JSON, affichage du tracé hors ligne et export GPX | N’alimente jamais `activity` ; tests de sauvegarde et de panne réseau |
| Mise à jour du journal publié | Schémas 3→6, 4→6 et 5→6, anciens champs préservés | Tests construits sur les schémas 3 et 4 livrés ; installation réelle sur S25+ à recetter |

## Non livré ou incomplet — bloque une déclaration « V1 conforme »

1. Health Connect : adaptateur Android réel pour l’import manuel borné, permissions granulaires et agrégats livrés en 0.9 ; les changements incrémentaux, suppressions à vérifier et reprise sont ajoutés en 0.10. La recette avec le fournisseur réel/Keystore sur S25+, la gestion complète des périodes de suivi expirées restent ouvertes ; la lecture planifiée facultative est ajoutée en 0.13. Samsung direct exige une intégration partenaire ; Strava nécessite backend OAuth et identifiants. Ces deux accès restent non implémentés.
2. Lectures Health Connect facultatives avec WorkManager, fenêtres modifiables, backoff et suivi ajoutés en 0.13. Confirmation du journal encore manuelle ; arrêt forcé/Doze/fournisseur réel à recetter. Synchronisation multi-appareils/cloud, états des autres sources, arbitrage et fusion explicite de conflits restent incomplets.
3. KnowledgePack distant signé, compatibilité, mise à jour atomique et rollback. Seul le pack embarqué avec empreinte est chargé. Pas d’import arbitraire de contenu depuis l’interface.
4. Catalogue exhaustif du matériel et de toutes les fiches annexées. Le pack 1.5 contient 201 fiches illustrées, 104 termes, 6 séances et 9 protocoles dont 8 guidés ; il ne prétend pas reprendre tous les programmes HYROX et unités d’élite.
5. Gestion anatomique complète de fatigue indépendante des qualités, planification d’échéance et prévention de starvation validées sur tous les scénarios. La reprise chiffrée par exercice 70/80/90 avec références fiables est livrée en 0.7 ; la reprise spécifique course/ruck et par variante reste partielle.
6. Progression des variantes, calibrations complexes et unilatéral asymétrique. La prise de repères dédiée en répétitions sur 22 mouvements bilatéraux est livrée en 0.8 ; elle ne constitue pas la batterie de tests standardisés. La proposition chargée peut intégrer une hausse ou baisse d’un palier confirmé ; les données nécessaires inconnues entraînent une abstention, pas une estimation inventée. La progression descriptive course/ruck est intégrée en 0.22.0 (distance, durée, allure, charge portée, RPE et contexte), avec dix tests métier et des parcours UI exécutés sur API 34/36. Elle ne clôt pas les calibrations spécialisées, la prescription de progression ou les asymétries.
7. Modification de séries provenant d’activités sans séance guidée associée et réordonnancement intégral de blocs déjà commencés encore incomplets. La 0.14 permet ajout/remplacement/retrait du travail restant et changement d’ordre, avec prérequis et étapes réalisées protégés. La correction des séries guidées est livrée en 0.6 ; composition, attente et saut restent disponibles. Le remplacement de prérequis, les adaptations spécialisées d’échauffement et la modification de la cible d’une étape ayant déjà du réalisé restent à compléter.
8. Carte corporelle avant/arrière et suivi facultatif implémentés en 0.17 avec huit zones larges. Les signalements et leurs corrections sont conservés. La granularité anatomique fine et les asymétries de restrictions restent à compléter.
9. Six protocoles internes guidés sont implémentés en 0.18 : tractions MAX, pompes MAX, pompes 120 s, dips MAX, suspension et planche plafonnée. Préparation, score brut, écarts, correction, comparaison et sauvegarde sont reliés au journal. Cooper/5 km et des bips facultatifs au premier plan sont ajoutés en 0.19. Les six distances fixes demandées et le Luc Léger à cadence interne versionnée sont ajoutés en 0.20. La batterie complète et les variantes réglementaires restent à compléter. La cadence du Luc Léger exige l’écran visible ; le guidage audio en arrière-plan n’est pas livré. Ces profils internes ne valent pas barème officiel ni validation médicale.
10. Vue par qualité et repères datés par exercice implémentés en 0.17 : dernier brut, meilleur historique/récent, référence de travail, médiane comparable et e1RM historique séparés. Les capacités actuelles et projections complètes de toutes les qualités/protocoles restent partielles ; aucun niveau actuel fictif n’est déduit d’un vieux record.
11. Verrouillage biométrique/code système facultatif implémenté dans le lot interne 0.16 ; recette physique encore à effectuer lors de la prochaine bêta groupée. Les curseurs Health Connect sont déjà chiffrés avec une clé Android Keystore depuis 0.10 ; jetons OAuth des futurs connecteurs non implémentés.
12. Pagination de l’historique, performance de plusieurs années de Room et reprise après crash réel du téléphone. Les migrations 3→6, 4→6 et 5→6 sont testées à partir du schéma publié en 0.1 avec une séance de fixture ; la mise à jour réellement installée sur téléphone reste à tester.
13. Réglages avancés d’accessibilité, haptique, grands caractères et parcours à une main entièrement recettés sur S25. La structure Compose utilise des contrôles de taille accessible, sans preuve exhaustive sur appareil.
14. Signature de production appartenant à l’utilisateur, distribution durable et recette physique Galaxy S25 sous Android 16. Le résultat de développement ne doit pas être présenté comme un APK de production certifié.

La recette indique séparément ce qui a réellement été exécuté. Un test écrit mais non exécuté n’est pas une preuve de réussite.

## Compléments de reprise 0.4.2

- Boucles publiées progressivement, choix conservé au tri, arrêt avec conservation et relance identique : `RouteControllerTest` et `RouteProgressUiTest`.
- Réponse serveur occupé distinguée d’un point introuvable : `MapHttpTest`.
- Lecture d’un vrai tracé long, contrôle des restrictions explicites et export/import GPX : ajouts dans `TravelModeTest`.
- Variante d’essai séparée après perte de la clé précédente ; récupération du journal par le JSON de sauvegarde. Aucune installation par-dessus la version 0.4.1 n’est annoncée.

Le périmètre V1 ouvert ci-dessus reste intégralement applicable.

## Correctifs 0.4.3

- Poursuite des orientations après une interruption de tentative vélo : `realLongRouteRemainsReachableAfterRejectedAndInterruptedOrientations`. Le lecteur reçoit les réponses réelles conservées, sans désactiver les exclusions d’accès.
- Arrêt immédiat côté appelant, ancienne réponse non mise en cache, nettoyage réseau hors du thread principal : `cancelReleasesTheGateWithoutWaitingForTheOldSocketAndNeverCachesItsResponse`.
- Délai global de requête et message de délai expiré : `totalRequestDeadlineReportsATimeoutAndLeavesNoPartialCache`.
- Les erreurs HTTP 429 interrompent aussi les requêtes d’affinement et d’altitude : `rateLimitStillStopsTheWholeSearchInsteadOfTryingFiveTimes`, `aRateLimitDuringDistanceRefinementKeepsTheFirstRouteAndStopsFurtherCalls`, `anElevationOutageKeepsTheMeasuredGeometryAndStopsFurtherCalls`.
- Relance visible après un résultat partiel : `anIncompleteSearchOffersRetryWithoutDiscardingTheAvailableLoop`.
- Aucun changement du moteur sportif 0.4.2, du schéma 6 ni du pack 1.3.0. Les exigences V1 ouvertes restent applicables.

## Compléments 0.5.0

| Demande | Livraison | Preuve / limite |
| --- | --- | --- |
| Pentes | Couche officielle IGN, classes en degrés à partir de 30° | Tuiles réelles vérifiées ; pas le pourcentage de pente du parcours |
| Randonnée hivernale | Couche IGN/Petzl, activation indépendante | Emprise alpine limitée publiée par le service ; traces non exhaustives |
| Topo 25 | Bouton vers le visualiseur officiel au centre/zoom courants | Consultation externe ; flux intégré non livré faute d’accès autorisé |
| Boucles qui disparaissent à la relance | Fusion des propositions, identité et sélection conservées | Test relance, nouvelle orientation, panne, doublon et changement de critères |
| Plusieurs boucles visibles | Affichage simultané, choix mis en avant, cadrage global | Test graphique à cinq tracés synthétiques ; sélection existante préservée |
| Explication des boucles absentes | État par tentative, dont doublon d’une recherche antérieure | Test rejets / duplications / interruptions ; cinq orientations ne garantissent pas cinq parcours |
| Matériel hors Profil | Onglet Exercices → Matériel, recherche et filtre | Parcours de lecture/modification des valeurs déjà enregistrées |

Le schéma 6, le moteur sportif 0.4.2 et le pack 1.3.0 restent inchangés. Les portes de validation V1 énumérées plus haut restent ouvertes.

## Progression et corrections 0.6.0

- Sections 26.3, 44 et 97 : expositions par activité et exercice, prescription et matériel explicites ; courbes descriptives et médiane de 3 à 5 séances comparables, sans assimilation à une capacité actuelle. Tests de progression et parcours UI.
- Section 26.3 : un seul palier confirmé peut être conseillé après deux réussites habituelles avec marge et technique déclarées. Les interruptions et contextes spéciaux empêchent une hausse. Le cas de trois séances sous la cible sur quatre entraîne un message de réévaluation ; le recalage automatique reste ouvert.
- Section 83 et invariants de journal : édition d’une série guidée validée, conservation de l’instant initial et audit par nouvelle révision. Pour une séance terminée, la contribution d’activité est révisée atomiquement. L’édition n’ajoute ni série ni activité et ne déplace pas les minuteurs.
- Migration 6→7 testée à partir du schéma 6 publié ; anciennes chaînes de migrations et cycle export/restauration réexécutés. Les actions de correction nouvelles ne sont pas exportables vers un ancien lecteur.

La reprise complète 70/80/90 %, la génération progressive automatique, la capacité actuelle par qualité et les autres lignes ouvertes restent à livrer.

## Prescription progressive et reprise 0.7.0

- Sections 26.3/42.6 : adaptation de nouvelles propositions, hausse/baisse d’un seul palier confirmé, reprise chiffrée par exercice avec trois phases. Références antérieures à une interruption d’au moins 28 jours conservées comme historiques.
- Comparaisons explicites par matériel et convention ; phases conditionnées au réalisé complet, à la technique et à la marge/effort connu. Recalcul après correction, suppression et interruption répétée. Pas de dette créée par consultation ou refus.
- Journal : préparation explicite d’une nouvelle suite ; données et prescription historiques conservées. Garde empêchant le démarrage d’un aperçu obsolète, avec erreur dans le dialogue.
- Schéma 7→8 : données brutes et corrections EDIT_RESULT conservées ; adaptation sauvegardée puis restaurée avec les mêmes effets sur le recalcul.

Les sections précédentes intitulées par version décrivent leur livraison historique. Les limites encore ouvertes sont celles de la liste courante « Non livré ou incomplet » et du document `PLANIFICATION-0.7.0.md`.

## Prise de repères par exercice 0.8.0

- Parcours dédié depuis Aujourd’hui : 22 mouvements, matériel confirmé, choix explicite des deux charges et dose sous-maximale ; aucune reprise automatique d’un ancien record.
- `WorkReference` : critères partagés entre le bilan et la reprise, avec explication des données manquantes. Le RIR réellement ressenti n’est jamais copié du RIR cible.
- Une calibration complète prépare une séance habituelle à dose conservée, sous réserve des restrictions et de la reprise. Les résultats historiques gardent leur contexte initial.
- Corrections, absence de données, sérialisation et export/restauration couverts par `CalibrationPlanningTest`, `CalibrationJourneyTest` et `CalibrationIntegrationTest`.
- Pas de changement de schéma ; les limites des calibrations spécialisées restent dans la liste courante et `REPERES-0.8.0.md`.

## Audit demandé de la 0.7 — correctif 0.8.1

Le périmètre 0.7 est audité dans `AUDIT-0.7.0.md`. La protection de l’aperçu est complétée par une lecture actuelle du journal et une garde transactionnelle des révisions. Tests : `committedInventoryChangeIsCheckedBeforeTheUiReceivesIt` et `aChangeBetweenValidationAndCommitCannotWriteASessionOrDecision`. Les limites V1 de la liste courante restent ouvertes.

## Import manuel Health Connect 0.9.0

- Adaptateur SDK AndroidX stable 1.1.0 ; six permissions de lecture indépendantes et accès facultatif depuis le Profil. État réellement demandé au système ; aucun accès à l’ouverture de l’application.
- Fenêtres de 7/14/28 jours calendaires, aperçu sans écriture puis confirmation ; séances terminées, mesures horodatées et agrégats journaliers pas/sommeil. Valeurs absentes non remplacées, RPE et distance inconnus préservés.
- Identifiants stables, doublons possibles laissés au choix, association explicite à une activité existante sans perte des séries. Corrections locales protégées, suppressions locales non rétablies, y compris après une association et une restauration.
- Transaction atomique liée aux révisions de l’aperçu ; contrôle d’autorisation avant/après lecture et avant import. Déconnexion sans suppression du journal.
- Aucune table ni nouveau format sérialisé : journal 8 conservé ; moteur 0.9.0 pour les nouvelles règles d’import. La validation sur appareil et la synchronisation complète restent ouvertes.
- Preuves et limites d’exécution dans `RECETTE.md` ; description complète dans `HEALTH-CONNECT-0.9.0.md`.


## Suivi Health Connect 0.10.0

- Curseurs par catégorie et aperçu chiffré persistés atomiquement ; reprise après interruption et prévention du rejeu après restauration.
- Flux ordonné de mises à jour/suppressions ; validation explicite et priorité aux corrections manuelles. Reçus de suppression audités.
- Agrégats relus sans zéro inventé. Période élargie sans abandonner l’ancien curseur. Expiration signalée et relecture bornée sans effacer le journal.
- Nouveau schéma 9 : table de suivi exclue des exports et reçu de suppression versionné ; migration depuis 8 et chaîne antérieure conservées.
- Contrôles : `HealthSynchronizerTest`, `HealthSyncIntegrationTest`, `HealthJourneyTest`, `HealthMappingTest`, `UpgradeTest`. Limites dans `HEALTH-CONNECT-0.10.0.md` ; résultats effectifs dans la recette courante.


## Sécurité de la bêta 0.10.1

Mode débogage retiré de l’APK distribué, contrôle des composants/permissions et des ressources TLS/sauvegarde sur le binaire, limites de lecture/UTF-8/JSON/PNG, protection CSV et projection des suppressions Health Connect. Guava est mise à jour après signalement de deux avis connus ; les verrous et empreintes des dépendances sont conservés. Tests ciblés et analyse OSV : voir `SECURITE-0.10.1.md` et la recette courante. Ces contrôles ne constituent ni un test d’intrusion indépendant ni une garantie de sécurité absolue. La recette physique, l’identité de publication durable et le reste de la V1 restent ouverts.


## Compléments 0.11.0 — minimum Android, mesures et doublons

- Minimum API 34 validé isolément en 0.10.2 ; target/compile API 37 stables et signature essai 2 inchangés. Le PDF complète la spécification et remplace les anciennes bornes minimales uniquement. Trois suites journal/UI/Health sont exécutées sur API 34, 35 et 36 ; recette physique distincte.
- Progression des observations : courbe, barres, nuage chronologique de points, min–max avec moyenne et histogramme de répartition. Unités et sources filtrables, valeurs brutes paginées, moyenne globale pondérée par nombre de mesures, médiane, minimum, maximum et variation absolue/relative. Aucune interpolation de données absentes, conversion corporelle ni cumul arbitraire.
- Trois taux de composition corporelle en % saisis comme estimations d’appareil. Les six catégories Health existantes restent inchangées ; aucune importation automatique nouvelle de composition corporelle n’est revendiquée.
- Mises à jour Health proches d’un autre fait : nouvelle révision explicite, non sélectionnée par défaut. Les activités longues qui se recouvrent presque entièrement sont signalées même avec un décalage de début supérieur à cinq minutes. Les mesures ne sont rapprochées que dans la même unité. Un rapprochement est une hypothèse, jamais une suppression automatique.
- Graphiques, bilan et lecture brute utilisent les entrées actives projetées du journal. Les corrections et tombstones continuent à exclure les anciennes valeurs ; l’audit complet reste dans la sauvegarde.

Ces ajouts ne ferment pas les exigences ouvertes de V1. Les validations de sécurité 0.10.1 restent requises. Le retour utilisateur valide la connexion Health sur son téléphone, sans valider tous les types de données, la révocation ou le Keystore.

## Complément 0.12.0

- Préférence d’origine Samsung sur doublons d’import reconnus, canal Health Connect maintenu, poids non soumis à cette préférence.
- Remplacement atomique et traçable des copies dans le journal ; fait brut conservé, correction manuelle et séparation explicite protégées.
- Agrégats des pas et du sommeil : plages Samsung prioritaires, complément hors chevauchement, inconnues préservées.
- Sixième graphique : camembert des effectifs de mesures par intervalle de valeurs, filtres et légende accessibles.
- Validation du fournisseur réel et des performances sur téléphone toujours distincte des tests locaux. Les intégrations directes Samsung/Strava, la synchronisation de fond et la V1 complète restent ouvertes.

## Complément 0.12.1 — sécurité et diagnostic

Retrait du service historique HC sur le minimum Android 14 et fermeture de l’ancienne entrée publique de confidentialité ; alias protégé conservé. Contrôles APK/avis renforcés et diagnostic manuel sans données de santé. Signature, permissions et journal conservés. Comparaison et limites dans SECURITE-0.12.1.md. L’alerte Play Protect de 0.12.0 demeure à identifier ; aucun certificat de sécurité ni résolution Google n’est revendiqué. Les exigences ouvertes de V1 restent inchangées.


## Complément 0.13.0 — lectures automatiques facultatives

Consentement local désactivé par défaut, catégories/période/horaires éditables, permission de fond séparée, capacité vérifiée. Deux chaînes WorkManager nommées, reprise après démarrage et backoff borné ; un même travail rejoué ne multiplie pas ses successeurs. Reprise à l’ouverture/fin de séance et retour réseau au premier plan ; les lectures locales ne nécessitent pas Internet.

Aperçu chiffré, confirmation explicite conservée, journal et séance active inchangés par le worker. Verrou partagé avec l’import manuel, génération de consentement et curseurs/révisions de la base. Permissions retirées ou désactivation empêchent une ancienne tâche d’enregistrer sa réponse. Source Samsung et dédoublonnage réutilisent le parcours existant.

Tests et limites dans `HEALTH-AUTO-0.13.0.md` et la recette courante. Le message actuel Play Protect est clarifié comme demande d’analyse d’application inconnue, sans verdict Google accessible. Les tests automatisés ne ferment pas la recette de fond sur Galaxy.


## Complément 0.14.0 — adaptation explicite d’une séance en cours

§83 : ajouter, remplacer, retirer la suite ou changer l’ordre avec aperçu et garde transactionnelle sur le journal actuel. Le réalisé et les anciennes cibles restent intacts ; les étapes retirées ne reviennent pas dans une suite ou une réinitialisation complète. Annulation de la dernière adaptation avant une nouvelle action de séance. Repos et pause conservés ; changement de mouvement par transition.

Les contrôles d’équipement, de charge, de restrictions et de reprise sont réutilisés. La fatigue liée au réalisé courant est prise en compte lors de la vérification d’un nouvel exercice exigeant, sans écrire d’activité provisoire au journal. Référence de volume conservée pour que le seul ajout d’un exercice ne modifie pas rétroactivement le crédit déjà réalisé.

Schéma 9→10 protégeant les nouveaux champs JSON, migration sans réécriture du journal ou du checkpoint santé. Tests et limites dans LIVE-EDIT-0.14.0.md et la recette courante. Aucun nouveau connecteur ou permission. Le rythme des bêtas demandé par l’utilisateur exclut la livraison séparée des seuls petits correctifs invisibles.

## Complément 0.15 — suggestion des valeurs lors d’une adaptation

La proposition reprend la dose courante, le dernier repère fiable du même mouvement ou un protocole existant identifié. Les valeurs restent modifiables ; sources et offre initiale restent séparées de l’acceptation et du réalisé. Les champs RIR et tempo sont expliqués et le tempo est décomposé en phases nommées. La personnalisation sans données suffisantes et la prescription spécialisée de tous les mouvements restent limitées : abstention explicite. Voir SUGGESTIONS-0.15.0.md et les résultats de RECETTE.md.

## Lot interne 0.16 — vérifié

Bornes des machines et charge précise ; préparation spécifique facultative liée aux nouveaux exercices contrôlés à dose facile ; verrouillage facultatif natif (biométrie forte ou code système). Voir LOT-0.16.0.md. La couverture des échauffements lourds et spécialisés reste ouverte. Les autres écarts de V1 ne sont pas clos par ce lot.

## Lot interne 0.17 — douleurs et progression

Silhouette avant/arrière et suivi facultatif (§96), correction de conservation de la date de fin, repères datés et comparaison récente par exercice, analyse par qualité (§97). Voir LOT-0.17.0.md et la recette courante. Les essais sur appareil seront regroupés avec les bornes, préparations et verrou du lot 0.16.

## Compléments 0.20

Distances fixes 5/10/15/21/30/42 km, bornes de stockage étendues, saisie h:mm:ss et références propres à la distance. Luc Léger 20 m : cadence locale identifiée, navettes entières par palier, échauffement directionnel, score déclaré et gestion des interruptions. Les événements audio sont conservés même si une préférence change ou si l’échec arrive après le score. La comparaison et la restauration conservent un unique résumé d’activité. Voir LOT-0.20.0.md, RECETTE.md et la recette groupée.

## Protection locale et sauvegardes 0.21

- Sauvegardes complètes `.psbackup` : mot de passe confirmé, format borné et authentifié, aperçu avant restauration, ancien JSON encore importable. CSV et GPX restent explicitement lisibles.
- Journal Room chiffré par SQLCipher 4.19.0 ; clé locale aléatoire enveloppée par Android Keystore. Migration par candidat privé, comparaison logique, promotion atomique et nettoyage conditionnel de l’original.
- Défauts de la première passe native corrigés : création explicite du candidat avant `ATTACH` et fixture WAL compatible Android 15.
- Preuve Android : 11/11 cas réussis séparément puis 11/11 groupés, couvrant réouverture, migration, WAL, interruption, clés manquantes/altérées, corruption, schéma incompatible, nouvelle clé locale et Unicode.
- Limites maintenues : Galaxy S25+/Android 16, Keystore matériel, journal personnel, gros historiques, Play Protect et audit externe non validés ; `release_go=false`.

## Progression descriptive course/ruck 0.22

- Vue dédiée, choix de discipline et période, dernière activité conservée même incomplète, volume connu, plus longue distance historique et contexte/RPE.
- Repères d’allure comparables à ±5 % de distance, même contexte et même charge portée connue en ruck ; médiane/écart sur au moins trois et au plus cinq activités récentes comparables.
- Dix tests moteur, deux parcours UI sur API 34/36, captures inspectées. Suite complète : 592 tests applicatifs réussis ; détails dans `LOT-0.22.0.md`.
- Aucune estimation de capacité ni hausse de prescription automatique. La recette physique reste distincte.


## Ergonomie et découverte 0.23 — retour téléphone du 17 septembre

- Accès depuis l’accueil et recherche de fonctions : tests course, silhouette corporelle, matériel/charges ; recherche de protocoles et redirection depuis le compositeur.
- Bornes pour les charges libres et machines, mode liste distinct ; unités, tare et historiques conservés. Saisie 2/50 en deux champs, charge intermédiaire permise sans paliers automatiques.
- IGN : décodage de noms/communes en listes ; recherche à proximité sans nom de terrain, résultats dans les 5 km et conservation des résultats partiels. Aucun lieu cartographié n’est certifié mesuré ou accessible.
- Palette claire/sombre harmonisée. Tests de parcours API 34/36 et détails dans LOT-0.23.0.md ; résultats exécutés dans BILAN.md.
- Retour physique confirmé par l’utilisateur en 0.22 : sauvegarde/restauration chiffrées, verrou/déverrou et protection des captures avec verrou activé. Play Protect : analyse incomplète, aucun verdict ; recette complète toujours ouverte.
- **Programme adaptatif livré en 0.26 pour Luc Léger, Cooper et chacune des distances 5/10/15/21/30/42 km.** Il propose les prochaines séances compatibles sans semaine imposée, date de fin ni dette. Une périodisation avancée, la fatigue musculaire calculée et les asymétries complètes restent ouvertes.


## Complément interne 0.24 — carte corporelle

Onze zones supplémentaires sélectionnables dont cuisse/adducteurs/ischios ; restrictions conservatrices des grandes zones du catalogue, côtés et historique préservés. Parcours de saisie, recréation, sauvegarde/restauration et filtrage testés. Pas encore d’anatomie fine du catalogue, de fatigue musculaire mesurée ni d’autorisation automatique du côté opposé. Voir LOT-0.24.0.md. Retour Play Protect positif rapporté sur la bêta 0.23, distinct des contrôles APK internes.


## Complément interne 0.25 — objectifs course et résultats

Accès dédié aux objectifs Cooper, Luc Léger, 5/10/15/21/30/42 km. Cibles facultatives adaptées à l’épreuve, modification conservant notes/référence initiale, résultats standardisés datés et écart descriptif sans automatiser le statut. Comparaison exacte du protocole/version/distance/conditions ; pas de performance créée par la cible. Voir LOT-0.25.0.md.

## Complément 0.26 — programme de course adaptatif

Accès depuis Aujourd’hui, Rechercher et Course et tests. Pour chaque objectif reconnu, l’application prépare une endurance facile complète, une séance de soutien et, seulement après un test standardisé exploitable, une séance spécifique à l’épreuve. La durée facile vient d’un réalisé récent toléré ou d’un départ prudent explicite ; l’allure spécifique vient du test daté, jamais de la cible. Restrictions de course/membres inférieurs, signal d’alerte, disponibilité, allure inconnue et séance en cours entraînent une abstention expliquée. Voir LOT-0.26.0.md.

## 0.27 — six lots de recette

Dates françaises, objectifs de toutes les épreuves visibles, distances libres à la demande explicite du 17 septembre, pause/suppression, accès direct et échéances. Voir LOT-0.27.0.md. La règle historique des huit distances est élargie pour les objectifs personnels uniquement ; les tests standardisés restent exacts. La périodisation complète de toutes distances et l’évaluation Play Protect côté Google restent ouvertes.


## Complément Coach multisport 0.28

| Demande | Réalisation et portée | Vérification |
| --- | --- | --- |
| Un programme pour plusieurs objectifs | Pool commun, dédoublonnage course, séances servant plusieurs objectifs et alternance conditionnelle | CoachExtensionTest |
| Horizon glissant4–5 séances | Cinq étapes si au moins deux candidats ; abstention si contraintes insuffisantes ; aucun calendrier hebdomadaire | CoachExtensionTest et CoachJourneyTest |
| Priorité distincte de l’intensité | HAUTE/MOYENNE/FAIBLE, choix éditable, règles de sécurité conservées | Tests moteur et parcours UI |
| Force et capacités physiques | Cibles structurées répétitions, charge, durée, distance, densité, fenêtre et convention de charge/côté | Validation des modèles, suivi et sauvegarde/restauration |
| Objectifs généraux et course libre | Formulaire général, distances libres existantes, gestion commune des statuts et échéances | Parcours0.27 conservés et nouveaux parcours Coach |
| Refus, sport externe, restrictions | Décision sans dette, recalcul du pool, contexte sans matériel et accès rapides | Tests refus/réouverture/démarrage, matrices et restrictions |
| Coach, graphiques et projections | Observations/séries/tests comparables, source et dates, pentes robustes et abstention explicite | Tests de comparabilité, scénarios et écrans |
| Blocs de séance complets | Échauffement, travail, tronc, mobilité et retour au calme contrôlés dans les candidats du Coach | Vérification moteur et démarrage UI |
| Cadence en gros lots | Lots ci-dessus regroupés avec audit0.27.1 ; checkpoint interne avant les validations finales | Sources, journaux de build, bilan et recette regroupée |

Les limites détaillées de LOT-0.28.0.md restent ouvertes, dont périodisation exhaustive, conflits physiologiques complexes, exercices personnalisés hors dictionnaire et option de création par phrase naturelle. Les exigences antérieures et les critères V1 ne sont pas annulés.


## Dix lots du cycle 0.29

Les exigences antérieures restent actives ; cette table ne déclare pas la V1 complète.

| Lot | Résultat intégré | Preuves ciblées |
| --- | --- | --- |
| 1 — Sources d’analyse | Choix séparé tests guidés, séries de travail, chaque provenance de mesure | CoachCycle029Test : sources et tests/travail ; CoachCycleJourneyTest : changement de balance |
| 2 — Dossier d’objectif | 100 dernières révisions, dates, cible, priorité/statut, écart et progression observée | CoachCycleIntegrationTest : révisions/restauration ; parcours création/pause/historique |
| 3 — Besoins par qualité | Objectifs concernés, statut du modèle, exposition et détails des 20 contributions les plus récentes | Tests moteur et parcours escalade/grip |
| 4 — Diagnostic des données | Absence/ancienneté/effort/quantité de relevés et horizon insuffisant explicités | Tests absence, ancienne mesure, effort inconnu, projection ; accès activité/repères |
| 5 — Phrase vers objectifs | Grammaire locale restreinte, dates complètes, relire/confirmer, transaction de 1 à 10 objectifs | Cas numériques/ambiguïtés ; refus de lots invalides/doublons ; recréation avant confirmation |
| 6 — Préférence | Choix séance ou qualité, expiration après 24 h ou activité effectuée après le choix | Restrictions, absence matériel, futur, expiration, sauvegarde et modifications concurrentes |
| 7 — Temps | Filtrage de prescriptions entières, estimation hors transitions | Tests de tous les blocs conservés et absence de dépassement par préférence |
| 8 — Gestion groupée | Recherche par nom, statuts, tri échéance/priorité, affichage par 20 | Parcours recherche/pause/filtre et conservation après restauration |
| 9 — Recalcul explicable | Nouveaux faits, corrections, faits retirés, objectifs modifiés, sans causalité inventée | Comparaison des identifiants et révisions au dernier Decision appliqué |
| 10 — Gros historiques | Décodage partagé ; calcul Aujourd’hui/Coach/analyse/détails en arrière-plan ; résultat obsolète rejeté ; validation de restauration hors interface | Snapshot de 3 000 activités ; course entre deux calculs ; refus de sauvegarde invalide sans perte |

Limites explicites : historique d’objectif limité à 100 révisions affichées ; toutes restent dans le journal. Calcul du modèle encore en mémoire, sans garantie chiffrée de latence sur téléphone ni pagination de toute la base. Prévisions conditionnelles, aucune simulation physiologique future. Assistant sans modèle génératif, incapable de comprendre une phrase arbitraire ; les formulaires conservent le périmètre plus large.

## Cycle après 0.29 — couverture des lots 1–2

| Demande | Réalisation et portée | Preuves exécutées |
| --- | --- | --- |
| Sélectionner plusieurs objectifs | Ensemble persistant d'objectifs actifs de natures différentes ; compatibilité des anciens journaux ; sélection vide = entretien général | `CoachExtensionTest`, `CoachCycleJourneyTest`, sauvegarde/recréation |
| Trajectoire commune sans fusion des faits | Le focus affecte la trajectoire et les besoins, jamais l'identité, le statut, l'historique ou les performances des objectifs | Tests moteur et parcours Tractions + Grip durable |
| Périodiser sans semaine fixe | Phase indépendante par objectif, recalculée depuis l'échéance ; prescriptions complètes existantes seulement | Frontières de phase et échéances multiples dans `CoachExtensionTest` |
| Protéger l'approche d'une échéance | Dépriorisation à 4–7 jours ; exclusion du travail difficile directement concurrent à 0–3 jours | Tests de classement, filtrage et abstention explicite |
| Ne pas inventer le résultat | Une échéance passée demande un réexamen et ne clôt jamais l'objectif | Tests de date passée et absence de performance créée |

Gate groupé : 703 tests applicatifs, 26 tests Python, assemblage Debug et Lint réussis ; zéro erreur Lint. Recette Galaxy, signature historique, Play Protect, Health Connect réel, Doze/arrêt forcé et Keystore matériel restent physiquement ouverts.
