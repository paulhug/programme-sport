# Galaxy 0.46 — lot 3 Work : GPS, rendu, archives et propriétaire natif

Checkpoint de développement, sans candidate ni APK. Mandat propriétaire après le lot 2 et
[issue #2](https://github.com/paulhug/programme-sport/issues/2), relue avec son ajout GPS du 10 octobre.
Base distante vérifiée : **165d1bdca6e4dbf9c04417c009723305bf9dbed4**, arbre
**efc04f34a9e48317f0366cf20860737155da8102**. Claude : **bf21d4a4af682295f9757fc7c4ed0f898c8110db**,
revérifié avant publication, en lecture seule. Aucun arbitrage Experience nouveau à intégrer.
Le HEAD local `5bc95a04194bbdf5f0ad6357e4743004fa0d0497` est le snapshot de vérification du lot 2,
pas le graphe distant. Checkout propre à la reprise ; publication différentielle sur le parent réel.

## Causes isolées et corrections codées

| Garantie | Cause reproduite / distinction | Correction Work | Preuve et limite |
| --- | --- | --- | --- |
| G46-MAP-02 · acquisition | Un statut réseau indisponible effaçait même un fix GPS récent. Une modification des fournisseurs remettait tout en attente. | Conserver seulement un fix frais d’un fournisseur toujours enregistré, avec permission identique ; revocation/âge/inactivité continuent à l’effacer. Fournisseur fusionné Android intégré s’il existe à partir d’API31 ; demande actuelle initiale annulable à partir d’API30, mises à jour continues conservées sur API28/29 ou refus OEM. | Contrôleur Android simulé : GPS/réseau/fused, résultat initial obsolète/tardif, arrêt, fallback et revocation. Pas de `getLastKnownLocation` ajouté, Google Play Services ni enregistrement de coordonnées. APIs anciennes gardées par version, pas exécutées dans ce banc API34. |
| G46-MAP-02 · caméra | MapLibre émet aussi idle après annulation d’une transition. Son ancienne cible pouvait écraser le nouveau centre GPS demandé et le zoom initial. | `OutdoorCameraTarget` refuse ce retour pendant un suivi avec fix exploitable. Le geste libère d’abord la caméra ; pan/zoom/rotation manuels restent acceptés. Coordonnées toujours éphémères. | Séquence cible GPS → ancien idle → exploration manuelle testée, plus parcours Compose/gestes natifs transmis. Pas de JNI/GPU MapLibre ni mesure de l’écart Galaxy. |
| G46-MAP-05 · secours | Le mutex Canvas entourait le réseau entier et la boucle attendait les tuiles une à une. Une requête lente bloquait les autres, même en cache. | Lectures visibles concurrentes ; quatre requêtes HTTP au plus, hits cache hors de cette file, mutations disque sérialisées. Annulation du viewport empêche publication tardive. Cache 64 Mio/2 048 entrées inchangé, pas de préchargement. | Contre-test avec tuile retenue par latch : autre tuile livrée avant elle, aucun résultat tardif après annulation. Ce correctif concerne le secours Canvas, pas la preuve du freeze natif Galaxy. |
| G46-MAP-05 · fil principal | Chaque viewport local préparait GeoJSON, positions de libellés et bitmaps sur le fil UI avant les mutations MapLibre. | Préparation CPU sur `Dispatchers.Default`, application du résultat sur main seulement si le style est encore le même ; cancellation Compose conservée. | Compilation Android et non-régressions style/lifecycle ; coût GPU et cadence physiques encore ouverts. Les améliorations HTTP du lot 2 restent inchangées. |
| G46-HEALTH-01 · consultation répétée | Les projections déjà indexées étaient redécodées et réagrégées à chaque retour, y compris sans révision nouvelle. | Cache mémoire borné à trois petites lectures complètes pour un propriétaire d’archive ; clé période/fuseau/query/résolution/reçu des têtes **et corrections**. Deux contrôles du reçu aussi sur hit. Pas de cache de résultat limité ni d’épisodes à payload structuré ; sources et schémas inchangés. | Framework SQLite natif hôte : réutilisation, exclusion, nouvel import, réouverture, propriétaire distinct et résolution. Benchmark comparable index chaud sans cache puis cache validé, même archive publique synthétique. Pas de SQLCipher ART/Keystore/archives privées exécutés. |
| G46-AI-01 · JNI | Timeout : ancien fil interrompu puis nouveau fil créé, alors que JNI peut ignorer l’interruption. Cancellation de l’attente laissait également l’ancien appel vivant ; fermeture pouvait se faire hors de son propriétaire. | Un seul `NativeTaskWorker`. Timeout/cancellation/libération mettent l’appel en quarantaine ; aucun chargement parallèle. Fermeture sur le même propriétaire après retour JNI, résultat invalidé, reprise possible après fermeture. `onDestroy` clôt son exécuteur, fermeture CPU en cas d’initialisation ratée. | Appel bloquant contrôlé, recovery, absence de second load, cancellation, libération en vol, fermeture lente sans bloquer le callback et refus après disposal. **Pas d’inférence Gemma**. JNI qui ne revient jamais reste indisponible ; aucune mort forcée de l’application. |
| G46-AI-01 · IPC | Liaison expirée/annulée non déliée ; callbacks d’une ancienne tentative capables de remplir un nouveau waiter. Mort de liaison pendant l’ouverture non signalée au waiter. | Une `ServiceConnection` par tentative, contrôle d’identité, publication volatile du Messenger, unbind après timeout/cancellation/death/null/release. Annulations automatiques transportées par ID de requête pour chat, préparation et diagnostic, sans annuler le tour suivant. | Binder/Messenger et callbacks simulés ; timeout de connexion, ancienne callback et reprise. Aucun crash natif réel ni mort Android/OEM observés. |
| G46-AI-01 · préparation | `prepare` pouvait retourner le backend courant sans effectuer sa préparation quand un autre appel tenait le mutex. | Attente cancellable du propriétaire, puis vérification du fichier et préparation de cette conversation. | Attente contrôlée → vérification réelle d’absence de fichier ; aucune réponse fabriquée, aucun poids réel présent. |
| G46-SEARCH-01 · accès existants | Finder exigeait la sous-chaîne entière : mots éloignés et fautes raisonnables perdaient une destination réelle. | Réutilisation du matcher borné `ContentSearch` sur les mêmes destinations et mêmes filtres. | Requête « carte relief », faute « exercisses », filtre puis reset, ID réellement ouvert. Finder reste un chercheur de fonctions ; recherche transversale/ranking chez Claude. |

Ces causes sont **prouvées sur leurs chemins de code/bancs**, pas attribuées définitivement au téléphone.
La recette Galaxy utilise encore l’APK 0.46.0/code56, sans ces trois checkpoints. Position loin du réel,
carte figée/tuiles absentes après 20–30 s : P0 physique toujours ouvert. Le précédent ordre de grandeur
200 m n’est ni une nouvelle mesure ni une valeur corrigée. Rayon Android ≠ certitude géographique.

## Terrain : capacité exploitable, sans verdict de sécurité

`OsmTopologyEvidence` fournit une lecture bornée, sans réseau ni stockage, de voies explicitement
référencées par ID OSM et sens. Elle conserve hash de réponse, identités, géométrie, accès spécifique
au mode, difficulté canonique/non reconnue, visibilité, surface, pente brute et appartenance réelle
aux relations. Accès conditionnels non résolus. Absence de tag = inconnu, pas autorisation par défaut.
Adaptation à l’activité, exposition, conditions actuelles, trafic et continuité d’accotement restent
inconnus. Une autorisation `foot=yes` ne neutralise ni un grade alpin ni une faible visibilité.

Une connexion demande le même **ID de nœud et ses mêmes coordonnées**. Nœud absent, direction
incorrecte, géométrie incohérente ou membres manquants produisent une issue explicite. Les relations
balisées ne deviennent ni géométrie complète ni sécurité. Aucun classement des alternatives,
remplacement route/sentier ou seuil normatif ajouté au moteur produit.

[Rejeu public](evidence/galaxy-recipe-lot3/terrain-evidence.json) des mêmes réponses du lot 2 :
2 034 voies, 1 959 accès non renseignés/interprétables, 34 restrictions explicites, 24 limitations,
17 autorisations par tag ; 5 grades alpins et 9 faibles visibilités reconnues. Difficulté inconnue ou
non canonique sur 1 798 voies, visibilité inconnue/non canonique sur 1 809. Ce sont des comptes du
**réseau**, jamais la couverture technique d’un trajet IGN. Le témoin de deux voies effectivement
connectées prouve seulement la topologie ; il n’est pas une recommandation de marche.

Le banc compare les arêtes IGN avec les arêtes OSM exactes, sans arrondi ni rayon de proximité :
aucune correspondance sur les 708 étapes testées. 634 n’ont pas d’arête exacte ; 74 géométries
d’étape ont moins de deux points utilisables malgré une longueur source, donc aucun raccord inventé.
Même une correspondance géométrique complète future serait distincte de l’identité du tronçon
(et d’un éventuel pont/tunnel) : **aucun transfert automatique de tags autorisé**.
`route-safety-v2` Claude et ses décisions ne sont ni remplacés ni raccordés unilatéralement.

## Capacités connues : état réel, pas nouveau cahier des charges

| Capacité | Code/contrat actuellement accessible | État et suite déterminée |
| --- | --- | --- |
| Programmes multi-objectifs | `GoalPrograms`, `GoalProgramComposer`, `GoalProgramsScreen`, `Programs2027Host` ; contrat PROGRAMS-2027 | Existe : objectifs distincts, héritage/exception, cycle de vie, journal et concurrence. `Snapshot.input` passe par `trainingGoals`, donc programme suspendu n’est pas une suppression des objectifs. Pas reconstruit. Actions de cycle de vie depuis Progrès encore annoncées « reste » par Claude ; existent dans feuille de route. |
| Prochaines séances / multisport | `Coach.build`, `CoachScreen`, `RunningPrograms`, `CoachRecovery`, `CoachPeriodization` | Existe : horizon glissant, propositions séparées du réalisé, objectifs priorisés, récupération/restrictions et matériel. Ne pas transformer la trajectoire en calendrier garanti ni inventer des réalisations. Recette réelle de compréhension/temps reste à faire. |
| Sports spontanés / historiques | `TrainingHome2027` → activité libre, `ActivityForm`, journal `HistoryScreen`, fiches réalisées/bilans | Entrées existantes et raccordées ; pas une capacité absente à recréer. Historique durable existant. Audit visuel/hiérarchie et accès Today avec séance active chez Claude ; restauration de séance conservée. |
| Santé globale / familles / originals | `Health2027`, `HealthReading2027`, `HealthMetricReading`, `HealthDataWorkspace`, `overviewPage`, `readHealthSummary` | Métriques longues et sources navigables ; résolutions multi-familles codées/testées mais **non raccordées à la présentation globale**. Les anciennes vues denses peuvent encore refuser honnêtement. Arbitrage Claude pour raccord, résolution, progression et drill-down global. |
| Synchro Santé | `HealthAutoController`, reader/preferences/work, `HealthAutoSettings`, imports Samsung/HC et staging | Pause/reprise/forcer et conservation des imports existent. Automatique HC prépare un aperçu à confirmer ; canal Samsung direct distinct. Pas de promesse de flux instantané ni changement de politique de confirmation. Cadence et permissions réelles encore ouvertes. |
| Assistant / historique long | `Assistant2027`, reprise temporelle, `LocalAssistantRuntime`, service isolé et contrats de consentement | Fil durable et reprise existent, moteur renforcé. Généraliste et multitours **à éprouver avec Gemma réel** ; présence d’un fichier/test de race n’établit pas l’inférence. Pas de redownload imposé. |
| Recherche transversale | Finder/AppDestinations, ContentSearch, catalogue/exercices/matériel et objets séparés | Matcher fonctions corrigé ; index/périmètres/présentation transversale restent partiels et non adoptés. « traction » ne devient pas un faux accès Finder : vraie recherche du catalogue disponible. Aucun index privé global ajouté. |
| Exercices / pédagogie | `ExerciseSketchPreview`, `ExerciseSheet2027`, `ExerciseExplorer2027`, contrat PEDAGOGY-2027 | 201 fiches/5 guides préservés. Vignettes encore legacy ; 3D manipulable/temporalité finale absente. Capacité de rendu et convention de vignettes à adopter par Claude, pas substitut 2D imposé. |
| Offline / imports-exports | `OfflineRouteController`, `OfflineMapStore`, `OfflineMapService`, GPX RouteMath/RoutePlanner, TCX, sauvegardes chiffrées et CSV | Capacité existe, paquets publiés distincts d’incomplets ; ouverture viewport IO/cancellation, routes aussi dans le hub. Pas de téléchargement massif. GPX = tracé, pas réalisation ; CSV distinct de sauvegarde. `route-export-v2` Claude non intégré ; FIT non annoncé comme parseur existant. |
| Navigation / fidélité | `MainActivity`, AppDestinations, Today/Training/Outdoor/Assistant/Programs/Progress/Health 2027 ; matrice de fidélité | 19 destinations réelles contrôlées statiquement. Haut Today inchangé. Présence/compilation ≠ fidélité physique ; bas Today, accueil avec séance, briefs et cohérence visuelle restent chez Claude. |

L’inventaire est une comparaison source, pas une nouvelle validation globale de ces fonctionnalités.
Les anciens tests non rejoués restent historiques. Aucune nouveauté plateau/mains libres/ciel/vidéo
n’est commencée. Aucun travail sur le corpus culturel de Work 2, aucun Editorial fusionné.

## Validation de ce checkpoint

**64 cas hôte distincts dans 18 classes et 5 contre-tests Python verts**, sans addition des
passages ni des lots anciens. Compilation Android et instrumentation réussies, instrumentation
non exécutée. Contrôles destinations/Compose/claviers et diff verts ; scan de l’index décrit
séparément. Dernière lecture comparable Santé : index chaud sans réutilisation **2 981,82 ms**,
cache avec reçu **159,21 ms** ; relevé hôte unique, pas performance Galaxy ni seuil de recette.

## Limites et prochaines preuves utiles

- Aucun appareil `adb`, aucun émulateur/system-image/KVM accessible ; pas de vraie inférence, poids
  Gemma, capture/rendu GPU, IPC Samsung/HC ou archive privée testés. SDK/Java/Gradle permettent
  compilation Android et tests hôte. Les APIs28/29/36 ne sont pas exécutées dans le filtre API34.
- GPS : comparer localement brut accepté, marqueur transmis, pixels et cible caméra avec référence
  physique, puis âge/fournisseur/permission à premier fix et après 30 s. Pas de coordonnées dans
  traces publiées. Séparer freeze UI, animation/caméra, fond absent et offset géographique.
- MapLibre : cache froid/chaud, erreurs/429, gestes et rotations, style en cours de remplacement,
  frames/main/GPU et arrière-plan ; le latch Canvas ne démontre pas la fluidité native.
- Santé : mêmes périodes et drill-down avec SQLCipher/Keystore natifs, changements concurrentiels,
  reprise de requête/index et mémoire maximale. Le cache ne retire aucune limite de vue ni ne
  produit de fausse exhaustivité. Les tables et originals ne changent pas.
- Assistant : poids/empreinte/runtime réel puis « Comment tu vas ? », sujet général, multitours,
  annulation/timeout, redémarrage isolé et reprise. Si JNI reste bloqué, signaler l’indisponibilité ;
  recyclage de processus à éprouver sans sacrifier l’UI ni prétendre que les threads sont tuables.
- Adoption Claude : résumé global Santé/source/résolution/drill-down ; présentation des axes et
  inconnus terrain ; Finder transversal ; vignettes/3D ; bas Today et accès général avec séance.
  Les capacités Work sont candidates, pas décisions de direction artistique.

Suite : raccorder les capacités adoptées, terminer les limites techniques et établir les preuves
natives accessibles, puis recevoir l’Experience Claude. La phase inédite vient **ensuite** ; validation
interne globale puis grosse bêta tardive. Ce checkpoint ne clôt ni G46 ni l’issue #2.
[Preuves exécutées](evidence/galaxy-recipe-lot3/README.md), [relais](GALAXY-0460-CLAUDE-HANDOFF.md).
Preview, version/code56, schéma, sauvegardes et `SEC-O2` restent inchangés ; aucun effacement.
