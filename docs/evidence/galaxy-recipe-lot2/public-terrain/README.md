# Sources publiques — banc Queyras G46-MAP-01

Collecte : **10 octobre 2026**, date/URL/hashes de chaque réponse dans `requests.json`.
Décompresser `public-responses.zip` pour les réponses exactes : géométries IGN par step, attributs,
réseau OSM complet de l’emprise et relations/membres. Les erreurs de préparation et l’essai
transitoire 502 sont conservés dans `protocol-negative/` à l’intérieur de l’archive.

- **IGN, BD TOPO / Géoplateforme** : Licence Ouverte 2.0.
  [IGN, données ouvertes](https://www.ign.fr/institut/des-donnees-et-logiciels-ouverts-au-service-de-la-nation),
  [jeu BD TOPO et licence](https://www.data.gouv.fr/datasets/bd-topo-r),
  [Licence Ouverte 2.0](https://www.etalab.gouv.fr/licence-ouverte-open-licence/).
  Versions de ressource conservées telles que renvoyées, sans prétendre contrôler leur date.
- **© OpenStreetMap contributors**, données sous **Open Data Commons Open Database License
  (ODbL) 1.0** : [licence](https://opendatacommons.org/licenses/odbl/1-0/),
  [copyright/attribution](https://www.openstreetmap.org/copyright).
  L’extrait OSM dans l’archive et les données dérivées OSM de l’analyse sont proposés sous cette
  même licence. Aucune licence du code applicatif n’est changée. Aucune base restreinte copiée.

Rejouer hors ligne : `python tools/galaxy-recipe/terrain_bench.py` ; contre-tests :
`python -m unittest discover -s tools/galaxy-recipe -p 'test_*.py'`.
`--fetch` renouvelle volontairement les quinze routes et l’unique emprise OSM fixe ; `--retry-failed`
réessaie les requêtes échouées. Pas d’appel implicite depuis l’app, ni de position utilisateur.
Le banc n’est pas embarqué dans l’APK. Le manifest distingue HTTP invalide, indisponibilité et
trajet absent ; une réponse absente n’est jamais transformée en géométrie.

Comparaisons descriptives, versions serveur parfois différentes. La couverture des tags du réseau
OSM n’est pas la couverture des trajets IGN. Toutes leurs évaluations d’adaptation/sécurité restent
**NON ÉVALUÉES** ; les inconnus par tronçon sont explicites. La fixture n’est pas une validation terrain.
