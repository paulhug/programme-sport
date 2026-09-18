# Maintenance et reprise du projet

## Ouvrir un nouveau poste de développement

Extraire les sources, installer JDK 17 et le SDK indiqué dans le README, puis construire avec le wrapper. Conserver la même identité de production et la même clé quand une distribution durable sera mise en place. Une clé de remplacement ne permet pas de mettre à jour silencieusement une application déjà signée.

## Contrôle du contenu embarqué

`tools/build_pack.py`, `tools/exercise_guides.py` et `tools/extended_guides.py` génèrent `content/src/main/resources/base-fr.json` et son SHA-256. Les fiches sont du contenu original et les coefficients des paramètres logiciels explicitement versionnés. Les croquis sont dessinés par `ExerciseDetails.kt` et `MoreSketches.kt`. Pour les modifier :

1. Modifier les données sources, augmenter la version du pack et, si nécessaire, des paramètres.
2. Exécuter `python3 tools/build_pack.py` puis les tests du moteur.
3. Vérifier toutes les prescriptions produites : conventions de charge, unités, quantités par côté, allures, repos, installation, sécurité et retour au calme.
4. Comparer les replays 30/90/365 jours. Une modification de paramètres peut changer les recommandations ; documenter cette différence sans altérer le journal brut.
5. Inspecter les écrans et les sauvegardes. Archiver la version précédente avant livraison.

## Fréquence de revue prévue par le cahier des charges

- Mensuelle : APIs Android, connecteurs et dépendances. Aucune connexion n’est déclarée prête uniquement parce que sa bibliothèque compile.
- Trimestrielle : sources scientifiques et qualité des prescriptions ; noter date, périmètre, personne responsable et différences adoptées.
- Semestrielle : audit du moteur, couverture des scénarios, restauration, migrations et longévité des données.
- Annuelle : révision du socle et de la distribution.

Ces échéances décrivent le processus à mettre en place. Elles ne constituent pas des automatisations créées ni une veille déjà effectuée.

## Sources techniques consultées

- Android, AGP 9.4 : https://developer.android.com/build/releases/agp-9-4-0-release-notes
- Configuration SDK Android 17 : https://developer.android.com/about/versions/17/setup-sdk
- Kotlin intégré à AGP : https://developer.android.com/build/migrate-to-built-in-kotlin
- Tests locaux Android / Robolectric : https://developer.android.com/training/testing/local-tests/robolectric
- Installation Robolectric 4.17 : https://robolectric.org/getting-started/

Consultation technique : 15 septembre 2026. Le succès réel de build est consigné dans la recette. Les versions publiées peuvent évoluer ; les sources livrées restent verrouillées sur les versions testées.

## Sources sportives et limites d’interprétation

Le cahier des charges reste la source des paramètres de conception. Les matrices initiales et seuils d’abstention de cet incrément n’ont pas reçu de validation clinique. La consultation des recommandations générales de l’ACSM ne valide ni ces matrices ni une prescription individuelle : https://acsm.org/ . La revue scientifique exhaustive demandée par la V1 reste ouverte.

Les annexes de programmes sont des prescriptions documentaires. Les 5 captures corporelles disponibles sont des lectures d’appareil, avec provenance et dates à confirmer individuellement. Ne pas sommer arbitrairement les segments, extrapoler les captures manquantes ni attribuer à toutes les images une date visible sur une seule.

## Fiches pédagogiques de 0.2

Les liens externes étayent les principes des fiches concernées ; ils ne sont pas des vidéos embarquées. Explications et croquis sont originaux et disponibles hors ligne. Sources primaires consultées le 15 septembre 2026 :

