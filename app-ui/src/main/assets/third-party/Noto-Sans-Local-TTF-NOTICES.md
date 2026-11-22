# Noto Sans — TTF des libellés locaux de la carte (D48)

Copyright 2018 The Noto Project Authors (github.com/googlei18n/noto-fonts).
Licence SIL Open Font License 1.1, texte intégral joint dans `Noto-Sans-Local-TTF-OFL.txt` et dans `docs/licenses/fonts/OFL-noto-sans-local-ttf.txt`.

Origine officielle GitHub : https://github.com/notofonts/noto-fonts
Commit épinglé : `ffebf8c1ee449e544955a7e813c54f9b73848eac`.
Fichiers upstream inchangés : `hinted/ttf/NotoSans/NotoSans-Regular.ttf`, `NotoSans-Bold.ttf`, `NotoSans-Italic.ttf`.
Version interne des trois fontes : **2.008** (ttfautohint 1.8). Total : **1 697 724 octets**, environ 1,62 Mio. Les empreintes et métadonnées sont dans `docs/third-party/Noto-Sans-Local-TTF.json`.

Ces TTF servent au pipeline bitmap Android existant des noms locaux/régionaux et des points de parcours, ainsi qu’au fallback Canvas `drawOfflineFeatures`. Le fallback charge les faces hors Main avec `computed`, ne dessine pas de labels tant que les faces ne sont pas prêtes, et garde les géométries visibles. Les sommets/eaux utilisent Italic, les lieux habités Bold, les autres labels Regular. Les catégories, tailles, métriques calculées au rendu, couleurs, halos et publication des images restent ceux du renderer reçu. Trois vraies faces sont chargées depuis les ressources locales ; aucune italique ni graisse n'est synthétisée avec `Typeface.create`. Aucun chargement HTTP de fonte ou de style n'est nécessaire pour ces bitmaps.

**Portée d'identité explicite :** la famille locale est Noto Sans officielle. La version TTF source exacte des glyphes PBF distribués par OpenFreeMap/MapLibre n'est pas établie ici. Ces TTF 2.008 ne sont donc pas revendiqués comme les octets sources des PBF ni comme une identité métrique pixel pour pixel avec eux. Les PBF ont leur reçu et leur licence séparés. Cette limite ne doit pas être masquée par le nom commun de la famille. Aucun protocole de glyphes SpaceGrotesk n'est ajouté.

Les caractères français/latin étendu et la ponctuation du témoin sont présents dans les trois cmap. Cela ne revendique pas tous les noms de lieux de tous les scripts. La relecture visuelle S21+ et le visa de Claude restent à recevoir ; validation des métadonnées TTF, compilation et tests hôte ne sont pas une preuve appareil.
