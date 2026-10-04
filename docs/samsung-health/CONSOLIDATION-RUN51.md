# Consolidation après retour physique Run50 — cycle Run51

État de travail, pas une livraison. Base reprise : `9171432c02024b745f19c001bfc91c221be65a1c`,
0.43.0 / 53. Mandat : [DIRECTIVE-RUN51](DIRECTIVE-RUN51.md). Aucun nouveau build signé à ce stade.

## P0 consultation : défaut reproduit et correction engagée

Le chemin Run50 `HealthDataWorkspace.overview → current(types=Exercise/Sleep/Distance/Calories)
→ HealthEpisodes.build` conservait les records complets des activités Samsung, donc leurs
`SESSIONS.log`, GPS et phases imbriquées, puis construisait les points et associations.
Le budget de 64 MiB concernait les pages JSON sérialisées, pas leur expansion en objets,
leurs copies et les points dérivés. La pagination de 20 épisodes arrivait ensuite, trop tard.
Le précédent test pluriannuel utilisait des enveloppes d’exercice HC sans log imbriqué :
il ne couvrait pas cette amplification Samsung. Un contre-test reproduit maintenant
1 800 points chargés par l’ancien chemin pour une simple liste, zéro par le nouveau chemin,
avec les 1 800 points toujours présents dans le détail et l’original intact.

Ce défaut architectural est établi par le code et le test synthétique. Il ne constitue
pas une attribution certaine du crash Galaxy privé, dont ni stacktrace ni archive ne sont
disponibles ici. La sonde JVM synthétique isolée confirme l’amplification : avec **256 MiB de heap**,
365 événements / 438 000 points (environ **33 453 345 octets JSON**, donc sous l’ancien
budget de 64 MiB) provoquent `OutOfMemoryError` en conservant les séries du mode `legacy`.
Le mode `indexed`, même générateur et même limite, termine avec 365 épisodes et zéro point
fin en liste. C’est une preuve d’allocation JVM, pas un essai Android/SQLCipher/Galaxy.
Reproduction : `gradle -I tools/health_archive_memory.gradle :domain-model:healthArchiveMemoryIndexed` ;
la tâche sœur `:domain-model:healthArchiveMemoryLegacy` **doit échouer par OOM** dans son
processus isolé et ne fait pas partie d’un gate normal censé rester vert.

Corrections engagées :

- schéma santé 3 : index compact chiffré dérivé, file de reconstruction persistante, une page
  à la fois, sans réécriture des sources ; migration ne décodant pas toutes les archives ;
- reconstruction à la demande de la période consultée, requêtes SQL bornées et lectures
  chaudes sans décodage brut ; confirmation/restauration enfilent leurs nouvelles pages ;
- consultation indépendante de l’import, fenêtres de 1/7/28 jours, navigation et saut de date ;
- détail chargé par fenêtres 15 min/1 h/6 h/24 h ; un dépassement garde les contrôles ouverts ;
- indices d’origine des tableaux conservés pour les références et corrections de points ;
- historique source : références seules dans la liste, original chargé au clic.

## P0 datation : aucune correction par supposition

Les deux lecteurs existants utilisent les `startTime/endTime` de mesure ; `importedAt` et
`modifiedAt` sont des champs d’audit distincts. La reconstruction prend aussi les dates de
mesure, sans repli sur l’import. Le cas mars → réception/mise à jour octobre passe sur le
stockage et la reconstruction synthétiques ; les contre-tests SDK multi-familles Samsung et HC passent.

L’audit compare l’enveloppe avec les sessions imbriquées, signale les intervalles invalides,
les sessions extérieures, chevauchantes ou l’écart enveloppe/session unique. Il ne déplace
jamais un événement en devinant quelle date serait vraie. Les écarts restent visibles dans
la fiche ; les comparaisons temporelles les excluent. Les dates brutes et dates d’audit ont
des libellés séparés. La cause des activités privées datées d’octobre n’est pas encore prouvée.

Références SDK primaires consultées :

- https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.data/-health-data-point/index.html
- https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.data.entries/-exercise-session/index.html
- https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-exercise-type/index.html

## Références physiques et suite du cycle

