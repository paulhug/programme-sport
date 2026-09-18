# Lot 0.23.0 — accès, charges et terrains

Application/moteur 0.23.0, code Android 31, Room 16, pack 1.6.0. Même identifiant et même certificat essai 2. Aucun changement de format du journal ou de sauvegarde.

## Parcours visibles

- Aujourd’hui : **Course et tests**, **Carte corporelle**, **Matériel et charges** dès le début de page.
- En tête d’écran : **Rechercher**, avec recherche sans accents de fonctions par noms et mots usuels : Cooper, corps, poids, sauvegarde, etc.
- Exercices : accès direct à Course et tests ; le compositeur de musculation dirige les recherches course vers leur écran dédié et ne conserve plus Squat dans une recherche sans correspondance.
- Course et tests : recherche et filtre course, huit protocoles course placés en premier ; distinction explicite entre test guidé et programme sur plusieurs semaines.
- Carte corporelle : vue avant/arrière, sélection puis consultation ou signalement. La navigation ne crée pas de douleur. Profil conserve aussi un accès direct.
- Palette verte complète, contrastes de texte/boutons et surfaces cohérents en clair et sombre.

## Charges

Deux modes explicites pour les matériels à masse numérique : bornes ou liste. Les anciennes listes libres restent des listes tant qu’un changement n’est pas enregistré. Les anciennes machines gardent leur présentation par bornes.

Minimum 2 / maximum 50 permet une saisie volontaire de 22,5 kg, mais refuse 51 kg. Les valeurs par main, par objet, ajoutées ou barre comprise restent distinctes. Une barre exige une tare connue et un minimum au moins égal à cette tare. Poids du corps sans lest et bandes ne proposent pas de bornes numériques. Aucun palier de progression n’est inventé ; les anciennes charges réalisées ne sont jamais recalculées.

## Recherche de terrains

En mode Luc Léger ou fractionné, **Trouver des terrains autour du départ** effectue deux requêtes IGN à la demande de l’utilisateur : catégories `stade` et `complexe sportif couvert`, priorité géographique autour du départ, dix résultats par catégorie. Les réponses sont filtrées à 5 km à vol d’oiseau, dédoublonnées et triées par distance. La liste est non exhaustive. Aucun nom de parc n’est nécessaire ; une adresse ou commune de départ suffit.

Les premiers résultats restent visibles si la seconde requête échoue. Annulation, invalidation et réessai utilisent le contrôleur existant ; aucune activité ni séance n’est enregistrée. Les coordonnées sont envoyées au fournisseur IGN déjà utilisé, uniquement sur action. Aucun nouveau fournisseur, compte ou accès GPS n’est introduit.

Le lecteur géographique accepte les champs `name` et `city` sous forme de chaîne ou de tableau. Le service réel a été interrogé sur le centre public de Lille (50,63 ; 3,06), avec réponses brutes dans `evidence/ergonomie-0.23.0/live-geocoding/`. Ces réponses ne prouvent ni l’ouverture des équipements ni leur aptitude au Luc Léger.

Références fournisseur : [guide IGN](https://cartes.gouv.fr/aide/fr/guides-utilisateur/utiliser-les-services-de-la-geoplateforme/geocodage/), [schéma officiel](https://data.geopf.fr/geocodage/openapi). La découverte utilise le géocodage direct avec biais géographique ; le géocodage inverse a une limite de rayon de 500 m et n’est pas présenté comme une recherche exhaustive à 5 km.

## Validation

Résultats finaux dans BILAN.md et RECETTE.md. Nouveaux tests métier des charges, décodage IGN, découverte/échec partiel/réessai, et parcours Compose API 34/36 : huit tests course, carte corporelle, recherche course, poids avec restauration, découverte et sélection d’un terrain sans nom connu. Captures locales avec données d’essai ; aucun résultat de test local n’est présenté comme une recette du Galaxy.

Le chiffrement natif, son instrumentation et les verrous de dépendances restent identiques aux sources validées en 0.21. La comparaison des huit fichiers est conservée dans `evidence/ergonomie-0.23.0/unchanged-encryption-sources.json`. Pas de nouvelle instrumentation native pour ce lot d’interface et de validation de matériel.
