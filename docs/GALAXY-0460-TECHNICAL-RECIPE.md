# Recette Galaxy 0.46.0 — reprise technique Work

10 octobre 2026. **Lot interne, pas une nouvelle candidate.** Branche autorisée :
`chatgpt/samsung-health-android-043`. Aucune écriture sur la branche Claude.

## Base vérifiée et portée des preuves

- Work distant au départ : `20aef866b325a8124e1c31866dcc23db60636835` ; son code produit est celui de
  `eaa99df1581ff53c330272ed6ce73743764cc882`, candidate privée Run65 `38052466440`, 0.46.0/code56.
- Claude au départ : `f1ff49aa1c5733ad38f3404f4d83d080f999a428`, puis
  `e201c07558af024f3fbe136eeb7df52aab9b6e15` pendant le lot. Les nouveaux commits sont Editorial/outillage/
  historique de relais, sans nouvelle demande bloquante. Aucun de ces ajouts n’est intégré.
- Borne Claude produit conservée : `21cc301`, corpus de 664 entrées. Les cinq guides avancés et
  les 196 fiches essentielles sont conservés. Aucune règle sportive, clé Preview, version, schéma
  de données ou politique de sauvegarde modifiée. `SEC-O2` reste une décision propriétaire.
- Sources récupérées à SHA immuable et contrôlées par empreinte de blob Git ; snapshot local de
  vérification, pas historique Git distant complet. Publication différentielle sur l’arbre du vrai
  HEAD Work, avec parent distant et contrôle de concurrence ; aucune suppression des fichiers
  historiques absents du snapshot local. Manifestes et rapports de tests dans
  [les preuves](evidence/galaxy-recipe-0460/README.md).
- Les **2 496 tests CI de Run65** sont une preuve de cette candidate, pas un résultat de ce lot.
  Les nouveaux tests hôte ne sont ni des conversations Gemma réelles ni des preuves Galaxy.
- Les images jointes retrouvées sont des inspirations Samsung datant de septembre ; elles ne
  documentent pas les défauts de la candidate. Aucun écart en pixels n’est fabriqué à partir d’elles.

## Classement des défauts et corrections

