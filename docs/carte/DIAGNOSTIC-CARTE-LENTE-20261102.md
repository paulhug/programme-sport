# Carte lente et saccadée — diagnostic de lecture du code (Claude, 02/11/2026)

**Constat du propriétaire (S25+) :** les tuiles mettent des dizaines de secondes, parfois près d'une minute, à arriver. C'est **pire avec la géolocalisation**. D'autres applications de cartes open source sont instantanées, y compris quand on déplace la carte. Ce n'est pas une question de réglage fin : c'est l'architecture du chargement.

Base lue : `codex/convergence-experience-20261102`, `MapLibreRouteRenderer.kt`, `NativeMap.kt`, `MapTileMemory.kt`, `SafeTileImages.kt`. Ce sont des hypothèses classées par probabilité : **à confirmer par mesure sur le S21+** avant de corriger (C10).

## Suspects, du plus probable au moins probable

| # | Ce que fait le code | Pourquoi c'est lent | Ce que font les applications fluides |
| --- | --- | --- | --- |
| 1 | **Un pilote réseau maison** (`GuardedTileRequest`) remplace celui de MapLibre. Il impose **2 requêtes simultanées pour OSM** (`SeenTiles.OSM_CONCURRENCY = 2`) et 6 pour IGN. | Un écran de téléphone a besoin de 20 à 40 tuiles, plus le zoom parent préchargé (`setPrefetchZoomDelta(1)`). Avec 2 requêtes à la fois, une file d'attente se forme, et chaque déplacement en rajoute. | Elles laissent MapLibre gérer : environ 20 requêtes en parallèle sur HTTP/2, avec un serveur conçu pour les applications. |
| 2 | **Aucun cache sur disque** : « Session memory only… Nothing is written to disk » (`SeenTiles`, `MapTileMemory`). Les requêtes « offline usage » de MapLibre sont rejetées. | Chaque ouverture de l'application retélécharge tout. Le cache intégré de MapLibre ne peut pas servir les tuiles déjà vues. | Un cache disque de plusieurs centaines de Mo : les zones déjà vues s'affichent instantanément, même sans réseau. |
| 3 | **Serveur OSM standard** (`tile.openstreetmap.org`) en tuiles **raster de 256 px** (`rasterStyleTileSize` renvoie toujours 256). | Ce serveur est bénévole et limite les applications : sa politique d'usage interdit l'usage intensif. Les tuiles de 256 px multiplient par 4 le nombre de requêtes sur un écran haute densité. | **Tuiles vectorielles** (OpenFreeMap, Protomaps/PMTiles, MapTiler…) : une tuile couvre bien plus de terrain, elle est dessinée par le téléphone et s'adapte à tout zoom sans nouvelle requête. Ou bien du raster en 512 px depuis un CDN. |
| 4 | **Géolocalisation** : un point GPS toutes les 2 s (`requestLocationUpdates(…, 2_000L, 0f, …)`). En mode suivi, chaque point déplace la caméra (`easeCamera` 280 ms). | Chaque déplacement change les tuiles visibles. Avec une file à 2 requêtes, les tuiles demandées sont annulées et redemandées avant d'arriver. C'est cohérent avec « pire avec la géolocalisation ». | Elles déplacent le repère sans bouger la caméra à chaque point, ou seulement quand le repère approche du bord. Le cache absorbe les petits déplacements. |
| 5 | **Une coroutine et une vérification d'image par tuile** (`SafeTileImages.acceptable`, en-tête seulement) et des diagnostics par tuile (`MapLoadCenter.observe`). | C'est un coût mineur, mais il peut s'ajouter quand la file est longue. La mémoire n'est pas la cause principale d'après ce code. | Rien de tout ça : le moteur natif traite directement les octets. |

**À noter :** le rechargement du style n'est pas déclenché par ta position. Le repère passe par une source GeoJSON séparée (`live-position`), et c'est correct.

## Ce que l'agent Codex doit mesurer d'abord (S21+, réseau 4G et Wi-Fi)