Run50 Galaxy : inspection tactile d’un point précis et pause/reprise ultérieure de séance
validées par le propriétaire. Ces constats ciblés sont conservés, pas étendus à d’autres fonctions.

Reste : terminer les preuves P0, l’accès Assistant local borné et la retrouvabilité des objets,
la généralisation des parcours, recherche/POI/qualité topologique, vrai paquet hors ligne,
consolidation navigation, tests volume/sécurité/restauration/non-régression, gate global et
un seul APK signé substantiel. Aucun de ces chantiers n’est déclaré terminé par ce document.

## Recherche Outdoor préparatoire

Le connecteur IGN accepte déjà les points intermédiaires ; le verrou boucle est dans
`RouteRequest`, la validation de fin de tracé, le contrôleur et l’UI. Réutiliser ce moteur.
L’autocomplétion IGN expose POI BD TOPO, adresses BAN, biais `lonlat` et filtre `bbox`.
Les serveurs de tuiles publics OSM raster et vector interdisent le téléchargement hors ligne
massif ; ne pas les détourner. Les extraits vectoriels BD TOPO par WFS sont une piste distincte
pour un paquet local, à valider en licence, couverture et rendu avant de promettre une carte.

Sources primaires :

- https://cartes.gouv.fr/aide/fr/guides-utilisateur/utiliser-les-services-de-la-geoplateforme/autocompletion/
- https://cartes.gouv.fr/aide/fr/guides-utilisateur/utiliser-les-services-de-la-geoplateforme/diffusion/wfs/
- https://operations.osmfoundation.org/policies/tiles/
- https://operations.osmfoundation.org/policies/vector/
- https://www.data.gouv.fr/datasets/bd-topo-r

## Checkpoint local P0

Les six classes ciblées passent : **28 tests, zéro échec/erreur/ignoré**.
Archive/index/détails, migration v1→v2→v3 et rollback, dates SDK multi-familles, parcours
sommeil/course, choix de métrique et restauration d’écran après arrière-plan/recréation.
Les rapports JUnit et la sonde mémoire sont dans `docs/evidence/run51-p0/`.
Une régression de feedback après correction a été détectée puis corrigée : ne plus
démonter la fiche pendant sa relecture, conserver son état pour le même épisode/fenêtre.
Le gate global du cycle et les essais volumétriques pluriannuels restent à exécuter après
les autres chantiers. Version inchangée ; aucun APK/CI supplémentaire.

## Checkpoint Assistant local et destinations d’enregistrement

Cinq requêtes typées : distance course/trail d’un mois, dernières sorties vélo, évolution de FC
explicitement au repos, deux sorties de 4,9–5,1 km, indices descriptifs de difficulté. Fuseau et
bornes exclusives visibles, dates de mesure seules, distances canoniques et ambiguïtés exclues.
Une demande « cette séance » demande le référent ; une insuffisance n’est ni zéro ni incapacité.
Recherche récente par fenêtres de 28 jours vers l’historique, sans charger les logs des séances.
Bornes de lecture explicites : 2 000 résumés/fenêtre, 4 000 épisodes/analyse ; aucune limite
sur la conservation brute ni troncature présentée comme résultat complet.

FC au repos : uniquement la famille HC explicitement nommée, médianes quotidiennes puis par
moitié de période, appareils/méthodes séparés, trois jours minimum par moitié. Une FC basse
ordinaire ne se substitue jamais à cette mesure. Comparaison 5 km : distances réelles, temps
écoulé avec pauses, aucun chrono artificiellement recalé. Difficulté : écarts descriptifs,
contexte absent nommé, causalité jamais établie.

Le modèle ne reçoit que les faits pertinents et références bornées ; aucune base brute, GPS,
note ni titre source libre. Résultat déterministe intact, fragments modèle non diffusés.
L’ajout éventuel sélectionne des paragraphes de méthode vérifiés : une liste noire de mots
ou de chiffres ne suffirait pas à empêcher une réattribution ou un nombre écrit en lettres.
« Voir pourquoi » et réglage d’accès local disponibles ; protection des captures Assistant.

Les confirmations enregistrent le reçu explicite et les liens vers les identifiants réellement
écrits : programme, objectif, séance, activité rapprochée, mesure, douleur. Programmes affiche
les séances prévues et l’accès aux programmes inactifs. Le lien reste dans les anciens tours.
Une destination supprimée est signalée, sans création d’un objet fantôme.

