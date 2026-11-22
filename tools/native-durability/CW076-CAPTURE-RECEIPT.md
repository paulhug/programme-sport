# Réception hôte CW076

Outil **en lecture seule**, Python 3.9+ et bibliothèque standard. Contrat : `cw076-native-style-captures-v1`, collecteur `NativeCw076StyleCaptureDeviceTest` et document `docs/operations/D20-CW076-STYLE-CAPTURES.md` du lot de captures (`/tmp/cw076-native-captures.patch`, SHA256 `e2f125c3e0df1025bb98ecaaa6711b9d60a2d4dbd9c112ae8b9ccecd3ac4af0c`). Il reçoit un dossier déjà exporté et extrait ; il ne lance ni extraction d'archive, ni ADB, ni réseau, ni instrumentation.

```sh
python3 tools/native-durability/cw076_capture_receipt.py /chemin/du/dossier/RUN \
  --source SHA40_DE_LA_PAIRE_ADMISE --run IDENTIFIANT_EXACT > reception.json
```

Les paramètres source/run doivent venir du reçu d'admission et de la commande du banc, indépendamment du manifeste exporté. Code de sortie 0 : intégrité complète selon ce contrat ; 1 : export refusé. L'outil ne modifie ni ne répare un export partiel. Conserver séparément les sorties instrumentation/XML et l'admission de la paire D20 : le SHA déclaré dans un manifeste ne prouve pas à lui seul le binaire ni l'origine physique.

Contrôles : source/run exacts ; collection terminée sans visa ; matrice unique quatre lieux × quatre zooms × deux thèmes ; 32 PNG finaux et 32 témoins avec noms exacts ; fichiers réguliers sans symlink dans le chemin ; aucun fichier supplémentaire ; plafond global 192 Mio ; SHA256 et tailles ; structure PNG, CRC, fin et longueur du flux zlib, dimensions et filtres de lignes. Les dimensions décodées sont bornées à 16384 par axe et 192 Mio décompressés par image ; PNG non entrelacé, comme l'export Bitmap Android. Les valeurs du manifeste sont contrôlées pour caméra/site/zoom/cap/inclinaison, source et calques géographiques, style stable autour de chaque PixelCopy, ordre des deux captures, frames/repaint, calques produit, échantillonnage déclaré du fond et géométrie synthétique.

Le petit témoin de fond est réduit par le collecteur : l'outil vérifie ses dimensions et son intégrité, mais ne prétend pas recalculer depuis cette miniature les statistiques des pixels natifs originaux. Les compteurs de features et frames sont des déclarations cohérentes du manifeste, pas une authentification cryptographique du SDK. L'outil n'interprète pas la lisibilité, les sentiers, les couleurs, la qualité esthétique, les FPS ou le GPU ; `claude_style_visa`, `physical_origin_authenticated` et `fps_gpu_measured` restent **false**. Claude conserve le visa esthétique. Utiliser un export local immuable pendant la vérification, pas un répertoire écrit simultanément.

Tests hôte :

```sh
python3 -m unittest discover -s tools/native-durability -p test_cw076_capture_receipt.py -v
```

Les fixtures créées uniquement en répertoire temporaire sont **SYNTHÉTIQUES**, avec `model=SYNTHETIC-NOT-A-DEVICE` et `run=synthetic-test-only`. Elles ne constituent aucune capture S21+, mesure native ni preuve du rendu produit. Contre-épreuves : source/run différents, matrice incomplète/dupliquée, PNG altéré même après recalcul du SHA, traversée/symlink, caméra/style/frame incohérents. Aucun oracle physique, timeout, guard produit ou gate existant n'est modifié.
