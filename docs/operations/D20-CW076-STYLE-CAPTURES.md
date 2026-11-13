# CW076 — 32 captures natives pour le visa de style de Claude

CW078 : la collecte source7a a produit 0/32 avec `MapLibreConfigurationException` à `map_creation`. La fixture monte directement le renderer sous `ComponentActivity` et doit donc appeler l’initialiseur **de production** `GuardedMapResources.initialize(activity)` sur Main avant `setContent`/`MapView`, après les gardes D20/réseau. Aucun transport, cache, police, permission ou cycle de vie alternatif. La capture physique à rejouer doit comprendre D48 ; cette correction de harnais et sa compilation ne donnent ni image ni visa. Le fond effectif accepte ses formes JSON hex ou CSS rgb/rgba opaque, sans inventer une couleur de remplacement.


Préparation du banc, sans capture acquise ni visa. Spécification : [STYLE-CARTE-VECTORIELLE-D47](../carte/STYLE-CARTE-VECTORIELLE-D47.md), Claude `64fca74c01349f1e51b87e3361a739004bec9c77`. Le sélecteur ajouté est :

`com.programmesport.adaptive.NativeCw076StyleCaptureDeviceTest#collectThirtyTwoPublicSiteZoomAndThemeFramesForClaudeReview`

Il faut une nouvelle paire D20 contenant ce sélecteur, admise selon les contrôles existants de source app/test, certificat D20 historique, UID, package et marqueur jetable. Aucun nouveau certificat, accès à une clé ou changement d'identité. La candidate16 et ses acquis restent séparés ; elle ne contient pas ce scénario. Codex Test Local reste seul responsable des opérations physiques.

Après admission de cette paire, Test Local peut lancer (remplacer SHA et identifiant) :

```sh
adb shell am instrument -w -r \
  -e class com.programmesport.adaptive.NativeCw076StyleCaptureDeviceTest#collectThirtyTwoPublicSiteZoomAndThemeFramesForClaudeReview \
  -e nativePlatformFixture true \
  -e nativeD20IsolatedFixture true \
  -e nativeSourceSha SHA40_DE_LA_PAIRE_ADMISE \
  -e nativeMapRealOsmNetwork true \
  -e nativeCw076Capture cw076-v1 \
  -e nativeCw076Run cw076-20261104-01 \
  com.programmesport.adaptive.d20.test/androidx.test.runner.AndroidJUnitRunner
```

`nativeCw076Run` est un identifiant neuf `[a-z0-9][a-z0-9-]{7,39}`. Le refus D20 ou l'absence de l'opt-in réseau bloque avant toute scène. Le transport, le cache et la source vectorielle sont ceux du produit : aucune tuile synthétique, réponse HTTP fabriquée, suppression de cache ou autorisation de localisation. Ne pas lancer ce cas sur un journal personnel. Il ne réinitialise/importe/écrit aucun journal, préférence ou archive ; le contenu synthétique existe seulement en mémoire. L'Activity est la `ComponentActivity` déjà fournie par `ui-test-manifest` dans debug/D20, sans `MainActivity` ni accueil éditorial.

## Matrice et preuves

| Site public fixe | Latitude | Longitude |
| --- | --- | --- |
| Chamonix | 45.9237 | 6.8694 |
| Calanques de Marseille | 43.2110 | 5.4390 |
| Lyon | 45.7640 | 4.8357 |
| Forêt de Fontainebleau | 48.4047 | 2.6987 |

Chaque site est observé aux zooms **10, 13, 15, 17**, chacun en **clair puis sombre** : 32 images finales. La caméra doit correspondre au centre, zoom, cap zéro et inclinaison zéro avant/après PixelCopy. Les coordonnées et le thème sont fixés par le test, jamais par le GPS ou les réglages personnels.

Chaque cellule monte le vrai `MapLibreRouteRenderer` avec `MapLayer.OSM` (source vectorielle `experience-vector`) et les couleurs du thème Compose. Les trois calques produit utilisent le vrai renderer : parcours, trace mesurée et position/précision **synthétiques** (20 m déclarés pour le point synthétique). La géométrie est dimensionnée par zoom pour rester visible ; ce n'est ni une prescription, ni une sortie faite, ni une mesure de précision réelle. Les couleurs/largeurs ne sont pas réimplémentées par le test : le code produit reçu les détermine. Attribution OpenFreeMap/OpenMapTiles/OSM visible sur chaque image finale.