- [ACE — Bodyweight squat](https://www.acefitness.org/resources/everyone/exercise-library/135/bodyweight-squat/)
- [ACE — Push-up](https://www.acefitness.org/resources/everyone/exercise-library/41/push-up/)
- [ACE — Glute bridge](https://www.acefitness.org/resources/everyone/exercise-library/49/glute-bridge/)
- [ACE — Supine dead bug](https://www.acefitness.org/resources/everyone/exercise-library/147/supine-dead-bug/)
- [ACE — Posture et mobilité](https://www.acefitness.org/resources/everyone/blog/7101/five-ways-to-improve-posture-and-mobility-at-the-office/)

## Services cartographiques

Recontrôler les capacités, limites de débit, formats et conditions avant toute diffusion plus large. Sources primaires consultées le 15 septembre 2026 :

- [IGN — calcul d’itinéraire](https://cartes.gouv.fr/aide/fr/guides-utilisateur/utiliser-les-services-de-la-geoplateforme/calcul-itineraire/) et [capacités effectives](https://data.geopf.fr/navigation/getcapabilities) : profil piéton, réseau BD TOPO, contraintes de nature/classement. L’application sérialise ses appels avec un intervalle minimal de 1 000 ms.
- [IGN — géocodage](https://cartes.gouv.fr/aide/fr/guides-utilisateur/utiliser-les-services-de-la-geoplateforme/geocodage/) et [capacités effectives](https://data.geopf.fr/geocodage/getcapabilities) : paramètre `index=address,poi`, ou `poi` seul pour les terrains ; aucune recherche automatique à chaque frappe.
- [IGN — altitude](https://cartes.gouv.fr/aide/fr/guides-utilisateur/utiliser-les-services-de-la-geoplateforme/calcul-altimetrique/) : points échantillonnés et altitude absente conservée comme inconnue.
- [OpenStreetMap — politique des tuiles](https://operations.osmfoundation.org/policies/tiles/) : attribution visible, User-Agent propre, cache, tuiles de la fenêtre visible uniquement, sans téléchargement massif.

La fixture `ign-public-loop.json` est une réponse réellement obtenue pour une boucle de test autour de la place de la République à Paris : 2 589,6 m, 108 points, version de ressource 2026-09-08. Ce lieu public n’est pas le domicile de l’utilisateur. Une recherche de stade a aussi été tentée mais a expiré ; elle n’est pas présentée comme un résultat validé. Les services externes n’offrent pas ici une garantie de disponibilité.

## Références ajoutées pour la v0.3

- [IGN — API de diffusion](https://cartes.gouv.fr/aide/fr/guides-utilisateur/utiliser-les-services-de-la-geoplateforme/diffusion/) : fonds WMTS. Le document de capacités et quatre requêtes de tuiles sur un lieu public ont été consultés ; résultats de décodage dans `evidence/ign-tiles-v03.json`.
- [TopoGrafix — schéma GPX 1.1](https://www.topografix.com/GPX/1/1/) : traces, segments et itinéraires.
- [CrossFit — catalogue des mouvements](https://www.crossfit.com/essentials/movements), [soulevé de terre](https://www.crossfit.com/essentials/the-deadlift), [burpee](https://www.crossfit.com/essentials/the-burpee), [swing](https://www.crossfit.com/essentials/the-kettlebell-swing) : références de démonstration ; les fiches françaises sont rédigées pour l’application. Le swing local est limité à hauteur de poitrine, alors que la démonstration CrossFit peut montrer une autre hauteur.
- [Concept2 — technique du rameur](https://www.concept2.com/training/rowing-technique) : séquence des jambes, du buste et des bras.

Les nouveaux appareils issus du catalogue restent à confirmer sur place. La fiche n’attribue pas au lecteur une capacité actuelle ni une charge utilisable. Les 200 croquis sont des positions clés originales, sans capture de mouvement ni validation biomécanique individuelle.

## Références et maintenance de la v0.4

- [BRouter](https://brouter.de/brouter-web/) et [paramètres du serveur](https://github.com/abrensch/brouter/blob/master/brouter-server/src/main/java/btools/server/request/ServerHandler.java) : profil vélo explicite, `profile:allow_steps=0`, `allow_ferries=0`, `allow_motorways=0`, `add_beeline=0`. Fixture enregistrée sur un lieu public ; vérifier le service lors d’une évolution du parseur.
- [Gestes multitouch Compose](https://developer.android.com/develop/ui/compose/touch-input/pointer-input/multi-touch) : transformation de caméra au centroïde ; niveaux de zoom décimaux.
- [Répertoire de mouvements CrossFit](https://www.crossfit.com/crossfit-movements), [lexique CrossFit](https://www.crossfit.com/essentials/crossfit-terms-explained), [anatomie des mouvements OpenStax](https://openstax.org/books/anatomy-and-physiology-2e/pages/9-5-types-of-body-movements). Les fiches et exemples français sont originaux.
- Chaque nouvelle fiche doit fournir matériel, consignes, variante, paramètres logiciels et recette de dessin exacte. Une variante de machine nécessite le support et la direction de résistance appropriés. Relancer la génération du pack et contrôler son empreinte.
- Le test graphique exige un croquis pour chaque ID et capture toutes ses phases ; inspecter les rendus, particulièrement les réceptions et les gestes inversés. Une réussite logicielle ne remplace pas un contrôle du mouvement par un enseignant sur une personne.

## Reprise de l’essai 2 (0.4.2)

La clé debug de l’ancienne installation est indisponible. Ne pas présenter une autre signature sous le même identifiant comme une mise à jour compatible. La variante livrée est désormais `preview`, identifiant `com.programmesport.adaptive.preview`. Conserver **Programme-Sport-cle-essai-preview.keystore** séparément du ZIP des sources et vérifier son certificat avec `docs/preview-signing.json`. Elle utilise l’alias et le mot de passe standards de développement Android (`androiddebugkey` / `android`) ; elle ne doit pas servir de clé de production. `SPORT_PREVIEW_KEYSTORE` désigne son chemin lors de la compilation.

La nouvelle signature et la clé doivent être sauvegardées avant diffusion de cette identité. `tools/package_delivery.py` vérifie le certificat et la variante réellement construite. Le code 0.4.1 et son journal restent récupérables par le JSON et par l’historique des livraisons ; la clé absente n’est pas recréable depuis l’APK.

Le script `tools/build_isolated.py` protège les fichiers en cours d’écriture d’une synchronisation de dossier. Réutiliser son répertoire privé pour les constructions suivantes ; seuls les rapports terminés et les APK sont recopiés. Les téléchargements d’outils doivent être vérifiés avant exécution. Une erreur de checksum n’autorise pas à supprimer la vérification du wrapper.

Références de cette reprise : [permissions d’accès OpenStreetMap](https://wiki.openstreetmap.org/wiki/Key:access), [profil BRouter](https://brouter.de/brouter/profiles2/fastbike-verylowtraffic.brf), [documentation Android CLI](https://developer.android.com/tools/agents/android-cli).

## Correctifs réseau 0.4.3

Consulter `CORRECTIFS-0.4.3.md`. Annuler libère l’attente locale et ferme la connexion hors du thread principal ; cela ne certifie pas l’arrêt distant. Le délai global est de 75 s. Les corps HTTP 400 doivent être lus jusqu’à leur borne même s’ils arrivent en plusieurs fragments. Une tentative interrompue ne consomme qu’une orientation ; HTTP 429 et les erreurs globales arrêtent les appels, y compris pendant l’affinement et l’altitude. Le bilan doit distinguer le dernier appel réel d’un replay sur une réponse historique conservée.


## Cartes et matériel 0.5.0

`RouteController` conserve les propositions si la demande est identique à la graine d’orientation près. `RouteCollection` donne une identité stable aux géométries déjà connues. Toute évolution du filtrage doit vérifier les branches distinctes, la sélection courante et la préservation lors d’une panne ; un simple recouvrement ne suffit pas pour éliminer une proposition.

Les bornes WMTS viennent du GetCapabilities du fournisseur. Ne pas remplacer `PM_6_16` par un jeu de matrices du fond de carte ; le rendu agrandit la dernière résolution disponible. `Topo 25` ouvre le visualiseur officiel. L’accès direct au flux nécessite un accès adapté et ne doit jamais récupérer la clé d’un autre site.

Le matériel reste dans les mêmes événements `equipment` du journal. Seul son accès UI a changé vers Exercices → Matériel. Le numéro d’application visible dans Profil provient désormais de la configuration du build pour éviter un ancien libellé figé.


## Bêtas et contrôle de sécurité (depuis 0.10.1)

Avant chaque bêta distribuée, relancer l’analyse des dépendances à partir des verrous runtime actuels, même si aucune version n’a changé : de nouveaux avis peuvent paraître entre deux publications. Ne pas considérer un ancien rapport sans alerte comme un état actuel. Exécuter les cinq tâches de validation en mode strict, sans filtre ni réécriture, puis le conditionnement qui contrôle le véritable APK et sa signature. Conserver les rapports datés avec l’archive des sources. Les scripts et leurs limites sont décrits dans `SECURITE-0.10.1.md`.

Faire un point de reprise avant un lot long ou une modification de dépendances, puis sauvegarder APK, sources et bilan après validation. Fournir régulièrement une bêta installable à l’utilisateur en distinguant les résultats locaux des essais sur téléphone. Les changements de clé, les permissions supplémentaires et les composants publics nouveaux nécessitent une revue explicite de compatibilité et d’accès ; aucun contournement de signature ou de contrôle d’intégrité ne constitue une réparation.