| ID | Constat confronté au code livré | Action Work dans ce lot | Limite / prochaine preuve |
| --- | --- | --- | --- |
| G46-MAP-01 · P0 | IGN piéton/plus court, préférence de chemin rural uniquement en mode Trail ; les étapes obligatoires ont un seul trajet par paire. Les attributs reçus ne renseignent pas SAC, visibilité du sentier, surface ou trafic. Une géométrie validée ne prouve pas sa praticabilité. | Voirie routière connue quantifiée dans les limites du tracé ; absence d’évaluation technique dite. Contraintes IGN réellement publiées étudiées. | **Sélection de parcours adaptés encore ouverte et bloquante.** Pas de remplacement aveugle des routes par des sentiers, ni de verdict sûr à partir du balisage. |
| G46-MAP-02 · P0 | Fournisseurs GPS/réseau Android, fraîcheur monotone et rejet des mesures périmées déjà présents. GeoJSON `[longitude, latitude]` correct. Le dernier fournisseur récent peut être retenu ; Google/Samsung peuvent avoir une autre chaîne de positionnement. | Le rayon Android est décrit comme estimé, sans « ± » garanti. Localisation volontaire et éphémère inchangée. | Écart apparent ~200 m **non reproduit/instrumenté**. Comparer fix brut, âge/fournisseur, point recherché/départ, projection native et coordonnée d’une application de référence. Ne pas annoncer une correction de position. |
| G46-MAP-03 · P0 | `distance × allure`, puis `withElevation` enrichissait seulement D+ et profil. L’allure personnelle est préremplie en Course ; **Marche avait déjà son champ séparé, vide**. | Marche : durée indicative avec allure explicitement saisie, sinon 4 km/h, et +1 min/10 m de montée. Recalcul après relief. Relief inconnu ⇒ pas de faux zéro. Course Trail/Côtes avec montée : pas de durée de trek extrapolée d’une allure plate. Origine du préremplissage expliquée, modification conservée. | Règle de planification, pas prédiction personnalisée. Descente, passages techniques, pauses, météo, charge et nuitées non modélisés. Anciennes durées enregistrées non réécrites ; méthode inconnue signalée pour Marche. |
| G46-MAP-04 · P0 | Rotation/boussole désactivées ; reconstruction de caméra sans orientation, donc retour implicite au nord possible au zoom/recentrage. Pinch deux sens validé par le propriétaire. | Rotation et boussole natives activées ; orientation conservée lors d’un changement de centre/zoom. Inclinaison reste désactivée dans l’attente du choix produit/relief. | Retour nord natif, continuité et rotation physique à rejouer ensemble lors du banc Android/Galaxy ; les tests de style ne prouvent pas le GPU. |
| G46-MAP-05 · P0 | Raster 256 px à résolution bornée par couche, surzoom de certaines couches, HTTP borné/cancellable, cache natif et secours distincts. Les données locales/positions ne rechargent pas tout le style à chaque pan. | Audit conservé ; pas d’augmentation artificielle de l’APK, de téléchargement massif OSM ou de migration de fonds sans preuve. | Tuiles vides/pixellisation **non reproduites sur le renderer Galaxy**. Mesurer requêtes/échecs, interruptions réseau, cache froid/chaud, erreurs de style, mémoire et surzoom par couche. Paquets régionaux selon licences et couverture réelle. |
| G46-HEALTH-01 · P1 | Trois mois de métrique scalaire relisaient le tableau de bord complet, parfois avec la période précédente ; reçu global ≤20 000 têtes, collections bornées. Les longues agrégations avaient aussi une borne calendaire de 3 661 jours. | Trimestre et périodes longues : lecture de la série/unité/source sélectionnée, agrégats journaliers. Semaine/mois dense : même repli explicite à cette résolution. Lecture longue jusqu’à la même borne de 100 ans que le lecteur général ; budgets de lots/points conservés. Reçu d’index constant en mémoire, cancellable et distinct du plafond de vue ; contrôle avant/après contre révision/correction concurrente. | Synthèses de familles et accueil toutes métriques restent bornés. La prochaine capacité doit paginer leurs séries/résolutions, sans convertir un dépassement en vide ni supprimer les limites fines. Pas de promesse de volume infini. |
| G46-HEALTH-02 · P1 | `HealthAutoController` déclenche lecture visible/reprise/réseau ; `HealthAutoWork` programme les fenêtres avec consentement d’arrière-plan distinct. Forcer, suspendre, reprendre existent ; suspension ne supprime pas le journal. | Parcours ciblés de consentement, jobs, génération périmée et staging rejoués ; politique inchangée. | Auto actuel = **lecture/aperçu Health Connect**, avec validation d’import conservée, pas publication instantanée ni import confirmé permanent. Samsung direct a son archive/import séparé. Arbitrer l’éventuelle confirmation automatique une fois consentie, sans la confondre avec les permissions ou la suppression. |
| G46-AI-01 · P1 | Installation affichée selon taille du fichier ; vérification du reçu/hash au processus d’inférence. `chat.tryLock` refusait immédiatement un message si `prepare` détenait le moteur. | Refus reproduit par contre-test, puis attente cancellable dans le délai client existant. Preuves volatiles séparées : fichier, reçu actuel, ouverture, chargement, réponse réussie. Échec/processus libéré invalide chargement et inférence, sans effacer les poids. UI ne déclare plus « prêt » à partir de la seule installation. | Cause exacte sur Galaxy ouverte : fichier/reçu, backend GPU/CPU, KV, mémoire, chaleur, JNI, mort du processus et délais. Aucun modèle réel disponible sur ce banc ; aucun conseil systématique de retéléchargement. |
| G46-SEARCH-01 · P2 | Catalogue : sous-chaîne normalisée, aucune tolérance à « coucher ». Finder global : destinations seulement, donc « traction » n’indexe pas les exercices. | Catalogue et sélecteur existant utilisent accents/alias, mots et distance d’édition bornée. Mots courts et premières lettres restent stricts. Résultats masqués par une famille comptés et filtre levable. | **Recherche globale encore à concevoir par Claude.** Pas d’index implicite des données Santé, conversations ou coordonnées. Capacités d’index transversal décrites dans le relais. |
| G46-UI-01 · P2 | Boutons de la séance Today dans une Row partageant la largeur restante. L’état actif remplace Today dans `MainActivity`, les composants Claude n’ont pas disparu. | Actions conservées dans un FlowRow pour revenir à la ligne. | Hiérarchie du bas de Today, accès accueil pendant séance, lisibilité anatomie et commandes secondaires : arbitrage Claude. Pas de durée inventée pour une horloge legacy incertaine. |
| G46-PED-01 · P2 | `ExerciseSketchPreview` dans catalogue/sélecteurs/éditeur ; `ExerciseExplorer2027` dans les cinq guides détaillés. Deux familles graphiques réellement raccordées. | Inventaire et chemins techniques transmis ; aucune vignette arbitraire ni guide remplacé. | Harmonisation des vignettes et expérience 3D temporelle manipulable : conception Claude, capacité Work après adoption. Les 196 autres fiches restent accessibles. |