Un fond neutre avec seulement le trajet ou l'attribution ne suffit pas :

1. La cellule attend une vraie frame SDK complète avec le témoin `probe.renderer` existant, fixe la caméra demandée, puis exige deux cycles séquentiels `triggerRepaint`/nouvelle frame complète. Une frame déjà en vol avant le changement de caméra ne suffit pas. Les compteurs sont conservés dans le manifeste ; ces repaint de collecte ne constituent aucune mesure de performance.
2. Le fond est d'abord capturé **sans aucun calque produit, boussole SDK ni texte d'attribution ajouté par l'hôte**. Des features rendues des seuls calques issus de `experience-vector` (background exclu) sont exigées dans le rectangle visible. La capture doit présenter au moins deux couleurs et des pixels opaques différents de son fond effectif. Le pas d'échantillonnage est explicite (4 px), sans seuil de contraste ou verdict de style inventé.
3. Après affichage des vrais calques synthétiques, une nouvelle capture exige à nouveau des features géographiques rendues avant/après, la caméra et le SHA du style inchangés autour de PixelCopy, et des features visibles de `route-line`, `measured-line`, `live-position-dot`. Une image uniforme, une source absente, une frame manquante, un calque absent ou un changement de fenêtre font échouer la cellule.

Les pixels sont copiés par **PixelCopy de la fenêtre Android, uniquement dans le rectangle MapView visible et focalisé** (méthode de `NativeMapDynamicEvidence`). `FLAG_SECURE` est vérifié et n'est jamais contourné. Ni snapshot SDK, ni dessin de remplacement, ni capture d'une autre application. Le petit témoin du fond est réduit à 320 px de large après sa vérification ; les 32 PNG finaux gardent la résolution native du rectangle de carte.

## Récupération et verdict

Sortie privée dans le seul paquet jetable :

`no_backup/cw076-v1/<SHA40>/<RUN>/`

Le chemin relatif `native_cw076_manifest` est envoyé dans la sortie instrumentation. Test Local conserve stdout/XML du banc et récupère tout le dossier via l'accès au paquet D20 déjà autorisé (`run-as`, sans `pm clear` ni réinstallation). Exemple d'export vers un fichier local neuf :

```sh
adb exec-out run-as com.programmesport.adaptive.d20 tar -C no_backup -cf - cw076-v1/SHA40_DE_LA_PAIRE_ADMISE/cw076-20261104-01 > cw076-20261104-01.tar
```

Le dossier contient `manifest.json`, **32 PNG finaux** `<site>-z<zoom>-<light|dark>.png` et les petits témoins `*-basemap-witness.png`. Le manifeste associe SHA source/site/zoom/thème à chaque PNG, ses dimensions, octets et SHA256, contexte caméra/style/source géographique avant/après, étapes et échecs, heures UTC et monotoniques. Il ne contient ni URL de transport, secret, identifiant matériel, donnée privée ni prétendu visa.

Une cellule échouée reste inscrite ; les cellules suivantes sont tentées, et les résultats partiels sont préservés. JUnit échoue si moins de 32 cellules sont reçues. `collection_complete` n'est vrai qu'avec les 32 cellules ; `claude_style_visa=false` reste toujours explicite. Les images finales et les témoins doivent être relus : le collecteur ne décide pas que sentiers/contraste/libellés sont conformes. **Claude donne le visa de style sur les captures S21+**, pas sur un succès JUnit ni sur ces fichiers de préparation.

Chaque scène/MapView est fermée, son témoin arrêté et son pilote d'Activity libéré en `finally`. Les PNG/manifestes sont volontairement conservés pour réception. Aucune donnée existante n'est effacée ; un dossier déjà présent est refusé. Budget local : au moins 256 Mio disponibles avant le lot, plafond de sortie contrôlé de 192 Mio. Nettoyage de ce seul dossier neuf après export vérifié par Test Local, jamais d'effacement global d'application. Aucune exécution native ou compilation n'est revendiquée par l'ajout de ce collecteur.

Réception technique CW076 : [126 tests hôte, compilation AndroidTest et Lint](../evidence/cw076-qualified-20261104). Le [validateur des exports](../../tools/native-durability/CW076-CAPTURE-RECEIPT.md) vérifie leur intégrité ; il ne remplace ni la collecte S21+ ni le visa de Claude.