Preuves locales : **17 tests moteur + 27 tests Android/Robolectric**, zéro échec/erreur/ignoré,
rapports dans `docs/evidence/run51-assistant/`. Archive multi-fenêtres et conversation après
réouverture, absence d’appel hors sujet/désactivation, modèle mal attribuant septembre/octobre,
valeurs en lettres, reçus canoniques, programme après recréation puis hub. Sources synthétiques ;
aucun test Galaxy, chiffrement natif SQLCipher ou exécution du modèle natif prétendus ici.

Recherche Outdoor : requêtes publiques réelles WFS/complétion IGN du 4 octobre 2026 réussies.
`BDTOPO_V3:troncon_de_route` expose géométrie 3D, nature, privé, accès piéton et restrictions ;
`detail_hydrographique` expose cascade/source ; la complétion renvoie Lac Sainte-Anne, Ceillac,
05600 avec catégorie lac. `ELEVATION.CONTOUR.LINE:courbe` est annoncé par GetCapabilities,
licence et contenu encore à vérifier avant activation. Aucune nouvelle source réseau activée
par ce checkpoint. BD TOPO sous Licence Ouverte 2.0, confirmée par l’IGN et sa fiche publiée :
https://www.ign.fr/institut/des-donnees-et-logiciels-ouverts-au-service-de-la-nation
https://www.data.gouv.fr/datasets/bd-topo-r

## Parcours ordonnés et géographie — checkpoint local

Le modèle réutilise le connecteur IGN/BRouter : boucle automatique, destination par étapes,
circuit fermé et aller-retour inversant les étapes. Origine séparée, étapes obligatoires
ordonnées, identifiants et noms conservés dans le parcours. L’éditeur accepte insertion,
suppression, déplacement par poignée et boutons accessibles ; son état et l’ordre survivent
à la recréation. Le choix « Destination / étapes » retire le retour automatique. L’accès au
terrain de fractionné conserve son fonctionnement propre.

La réponse fournisseur est validée contre la destination et l’ordre des étapes ; pas de
liaison droite ajoutée quand le réseau ne dessert pas exactement le point. Un POI peut être
le centre d’un lac ; pour une arrivée ouverte, le recalage maximal est 150 m, affiché au-delà
de 10 m. Départ 100 m, circuit fermé à 30 m et intermédiaires à 120 m restent contrôlés.
Le générateur rejette un retracement immédiat significatif sans étape obligatoire au bout,
et les boucles dont plus de 30 % de la longueur répète des segments. Les retours demandés
et étapes en impasse restent licites, répétitions signalées. Ce contrôle ne transforme pas
une intersection géométrique en connexion : seul le graphe fournisseur produit le chemin.

La recherche IGN accepte désormais quinze résultats et un biais autour du départ. Suggestions
par complétion après activation explicite, temporisation et annulation de la demande ancienne.
Noms, commune, code postal, France et catégorie différencient les homonymes et le centre
administratif d’une commune de sa zone habitée. Pas de serveur propriétaire scrappé.

Les attributs demandés ont été vérifiés dans `navigation/getCapabilities` le 4 octobre 2026 :
nature, accès piéton, nom, position au sol, restriction et identifiant BD TOPO. Les contraintes
existantes piéton/vélo restent appliquées ; les surfaces affichées sont des natures cartographiques,
pas une expertise du terrain. Le réseau d’accès et les barrières non exposées ne sont pas
reconstruits à partir de simples croisements ou POI. Profil optionnel : son échec ne perd plus
le parcours ordonné valide.

Réponses publiques IGN réelles conservées en fixtures, sans position appareil/donnée privée :
Ceillac (lieu habité) → Lac Sainte-Anne → Lac Miroir → Ceillac : **15 370 m / 1 077 points** ;
Ceillac → Lac Sainte-Anne : **7 406,4 m / 456 points**, arrivée sur le chemin à **113 m** du
point POI, écart annoncé, aucun point fictif ajouté vers le lac. Les noms, coordonnées et
réponses proviennent des services IGN le 4 octobre 2026. Aucune validation terrain prétendue.

