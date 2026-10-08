# Rapport d'intégration — phase 2 des chantiers Claude (F, G, H, I)

> **Suite : [rapport de la phase 3](INTEGRATION-REPORT-PHASE3.md)** (8 octobre, HEAD Work `8fd0a2d`). Les décisions « seuil de jonction 25 m » et « ABI » de ce rapport sont closes : Work a raison sur les raccords (règle reprise), et garde 4 ABI pour sa candidate.

> Branche `claude/v2-specialized-systems`, jamais fusionnée, rien poussé ailleurs. **Dernier HEAD
> Work observé : `347fe2c`** (`chatgpt/samsung-health-android-043`, 2026-10-07 22:59 +0200,
> candidate 0.46.0 / 56). La phase 1 (A–E) reste décrite dans [INTEGRATION-REPORT.md](INTEGRATION-REPORT.md).
> Aucun APK, aucune bêta, aucune release, aucun workflow modifié. Rien n'a tourné sur Android ni
> sur Galaxy : toutes les mesures sont faites sur JVM de développement, avec des positions simulées.

## 1. Ce qui est prêt, testé, expérimental

| Chantier | Livrable | Testé | État |
| --- | --- | --- | --- |
| F — Navigation | `:navigation-v2` ([contrat](NAVIGATION-V2.md)) | 23 tests, simulations sur le trek public réel, 60 parcours sans événement parasite | **prêt**, adaptateur candidat compilé contre Work |
| G — Export | `:route-export-v2` ([contrat](ROUTE-EXPORT-V2.md)) | 12 tests, relecture par `GpxImport` de Work | **prêt** |
| H — Médias | `:media-factory-v2`, `extract_poses.sh` ([contrat](MEDIA-FACTORY-V2.md)) | 9 tests sur les 201 séquences réelles | **prêt** pour 180 exercices (synthétique, non relu) ; 21 séquences à reprendre chez Work |
| I — Compatibilité | `tools/v2/compat/run_compat.sh`, adaptateurs, comparaison | exécuté contre `3d66b68` et `347fe2c` | **outil prêt** |
| Ajustements A–D | `RouteIndex.candidates/nearest/legAt`, couches `live-*` dans `MapStyleV2`, relecture pédagogique dans le schéma média | suites A–D vertes | prêt |

**Expérimental / à ne pas intégrer tel quel** : `TrackSimulator` (outil de test, positions marquées
`SIMULATED`) ; `CameraFollow` (Work a livré son propre suivi de caméra, à garder) ; le tracé du
matériel par la fabrique (limité à ce qui est tenu ou suspendu) ; l'extracteur de poses (dépend de
la forme des fichiers de croquis de Work) ; laboratoires MapLibre et compatibilité (outils hors APK).

**Totaux** : 93 tests JUnit des 6 modules V2 (anatomie 28, médias 10, carte 11, navigation 23,
export 12, fabrique 9), plus 28 tests du contrôle qualité visuelle.

## 2. Compatibilité avec le HEAD Work `347fe2c`

`tools/v2/compat/run_compat.sh 347fe2c` :

| Vérification | Résultat |
| --- | --- |
| Modules V2 recompilés contre `domain-model`, `content`, `engine-core` de Work | **93/93** |
| Adaptateur `OutdoorLocationFix → PositionFix`, `NavigationState → OutdoorRouteProgress` | **compile** contre les vrais types de Work |
| Fusion à blanc (`git merge-tree`, aucune écriture) | **aucun conflit** ; hors nouveaux dossiers, seule `settings.gradle.kts` change (une `include`) |
| Contrôle de qualité visuelle sur Work | 0 erreur, 7 avertissements (inchangés depuis `b8f60a3`) |
| Styles MapLibre (V2 et réel de Work, validateur officiel, à `3d66b68`) | 6/6 valides et conformes |
| Surface de contrat touchée depuis `3d66b68` | aucune |

