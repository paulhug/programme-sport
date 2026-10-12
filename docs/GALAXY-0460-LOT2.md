# Recette Galaxy 0.46 — issue #2, deuxième checkpoint technique Work

Mandat exécuté depuis [l’issue #2](https://github.com/paulhug/programme-sport/issues/2), le 10 octobre 2026.
Base distante **cba8d416d76a58cbb2446ab1f19e1eb4963b600e**, arbre **f7b81d5d1d2525f0860d553ee2b6be5c386476a1**.
Claude vérifié **d9b041e95b4bd575db42899a813abafa2c00f6fd** : un commit depuis `e201c075`,
Editorial/outillage et réception du relais G46, aucun arbitrage Experience nouveau. Branche Claude en lecture seule.
Revérification avant publication : **bf21d4a4af682295f9757fc7c4ed0f898c8110db**, un commit Editorial
supplémentaire et registre confirmant WC-G46-* en attente ; aucun arbitrage Experience à intégrer.

Le premier lot est préservé. Ce checkpoint ne constitue pas une candidate, une validation Galaxy,
ni la clôture de l’issue. Pas de modification de version, signature Preview, schéma, politique de
sauvegarde, corpus Editorial ou données personnelles. Today et les 201 fiches/5 guides sont préservés.

## Résultats par garantie

| ID | Cause / preuve | Changement ou capacité Work | Limite toujours ouverte |
| --- | --- | --- | --- |
| G46-MAP-01 | Banc exact de cinq étapes publiques, trois politiques IGN, géométries et attributs archivés ; réseau OSM séparé. Une nature vide était comptée comme connue par le parseur. | Une nature vide reste inconnue ; couverture de nature quantifiée séparément du revêtement. Banc reproductible et contre-exemples au remplacement automatique des routes par des sentiers. | **Adaptation/sécurité non évaluée**. Aucun rapprochement IGN↔OSM validé, aucune sélection de parcours déclarée sûre ; P0 reste ouvert. |
| G46-MAP-02 | Fix accepté Android, marqueur GeoJSON, projection native et caméra sont des états distincts ; la caméra peut être volontairement éloignée. | Diagnostic local ouvert volontairement depuis la carte avec localisation active : fournisseur, âge monotone, permission, coordonnées, point de départ, marqueur transmis, pixels, aller-retour de projection et référence facultative saisie. | Aucun écart Galaxy mesuré. Une projection numérique cohérente ne prouve ni l’alignement des tuiles ni le symbole rendu par le GPU. |
| G46-MAP-05 | Le transport natif perdait ETag/Last-Modified, inventait sept jours de fraîcheur, ramenait 429 à une erreur générique ; callbacks d’un style identique réinstallé non distingués. | Revalidation 304 et règles du serveur transmises au SDK ; 429/503 et Retry-After conservés, sans boucle de retry ajoutée. Validation bitmap libérée. Génération de style interdit un callback périmé. Compteurs locaux par statut/octets, sans URL ni XYZ. | Cache interne, tuiles effectivement rendues, blancs, cache froid/chaud, surzoom, GPU/CPU et réseau Galaxy restent à mesurer. Le cache Canvas de secours garde sa politique historique distincte. |
| G46-HEALTH-01 | Le reçu plafonnait à 20 000 têtes avant une recherche filtrée ; une journée dense bloquait aussi une vue générale. | Reçu streaming et pagination par clé de révision sur les projections existantes ; une petite recherche peut être complète dans une archive dense. Synthèses typées multi-familles/source/unité à résolution jour/mois/année, en un passage, avec originaux des extrema et de la dernière valeur. | Nouvelle synthèse **PRÉPARATION PLATEFORME — NON NORMATIVE, non raccordée à l’Experience**. Les vues complètes anciennes gardent leurs bornes ; aucune liste tronquée n’est devenue un total. |
| G46-HEALTH-02 | Collecte Health Connect, staging et confirmation sont distincts du canal Samsung direct et des permissions. | Aucun changement de politique ; corrections de lecture indépendantes du consentement/import. Banc SQLCipher/Keystore dense ajouté à l’instrumentation jetable. | Test natif compilé, exécution et coûts natifs à établir ; aucune archive privée ni cadence Samsung/HC réellement mesurée dans ce lot. |
| G46-AI-01 | Un changement de fichier pouvait effacer la preuve UI sans invalider la génération en vol ; l’identité du moteur mis en cache ignorait la modification du fichier ; refus d’empreinte supprimait immédiatement poids et reçu. | Publication des preuves sérialisée avec libération/mort du processus ; changement de fichier invalide génération et backend. Identité native inclut mtime. Fichier/reçu refusés conservés pour diagnostic, inférence interdite, sans téléchargement imposé. | Poids de test : **12 octets synthétiques**, pas Gemma. Backend/KV/JNI/PSS/temps, conversation généraliste, multi-tours et reprise Galaxy restent ouverts. |

## Banc terrain public : conclusions mesurées et limites

Les mêmes six lieux publics que la fixture précédente sont utilisés : Guillestre, Ceillac, Lac
Miroir, Lac Sainte-Anne, Saint-Véran, Ceillac. Ils ne reconstruisent pas le trajet privé de 81 km.
Les réponses exactes et leurs hashes sont dans [l’archive publique](evidence/galaxy-recipe-lot2/public-terrain/public-responses.zip) ;
[manifestes](evidence/galaxy-recipe-lot2/public-terrain/requests.json) et
[analyse par tronçon](evidence/galaxy-recipe-lot2/public-terrain/analysis.json).

| Étape | Plus court, km | Chaussées identifiées, km | Préférence chemin rural | Interdiction expérimentale de deux natures de chaussée + bretelle |
| --- | ---: | ---: | --- | --- |
| Guillestre → Ceillac | 12,558 | 11,656 | même géométrie | aucun trajet reçu (404) |
| Ceillac → Lac Miroir | 5,094 | 1,666 | même géométrie | 26,709 km, chaussées de ces natures absentes, difficulté inconnue |
| Lac Miroir → Lac Sainte-Anne | 2,866 | 0 | même géométrie | 2,866 km ; premier essai 502, une reprise documentée réussie |
| Lac Sainte-Anne → Saint-Véran | 18,955 | 0,558 | même géométrie | aucun trajet reçu (404) |
| Saint-Véran → Ceillac | 12,323 | 2,289 | même géométrie | aucun trajet reçu (404) |

Ce sont les résultats **observés**, pas une preuve causale contrôlée : les versions déclarées par
le serveur varient du 5 au 8 octobre entre requêtes, même reçues le même jour. L’analyse consigne
l’égalité exacte des géométries et l’égalité ou différence des versions. Les attributs « route » ne
renseignent ni accotement, ni trafic, ni visibilité. Zéro chaussée de ces natures ne signifie pas
zéro danger ni absence de tous véhicules.

L’expérience d’interdiction de chaussées est **hors produit**. Elle peut ne rien trouver ou imposer
un détour de plus de cinq fois la longueur sans évaluer les passages alpins. Elle ne peut donc pas
être adoptée comme solution automatique. La préférence de chemin rural du produit reste inchangée.
Le protocole GET accepte des objets séparés par `|`, au plus trois contraintes : les deux erreurs
de préparation du banc (tableau JSON et quatre contraintes) sont archivées comme contre-preuves de
protocole, pas assimilées à des échecs de routage valides.

OSM : 2 034 voies et 220 relations de marche/randonnée dans l’emprise publique fixe. `sac_scale`
présent sur 243 voies, `trail_visibility` sur 225, `surface` sur 780, `foot` sur 22 et `access` sur 57.
Des valeurs alpines existent (4 `alpine_hiking`, 1 `demanding_alpine_hiking`) et 7 valeurs `Hiking`
ne correspondent pas à l’écriture canonique. **Ces comptes décrivent le réseau, pas la couverture
d’un parcours IGN.** Relations exactes et membres archivés ; relation balisée ≠ sécurité. Aucun
voisin spatial n’est devenu une preuve de raccord ou un attribut technique du tracé.
Chaque tronçon de l’analyse expose géométrie source, nature, accès reçus et inconnus ; les attributs
OSM ne lui sont pas inventés. Les modules `route-safety-v2`/`map-v2` restent non raccordés selon Claude.

## Santé : contrat de synthèse et risques

`overviewPage` utilise les tables/index existants, jusqu’à 256 projections compactes par page et
8 Mio de payload. Le curseur est le dernier ID **scanné**, même si une limite temporelle précise
exclut son observation ; aucune pagination par offset. Un index en attente empêche une page de
prétendre être exhaustive. Le reçu avant/après l’ensemble invalide import, suppression, révision
ou correction concurrente. Les originaux et leurs révisions restent consultables séparément.

`readHealthSummary` compte uniquement les **en-têtes scalaires**, par métrique/unité/source et
période. Il conserve count/sum/extrema/dernière observation, descripteurs de mesures fines et
comptes d’exclusion qualifiés. Une somme d’observations **n’est pas un total d’activité vérifié** ;
aucune fusion des sources, phases de sommeil ou mesures fines fabriquée. Les périodes sans
observations sont absentes. Limites explicites : 100 ans, 2 millions de têtes, 20 millions de
valeurs, 100 000 buckets et 2 000 descripteurs ; dépassement ou mutation ⇒ résultat entier refusé.
Les fenêtres fines et les totaux d’intervalles historiques conservent leurs propres garanties.
Une recherche filtrée ne certifie pas les totaux de la journée entière, même si ses résultats sont
complets pour la requête ; aucune absence d’intervalle sélectionné ne devient un faux zéro global.

Le test dense couvre 20 161 en-têtes, deux familles et douze années, drill-down original,
pagination de 777 révisions sans doublon, correction entre pages, cancellation et séparation de
sources. Le test de recherche conserve un refus général plutôt qu’afficher les 2 000 premiers
éléments comme une totalité. Mesures froid/chaud hôte documentées dans les preuves, sans seuil
arbitraire d’acceptation ni extrapolation ART/Galaxy. L’instrumentation native prévue utilise
seulement l’UID debug jetable explicitement marqué, refuse une archive existante et nettoie ses
propres données synthétiques. Aucun effacement d’une installation utilisateur.

## Diagnostic position et confidentialité

Le bouton de diagnostic exige le mode Ma position actif ; il n’active ni GPS, ni fond réseau.
Le dialog ne sauvegarde aucun état, fichier, préférence, log ou presse-papiers ; sécurisé contre
capture, fermé en quittant le premier plan ou en suspendant la localisation. La référence est
facultative et saisie par la personne. Les `toString` des structures sont expurgés.

La mesure présente le fix **accepté** par le contrôleur (coordonnées Android inchangées), son âge
monotone et la permission actuelle. Les fixes rejetés ne sont pas archivés. Le marqueur présenté
est celui transmis à la source GeoJSON, pas une mesure du pixel effectivement peint par le GPU.
Le diagnostic de projection natif est indisponible sur le renderer Canvas de secours. Les coordonnées
restent uniquement visibles dans l’appareil ; les preuves Git ne contiennent que les points publics
Queyras et les points synthétiques des contre-tests.

## Relais Claude et convergence

Complément au relais `WC-G46-HEALTH-01` : typed summary/provenance/résolution disponibles, décisions
sur family/home/history/drill-down et grammaire des totaux à adopter **avant** raccord Experience.
Complément `WC-G46-MAP-01` : faits de couverture et protocole de diagnostic disponibles ; forme et
classement de risque restent ouverts, aucun label « sûr ». `WC-G46-AI-01`/`CW-ASSISTANT-003` : preuves
runtime renforcées, test réel toujours demandé ; pas de substitution d’un test brut au dialogue produit.
Le registre canonique, tenu par Claude, n’est pas modifié par Work. Les autres arbitrages du
[premier relais](GALAXY-0460-CLAUDE-HANDOFF.md) restent reçus, non adoptés.

Un refus d’empreinte invalide aussi le statut de vérification pour cette identité de fichier dans
la session, même si son reçu est conservé ; un rafraîchissement disque ne rétablit pas cette preuve.

Travaux connus restant à achever : rapprochement topologique des réseaux et praticabilité par
discipline ; mesures natives GPS/tuiles ; synthèses Santé adoptées puis raccordées sans faux totaux ;
Gemma réel et conversations de reprise ; P2/recherche/3D/navigation et arbitrages Experience, puis
intégration sélective sans perdre les acquis. Le chantier Claude doit aboutir.

La [directive prioritaire de calendrier](RELEASE-CONSTRAINT-ISSUE-2.md) ajoute **ensuite une nouvelle
phase d’idéation, sélection et réalisation de capacités inédites**, avant assemblage/convergence
interne et contrôle complet d’un arbre consolidé. La bêta Galaxy vient seulement à ce jalon tardif ;
aucune candidate n’est prévue à la seule fin des corrections techniques. Les illustrations musique
et ciel ne sont pas des fonctions adoptées. Horizon propriétaire : deux ou trois grandes vagues
de nouveautés au maximum vers l’officielle, sous conditions de qualité/sécurité/fiabilité.
`SEC-O2` reste propriétaire ouvert. Aucun test individuel propriétaire demandé après chaque correction.

[Commandes, résultats et limites de validation](evidence/galaxy-recipe-lot2/README.md).
