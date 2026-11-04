# CW076 — option concrète de glyphes locaux, prototype hors production

**32 blocs PBF officiels, 386 724 octets au total**, générés depuis les cinq fontes déjà embarquées : Space Grotesk500/700 et Barlow Condensed600/700/800. Les fontes sources ne sont pas modifiées. Tous les glyphes de leurs cmap sont conservés : 231 par face Space Grotesk,221 par face Barlow. Aucun glyphe ni SDF n’a été dessiné, remplacé ou inventé par le prototype.

Générateur upstream officiel **Mapbox node-fontnik0.7.7**, format PBF `llmr.glyphs` utilisé par MapLibre. Publication npm `fontnik`, dépôt déclaré `mapbox/node-fontnik`, gitHead `dd14aa539c4888d557f1eb0d9ce6a530b5a18567`. L’archive officielle est vérifiée par son SRI SHA512 et son SHA256 ; le binaire Linux-x64 inclus est épinglé séparément. Node24.19.0, fontTools4.61.1 existants ; aucun `npm install`, script d’installation, serveur ou dépendance produit ajouté. GitHub API était bloquée par le proxy403 ; le registre npm officiel a fourni le paquet vérifié. Les seules requêtes externes sont des GET de métadonnées et de l’archive publique : aucune fonte n’a été téléversée. La génération et les validations ont tourné localement sans accès réseau supplémentaire.

Validation indépendante bornée du schéma officiel `glyphs.proto` : un fontstack exact par bloc256, UTF8/intervalle exacts, identifiants uniques et strictement égaux à la cmap source pour chaque intervalle, métriques bornées, bitmap SDF conforme à la bordure3px `(width+6)*(height+6)`, pas de bitmap constant substitué, hashes SHA256 de chaque PBF. Une seconde génération native complète des32blocs a produit exactement les mêmes octets. `VALIDATION.json`, `REPRODUCTION.json` et `TOOLCHAIN.json` portent les reçus.

## Option d’assets pour une réception ultérieure

`candidate-assets/map-glyphs-v1/<fontstack>/<range>.pbf` contient seulement les32sorties vérifiées et les notices OFL. `asset-schema.json` propose `asset://map-glyphs-v1/{fontstack}/{range}.pbf`, les noms exacts et les chemins. **La résolution de cette URL par MapLibre Android et le rendu/shaping GL n’ont pas été exécutés** : c’est un schéma possible à qualifier, pas un raccord livré. La couche d’admission actuelle ne doit pas être contournée pour le recevoir. Aucun fichier de la centrale, style produit, gate ou cache n’a été modifié.

Les noms internes existants comptent : le fichier Space Grotesk500 a la famille typographique «Space Grotesk Light» et le style «Medium» ; son poids OS/2 est bien500. Le fontstack officiel est donc `Space Grotesk Light Medium`, et celui du700 `Space Grotesk Light Bold`. Le prototype conserve ces noms et les octets des fontes plutôt que de rebaptiser un sous-ensemble ou de modifier ses métriques. L’apparence reste à viser par Claude, sans promesse d’identité pixel avec Compose.

## Couverture réelle et limite à traiter

Les fichiers app sont des sous-ensembles latins, pas une couverture mondiale. Ils couvrent les lettres et ponctuations du témoin «Expérience2027 · Saint-Étienne · L’Haÿ-les-Roses · Cœur · Œuilly · €12,5 –24m». **U+202F, espace fine insécable, manque dans les cinq fontes** ; les écritures non couvertes ne sont pas fabriquées. Une politique explicite reste nécessaire pour les noms hors couverture : fonte locale complémentaire autorisée, évolution des fontes sources ou autre choix validé. Aucun fallback réseau silencieux n’est proposé. Le prototype ne garantit donc pas encore tous les libellés OSM du monde ni toutes les langues.

Les licences SIL OFL1.1 existantes de Space Grotesk et Barlow sont préservées dans `licenses/` et dans les assets candidats. La licence BSD upstream du générateur est conservée ; le générateur est un outil de construction, pas une bibliothèque Android ajoutée au produit.

## Reproduction locale bornée

Depuis le paquet extrait : `python3 prepare-vendor.py`, puis `node reproduce-check.cjs`. Cette commande régénère chaque bloc en mémoire et le compare à l’asset existant, sans serveur ni écrasement des PBF. Pour une génération neuve, copier `fonts/`, `vendor/`, `plan.json`, `TOOLCHAIN.json`, `prepare-vendor.py`, `generate.cjs` et `validate.py` dans un dossier de travail vide, puis lancer ces trois scripts. La génération refuse d’écraser un bloc, reste séquentielle et impose128Kio par bloc/2Mio au total. Aucune partie n’a exécuté Gradle, ADB, test matériel ou upload externe.