## 3. Performances mesurées (JVM de développement, positions simulées)

| Mesure | Résultat |
| --- | --- |
| Navigation, GPS simulé ±8 m : erreur de progression médiane / p99 | 2,5 m / 10,6 m ; pire p99 sur 20 graines : 11 m |
| Navigation, GPS simulé ±20 m : médiane / p99 | 7,2 m / 37 m ; pire p99 sur 20 graines : 50 m (lacets serrés) |
| Navigation : coût par position | ≈ 20–40 µs (`OutdoorProgress` de Work : ≈ 3,8 ms) |
| Export GPX du trek (5 339 points, 5 étapes) | 276 Ko en 8,6 ms ; version montre (500 pts/tronçon) : 102 Ko, écart mesuré 5,1 m |
| Export GeoJSON du trek | 109 Ko en 5,5 ms |
| Fabrique : 201 exercices | 875 médias, 1 750 SVG, 11,3 Mo en ≈ 3,3 s ; principale ≈ 8,6 Ko, vignette ≈ 5,9 Ko |

## 4. Chevauchements avec Work

| Domaine | Work (`3d66b68`/`347fe2c`) | Claude | Proposition |
| --- | --- | --- | --- |
| Localisation Android | `OutdoorLocationController`, consentement, permissions, caméra libre/recentrage, couches `live-*` | rien (volontairement) | **Work garde tout** ; Claude s'est aligné sur `OutdoorLocationFix` |
| Progression sur l'itinéraire | `OutdoorProgress`, sans état, prudent | `RouteNavigator`, continuité | brancher `RouteNavigator` derrière `OutdoorRouteProgress` par l'adaptateur (§5) ; à défaut, corriger le seuil de jonction de Work |
| Export GPX | `RouteMath.gpx` | `RouteExport` (étapes, métadonnées, décimaux corrects, GeoJSON, plafond montre) | remplacer l'appel, ou au minimum corriger le formatage des nombres |
| Illustrations | figures volumiques dessinées en Compose, poses dans les croquis | fabrique SVG depuis ces mêmes poses + contrôle des poses | Work garde son rendu ; il utilise le **rapport de contrôle** pour corriger ses poses et, s'il le souhaite, les SVG pour exports et vignettes |
| Caméra | suivi de Work | `CameraFollow` | garder celui de Work |

Mesure qui fonde la proposition sur la progression (mêmes positions simulées du trek public, GPS
±8 m) : Work donne une progression 52 % du temps (le reste : `AMBIGUOUS`), une distance restante
19 % du temps, une prochaine étape 24 % du temps ; `RouteNavigator` : 100 %, 100 %, 100 %, p99
comparable (10,6 m contre 11,1 m). Causes : passages superposés (aller-retour de Saint-Véran,
demi-tour de Sainte-Anne) et seuil de jonction de 0,01 m alors que les jonctions réelles mesurent
0,24 m et 3,42 m.

## 5. Ordre d'intégration recommandé (quand Work aura fini son lot)

1. **Branche d'intégration** : fusionner `claude/v2-specialized-systems` (fusion à blanc propre),
   lancer la CI ; ajouter les tâches `:anatomy-v2:test … :media-factory-v2:test` à `validate-cycle.yml`.
2. **Export (G)** — petit, isolé, corrige deux défauts réels : remplacer `RouteMath.gpx` par
   `RouteExport.export` et brancher `HandoffRegistry` sur le bouton de partage existant.
3. **Navigation (F)** — derrière l'interface de Work, avec `WorkOutdoorAdapter.kt` : un
   `RouteNavigator` par session « Suivre ce parcours » ; Work garde contrôleur, caméra, écran.
   Valider sur Galaxy avec le protocole de `docs/RECETTE-V2-GALAXY.md` de Work.