## Cartographie : données, couverture et limites

Le code utilise déjà `data.geopf.fr` (itinéraire, géocodage, altimétrie, WMTS). L’évolution vers
`cartes.gouv.fr` n’exige donc pas une migration générale. Les capacités IGN consultées dans ce lot
confirment `bdtopo-pgr`, le profil piéton et les attributs/contraintes réels. `nature` accepte les
interdictions ; **pas une préférence « sentier » inventée**. Classe administrative/importance/
itinéraire vert proposent d’autres contraintes, sans fournir une difficulté de randonnée.

Les fixtures publiques Queyras collectées le 4 octobre contiennent 51,796 km, dont environ 16,169 km
de « route à 1 chaussée », 26,945 km de sentier, 4,975 km de route empierrée et 3,708 km de chemin.
C’est un constat de données **sur cette fixture**, pas la reproduction du parcours Galaxy de 81 km.
La nature d’une voie n’indique ni trafic, ni accotement, ni vide, ni exposition, ni praticabilité du jour.

| Source / capacité | Apport utile | Ce qu’elle ne prouve pas / intégration nécessaire |
| --- | --- | --- |
| IGN BD TOPO / Géoplateforme | réseau, nature, accès, identifiant de tronçon, restrictions ; relief RGE ALTI reçu séparément | pas de SAC/surface/visibilité du sentier dans les attributs de cet itinéraire ; relief échantillonné et lissé, pas examen technique |
| OSM | `highway`, `foot`, `surface`, `smoothness`, `sac_scale`, `trail_visibility`, passages ; relations de réseaux pédestres | tags souvent absents ; relation balisée ≠ sûre ; absence de tag ≠ niveau facile ; rapprochement géométrique et couverture par segment à vérifier |
| Réseaux/itinéraires balisés et information locale | identité du parcours et contexte récent lorsqu’une source réutilisable le permet | vérifier licence, attribution, conditions d’accès et fraîcheur ; aucune copie d’une base restreinte |
| Modules V2 déjà présents | règles d’évidence/segments capables de distinguer incompatible, difficile et données insuffisantes | `route-safety-v2`/`map-v2` restent **candidats non raccordés**, conformément à OUTDOOR-2027 §3 ; pas d’intégration forcée |

Suite Work P0 : banc public Guillestre/Ceillac/Queyras avec routes/sentiers connus, comparaison de
contraintes valides, couverture OSM/IGN segmentée, trous explicites et coût réseau. Garder une
alternative seulement si son adaptation à la discipline est étayée ; sinon expliquer l’évaluation
insuffisante. Ne pas transformer une préférence de routage en promesse de sécurité.