Suite : paquet vectoriel local avec marge et manifeste de couverture, POI et courbes, lecture
par fenêtre de carte, taille estimée/plafond puis taille réelle. Les sources BD TOPO et Courbes
de niveau sont publiées sous Licence Ouverte 2.0 ; seules leurs extractions WFS sont prévues,
pas de téléchargement massif de tuiles OSMF. Source primaire des courbes vérifiée :
https://www.data.gouv.fr/datasets/courbes-de-niveau-4
https://cartes.gouv.fr/aide/fr/partenaires/ign/observations-regulieres-territoire/relief/courbes-niveau/

Références fonctionnelles consultées (documents publics seulement, aucune dépendance ni
récupération de leurs cartes) : komoot distingue téléchargement de l’itinéraire et carte de
région ; AllTrails expose une zone personnalisée et les types de fonds à conserver. La recette
Programme Sport doit rendre ces éléments séparément vérifiables après coupure du réseau.
https://support.komoot.com/hc/en-us/articles/10356476920986-Download-routes-and-maps-for-offline-use
https://support.alltrails.com/hc/en-gb/articles/37758009767444-Download-custom-areas-for-offline-use

Checkpoint parcours : **50 tests ciblés**, zéro échec/erreur/ignoré, répartis en 26 moteur,
15 connecteur et 9 UI/service. Rapports conservés dans `docs/evidence/run51-itinerary/`.
Le parcours UI ajoute les deux lacs, les réordonne, recrée l’écran, en retire un puis passe
à une arrivée ouverte. La vérification tactile du profil et la découverte de terrains sont
préservées. Les recettes publiques ci-dessus passent dans le parseur réel. Pas d’APK nouveau ;
paquet hors ligne, consolidation des hubs et gate transversal restent en cours.

## Socle du paquet hors ligne — premier checkpoint, UI à raccorder

Douze couches vectorielles WFS : chemins/routes, bâtiments, plans d’eau, cours d’eau, végétation,
courbes, détails hydrographiques/orographiques, sites/refuges, transport, hameaux et lieux-dits.
Zone rectangulaire couvrant le tracé et une marge de 250 m à 5 km (limite d’extraction 500 km²,
30 000 objets, transfert et stockage par paquet bornés à 64 Mio). Ce rectangle inclut aussi
les espaces entre les branches du parcours ; il ne prétend pas être un corridor exact.

Pré-estimation par comptage et échantillon, explicitement approximative. Pagination ordonnée
par identifiant source, nombre total contrôlé et répétition de page rejetée ; aucune tuile OSMF
préchargée. Les deux clés de tri WFS `cleabs` / `id` ont été testées sur le service IGN réel.
Les géométries sont découpées à la zone sans simplification du détail. Les attributs non utiles
sont abandonnés. Ces géométries cartographiques ne créent jamais de réseau routable.

Stockage par pages AES-GCM avec AAD liant paquet et nom, SHA-256 de chaque page, fichier de
manifeste publié en dernier par remplacement atomique après relecture/intégrité. L’ancien
paquet reste consultable si le remplacement n’aboutit pas. La lecture par fenêtre conserve
au maximum 60 000 points / 2 500 objets ; une densité excessive est explicite, un zoom plus
étroit reste consultable. Les originaux stockés ne sont pas dégradés par ce plafond de vue.

**7 tests ciblés** du socle passent, rapports dans `docs/evidence/run51-offline/` : réouverture
sur un nouvel objet sans aucun port HTTP, conservation de 1 001 points/altitudes, zoom, densité,
interruption/remplacement, mauvais secret, altération, chemins interdits, pagination et source
répétée. Clé aléatoire de test ; aucune validation Keystore matériel. Raccordement Android/UI,
prévisualisation/taille/contenu, gestion/suppression et recette utilisateur restent à effectuer.


## Paquet hors ligne raccordé à Outdoor