4. **Profil synchronisé (C)** : `RouteIndex` dans `ElevationChart` (passages répétés).
5. **Anatomie (A)** dans l'écran Corps, puis **médias (B + H)** dans le détail d'exercice pour les
   exercices non marqués « à reprendre », avec la mention « illustration synthétique ».
6. **Contrôle qualité (D)** en étape non bloquante de CI.

## 6. Retours bêta 0.43 / Run50 → état V2 actuel

Vérifié sur `347fe2c` (lecture du code et des tests de Work) et sur les modules Claude.
« Testé » = tests Robolectric/JVM de Work sur fixtures ; aucun n'est une recette Galaxy.

| # | Retour physique | Work `347fe2c` | Preuves (tests de Work) | État | Modules Claude |
| --- | --- | --- | --- | --- | --- |
| 1 | Archive Santé volumineuse → crash | index compact, fenêtres et pages, détail à la demande, lecture bornée avec état explicite, aucune réduction de période | `HealthVolumeTest.threeYearsOfFineSamplesStayPaged…`, `HealthArchiveBrowseRegressionTest` (aperçu sans échantillons, fenêtres indépendantes, période limitée jamais dite complète), `HealthArchiveMemoryProbe` | **corrigé, testé synthétiquement** ; archive privée sur Galaxy **à valider** | aucun accès Santé ; aucun risque introduit |
| 2 | Activités anciennes affichées début octobre | date de source ≠ date de réception, heure inconnue distinguée de minuit | `marchActivityReceivedAndModifiedInOctoberStaysInMarchAfterReopen`, `ActivityTimestampJourneyTest` (4) | **corrigé, testé** ; cause sur l'archive privée **à confirmer sur Galaxy** | F : instant de mesure seulement, horloge monotone, jamais l'heure de réception, aucune horloge lue (testé) ; G : aucun horodatage de point, date d'export fournie par l'appelant ; H : sans objet |
| 3 | Inspection tactile d'un point de courbe (validée Run50) | graphiques V2 reconstruits avec gestes | `tappingDecimatedChartInspectsOriginalNanosecondPointAndOpensItsSource`, `profileSelectsARealPointAndAccessibleControlsReachTheEndpoints` | **préservé en test** ; l'interface ayant été refaite, **re-recette Galaxy nécessaire** | C : `RouteIndex.pointAt/locate` donnent le point exact profil ↔ carte (non branché) |
| 4 | Pause / sortie / reprise de séance (validée Run50) | état `PAUSED` persistant, « Séance en pause » | `LiveEditIntegrationTest` (`Stage.PAUSED`), `aPainSignalPausesTheLiveSessionInTheSameTransaction` | **préservé côté données** ; écran de séance modifié par la V2 (+68/−46 lignes) → **re-recette Galaxy** ; aucun test nommé « quitter puis reprendre après recréation » trouvé : **à ajouter** | F : reprise après mort du processus prévue (`startHintM = progressM` sauvegardé par Work) |
| 5 | ProgramCreate difficile à retrouver | reçus transactionnels, lien vers l'objet canonique, hubs | `savedProgramReceiptSurvivesRecreationAndOpensSameProgramAsHub`, brouillons qui survivent à la restauration | **corrigé, testé** ; **Galaxy à valider** | sans objet |
| 6 | Assistant et données Santé | accès local sourcé, pièce jointe privée et consommée une fois, conversation générale préservée | `AssistantContextV2JourneyTest`, `metadataAttachmentKeepsTheFreshHealthAnswerAndGeneralConversationIsUnchanged`, `…OrdinaryPhrasesStayGeneral`, `AssistantHealthMetricArchiveTest` | **corrigé, testé localement** ; FLAG_SECURE et observations proactives (Run51) **à revalider sur Galaxy** | sans objet |
| 7 | Outdoor : boucles, POI, demi-tours, croisement ≠ connexion, A→B, multi-étapes, aucune liaison fictive | itinéraires ordonnés, culs-de-sac refusés, aucun point fabriqué à un croisement, accès routés réels | `RouteItineraryTest` (8, dont `deadSpurRejected…`, `missingWaypointCannotBeFabricatedAtCrossing…`, `realPublicCeillacLakeRecipesKeepRoutedAccess…`, `…NeverFabricatesConnector`) | **corrigé, testé sur fixtures publiques réelles** ; praticabilité et recherche de POI **à vérifier sur place** ; **nouveau risque** : progression Work muette sur les passages superposés et distance restante coupée par le seuil de 0,01 m (constat 7) | F : jamais de liaison entre tronçons, croisement et passage répété départagés par continuité (aller-retour de 10,4 km testé) ; G : un tronçon = un segment ; C : `PoiHierarchy` |
| 8 | Hors ligne : vrai paquet, réouverture sans réseau | paquets WFS chiffrés, marge et taille explicites, réouverture sans réseau ; position live en GeoJSON local, GPS sans fournisseur réseau | `downloadCloseDisableNetworkReopenAndZoomThePersistedZoneFromItsHub`, `accuracyUsesRealMetresAndLocalStyleRetainsOnlyInlineLiveSources`, `approximatePermissionCanUseGpsWithoutAnyNetworkProvider` | **corrigé, simulé** ; mode avion et position sur fond hors ligne **à valider sur Galaxy** | F, G, H : aucun réseau (vérifié par test pour F) ; `MapStyleV2` porte les couches `live-*` locales |
| 9 | Sécurité, restauration, gros volumes, mort du processus | SQLCipher, restauration additive et idempotente, brouillons et reçus qui survivent à la recréation | `twentyThousandSourcesRestoreExactlyAndCancellationLeavesNoPartialData`, `freshSeparateStoreRestores…Idempotent`, `wrongPasswordAndCiphertextTruncationDoNotCreatePendingRestoreRows` | **testé localement** ; Keystore et arrêt réel du processus **à valider sur Galaxy** | aucune base, aucune persistance, positions jamais conservées ni journalisées, coordonnées masquées dans les textes |

