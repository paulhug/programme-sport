# Organisation cible, composants et Outdoor — consolidation après run49

Les améliorations raccordées décrites ici sont dans l’APK signé Run50, source `1e0c66c`.
Gates local/CI et octets vérifiés (GATE-FINAL-RUN50) ; les capacités futures de la roadmap
restent futures. Aucun essai matériel Galaxy du lot revendiqué.

Décisions de ce cycle, sans refonte de l’Assistant. Les références publiques ci-dessous ont été
consultées le 4 octobre 2026 ; aucune session personnelle Samsung Health ou Apple Santé n’a été
testée. Les captures locales de recette sont produites avec des fixtures SYNTHETIC.

## Destinations durables

| Espace conceptuel | Accès actuel conservé | Responsabilité et fiche de référence |
| --- | --- | --- |
| Aujourd’hui | Onglet Aujourd’hui, séance active | Prochaine action et reprise ; `LiveScreen` / journal de séance, jamais une seconde exécution |
| Entraînement | Objectifs, programmes, coach, exercices | Trajectoire glissante et prescriptions ; matériel depuis Exercices |
| Santé / récupération | Centre de synchronisation → archives Samsung / HC | Même `HealthDataWorkspace`, même fiche `SamsungEpisodeDetail` malgré son nom historique ; sources brutes séparées et corrections communes |
| Progrès | Progrès / analyses, analyses santé des archives | Comparaisons explicables ; aucune adaptation automatique du programme à partir du nouvel import |
| Cartes / Outdoor | Carte et parcours ; accès depuis une prescription course | Parcours prévu enregistré au journal ; import GPX distinct d’une activité réalisée |
| Assistant | Destination existante | Inchangée ; « Retour bêta 43 » reste son chantier séparé |
| Paramètres | Paramètres → Gestion des données ; centre de synchronisation | Permissions, sources, sauvegardes et diagnostic ; sauvegarde santé accessible sans SDK ni autorisation fournisseur |

Ce ne sont pas sept nouveaux onglets. Les identités du journal et les références d’épisodes
restent les points d’entrée partagés. Un écran source choisit le canal d’import ; la fiche
consultée n’est pas une copie spécifique à ce canal. L’état de navigation n’emporte ni mot de
passe, ni page brute, ni URI privée dans SavedState. Les confirmations restent des actions
explicites distinctes de la visite d’un écran.

## Références observées et proposition locale

La documentation Apple présente un résumé, des graphiques ouvrant des détails, des périodes et
les données sources. La page Samsung organise ses illustrations autour de sommeil, activité et
mesures, avec cartes et approfondissement. Ces constats documentaires inspirent une hiérarchie
résumé → courbe → tableau → provenance ; ils ne constituent ni une copie de leurs ressources ni
une preuve que l’on connaît leurs écrans privés ou tous leurs comportements.

La proposition Programme Sport réutilise le système Android existant : MaterialTheme et ses
couleurs sémantiques, `Page`, `Panel`, `Overline`, `Metric`, `GroupDivider`, boutons pleine largeur
et formulaires protégés. Pas de nouvelles couleurs codant seules une réussite ou une erreur.
Les états ont du texte : lecture, partiel, confirmation attendue, erreur, absence de série.
Les marges existantes de Page/Panel structurent les écrans ; les détails sont espacés de 8/12 dp,
les groupes de 16/24 dp, les commandes essentielles gardent la taille tactile Material.

Application concrète :

- `HealthArchiveOverview` réutilise Panel pour les deux canaux, avant l’ancien import simplifié.
  Dernier essai, dernière lecture confirmée, pages, bilan et action viennent des métadonnées
  durables. Une longue série d’essais HC ne masque pas la dernière confirmation Samsung.
  Les boutons d’accès restent au-dessus des bilans, dans les mêmes emplacements pendant leur
  chargement ou leur échec : une mise à jour asynchrone ne remplace plus la cible d’un appui.
- Les fiches communes fournissent des courbes partageant un repère temporel et sélectionnent un
  vrai point original ; tableaux de 25 lignes triables ; phases du sommeil paginées par 20.
  Les dates exactes et offsets restent accessibles, sans interpolation au-delà des trous.
- `EpisodeDisplayData` prépare séries, phases et enveloppes de dessin sur Default ; le tri
  détaillé est différé à l’ouverture du tableau et sort du thread d’interface.
- Corrections et provenance restent progressives, avec confirmation et historique ; la
  sauvegarde montre son inventaire avant authentification et commit.
- Le profil de relief expose maintenant un point existant par toucher et par boutons. Il ne
  présente pas une altitude interpolée comme une mesure GPS réelle.

Les rendus 360 × 640 à 130 % des fiches, corrections, sauvegardes et centre commun sont des
preuves locales ; les essais de soleil, lecteur d’écran complet, clavier réel, biométrie et
Galaxy restent dans la recette physique. Ne pas retirer FLAG_SECURE pour fabriquer ces preuves.

## État cartographique réel