1. Ouvrir Carte sans géolocalisation. Relever :
   - le temps avant la première tuile ;
   - le temps avant un écran complet ;
   - le nombre de requêtes ;
   - l'**attente en file** par rapport à la **durée réseau** (déjà relevées dans `TileObservation.queueMs`).
2. Même mesure **avec** le suivi de position, pendant 60 s de marche ou en simulation.
3. Fermer puis rouvrir l'application au même endroit : est-ce que tout se retélécharge ? (Cela vérifie le suspect n°2.)
4. Expérience à blanc, en Debug seulement : `OSM_CONCURRENCY` à 8 et cache disque MapLibre activé. Comparer.

Si `queueMs` domine, les suspects 1 et 4 sont confirmés. Si la réouverture retélécharge tout, le suspect 2 est confirmé.

## Pistes de correction, à choisir après mesure (décision technique de Work/Codex)

- **Rendre le réseau et le cache à MapLibre** :
  - un cache disque (ambient cache) d'au moins 200 Mo ;
  - les gardes de sécurité utiles conservées : liste d'hôtes autorisés, pas de redirection, taille maximale.
- **Changer de source de fond** pour une source faite pour les applications. De préférence des **tuiles vectorielles** (OpenFreeMap ou PMTiles hébergé), sinon du raster en 512 px.
  - La politique OSM d'usage des tuiles doit être respectée dans tous les cas.
  - Le choix de la source relève de Work, à cause des conditions d'usage et des coûts.
- **Suivi de position** : bouger la caméra seulement quand le repère sort d'une zone centrale, et ne pas annuler les tuiles déjà en vol.
- **Précharger** une zone autour de la position, et autour d'un parcours au moment de sa préparation. Les cartes régionales hors ligne existent déjà (`regionalMode`) : les proposer.

## Expérience attendue (Claude)

La carte est utilisable en moins de 2 s, sans écran blanc. Une zone déjà vue s'affiche instantanément, même sans réseau. Glisser, zoomer et suivre sa position restent fluides : aucune tuile visible ne doit rester vide plus d'une seconde en 4G.

## Complément du 03/11 — premier test physique S21+ et scénarios qui reproduisent le constat du propriétaire

**Résultat S21+ (source `f17f51a6`, Codex Test Local)** : avec OSM réel, première tuile SDK en 1,58 s et première frame complète en 1,76 s ; glisser et zoomer fluides. C'est **encourageant, mais ça ne reproduit pas le constat** (des dizaines de secondes, pire avec la géolocalisation). Le test part d'une position fixe, sans GPS, au Wi-Fi, en processus neuf, sur 16 tuiles.

Scénarios à jouer ensuite sur le S21+ (même variante D20, une fois chacun), dans cet ordre :

1. **Suivi de position** : GPS simulé qui avance à allure de marche (environ 1,4 m/s) pendant 60 s, mode suivi actif. Mesurer le nombre de tuiles demandées, annulées et rendues, l'attente en file (`queueMs`) et la durée la plus longue avec une tuile visible vide. Ce scénario vérifie les suspects 1 et 4.
2. **Déplacement long** : glisser sur 5 écrans d'affilée, puis dézoomer de 3 niveaux. Mesurer le temps avant un écran complet après chaque geste.
3. **Réouverture** : tuer l'application, la rouvrir au même endroit. Compter les tuiles retéléchargées : si c'est presque toutes, le suspect 2 (pas de cache disque) est confirmé.
4. **Réseau mobile limité** : profil 4G moyen (ou débit bridé). Mêmes mesures que 1.
5. **Pixels visibles** : capture d'écran toutes les 500 ms pendant les scénarios 1 à 3, pour voir le premier rendu réel et non le seul callback du SDK.

**Seuils d'expérience (Claude)**, à vérifier dans ces scénarios :
- aucune tuile visible ne reste vide plus d'une seconde ;
- une zone déjà vue se réaffiche en moins de 300 ms ;
- en suivi, le repère avance sans « trous » de carte.

Si ces seuils tiennent sur le S21+ mais pas sur le S25+ du propriétaire, comparer les deux appareils (version de l'application, réseau, densité d'écran) avant toute modification du transport.