## 7. Décisions qui restent réellement à prendre

| Décision | Qui | Recommandation |
| --- | --- | --- |
| Progression Outdoor : prudence sans état (Work) ou continuité (Claude) | Work / propriétaire | continuité, par l'adaptateur ; garder les règles de prudence de Work (approximatif, imprécis, ancien) |
| Seuil de jonction entre tronçons | Work | 25 m (jonctions réelles 0,24 et 3,42 m) au lieu de 0,01 m |
| `abiFilters` avant la 0.46.0 (quatre ABI, +48,9 Mo) | Work / propriétaire | `arm64-v8a` pour l'APK utilisateur |
| Montrer des illustrations synthétiques non relues | propriétaire | oui, avec la mention, sauf les 21 « à reprendre » ; désigner un relecteur pour `APPROVED` |
| Reprendre les 21 séquences et la recette squat ; ajouter la position des appuis | Work | oui ; relancer l'extraction et la fabrique |
| TCX (horaires virtuels) et FIT (licence du SDK Garmin) | propriétaire | ne pas activer pour l'instant |
| Envois directs Garmin / Samsung / autres (compte, réseau, SDK) | propriétaire | ne pas activer ; partage système suffisant |
| Contrôle qualité visuelle en CI | Work | non bloquant pendant un cycle, puis bloquant sur les erreurs |

## 8. Points ouverts côté Work relevés pendant la phase 2

- Constat 4 (ABI) toujours ouvert à la veille de la 0.46.0.
- Constat 7 (progression Outdoor muette sur la moitié du trek, seuil de jonction).
- Export GPX : notation scientifique près de Greenwich, étapes perdues.
- Poses : 21 séquences incohérentes, recette squat × 1,93, 48 appuis absents des données.
- Run50 n° 4 : test « quitter puis reprendre une séance après recréation » non trouvé.
- 7 avertissements du contrôle qualité (inchangés).