Le téléchargement est explicite après estimation : rectangle de l’itinéraire + marge choisie
250 m à 5 km, 500 km² maximum, 30 000 objets, 64 Mio par téléchargement/paquet, 256 Mio total.
Une limite est visible ; l’ancien paquet complet reste publié. Les extractions WFS ne passent
pas dans le cache HTTP en clair. Stockage privé `noBackupFilesDir`, clé Keystore indépendante,
AES-GCM par page ; une clé absente avec des pages existantes n’est jamais régénérée en silence.
Suppression depuis Outdoor et remise à zéro raccordées ; liens symboliques rejetés, y compris
à la racine avant lecture/liste/effacement.

Carte native : routes, bâtiments, eau, végétation, courbes et lieux, à la précision source
conservée ; relecture seulement des pages intersectant le viewport puis clipping. Budget de
60 000 points / 2 500 objets par vue, message demandant le zoom en cas de densité. Les données
restent dans le paquet. Couverture bordée, absence de couverture nommée. Liste de POI par
fenêtre avec noms, nature, altitude et provenance, dix à la fois. Ni potable ni ouvert ni
franchissable ne sont déduits de la seule présence sur une carte. Aucune géométrie dessinée
ne devient un graphe de routage.

Les zones enregistrées conservent la trace et l’ajoutent aussi aux parcours prévus. Leur liste
reste accessible après réouverture ; un changement de géométrie demande de télécharger la
nouvelle couverture ou de rouvrir la trace du paquet. Altitude du profil et courbes distinguées
du relief ombré et de la grille altimétrique non inclus ; calcul/routage hors ligne non fourni.
Une carte téléchargée n’effectue pas de requête de tuile. Le changement explicite de fond
raster retrouve le fonctionnement interactif existant, sans extraction massive de tuiles.

Preuves ciblées : **19 tests** (4 UI, 9 connecteur, 6 stockage), zéro échec/erreur/ignoré,
`docs/evidence/run51-offline`. La recette UI utilise une nouvelle instance de stockage et de
contrôleur après fermeture/recréation avec une fonction réseau qui échoue à tout appel.
Les deux validations physiques Run50 restent distinctes : le test du point de profil et celui
du pincement passent ici ; cela ne transforme pas le simulateur en téléphone Galaxy.

Protocole public vérifié le 4 octobre : les douze couches WFS répondent en EPSG:4326 avec
ordre stable, dont les polygones multiples, courbes, hameaux, lieux-dits et transport. Une
extraction complète du circuit Ceillac est en cours de vérification ; elle n’est pas encore
une preuve de paquet prêt dans ce checkpoint. Aucune nouvelle CI, version ou APK.


## Extraction réelle, hubs et vues denses — consolidation

L’extrait public Ceillac a révélé une erreur de dimensionnement : WFS renvoie les courbes
entières intersectant le BBOX ; le premier petit objet n’était pas représentatif. Le plafond
initial de transfert de 64 Mio aurait refusé cette sortie ordinaire. Estimation corrigée sur
une page de 20 objets/couche, moyenne non plafonnée, transfert et stockage distingués. Limites
finales : 256 Mio reçus, 64 Mio par paquet, 256 Mio de stockage total. Cadence des extractions
IGN : cinq appels/s maximum (service WFS publié à trente), autres appels inchangés.

Preuve : **135 296 145 octets reçus**, **16 549 531 octets conservés**, 200 pages et 1 077 points
de trace inchangés. Estimations : transfert 152 938 793, stockage 14 439 232 octets. Le pipeline
Kotlin rejoue les 212 réponses effectivement collectées, vérifie le BBOX exact, chiffre et publie.
Nouveau magasin sans réseau : détail près de Sainte-Anne, 15 objets / 423 points. Vue générale
dense signalée, POI prioritaires. Heap de la sonde : **256 Mio**. Preuves compactes dans
`docs/evidence/run51-consolidation`, extrait public volumineux non versionné. Collecte réelle,
rejeu logiciel et essai Galaxy restent distincts.

Santé ouvre l’archive existante sans exécuter l’import automatique HC ; liens vers sources et
Assistant. Outdoor a son groupe, entraînement conserve Exercices/Programmes/Tests. Fenêtres
1/7/28 jours puis 1 h/15 min, frontières et changement d’heure testés. JSON technique préparé
hors UI avec budget préalable ; si trop grand, retour aux champs, dont vingt seulement sont
matérialisés par page sans changer les indices source.

