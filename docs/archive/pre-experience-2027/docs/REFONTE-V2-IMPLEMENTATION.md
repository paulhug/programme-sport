> **ARCHIVE — SUPERSEDED comme guide de développement actuel.** Les preuves datées et contrats utiles restent consultables ; appliquer les lois et BOUNDARIES 2027 du dépôt courant. Cette archive ne réactive aucun gel ni aucune ancienne UI.
>
> Copie intégrale de `docs/REFONTE-V2-IMPLEMENTATION.md` au HEAD `8fd0a2d8917cb37748faee36876e7b2930fd52b4`, blob `8e7f1521c2fbc7ef0971b1f5712cbfc0f3b0fa69`. Le corps original commence après le séparateur ; il est conservé sans modification. Les liens relatifs historiques se résolvent dans [le document du snapshot source](https://github.com/paulhug/programme-sport/blob/8fd0a2d8917cb37748faee36876e7b2930fd52b4/docs/REFONTE-V2-IMPLEMENTATION.md), pas depuis ce dossier d’archive.

---

# V2 — état d'implémentation et reprise

Directive prioritaire : [REFONTE-RADICALE-V2](REFONTE-RADICALE-V2.md). Les missions Run52 et les
critères physiques Run51/0.43 restent obligatoires. Une ligne codée n'est jamais une validation.

## Checkpoint 7 — localisation Outdoor réelle opt-in

Base distante vérifiée : `98cb4fed5a5b64d6bc3158c168f5fdadcac80129`, sixième checkpoint.
Candidate **0.46.0 / 56**, aucune micro-bêta. Le mandat du propriétaire supersède le retrait
historique de FINE/COARSE décrit au checkpoint 3 ; WIFI reste retirée, BACKGROUND interdite.

Ma position et suivi de parcours utilisent Android au premier plan et MapLibre localement.
États permission/qualité/fraîcheur, précision, marqueur, recentrage, caméra libre, progression
sur segments réels et profil synchronisé sont intégrés. Les couches IGN/OSM/photo/relief/
courbes/pentes/hiver, POI, offline, Boucle/A→B/Trek, GPX et export protégé sont conservés.
Le centre live ne devient pas implicitement une requête de tuile, de trajet ou de Topo25.

Architecture et limites : [OUTDOOR-LOCALISATION-V2](OUTDOOR-LOCALISATION-V2.md).
Le gate transversal propre du nouveau SHA, la CI, la signature, le manifeste de l'APK réellement
livré et la recette physique Galaxy restent des niveaux de preuve distincts.

## Checkpoint 1 — socle visuel et premiers parcours, 7 octobre 2026

Base `b77170725bca1198281431e742ede1fe4397c86a`. Version inchangée 0.45.0 / 55.
Pas d'APK, pas de CI, pas de secret nouveau. La source du checkpoint est identifiable dans
l'historique Git après le commit qui contient ce document.

| Surface | État à ce checkpoint | Reste à vérifier/implémenter |
|---|---|---|
| Identité et navigation | Nouveau langage de lumière/pastels, navigation flottante, 5 routes conservées | Rendus petits écrans/clair/sombre/grands textes, accessibilité |
| Aujourd'hui | Objet de rythme enregistré, message et séance du moteur, actions existantes | Signaux Santé réellement présents, continuité vers détails |
| Graphes | Glissement horizontal, réticule, area sans combler les lacunes, exact/accessible | Parcours tactiles et densité, rendu, comparatifs avancés |
| Entraînement | Séance chaude, trajectoire et exploration visuelle | Exécution/pause/reprise, écrans secondaires |
| Programmes | Hub reconstruit, moteurs/liens canoniques conservés | Fiches, modification/suppression, calendrier |
| Progrès | Lecture expressive, domaines liés, absence de durée respectée | Objectifs/records, drill-down complet |
| Santé et sous-métriques | Travail parallèle hors checkpoint | Heures/périodes, données fines, baseline/contexte/source |
| Couverture Samsung | Travail parallèle hors checkpoint | Index borné, calendrier, imports/erreurs/statut honnête |
| Outdoor | Évaluation MapLibre Native en cours, hors checkpoint | Transport protégé, GPU/caméra/couches/offline/segments |
| Corps et exercices | Reconstruction des illustrations en cours, hors checkpoint | Anatomie/latéralité, posture/amplitude/alignement, médias |
| Assistant, profil, paramètres | Travaux en cours, hors checkpoint | Continuité et scénario général multitour |
| États secondaires | Socle commun seulement | Inventaire exhaustif et suppression des vestiges V1 |

Contrôles rapides réussis : `check_compose_imports.py`, `check_gradle_scripts.py`,
`check_workflow_self_trigger.py`. Ils ne prouvent ni la compilation, ni l'ergonomie. La compilation
Android est en cours ; le runtime Gradle/JDK/SDK est hors dépôt. Aucune assertion historique ou
test métier retiré. L'AAR Samsung officiel et les dépendances vérifiées restent requis.

## Politique de suite

Checkpoint substantiel → tests ciblés → intégration des grands domaines → revue des 23 missions
V2 → gate transversal cohérent → une seule bêta signée. Pas de validation écran par écran.
Les états `codé`, `compilé`, `testé localement`, `validé CI`, `signé`, `Galaxy` restent séparés.

## Checkpoint 2 — intégration des univers, 7 octobre 2026

Parent : `2fa8e60db40933e42c00d8c04753448934d29014`. Version inchangée. Aucun APK/CI/tag.

| Univers | Code intégré | Preuve locale à ce checkpoint | Reste ouvert |
|---|---|---|---|
| Santé | Fiches source/unité, heures, calendrier, exacts, min/max/moyenne, contexte, précédents et quartiles ≥8 | Exploration moteur 9 tests ; 7 parcours métriques ; sommeil et archives | Séries fines longues ; énergie/température Samsung ; contexte Assistant |
| Aujourd'hui | Trois signaux réels au maximum, liens métriques, confidentialité active | 3 tests signaux, shell et rendus | Recette données privées Galaxy |
| Couverture | Calendrier réel, quantités/fenêtres/statuts/erreurs, source et diagnostic | 5 domaine, 3 store et 5 parcours UI | Ventilation producteurs HC, exhaustivité réelle toujours non prouvée |
| Outdoor | MapLibre Native, ressources locales, transport contrôlé, segments/POI/profil/caméra/offline | 6 tests style/transport ; parcours map, couches, offline et itinéraire réussis | GPU, mémoire, fluidité et praticabilité terrain sur Galaxy |
| Anatomie/médias | Atlas face/dos, zones canoniques, poses originales volumétriques et atelier | 2 tests ; 5 familles de mouvements, atlas et atelier relus à 360dp/130 % | Autres poses, rendus calibration/tests, essai physique |
| Programme/progression | Objectifs, exercices, historique, calendrier et records navigables ; comparaisons par source/origine/unité | 12 tests nouvelles comparaisons ; shell/progrès | Compositeur/adaptation live, parcours historiques complets |
| Assistant et réglages | Généraliste, contexte choisi, actions confirmées, import et sauvegardes réorganisés | Compilation ; routes 19/19 | Suite multitour et sécurité intégrales ; contexte fiche Santé |
| Socle secondaire | Formulaires, erreurs, actions et dialogues partagés V2 | Contrôles statiques réussis, navigation, graphes/grands textes | Audit des vestiges et notification motion dans test Robolectric |

Les deux lots UI ont exécuté respectivement 64 tests (18 échecs) puis 44 (3 échecs).
Les assertions métier ont été conservées ; les marqueurs de navigation suivent les nouvelles
compositions. Deux sélecteurs de source et la notification du provider simulé sont en correction.
Ces lots recouvrent plusieurs tests : ne pas additionner leurs totaux ni déclarer le gate complet.

La maintenance des verrous conserve toutes les coordonnées antérieures et les 962 empreintes
d'artefacts existantes. MapLibre 13.6.1 et ses dépendances ajoutées sont verrouillés et vérifiés ;
licences/notices originales sont embarquées. Évaluation : `design-v2/OUTDOOR-MAPLIBRE.md`.

La revue finale reste active : un agrégat calculé à partir de mesures observées est explicable,
mais un score physiologique ou une période non mesurée ne doit jamais être inventé.

## Checkpoint 3 — profondeur et continuité, 7 octobre 2026

Parent : `b8f60a3c9212deacdd82838ce2c6d8a9923ba829`, arbre parent
`c8275742408c39de5ea58d8bca03026e6d1f9a2a`. Version inchangée 0.45.0 / 55. Aucun APK ou CI.

- Séries fines longues : lecture par jours/heures bornés, nombre réel de mesures, moyenne
  pondérée par échantillons, extrema originaux et retour au jour/point source. Une limite
  rend la synthèse entière indisponible ; les jours absents ne deviennent pas des zéros.
- Énergie et température Samsung : scores et unités fournis, températures absolues et extrema
  sources séparés. Sommeil HC : fenêtre coucher–réveil calculée explicitement, réveils inclus,
  distincte de la durée réelle de sommeil. La découverte d'une série n'est jamais sa dernière mesure.
- Couverture : cache SQLCipher v4 additif par révision et producteurs HC réels. Application
  absente, classement incomplet et source illisible restent distincts. Reprise mensuelle bornée ;
  une page illisible ne bloque plus les suivantes. Identités techniques repliées.
- Assistant : contexte typé sans copie des mesures, relecture actuelle au Send, consentement
  vérifié avant l'ouverture et avant la réponse, confidentialité des échanges Santé ciblée.
  Correction de priorité douleur/palpitations écrite après le lot UI ; régression à réexécuter.
- Forme et capacités : cinq axes ouvrent leurs faits datés et leurs sources ; absence de score
  global vérifiable explicitée. Compositeur, adaptation live, tempo/RIR, corrections de séance,
  verrouillage, imports et diagnostics reconstruits. Journal : conflits visibles et détail source.
- Mouvement : expansion hebdomadaire partagée, tracés progressifs et préférence système observée.
  MapLibre : permissions GPS/Wi-Fi inutilisées retirées, Vulkan facultatif, notices conservées.
  L'audit APK exige désormais les classes V2 et la bibliothèque ELF arm64 sans prétendre prouver le GPU.

### Preuves et limites de ce checkpoint

Compilation principale et tests Kotlin réussies avec dépendances vérifiées strictement.
Moteur : lot de 52 tests réussi, puis 16 tests sommeil/contexte réussis après ajout de la fenêtre
HC (lots recouvrants). Domaine couverture : 8/8 après reprise dédiée. UI : 126 exécutés,
102 réussis, 24 échecs. Parmi les réussites : archives, migration/reprise de couverture,
signaux du jour, anatomie, capacités, tempo/RIR, réduction système des animations, contexte
Assistant et diagnostics. Les échecs de fixtures/cibles défilantes, la priorité du triage et
les derniers raccords Santé sont corrigés ou en correction ; **le gate UI n'est pas déclaré vert**.
Audit packaging : 13 tests Python réussis. Aucun contrôle historique retiré.

Captures synthétiques natives relues pour courbes mensuelles, phases sommeil, atlas/exercices,
couverture et plusieurs espaces principaux. Cela ne prouve ni la fluidité GPU ni la recette Galaxy.
Suite : propager l'heure inconnue aux dernières synthèses, exclure les activités à relire des
comparaisons Endurance sans effacer leurs sources, terminer les derniers formulaires et leurs
gardes d'abandon, réexécuter les corrections groupées, puis un gate transversal cohérent.
Ce checkpoint sauvegarde le travail substantiel ; ce n'est pas une bêta intermédiaire.

Audit Git : delta de ce checkpoint sans finding ; l'historique conserve un finding
`unreadable-archive` sur le ZIP documentaire déjà tronqué dans `b771707`. Les empreintes du
HEAD initial/distant sont identiques. Scanner inchangé ; détail dans `KNOWN_ISSUES.md`.

## Checkpoint 5 — gate local et corrections consolidés, prêt pour l'unique CI

Parent **`06dc7b9007f01327f3e9373e3fada8710029fc69`**, arbre
`63cc2c1e14c0f93e4fe03bcaa9c66038985cae69`. Candidate **0.46.0 / 56** ; aucun APK V2,
dispatch CI ou nouvelle signature. Les assertions métier historiques restent conservées.

| Étape | Résultat établi | Portée exacte |
|---|---|---|
| Passage complet sur checkpoint 4 propre | 1916 tests, dont 737 UI ; neuf échecs UI, zéro erreur/ignoré | Six modules ; [rapport initial](evidence/v2/transversal-first.json), premier passage non vert |
| Corrections groupées et réexécution | Sept classes UI, 35/35, aucun échec/erreur/ignoré | Navigation sauvegardes/programmes, sélecteurs des références et Santé ; nouveau test du format des moyennes |
| Consolidation des rapports par suite | 1917 cas distincts verts, dont 738 UI ; zéro échec/erreur/ignoré | [local-final.json](evidence/v2/local-final.json) ; corrections locales `sourceDirty=true`, pas une seconde exécution intégrale |
| Lint Preview initial et après corrections | Zéro erreur/fatal, 29 avertissements | Aucun assemblage/signature APK ni résultat matériel déduit |

Répartition consolidée : domaine 93, moteur 935, contenu 3, connecteurs 118, données locales
30, UI 738. Les résultats ciblés antérieurs ne sont pas ajoutés à ce total. La présentation
des moyennes calculées est arrondie à deux décimales et marquée `≈` si différente ; le volet
Calcul et précision montre le résultat dérivé à six décimales et sa méthode. Les mesures
originales, extrema, unités et horodatages ne sont pas arrondis par ce changement.

Suite : sauvegarder ce checkpoint, puis un seul workflow `build-preview.yml` sur HEAD exact,
`publish_release=false`, gate complet propre, lint, signature historique et audits. CI V2,
octets de l'APK livré, source embarquée, certificat et accessibilité ne sont pas encore établis.
La recette matérielle des 23 missions reste ouverte.

## Checkpoint 6 — Run53, synchronisation du banc matériel et pose haute de traction

Parent poussé **`4fb67ff7130ea2efd2c48b262d923385ff3dd87b`**, arbre
`11413ba69d763ab2fa4a3df1b65232347594f8dd`. Candidate **0.46.0 / code 56**, sans APK V2 livré.

| Étape | Résultat réel | Limite / suite |
|---|---|---|
| CI Run53, tentative 1 | Run `37663211886`, job `112935725414`, terminé en échec à 18:17 UTC ; UI 737/738, timeout calibration API 34 ; cinq autres modules réussis | Aucun APK/artefact ; assemblage/signature/audits sautés |
| SDK et nettoyage | SDK officiel 1.1.0, 501608 octets/SHA validés à 17:58:37 UTC ; pointeur neutralisé ; nettoyage clé/SDK réussi | Aucun autre secret/certificat modifié, statut ancien de job en cours non réutilisé |
| Correctif du banc matériel | Fermeture du formulaire et du message réellement attendue avant le clic ; budgets/assertions conservés, diagnostic et non-écriture renforcés | Aucun correctif produit de calibration ; causalité du timeout non définitivement établie |
| Tests ciblés finaux | Anatomie 2/2 à 18:42 UTC + matériel 3/3 à 18:46 UTC, cinq cas distincts, zéro échec/erreur/ignoré | Deux lots locaux finaux ; passages antérieurs historiques, pas un gate CI complet |
| Lint et contrôles statiques | lint Preview zéro erreur/fatal, 29 avertissements ; 12 contrôles statiques verts | Pas un assemblage/signature APK |
| Illustration de traction | Pullup/chinup/neutral relus clair/sombre ; chest_bar corrigé et relu, tête entière, barre au sternum supérieur, mains fixes | Rendus natifs synthétiques 360 dp / texte 130 % ; aucune validation Galaxy anticipée |
| Capacité de lancement | Quatre appels navigateur expirés après 300 s, reset/état compris ; GitHub lecture/push disponible | Dispatch et administration SDK absents du connecteur, aucune nouvelle autorisation requise |

Preuve durable : [run53-first-ci.json](evidence/v2/run53-first-ci.json), run et job terminés.
Validation finale liée aux sources actuelles :
[checkpoint-6-tests.json](evidence/v2/checkpoint-6-tests.json).

Le lot local est vérifié ; sauvegarder le checkpoint, vérifier son HEAD distant, puis,
quand la capacité d'outil revient, lancer `build-preview.yml`, `source_ref` égal à son
**nouveau SHA complet**, `publish_release=false`.
La procédure SDK reste couverte par l'autorisation acquise de la mission, avec neutralisation
après lecture vérifiée et nettoyage du runner. Rejouer le cinquième checkpoint ne testerait
pas ces corrections. L'indisponibilité observée du navigateur est une limite d'outil, sans
blocage d'authentification constaté.
Le run Run53 échoué reste une preuve d'incident ; les 1917 cas consolidés localement ne sont
pas présentés comme 1917 cas CI verts. Matériel GPU/IPC et recette Galaxy restent ouverts.

## Matrice des 23 missions V2 — raccords et recette

Revue du 7 octobre 2026, après le checkpoint 3 et les corrections groupées suivantes.
Les fichiers et objets/fonctions cités ci-dessous désignent le code réel : UI dans
`app-ui/src/main/kotlin/com/programmesport/adaptive/`, moteurs dans
`engine-core/src/main/kotlin/com/programmesport/`, archive/domaine dans
`domain-model/src/main/kotlin/com/programmesport/healtharchive/` et `data-local`.
Les suites citées existent ; leurs lots ciblés recouvrants ne constituent pas le gate final.
Les rapports de compilation/JUnit sont consolidés par le gate, sans additionner plusieurs
passages d'un même cas. **Aucune ligne de cette matrice n'affirme une validation Galaxy.**

| Mission | Comportement réellement raccordé / fichiers | Preuve ciblée existante / limite |
|---|---|---|
| 1 · État du jour | `MainActivity`, `SignatureV2`, `TodayHealthSignals` : état/semaine du journal, jusqu'à trois signaux reçus ouvrables, prochaine séance moteur | `Run52ProductShellTest`, `TodayHealthSignalsTest` ; première impression et données privées à recetter |
| 2 · Univers BPM | `HealthHomeScreen`, `HealthMetricReading`, `HealthMetricViews` : séries fines, dernière valeur, extrema, moyenne, exacts/source | `HealthMetricV2JourneyTest`, `HealthMetricExplorerTest` ; réception réelle Samsung/HC non prouvée |
| 3 · Heures/jour/semaine/mois | `HealthMetricExplorer`, `HealthMetricAggregateViews` : périodes, jours calculés, retour aux mesures originales | `HealthMetricV2JourneyTest`, `HealthMetricAggregationJourneyTest` ; plafonds explicites, aucune synthèse partielle |
| 4 · Point précis | `ProductComponents`, `HealthMetricViews` : glissement/réticule, point exact et boutons accessibles | `HealthMetricV2JourneyTest`, parcours graphiques Run52 ; tactile/haptique Galaxy à éprouver |
| 5 · Contexte de mesure | `HealthMetricExplorer.contextIndex`, `HealthMetricViews` : événements chevauchants, filtres disponibles et source du point | `HealthMetricV2JourneyTest`, `HealthSessionContextTest` ; contexte absent/limité annoncé, repos jamais déduit d'un BPM |
| 6 · Sommeil trois mois | `HealthDashboard`, `HealthMetricReading`, `HealthMetricAggregateViews` : durée fournie ou fenêtre HC calculée séparée, accès jour/source | `HealthProductJourneyTest`, `HealthMetricAggregationJourneyTest`, `HealthSleepV2InteractionTest` ; phases/scores seulement si reçus |
| 7 · Tendance | `HealthMetricExplorer`, `HealthMetricAggregates` : comparaison précédente, moyenne pondérée par mesures, Q1–Q3 explicables | `HealthMetricExplorerTest`, `HealthMetricAggregatesTest` ; période/comparables insuffisants restent indisponibles |
| 8 · Activité historique | `HealthHomeScreen`, `HealthArchiveOverview`, `HealthArchiveNavigation` : recherche globale et détail daté avant import | `HealthProductJourneyTest`, `HealthArchiveBrowseRegressionTest`, `HealthSourceDatesRegressionTest` ; archive privée pluriannuelle à éprouver |
| 9 · Récente/meilleure | `ProgressHomeScreen`, `EnduranceProgressScreen`, moteur `EnduranceProgress` : distances/contexte comparables, résultats à relire exclus | `EnduranceProgressTest` ; absence et non-comparabilité conservées |
| 10 · Forme et axes | `ExerciseProgressScreen`, `CapacitiesScreen` : cinq dimensions ouvrent faits datés, sources, exercices/tests/activités | `CapacitiesJourneyTest` ; aucun score global vérifiable fourni, pratique de mobilité distincte d'amplitude mesurée |
| 11 · Évolution exercice | `ExerciseProgressScreen`, moteur `ExerciseProgress` : dernier/précédent, records, charge/reps/volume et séances liées | `ExerciseProgressTest`, parcours Progrès/Force ; matériel, convention et technique restent séparés |
| 12 · Couverture Samsung | `HealthDataCoverageScreen`, `HealthCoverage`, `HealthDataStore` : lectures/fenêtres/quantités/catégories/erreurs, calendrier dérivé SQLCipher | `HealthCoverageTest`, `HealthCoverageStoreTest`, `HealthCoverageJourneyTest` ; archive reçue distincte d'exhaustivité fournisseur |
| 13 · Périodes manquantes | Mêmes fichiers : mois/jour/catégorie, absence reçue visible, index mensuel borné/reprenable | Suites couverture ; enveloppe d'événement non transformée en jours observés |
| 14 · Canaux/producteurs | `HealthProducerLabels`, `HealthDataCoverageScreen`, `HealthSourceV2` : direct/HC, Samsung/autres/provenance absente/cache incomplet distincts | Suites couverture ; IDs exacts au diagnostic, aucune attribution Samsung devinée |
| 15 · Trek | `RouteWaypointsEditor`, `RoutePlanner`, `RouteItinerary`/contrôleur : étapes, poignée/boutons, inversion, calcul par tronçon/cache | `RouteItineraryJourneyTest`, `RouteWaypointsDragTest`, preuve publique `RoutePublicTrekTest` Run52 ; praticabilité terrain non validée |
| 16 · Boucle | `RoutePlanner`, `RouteQuality` : pénalité impasse/retracement, aller-retour volontaire distinct | Suites qualité/itinéraires conservées ; contrôler les nouvelles boucles réelles |
| 17 · Carte/profil | `RoutePlanner.ElevationChart`, `MapLibreRouteRenderer` : sélection partagée carte/profil, altitudes et segments conservés | `RouteProfileInspectionTest`, `RouteProgressUiTest` ; altitude absente non inventée |
| 18 · Carte moderne | `MapLibreRouteRenderer.routeMapStyle`, transport protégé, `OfflineMapPanel` : moteur natif, halo/labels locaux, caméra, couches/POI/offline | `MapLibreStyleTest`, `MapLibreTransportTest`, parcours map/offline ; GPU Vulkan, mémoire et fluidité non validés par Robolectric |
| 19 · Pourquoi séance | `ProductHomeScreens.TrainingHomeScreen`, Coach/programmes : raisons moteur et quatre prochaines, prescriptions conservées | Parcours Programmes/Entraînement Run52, `LiveEditJourneyTest` ; pause/reprise physique à conserver |
| 20 · Corps crédible | `BodyMap`, zones canoniques `BodyLocation` : atlas face/dos, latéralité, sélection précise | `AnatomyMediaV2Test`, `DetailedBodyJourneyTest`, captures synthétiques ; jugement anatomique/tactile physique ouvert |
| 21 · Apprendre exercice | `ExerciseDetails` : poses originales volumétriques, phases manuelles/animation, atelier agrandi, consignes et liens médias explicites | `AnatomyMediaV2Test` ; cinq familles relues, vidéos externes non intégrées, pédagogie physique à recetter |
| 22 · Toute l'application | `GoalProgramsScreen`, `GoalProgramComposer`, `Screens`, `Forms`, `SettingsScreen`, `AppLock`, composants/modales partagés | `SecondaryFormsJourneyTest`, `GoalProgramComposerJourneyTest`, navigation, live/import/diagnostic ; cohérence de toutes surfaces sur Galaxy à juger |
| 23 · Assistant général | `AssistantScreen`, `AssistantSession`, `AssistantSelectedContext`, adaptateur `AssistantHealthArchive` : général sans contexte forcé, contexte choisi au seul message, faits frais/consentement/triage | `AssistantContextV2JourneyTest`, `AssistantHealthMetricArchiveTest`, `AssistantHealthMetricContextTest`, suites multitour historiques ; génération/performance du modèle réel à éprouver |

Les preuves durables Run51/Run52 restent dans `docs/evidence/run51-*`, `run52-product/` et
leurs gates archivés ; elles ne prouvent pas les modifications V2. Le passage après corrections
est conservé dans [checkpoint-4-tests.json](evidence/v2/checkpoint-4-tests.json) : **60 UI,
35 moteur, 13 domaine**, sans échec/erreur/ignoré ; **156 tests Python et 12 contrôles statiques**
réussis. Ce sont des contrôles ciblés de correction, pas un passage intégral des six modules.
Candidate prévue **0.46.0 / code 56**, sans APK construit ou livré à ce stade. Le passage
transversal local et sa consolidation après corrections sont décrits au checkpoint 5 ci-dessus.
La CI complète, lint dans ce checkout propre, manifeste fusionné, classes/ELF dans l'APK signé
et identité exacte restent une étape de livraison distincte. Un paquet ELF présent ne prouve
pas le rendu GPU. Le premier essai CI V2 Run53 a échoué ; son incident et le correctif suivant
sont conservés au checkpoint 6 ci-dessus.

Recette physique unique, toutes surfaces et non-régressions :
[RECETTE-V2-GALAXY](RECETTE-V2-GALAXY.md). Toute absence de données, limite ou fonction
conditionnelle y est explicitée ; la recette ne demande ni effacement ni données privées.