Sources primaires consultées : [IGN — calcul d’itinéraire](https://cartes.gouv.fr/aide/fr/guides-utilisateur/utiliser-les-services-de-la-geoplateforme/calcul-itineraire/),
[services Géoplateforme](https://geoservices.ign.fr/documentation/services),
[OSM SAC](https://wiki.openstreetmap.org/wiki/Key:sac_scale),
[ODbL/attribution](https://www.openstreetmap.org/copyright),
[Android Location](https://developer.android.com/reference/android/location/Location#getAccuracy()),
[MapLibre UI](https://maplibre.org/maplibre-native/android/api/-map-libre%20-native%20-android/org.maplibre.android.maps/-ui-settings/),
[règle de planification Mountaineering Scotland](https://www.mountaineering.scot/safety-and-skills/essential-skills/navigation/planning-and-following-a-route).
Licences à vérifier **par jeu de données/service**, pas déduites d’un nom de plateforme.

## Risques de régression et validations

- Santé : coûts d’index, révisions concurrentes, exclusion/restauration, unités/sources, périodes
  clairsemées, jours DST, drillage vers l’original. Les limites 2 000 enregistrements par lot,
  20 000 valeurs fines, 30 000 lectures et 20 millions de points restent ; le reçu long a un budget
  de 2 millions de têtes sans payload brut. Au-delà : incomplétude explicite, pas faux zéro.
- Marche : limite du modèle de temps, relief incomplet, recalcul après enrichissement, tronçons
  manquants, sommes multiétapes et sauvegardes anciennes. Aucune conversion en planning de nuitées.
- Assistant : attente/cancellation, libération/mort, reçu périmé, sélection, reprise des longs fils
  et consentement Santé. Mesurer « Comment tu vas ? », sujet général, suite non sportive, interruption,
  reprise après plusieurs jours, CPU/GPU et pression mémoire avec Gemma réel.
- MapLibre : pinch préservé, rotation/recentrage/retour nord, lifecycle, offline et absence de réseau
  tacite. Les limites raster ne se résolvent pas en grossissant l’APK.
- Today/catalogue : petit écran, texte 200 %, ouverture/retour, recherche réelle vers le guide,
  favoris/citations et navigation ; pas d’assertion « fidèle » fondée sur une compilation.

Le détail des commandes et résultats est dans [les preuves du lot](evidence/galaxy-recipe-0460/README.md).
La [matrice de fidélité](GALAXY-0460-PRODUCT-FIDELITY.md) et le
[relais Claude](GALAXY-0460-CLAUDE-HANDOFF.md) portent les décisions Experience restantes.

## Convergence vers une grosse bêta

1. Achever la preuve P0 de sélection terrain et le diagnostic natif position/tuiles ; aucune
   candidate tant que l’évaluation inconnue peut se lire comme une adaptation sûre.
2. Étendre le lecteur de synthèses Santé par séries/résolutions/pagination, mesurer mémoire/temps
   sur grosse archive synthétique puis vraie archive consentie ; conserver original et révisions.
3. Éprouver Gemma installé sans imposer de téléchargement : conversation généraliste, montée en
   charge et reprise, raison exacte de chaque repli.
4. Claude arbitre les relais visuels/navigation/recherche/brief Santé ; Work continue la plateforme
   indépendamment de l’expansion Editorial. Intégration sélective uniquement après adoption.
5. Rejouer les parcours hôte et banc Android natif pertinents, puis **un contrôle complet** sur un
   arbre consolidé avant livraison. Préparer une seule candidate privée justifiée, signature Preview
   historique, données conservées, session Galaxy complète et critères de recette explicites.

Ce checkpoint améliore des causes prouvées ; il **ne ferme pas la recette Galaxy globale**.