Terrain BRouter : surfaces, régularité, cotation si exposée, pont, gué, barrière ; une interdiction
explicite de nœud est contrôlée séparément des droits du chemin. Distances d’attributs vérifiées
avant répartition. Pentes entre points espacés de 20 m à 2 km, sans raccorder les altitudes
absentes ni annoncer une pente maximale réelle. Source primaire inspectée :
https://github.com/abrensch/brouter/blob/master/brouter-core/src/main/java/btools/router/MessageData.java
et `OsmTrack.aggregateMessages` du même dépôt (distances de liens agrégées).

Premier lot ciblé : **21 moteur + 9 connecteur + 30 UI**, sans erreur/ignoré. Les deux XML moteur
anciens non réexécutés sont retirés de ce dossier pour éviter de les compter à nouveau. Ensuite,
stockage, hub local et vue brute dense passent, puis volume mixte : **trois ans, 3 756 records,
1 576 800 points FC HC + 188 400 points de logs Samsung**, 1 095 pages et 137 622 496 octets bruts.
SQLite de bureau/Robolectric ; pas de SQLCipher/Keystore/Galaxy physique revendiqué. Gate global
encore à faire, version préparée **0.44.0 / 54**, aucun nouvel APK livré.

Déplacement des étapes : le dépôt utilise maintenant la hauteur réelle des lignes pour le
glisser-déposer, et non un pas arbitraire de 120 dp. Le test tactile par appui long sur deux
lignes de hauteurs différentes passe, ainsi que la recette Ceillac/recréation/ordre par boutons.


## Corrections regroupées à la sortie du gate transversal

Le gate a reproduit une régression de navigation : `QuickAccess` prenait les huit premières
entrées du catalogue de recherche. L’ajout de Santé en retirait silencieusement le programme
de course. Les raccourcis sont désormais sélectionnés explicitement dans le catalogue commun :
Coach, Programmes, Tests, programme de course, Corps, Santé, Outdoor et Synchronisation.
Le hub Programmes porte les programmes d’objectifs ; l’Assistant possède déjà sa carte et son onglet.
Les recettes de création et reprise de programme de course restent inchangées et sont ajoutées
au gate CI sélectionné. Aucune attente artificielle ne remplace le raccourci manquant.

Les autres corrections portent sur les contrats de tests devenus obsolètes :
- les fixtures de comparabilité Samsung disposent maintenant des dates internes requises ;
  un contre-test séparé conserve une session sans dates et vérifie son exclusion, sans mutation ;
- l’objectif d’un programme archivé reste directement ouvert, avec accès supplémentaire à la
  bibliothèque des programmes inactifs ;
- le reçu nommé « Objectif enregistré » est contrôlé avec sa référence réelle et disparition
  de la confirmation, au lieu de l’ancien texte générique ;
- les vues brutes attendent la préparation asynchrone du JSON avant de vérifier chaque bloc ;
- la recette de remise à zéro délègue explicitement la purge Keystore hors ligne, comme celle
  de santé déjà simulée sur JVM, et vérifie que les deux purges sont appelées. Les tests réels
  du magasin chiffré restent distincts ; aucun Keystore matériel n’est prétendu simulé.

Le premier redémarrage moteur a échoué sur un `EOFException` des résultats de test locaux,
sans nouveaux XML : ses anciens rapports en échec ne sont pas recomptés. Nettoyage ciblé des
résultats moteur puis reprise du gate. Les rapports finaux, pas ces essais interrompus, font foi.
Le contrôle de packaging exige maintenant 34 définitions de classes réelles, incluant archive
indexée, audit temporel, Assistant santé, itinéraire et stockage/cartes hors ligne.


Gate local terminal : **1 737 tests**, sans échec/erreur/ignoré, 154 Python, 12 contrôles
statiques, Lint 0 erreur / 26 avertissements. Une dernière assertion ajoutée au reçu comparait
l’ID de révision du journal à l’ID de l’objectif : comparaison corrigée vers `entity`, puis
les six tests de cette suite seuls rejoués et remplacés dans les preuves complètes. Aucun
nouveau code produit après le gate complet. Les anciens résultats ne sont ni conservés comme
succès ni additionnés. Voir GATE-FINAL-RUN51 pour la provenance exacte des rapports.
