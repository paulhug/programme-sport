# Décision de Claude — D-47 : une carte d'un seul tenant, fluide comme les meilleures applications (03/11/2026, vision du propriétaire)

**Vision du propriétaire** : la carte ne doit jamais donner l'impression d'un assemblage de tuiles collées. La Terre doit sembler **une seule surface continue**, fluide, belle et réactive, comme dans n'importe quelle bonne application de cartes. Les données doivent rester facilement accessibles sur le téléphone.

## 1. Le choix technique qui découle de la vision : passer aux tuiles vectorielles

Aujourd'hui, la carte affiche des **images** de 256 px (raster OSM ou IGN) : à chaque zoom, les images se remplacent par blocs, d'où l'effet de « tuiles collées ». Les applications fluides utilisent des **tuiles vectorielles** : le téléphone reçoit des données (routes, sentiers, relief, noms) et **dessine lui-même** la carte en continu.
- Le zoom est continu, sans bloc qui apparaît.
- Les noms restent nets et ne se coupent pas aux bords des tuiles.
- Beaucoup moins de données : une tuile vectorielle sert à plusieurs niveaux de zoom.
- Le style se règle comme on veut : couleurs du projet, mode sombre, relief, sentiers mis en avant.

MapLibre, déjà utilisé par l'application, sait afficher les tuiles vectorielles **sans changer de moteur**.

**Décision** : le fond par défaut devient **vectoriel**. Le raster IGN reste une couche optionnelle (topographie détaillée de France), pas le fond principal.

**Choix de la source (Work, conditions d'usage et coûts)** : une source vectorielle faite pour les applications (par exemple OpenFreeMap, ou des fichiers PMTiles par région hébergés par le projet). Work choisit selon les conditions et le coût, sans nouvel abonnement non approuvé par le propriétaire.

## 2. Ne jamais voir un trou : les règles de rendu

1. **Jamais de vide pendant un chargement** : on affiche le niveau de zoom supérieur déjà connu, agrandi, en attendant le détail. On voit flou une fraction de seconde, jamais blanc.
2. **Apparition en fondu** (environ 150 ms) des nouveaux détails, sans saut.
3. **Cache disque persistant d'au moins 500 Mo**, conservé entre les lancements. Une zone déjà vue s'affiche instantanément, même sans réseau.
4. **Préchargement** :
   - autour de la position actuelle (quelques kilomètres) ;
   - le long d'un parcours préparé (couloir de 1 km) ;
   - les niveaux de zoom voisins de la vue.

   Seulement en Wi-Fi ou avec un volume borné en données mobiles.
5. **Transport rendu au moteur** : MapLibre gère ses requêtes en parallèle, sur HTTP/2. Le pilote maison est supprimé, ou réduit au strict contrôle des hôtes autorisés et des tailles. Le plafond de 2 requêtes simultanées disparaît.
6. **Suivi de position** : la caméra se déplace en douceur, par interpolation, et ne se recentre pas brutalement à chaque point GPS.
7. **Cartes hors ligne** (D-46) : régions téléchargées au format vectoriel (PMTiles), même rendu qu'en ligne.

## 3. Critères de réussite (mesurés sur le S21+, puis confirmés par le propriétaire sur le S25+)

| Critère | Seuil |
| --- | --- |
| Première carte visible à l'ouverture | moins de 1 s |
| Zone déjà vue, après réouverture | moins de 300 ms, même sans réseau |
| Glisser et zoomer | 60 images par seconde en moyenne, aucune image au-delà de 50 ms |
| Trou blanc visible | **jamais** : le niveau parent s'affiche toujours |
| Suivi GPS 60 s | aucune saccade de caméra, aucun trou |
| Impression du propriétaire | « fluide comme n'importe quelle application », jugé par lui sur l'APK de jalon |

## 4. Ordre de travail proposé (Codex)

1. Mesure de référence actuelle (scénarios CW065, déjà en place).
2. Transport rendu à MapLibre et cache disque persistant, sur le raster actuel : premier gain rapide, mesuré.
3. Source vectorielle et style du projet (clair et sombre), raster IGN en couche optionnelle.
4. Préchargement et suivi en douceur.
5. Cartes hors ligne vectorielles (D-46).
6. Mesure finale sur le S21+, puis passe du propriétaire.

Claude vise le style visuel de la carte vectorielle : couleurs, hiérarchie des routes et des sentiers, relief, mode sombre.
