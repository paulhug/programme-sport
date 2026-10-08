> **ARCHIVE — SUPERSEDED comme guide de développement actuel.** Les preuves datées et contrats utiles restent consultables ; appliquer les lois et BOUNDARIES 2027 du dépôt courant. Cette archive ne réactive aucun gel ni aucune ancienne UI.
>
> Copie intégrale de `docs/OUTDOOR-LOCALISATION-V2.md` au HEAD `8fd0a2d8917cb37748faee36876e7b2930fd52b4`, blob `2efe38e2c7d61332f6762ec8658371d1ddf34818`. Le corps original commence après le séparateur ; il est conservé sans modification. Les liens relatifs historiques se résolvent dans [le document du snapshot source](https://github.com/paulhug/programme-sport/blob/8fd0a2d8917cb37748faee36876e7b2930fd52b4/docs/OUTDOOR-LOCALISATION-V2.md), pas depuis ce dossier d’archive.

---

# Outdoor V2 — Ma position et progression locale

**État actualisé au 8 octobre, Run57 :** le gate complet de `a5616c75` est vert (2 015 tests),
le SDK réel, les classes V2 et MapLibre arm64 sont présents dans l’APK signé et contrôlé en CI.
L’artefact existant est récupéré et ses octets, identité, signature et contenu sont vérifiés
localement ; la recette Galaxy reste à exécuter. Preuve :
[run57-local-delivery.json](evidence/v2/run57-local-delivery.json).
Voir [GATE-V2-RUN53](GATE-V2-RUN53.md). Le bilan CP7 ci-dessous est historique ; Outdoor
et ses tests ciblés n’ont pas été recommencés pendant cette reprise.

Exigence intégrée à la candidate **0.46.0 / code 56**, sur la branche
`chatgpt/samsung-health-android-043`. Elle complète la V2 entière ; elle ne donne pas lieu à une
micro-bêta. Le premier Run53 concernait `4fb67ff7130ea2efd2c48b262d923385ff3dd87b` et a échoué
avant l’assemblage. Le sixième checkpoint `98cb4fed5a5b64d6bc3158c168f5fdadcac80129` conserve
ses corrections ; la localisation doit être validée sur le **nouveau HEAD qui l’intègre**.

Ce document décrit le contrat fonctionnel et les contrôles de livraison. Validation locale
ciblée actuelle : **100/100 cas distincts** (moteur 22, UI 78), dont **86 nouveaux**, zéro
échec/erreur/ignoré ; 156 tests Python, 12 contrôles statiques et lint Preview zéro erreur/fatal,
29 avertissements. Preuve : [checkpoint-7-tests.json](evidence/v2/checkpoint-7-tests.json).
Le gate intégral sur checkout propre, la CI, l’APK signé et la recette Galaxy restent
**non exécutés pour ce nouveau checkpoint**.

## Une activation explicite dans Outdoor

L’ouverture d’Outdoor, la consultation d’un parcours, l’import GPX et le choix d’un fond ne
demandent pas la localisation. **Ma position** ou **Suivre ce parcours** active une session
locale. La demande Android apparaît seulement après cette action, si aucune permission de
localisation n’est déjà accordée. Une permission déjà accordée ne remplace jamais cette
activation : le contrôleur reste arrêté avant l’action de l’utilisateur.

Android reçoit une demande groupée de localisation précise et approximative. Une autorisation
approximative permet de voir la mesure fournie et son incertitude ; elle n’est ni un refus ni une
raison de répéter automatiquement la demande de précision. Les réglages Android restent
accessibles par une action explicite. Un refus laisse la carte, les parcours et les fonctions
de préparation disponibles.

Le marqueur bleu correspond à une mesure Android récente. Le disque représente la précision
horizontale annoncée par le fournisseur, lorsqu’elle existe ; il n’est pas une garantie que la
position réelle reste dans ce disque. Une précision absente reste inconnue. Aucune coordonnée
de départ, dernière position enregistrée ou mesure trop ancienne ne devient une position live.

L’interface distingue la localisation inactive ou en pause, la recherche d’une mesure, le refus,
la localisation système désactivée, l’indisponibilité temporaire, une mesure trop ancienne et
l’autorisation approximative. La précision chiffrée complète cet état. Une nouvelle mesure
valide permet de reprendre sans inventer une position entre deux mises à jour.

## Android acquiert, MapLibre affiche

`OutdoorLocationController` lit les fournisseurs Android par `LocationManager`. Il transmet
un `OutdoorLocationFix` éphémère au rendu et au moteur de progression. Il ne lance aucun
service et n’installe aucun moteur de localisation MapLibre ou Google supplémentaire.

La permission Android reste déterminante pour la précision délivrée, y compris lorsqu’une
mesure provient du fournisseur GPS. La localisation approximative peut recevoir une mesure
obfusquée par Android ; sa disponibilité et sa cadence dépendent du système et de ses
fournisseurs. La demande d’intervalle ne promet pas des mises à jour à cadence fixe, en
particulier avec une permission approximative. Le choix approximatif ne certifie pas une
progression précise.

Dans MapLibre, le point et le disque sont des sources GeoJSON inline, mises à jour sur le
style déjà chargé. Le tracé, les labels locaux et les couches ne sont pas reconstruits à
chaque mesure. Aucune télémétrie, police distante, sprite distant, préchargement de tuiles ou
journal de caméra n’est activé pour cette fonction. Le rendu Canvas existant constitue le
repli explicite lorsque le moteur natif n’est pas disponible ; les tests de ce repli ne
prouvent pas le fonctionnement GPU MapLibre.

## Caméra libre et recentrage

Le suivi de caméra est visible et contrôlable. Un déplacement manuel de la carte le suspend ;
les mesures continuent à mettre à jour le point. **Recentrer sur moi** effectue un recentrage
ponctuel. **Suivre ma position** réactive ou désactive explicitement le suivi. Cadrer les
parcours ou ouvrir un POI libère aussi la caméra. Une animation de recentrage programmée
n’est pas confondue avec un geste manuel.

L’inspection de la carte et du profil ne doit pas forcer une caméra live à chaque mise à jour.
Les interactions importantes ont un état visuel et respectent le réglage haptique de
Programme Sport. Les boutons de recentrage restent indisponibles sans mesure utilisable.

## Progression sur les tracés réels

**Suivre ce parcours** active la comparaison locale avec le parcours sélectionné. La distance
au tracé est calculée par projection sur ses arêtes réellement conservées. Les segments
disjoints restent disjoints : aucun raccord n’est créé entre deux sommets simplement parce
qu’ils sont voisins dans une liste aplatie.

La progression affichée est une **position le long de la géométrie source**, pas une distance
GPS parcourue ou enregistrée. Le total géométrique n’inclut aucune liaison manquante et peut
différer de la distance descriptive fournie par un service. L’incertitude de la distance au
tracé reste visible lorsqu’une précision horizontale existe.

La progression précise et la distance sur le tracé jusqu’à la prochaine étape exigent une
mesure récente, une autorisation précise, une précision suffisante et un appariement sans
ambiguïté. Une boucle au départ/à l’arrivée, un croisement ou une portion aller/retour
superposée peut empêcher de savoir sur quelle portion se trouve la personne : l’interface le
dit et masque la progression fiable. Elle ne choisit pas une branche par ordre de liste.

Une étape géocodée hors du réseau n’acquiert pas une distance de liaison inventée. Une
discontinuité entre le segment actuel et une étape suspend la distance de continuation.
L’arrivée d’une boucle correspond à son occurrence terminale sur le tracé, tout en gardant
les états ambigus près du départ et de l’arrivée. La praticabilité du terrain reste à vérifier
sur place ; aucun guidage vocal, recalcul automatique ou instruction de sécurité terrain
n’est annoncé.

La synchronisation altimétrique sélectionne un échantillon déjà retenu dans le profil du
segment concerné lorsque l’appariement est fiable. Elle ne fabrique pas une altitude à partir
du GPS et ne déclenche aucun service d’élévation. Une inspection manuelle demeure disponible.

## Confidentialité du point et du fond de carte

Le point live et les résultats de progression restent sur l’appareil. Ils ne sont transmis ni
aux services de routage, de géocodage ou d’altitude, ni à l’Assistant. Le modèle live n’est pas
sérialisable et ne devient pas un journal, une trace GPX ou une sauvegarde automatique. Les
coordonnées ne figurent pas dans les messages d’erreur ou les journaux de production.

Les requêtes d’un fond online révèlent néanmoins la **zone affichée** au fournisseur : un
fond qui suit la caméra GPS peut donc révéler la zone actuelle. Un accord online antérieur
pour préparer un parcours n’autorise pas silencieusement cet usage. À l’activation live, les
fonds distants sont suspendus ; l’utilisateur peut autoriser explicitement les fonds IGN/OSM
autour de sa position, après lecture de cette conséquence. Les données offline restent
affichables sans cette autorisation.

Arrêter les mesures n’efface pas automatiquement le centre visible de la carte. La protection
réseau doit donc continuer à couvrir un viewport provenant du live après cet arrêt : aucun
retour implicite au précédent accord online. De même, **Topo 25 · ouvrir chez IGN** demande
une confirmation lorsque le centre visible peut correspondre à une position live ou à son
dernier recentrage. Cette ouverture envoie ce centre à `cartes.gouv.fr`, uniquement après
l’action confirmée. Les liens de crédits constants ne contiennent pas de coordonnées.

Le transport MapLibre conserve la liste étroite des tuiles IGN/OSM autorisées, le refus des
ressources/styles distants et des téléchargements offline natifs non autorisés, l’annulation
des requêtes lorsque le réseau est coupé et l’absence de redirections vers un autre hôte.
L’autorisation de localisation ne modifie aucune de ces limites.

## Arrêt et permissions attendues

L’acquisition ne fonctionne que pendant une session activée et un écran Outdoor visible et
actif. La pause de l’application, l’extinction de l’écran, la sortie d’Outdoor, l’arrêt
explicite et la destruction du contrôleur retirent les callbacks. Une mesure tardive d’une
session arrêtée ne peut pas rétablir le point. Le retour dans une composition Outdoor neuve
ne restaure pas automatiquement l’opt-in. Une réduction ou révocation de permission est
réévaluée ; une position précise antérieure n’est pas conservée comme mesure approximative.

| Permission | Contrat V2 attendu |
| --- | --- |
| `ACCESS_FINE_LOCATION` | Déclarée ; demandée au runtime uniquement après l’activation explicite |
| `ACCESS_COARSE_LOCATION` | Déclarée et demandée avec FINE ; choix approximatif respecté |
| `ACCESS_BACKGROUND_LOCATION` | Retirée du manifeste fusionné ; jamais demandée |
| `ACCESS_WIFI_STATE` | Toujours retirée, même si MapLibre la déclare |
| `FOREGROUND_SERVICE_LOCATION` | Retirée ; aucun service de localisation |
| `FOREGROUND_SERVICE` | Retrait existant conservé |
| Permissions santé et réseau existantes | Conservation du périmètre audité ; aucun élargissement implicite par la localisation |

`READ_HEALTH_DATA_IN_BACKGROUND` concerne la lecture santé existante ; elle n’accorde aucun
accès de localisation en arrière-plan. Les capacités matérielles localisation/GPS/réseau sont
facultatives : la préparation Outdoor reste utilisable sans capteur de localisation.

**Ce tableau n’est pas une preuve de permissions présentes dans un APK.** La preuve finale
doit provenir des octets du seul APK V2 signé, via `tools/audit_apk_security.py` et le manifeste
compilé lu par `aapt2`. Le rapport doit énumérer les permissions réellement présentes,
valider leur allowlist exacte et l’absence de WIFI/BACKGROUND/services de localisation. Le
contrôle `tools/check_samsung_recipe_apk.py` vérifie en outre les définitions DEX des classes
live et MapLibre. Ces rapports doivent être conservés avec le SHA-256 du binaire, son HEAD
embarqué, son identité Preview et le certificat historique. Ils ne sont pas encore établis
pour ce nouveau checkpoint.

## Parcours offline et futurs transferts

Le mode live s’intègre à Plan IGN, OpenStreetMap, orthophoto IGN, relief ombré, courbes de
niveau, pentes ≥ 30°, randonnée hivernale, POI, zones offline, tracés réels et profils
altimétriques. Boucle, A → B et Trek/multi-étapes gardent leurs contrats de géométrie et leurs
validations. Les fonds disponibles dans un paquet offline restent limités aux couches,
à la couverture et aux licences réellement enregistrées ; une couche distante n’est pas
présentée comme téléchargée. Le calcul ou recalcul distant reste distinct de la progression
locale sur un parcours déjà disponible.

Le parcours prévu `RunningRoute`, ses segments, ses étapes et sa provenance constituent le
contrat durable pour les transferts futurs. L’export GPX existant reste une action explicite
protégée, portant sur le tracé prévu. Le fix live et l’opt-in demeurent séparés de cet objet.
Un futur adaptateur montre/application pourra consommer ce contrat ou l’export GPX, avec
ses capacités et son consentement propres. Aucun couplage à une marque, permission Bluetooth,
envoi de position ou intégration montre complète n’est requis pour livrer cette bêta.

## Validation locale, binaire et recette Galaxy

Les tests doivent couvrir l’absence d’acquisition avant opt-in même avec une permission déjà
accordée ; la demande groupée uniquement après action ; permissions précise/approximative,
refus et révocation ; fournisseurs désactivés/absents ; âge monotone, mesures invalides et
callbacks tardifs ; arrêt sur pause, sortie et destruction. L’acquisition approximative avec
les fournisseurs Android disponibles ne doit pas dépendre d’une hypothèse de GPS précis.

Les tests du moteur doivent inclure projection, distance/incertitude, étapes ordonnées,
arrivée de boucle, ambiguïtés, longitude ±180°, singleton et segments disjoints. Ceux du
rendu et des interactions doivent couvrir le point/disque inline, le passage en carte libre,
le recentrage ponctuel, la réactivation du suivi, l’absence de progression trompeuse, les
consentements réseau et IGN, y compris **après l’arrêt live**, et les fonctions Outdoor
existantes. Les fixtures synthétiques ne constituent pas une mesure de position personnelle.

Après le checkpoint substantiel : vérifier le HEAD distant exact ; exécuter les tests ciblés
nécessaires ; passer le gate transversal propre ; construire uniquement la bêta complète par
`build-preview.yml`, `source_ref=<HEAD exact>`, `publish_release=false`. La procédure SDK
Samsung déjà autorisée reste inchangée : pointeur privé temporaire, lecture et empreinte
officielles vérifiées par le runner, neutralisation immédiate, nettoyage éphémère. Aucun ancien
Run53 ou ancien résultat local n’est recyclé comme validation de la localisation.

La recette physique Galaxy doit vérifier les vrais dialogues Android, le choix approximatif,
la coupure/reprise des fournisseurs, la fraîcheur à ciel ouvert, le point et son disque sur
MapLibre GPU, les gestes, la caméra libre/suivi, la progression sur un parcours réel, le
profil conservé, les cartes offline en mode avion, le refus du réseau, l’arrêt en quittant
Outdoor et écran éteint, ainsi que le retour depuis les réglages. L’IPC, le GPU, la batterie,
la cadence réelle, la praticabilité terrain et le ressenti restent des essais physiques.

## Références techniques

- [Android — demande de localisation au runtime](https://developer.android.com/develop/sensors-and-location/location/permissions/runtime).
- [Android — LocationManager](https://developer.android.com/reference/android/location/LocationManager).
- [Android — capacités matérielles du manifeste](https://developer.android.com/guide/topics/manifest/uses-feature-element#permissions).
- [AOSP Android 15 — LocationManager](https://github.com/aosp-mirror/platform_frameworks_base/blob/android-15.0.0_r1/location/java/android/location/LocationManager.java).
- [AOSP Android 15 — contrôle des permissions dans LocationManagerService](https://github.com/aosp-mirror/platform_frameworks_base/blob/android-15.0.0_r1/services/core/java/com/android/server/location/LocationManagerService.java).
- [AOSP Android 15 — résultats approximatifs et cadence dans LocationProviderManager](https://github.com/aosp-mirror/platform_frameworks_base/blob/android-15.0.0_r1/services/core/java/com/android/server/location/provider/LocationProviderManager.java).

Les signatures MapLibre utilisées ont été relues dans l’AAR **13.6.1** verrouillé et vérifié
par le projet ; cette lecture n’est pas une preuve de rendu sur appareil.