| Capacité | Implantation et limite |
| --- | --- |
| Plan IGN / photos / OSM | Fonds en ligne dans `NativeMap`, viewport et cache ; pas de zone hors ligne préparée |
| Relief / courbes / pentes / hiver | Couches existantes, profils altimétriques ; pente en degrés, pas un verdict de sécurité ; emprise/zoom décrits dans CARTES-0.5.0 |
| Topo25 | Lien au visualiseur IGN ; aucun fond Topo25 intégré ni clé récupérée ailleurs |
| Course / marche / vélo | `RouteService`, IGN et BRouter distants selon mode ; calcul annulable et tentatives expliquées |
| Variantes | Propositions conservées, sélection et comparaison visuelle existantes ; enregistrement au journal pour survivre au processus |
| GPX | Analyseur réel, segments distincts, import/export protégé ; itinéraire prévu, pas crédit d’entraînement |
| Profil | Inspection d’un échantillon existant, distance cumulée dans son segment, altitude et coordonnées ; pas encore de curseur synchronisé carte/FC |
| Hors ligne | Traces et profils déjà enregistrés consultables ; pas de GPS live, guidage ni recalcul local ; tableau explicite dans l’écran |
| Favoris / collections / points de passage | Parcours enregistrés accessibles ; collections nommées et éditeur général de points de passage non livrés |
| Exclusions personnelles / cimetières | Non livrées dans le calcul actuel ; ne pas afficher un évitement que les services ne garantissent pas |

Le bouton anciennement nommé « Mode hors ligne » est précisé en « Couper les fonds en ligne ».
Le panneau de disponibilité distingue trace, fond, position, calcul et altitude. Aucun téléchargement
massif de tuiles n’est déclenché pour rendre ce texte vrai.

## Contraintes vérifiées et décisions

OSMF interdit le préchargement massif et les fonctions de téléchargement hors ligne sur
`tile.openstreetmap.org`. Les consultations interactives doivent respecter attribution,
identification et cache HTTP. Une licence ouverte des données OSM ne constitue donc pas une
permission de télécharger son serveur de tuiles par zones. Décision : aucun bouton de zone sur
ce serveur ; choisir ultérieurement une source autorisant explicitement ce produit.

IGN distingue Plan IGN téléchargeable et services WMTS/WMS/TMS. L’application officielle IGN
propose ses propres zones hors ligne, ce qui ne prouve pas que notre client WMTS possède le même
contrat ou le même format d’empaquetage. Décision : étudier le produit téléchargeable, sa licence,
les attributions par couche et le format réellement rendu avant d’ajouter un gestionnaire de
paquets. Topo25 reste externe tant qu’un accès de flux adapté n’est pas établi ; aucune souscription.

BRouter est un moteur disponible sous licence MIT, capable de fonctionner avec ses fichiers de
graphe `.rd5`. Le connecteur présent appelle un serveur : il n’installe ni moteur local ni graphe.
Décision : une intégration hors ligne doit vérifier moteur/profils/graphe compatibles, couverture,
versions, téléchargement, taille et batterie. Le cache de carte n’apporte aucun graphe routable.

## Feuille de route Outdoor avec critères de sortie

1. **Exclusions locales réellement appliquées.** Commande datée, réversible et privée, géométrie
   bornée et distinction transit/destination. Faire vérifier les arêtes du résultat ; rejeter une
   proposition si aucun détour compatible n’est calculable. Une géométrie tracée ne crée pas une
   connexion. Tests indispensables : cimetière à une entrée, enceinte/portail, impasse, chemins
   parallèles, pont sans jonction, escalier, accès piéton interdit au vélo et fermeture temporaire.
   L’actuel retour géométrique distant ne permet pas de certifier seul ces cas : pas de badge
   « évite les cimetières » avant raccordement et contre-épreuves.
2. **Dossier de sortie versionné.** Réunir trace, variantes, profil, points de passage/repli et
   couches autorisées ; inventaire explicite de ce qui est téléchargé/vérifié/manquant. POI avec
   source et date, sans garantir eau, ouverture ou accès. Prévoir suppression et contrôle de taille.
3. **Fond hors ligne puis routage.** Deux capacités indépendantes, contrôlées séparément en mode
   avion après destruction du processus. Choix du fournisseur/licence et budget de stockage avant
   implémentation ; aucune infrastructure cloud nécessaire par défaut.
4. **Position / retour sur trace / guidage.** Consentements, permissions et consommation réels ;
   distinguer mesure GPS et rapprochement estimé à la trace. Ne pas convertir une distance de carte
   en certification d’un test Luc Léger/Cooper. Pas de faux SOS ou d’assistance promise sans réseau.
5. **Conditions de terrain.** Bulletin/météo/fermeture datés, provenance et couverture. Difficulté,
   exposition, équipement et compétences déclarées séparés de l’endurance. Ni couche de pentes ni
   historique sportif ne permet un avis automatique de sécurité avalanche/haute montagne.

Références primaires :
- https://support.apple.com/fr-fr/guide/iphone/iphe3d379c32/ios
- https://www.samsung.com/fr/apps/samsung-health/
- https://operations.osmfoundation.org/policies/tiles/
- https://cartes.gouv.fr/aide/fr/partenaires/ign/representations-cartographiques-souveraines/plan-ign/
- https://cartes.gouv.fr/aide/fr/guides-utilisateur/rechercher-une-donnee/telechargements-et-flux/
- https://www.ign.fr/telechargez-application-cartographique-cartes-ign
- https://github.com/abrensch/brouter
- https://www.brouter.de/
