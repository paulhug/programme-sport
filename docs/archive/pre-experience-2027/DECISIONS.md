> **ARCHIVE — SUPERSEDED comme guide de développement actuel.** Les preuves datées et contrats utiles restent consultables ; appliquer les lois et BOUNDARIES 2027 du dépôt courant. Cette archive ne réactive aucun gel ni aucune ancienne UI.
>
> Copie intégrale de `DECISIONS.md` au HEAD `8fd0a2d8917cb37748faee36876e7b2930fd52b4`, blob `ce9b7d862a01fba62567aee53499abf531c67037`. Le corps original commence après le séparateur ; il est conservé sans modification. Les liens relatifs historiques se résolvent dans [le document du snapshot source](https://github.com/paulhug/programme-sport/blob/8fd0a2d8917cb37748faee36876e7b2930fd52b4/DECISIONS.md), pas depuis ce dossier d’archive.

---

# Décisions de référence

## 8 octobre 2026 — livrer les octets Run57 existants, renderer 2027 encore évolutif

Le transfert est résolu par la copie prise en charge de la référence du connecteur ; ZIP/APK,
signature v3, certificat, identité et contenu sont contrôlés localement. Le SHA produit reste
`a5616c75` ; aucun nouveau gate n’est justifié par cette preuve documentaire.
`docs/evidence/v2/run57-local-delivery.json` distingue les contrôles locaux des 23 audits CI.

La relecture Claude sur `ef70fb3` ne trouve aucun nouveau checkpoint. Garder Work pour cette
candidate n’en fait pas une cible visuelle définitive : moteur/taxonomie et renderer sont
évalués séparément. La cible reste 2008 → 2027 ; une meilleure couche Claude doit être reprise
ou combinée lorsqu’un gain réel est démontré, sans inertie ni fusion automatique.
Garmin spécifique/propriétaire n’est plus une priorité ; les frontières d’export/handoff restent génériques.

La marge Actions est désormais plus large selon la directive utilisateur du 8 octobre :
aucun contrôle utile ne doit être bloqué pour quelques minutes. Conserver tests locaux/ciblés,
checkpoints substantiels et gate final unique par vraie candidate modifiée ; pas de répétition
d’un gate déjà vert, de workflow exploratoire ni d’artefacts intermédiaires inutiles.

## 7 octobre 2026 — conserver le binaire Run57, ne pas reconstruire pour un transfert

Run57 est vert sur `a5616c75`, avec 2 015 tests, signature Preview et 23 audits APK réussis.
Le blocage de téléchargement est externe au produit. Conserver cet artefact privé exact et
demander seulement son ZIP ; aucun nouveau build, secret, changement de code ou élargissement
de droits n’est justifié. Les octets locaux et la recette Galaxy restent non vérifiés.
Preuve : `docs/evidence/v2/run57-ci.json`.

## 7 octobre 2026 — attendre le contenu après une navigation pendant l’ouverture Room

Run56 échoue une fois sur 805 cas UI, avant assemblage. Les annotations et le journal
établissent un échec de test, sans rejet SDK ou quota. Reproduction contrôlée : les actions
hautes Paramètres/Synchronisation sont cliquables avant la première émission du journal ;
`waitForIdle` de Compose ne couvre pas cette lecture asynchrone. Le helper partagé attend
le contenu propre à la destination, avec le délai et les assertions existants. Le produit,
la sauvegarde et les politiques de sécurité restent inchangés.

La matrice Run50 de Claude (`ef70fb3`) justifie aussi un test UI de pause, sortie de séance,
recréation d’activité et reprise explicite. Cette preuve ne sera pas assimilée à une mort
réelle de processus ou à la recette Galaxy. Corrections de tests groupées, preuves conservées,
puis un seul gate final ; aucun test Outdoor ciblé répété ni micro-bêta.

## 7 octobre 2026 — consolidation V2, reprise SDK et intégration Claude sélective

- Base distante vérifiée `347fe2cf1407f4879d05d7ddf954473282d6c9a8`. Run54 avait échoué
  avant tout build sur l’approvisionnement SDK ; ne pas le présenter comme un gate produit.
- Run55 `37689655076` lancé une seule fois sur cette base, `publish_release=false`.
  Le runner a vérifié l’AAR officiel (501608 octets, SHA-256 inchangé), puis seul le pointeur
  existant a été neutralisé. L’autorisation explicite couvre le même cycle pour le SHA consolidé.
- Corrections groupées : course de chargement du choix horaire Santé, synchronisation du test
  matériel sur le calcul réellement rendu, export GPX conforme aux décimaux/XML, options
  Assistant au toucher, navigation et mouvement réduit cohérents.
- Revue Claude en lecture seule sur `d16ebf1`, puis `26c24e3`, sans fusion : adoption ciblée du
  contrôle D et du constat GPX ; moteurs A/B/C/F et fabrique H non embarqués. Comparaisons,
  chiffres rapportés, contrats, risques et limites :
  [REVUE-INTEGRATION-CLAUDE-V2](docs/REVUE-INTEGRATION-CLAUDE-V2.md).
- Le contrôle D devient strict dans Preview après résolution des sept avertissements réels.
  Il ne constitue ni une validation esthétique ni une relecture pédagogique des illustrations.
- Après les suites ciblées gratuites, un seul gate complet CI sur le nouveau SHA significatif ;
  aucune répétition des suites Outdoor ciblées déjà validées, aucune micro-bêta ni Release/tag.


## 2026-10-07 — Outdoor V2 : localisation réelle opt-in

- Mandat explicite du propriétaire : Ma position et suivi de parcours font partie de la
  V2 0.46.0 / 56. Le retrait historique des permissions FINE/COARSE est supersédé pour ce besoin.
- Demande runtime FINE + COARSE ensemble, uniquement après activation. La précision accordée
  et la précision réellement fournie sont distinctes. L'approximation reste utilisable.
- Android LocationManager fournit les fixes ; MapLibre reçoit uniquement des sources GeoJSON
  locales. Pas de composant de localisation MapLibre, service GPS, permission BACKGROUND,
  permission Wi-Fi, nouvelle dépendance, télémétrie ou enregistrement de traces live.
- Acquisition uniquement dans Outdoor repris au premier plan ; pause/sortie/arrêt enlèvent les
  callbacks et le point. Consentement, coordonnées de caméra et fixes restent en mémoire.
- Une caméra ayant montré le GPS reste privée après l'arrêt : fonds distants suspendus sans
  accord spécifique pour IGN/OSM, et ouverture Topo25 confirmée explicitement. Le routage,
  géocodage, altimétrie distante et Assistant ne reçoivent jamais automatiquement un fix live.
- Distance/progression calculées sur les arcs sources, sans joindre les segments séparés.
  Fix ancien, approximatif, précision inconnue/>50 m, éloignement ou branche ambiguë : pas de
  progression fiable annoncée. Le profil sélectionne un échantillon cartographique existant.
- Le GPX canonique et son export volontaire protégé restent la frontière préparée pour une
  future application/montre. Aucune intégration montre complète ni envoi live implicite.
- La procédure SDK et `build-preview.yml` sur le nouveau HEAD exact, `publish_release=false`,
  puis neutralisation immédiate après vérification restent autorisés. Ne pas rejouer Run53
  sur l'ancien SHA ni demander une nouvelle autorisation de cette même procédure.

Contrats, limitations et recette : [OUTDOOR-LOCALISATION-V2](docs/OUTDOOR-LOCALISATION-V2.md).

## 2026-10-07 — V2 radicale : saut 2008 → 2027, sans angle mort

- `docs/REFONTE-RADICALE-V2.md` devient la référence produit/UX/UI prioritaire. La cible
  visuelle Run52 est supersédée ; ses acquis fonctionnels et non-régressions restent obligatoires.
- La transformation attendue est générationnelle : **2008 → flagship 2027**, pas un reskin.
  Toute l'application est dans le périmètre, y compris programmes, exercices, Assistant,
  paramètres, cartes, corps humain, blessures/douleurs, illustrations et vidéos.
- Les références Programme Sport archivées sous `docs/design-v2/` fixent l'identité esthétique.
  Les références Samsung Health fixent à la fois la profondeur fonctionnelle **et** un niveau
  d'élégance/continuité à atteindre. Figma live n'est plus une dépendance.
- Toute métrique importante doit proposer un drill-down riche lorsque les données le permettent :
  périodes, valeurs exactes, min/max/moyennes pertinentes, tendances, contexte, événements liés,
  provenance et source, sans valeur inventée.
- Samsung doit devenir vérifiable : couverture temporelle, trous, catégories, fenêtre lue et
  statut honnête ; jamais « 100 % synchronisé » si l'exhaustivité n'est pas prouvable.
- Outdoor/maps doit être revu en esthétique **et** interaction/performances. MapLibre
  Native/Compose doit être évalué sérieusement, sans migration dogmatique si un blocage réel
  le rend mauvais.
- Benchmark concurrentiel au cas par cas : reprendre une excellente idée si elle est optimale,
  l'améliorer/combiner si possible, inventer si nécessaire. Pas de copie de code/assets
  propriétaires ni reproduction servile.
- Work est autonome sur les choix réversibles. Pas de validation écran par écran et pas de
  micro-bêta. Les longs cycles doivent pousser des checkpoints GitHub substantiels assez tôt.

## 2026-10-04 — Run52 : gate complet, compatibilité SQLite et état de lecture conservé

- La refonte passe en 0.45.0 / 55, sans APK intermédiaire. Le gate CI final englobe toutes les
  suites UI ; le contrôle du binaire inclut les nouvelles implémentations Run52 (45 classes DEX).
- Recherche FTS avant pagination ; décodage des seuls petits objets de métadonnées par lots de
  100 pour filtrer les archives. Aucune dépendance JSON1 ni migration Room supplémentaire : le
  journal reste canonique et compatible Android 14. Le test couvre plus de 100 fils archivés.
- Samsung : le choix Mes données / Sources et imports survit à la recréation. La sélection
  automatique autour des dernières données ne se fait qu’au premier accès ; une période vide
  choisie volontairement reste vide et datée. Les imports en attente gardent leur accès de reprise.
- Les tests historiques suivent les nouveaux gestes sans abandonner leurs assertions. Une
  fixture datée en UTC se sélectionne selon ses véritables jours locaux ; un snackbar termine
  sa durée normale avant un clic qu’il recouvre. Aucune correction de données pour faire passer un test.
- Validation locale composée : passage complet puis corrections ciblées, 1772 cas verts.
  La CI finale devra prouver séparément le commit exact, la signature et les octets livrés.


## 2026-10-04 — Run52 : licence autorisée, contexte choisi et géométries par tronçon

- Accord explicite du propriétaire sur la licence Android SDK. Réinstallation autorisée et
  effectuée ; il ne subsiste aucun blocage de décision à ce sujet.
- Un contexte Assistant est une sélection typée, facultative, valable pour un message. Les
  identifiants sont résolus depuis le journal courant ; aucune valeur copiée dans un libellé
  d’interface ne devient un fait moteur. Le tour conserve la sélection et ses citations.
- L’historique des conversations applique recherche et filtre d’archive en SQL avant pagination.
  Un ancien fil et un titre renommé restent retrouvables ; supprimer le fil supprime ses résultats.
- Un trek est une liste ordonnée de calculs source validés. La reprise conserve les bons
  tronçons, chaque accès reste borné, et des géométries séparées ne sont jamais raccordées par
  un segment fictif. Les points administratifs et les lieux habités ne sont pas interchangeables.
- Les courbes d’affichage peuvent être réduites, jamais les observations servant aux calculs
  ni à la table exacte. Les périodes comparées gardent source, appareil et unité identiques.
- Les tests de parcours suivent la navigation nouvelle ; aucune ancienne destination factice
  ni ancien testTag « Plus » n’est réintroduit pour rendre la suite verte.
- Ce checkpoint reste un travail Run52 : pas de nouvelle bêta avant revue complète et gate.

## 2026-10-04 — Run52 : premier socle de la refonte, validation Android séparée

- Les cinq entrées permanentes deviennent Aujourd’hui, Entraînement, Assistant, Santé et
  Progrès. Les destinations historiques restent joignables par les hubs et la recherche ; les
  fonctions et objets canoniques ne sont pas recréés.
- L’accueil quitte les grandes cartes promotionnelles Assistant/synchronisation/feuille de
  route. La semaine, la séance proposée et les derniers résultats portent la lecture.
- Le tableau Santé utilise un index scalaire chiffré versionné, reconstruit par pages, et des
  lectures bornées. Aucune somme multisource ou durée de sommeil déduite d’une enveloppe
  coucher-réveil. Sources/appareils/unités restent séparés, dates source et exclusions préservées.
- Le socle n’est pas une bêta : refonte Progrès/Outdoor/Assistant et tests UI restent à poursuivre.
- Réinstallation du SDK Android suspendue à l’accord sur la licence SDK (loi VII, exception 8).
  Pas de fichier d’acceptation fabriqué, pas de dispatch CI utilisé comme boucle de compilation.

## 2026-10-04 — Run52 devient la refonte totale du produit

Le propriétaire demande une transformation visible et globale de l'application, pas un reskin
ni une micro-bêta. Les critiques Run51 et celles héritées de 0.43 sont conservées ensemble.
La refonte doit s'inspirer explicitement des meilleures pratiques de Samsung Health, Apple Health/
Fitness, Google Health/Fitbit, Huawei Health, Garmin Connect, Oura, WHOOP, Strava, Hevy/Strong,
Komoot/AllTrails et Technogym : résumé personnalisable, cartes lisibles, familles claires,
historique/tendances, recherche, graphiques cohérents, drill-down, filtres sport, route planner
explicite et données techniques reléguées en second niveau.

La navigation cible est limitée à cinq destinations : Aujourd'hui / Entraînement / Assistant /
Santé / Progrès. "Objectifs" et "Plus" cessent d'être des destinations fourre-tout. Santé devient
une expérience de lecture avant d'être un outil d'import ; provenance et diagnostic restent
accessibles sans dominer. Outdoor expose dès l'entrée Boucle / A→B / Trek. L'Assistant répond
normalement aux questions ordinaires et n'injecte santé/programme que si pertinent.

La directive complète est [REFONTE-TOTALE-RUN52](docs/REFONTE-TOTALE-RUN52.md). Aucun APK ne
doit être produit tant que cette transformation n'est pas suffisamment substantielle pour
rentabiliser une vraie recette utilisateur.

## 2026-10-04 — retour physique Run51 : route explicite, conversation normale, données retrouvables

Le mode point-à-point doit être visible avant la carte et les outils hors ligne : une fonction
présente mais introuvable n’est pas livrée. Les centres géocodés peuvent être recalés vers le
réseau piéton dans une borne documentée ; seule la géométrie renvoyée par le service est affichée,
jamais un segment direct fabriqué pour rejoindre artificiellement un lac, un village ou un sommet.
La détection de branche aller-retour doit tolérer quelques mètres de jitter réel.

`FLAG_SECURE` appartient aux écrans qui exposent directement l’archive santé, pas à toute
conversation Assistant. Une question sur l’accès aux données reçoit une réponse de capacité
courte et déterministe. Les observations proactives santé/programme ne remontent plus dans une
conversation ou une explication ordinaire : elles restent autorisées lorsqu’une décision
d’entraînement est réellement en jeu.

La validation Samsung inclut désormais la **retrouvabilité**. L’audit complet, les sources brutes,
les diagnostics et les imports restent accessibles, mais sont séparés du parcours principal
« Mes données ». Une archive existante doit conduire d’abord aux informations consultables,
avec recherche, filtres et accès rapide aux dernières données, plutôt qu’à la plomberie d’import.

Ces changements appartiennent à un même lot correctif post-Run51. Ils ne justifient pas une
micro-bêta isolée ; ils seront validés ensemble avant la prochaine livraison substantielle.

## 2026-10-04 — nouveau mandat après retour physique Run50

Les P0 consultation volumineuse et dates passent avant les nouvelles fonctions. Préserver
les données brutes et plusieurs années d’historique ; une borne de vue impose une navigation
explicite, jamais un crash ou une limite d’import déguisée. Ne pas deviner une date corrigée.
Le propriétaire lève le gel Assistant pour les requêtes analytiques locales santé et la
découvrabilité des plans enregistrés. Réutiliser les moteurs déterministes et rendre la
provenance consultable ; revue du modèle de menace avant élargissement. Aucun envoi implicite.
Outdoor doit réutiliser IGN et ses intermédiaires, généraliser les destinations/étapes et créer
un vrai paquet hors ligne autorisé. Directive complète : docs/samsung-health/DIRECTIVE-RUN51.md.

## 2026-10-04 — consultation locale commune et limites mesurées de WFS

Santé réutilise l’écran multi-sources en consultation, sans permission ni import implicite,
même si l’automatique est configuré ailleurs. Sources/imports et sauvegardes restent dédiés.
Outdoor regroupe parcours et cartes téléchargées, sans imposer de nouvel onglet.
Les fenêtres fines avancent en minutes réelles, pour conserver les heures répétées d’automne.
La vue JSON volumineuse est optionnelle ; l’arbre des champs reste paginé et accessible.

WFS renvoie des objets entiers intersectant la zone. L’extraction Ceillac mesurée invalide
l’estimation sur un seul petit objet et le plafond de transfert confondu avec le stockage.
Échantillon d’une page/couche ; maximum 256 Mio reçus, 64 Mio par paquet et 256 Mio de stockage
total. État explicite et ancien paquet conservé si dépassement. Aucun droit nouveau sur les
tuiles interactives, aucun graphe de routage fabriqué à partir du dessin.

## 2026-10-04 — frontière santé Assistant et reçus canoniques Run51

Un port local typé sélectionne uniquement les familles et fenêtres pertinentes. L’index compact
sert les agrégats ; aucun SQL, GPS, note ni titre fournisseur n’entre dans le contexte modèle.
Le résultat du calcul est toujours affiché intégralement. Un filtre de nombres ne prouvant pas
leur bonne attribution, le modèle peut seulement sélectionner des explications de méthode
vérifiées pour ces réponses santé. Le reste de l’Assistant conserve son comportement existant.
Les reçus de confirmation et leurs liens sont écrits dans la même transaction que les objets ;
un rapprochement d’activité pointe vers l’ID canonique réellement conservé.

## 2026-10-04 — étapes Outdoor, points de lieux et extraits hors ligne

Les étapes demandées et le tracé routé sont deux objets distincts. Généraliser le contrat des
parcours autour des intermédiaires IGN existants ; jamais relier directement un lac, une cascade
ou une destination mal desservie. Un recalage reste borné et explicitement annoncé. Les branches
avec demi-tour sont rejetées sauf demande d’aller-retour ou étape obligatoire au bout.
Le paquet de sortie utilisera des extractions vectorielles IGN WFS sous Licence Ouverte 2.0,
BD TOPO et Courbes de niveau, avec taille/couverture et fonctions distinctes. Les documents
publics komoot/AllTrails servent uniquement de références fonctionnelles ; aucune dépendance
à leurs données. Ne pas détourner les serveurs de tuiles OSMF pour le hors ligne.

## 2026-10-04 — livraison unique de consolidation Run50

Le lot est livré par un seul dispatch signé, source exacte `1e0c66c`, version 0.43.0 / 53,
package Preview et certificat historiques. La source/run embarquée et le SHA-256 distinguent
cette bêta des recettes précédentes. Aucun tag ni Release. Les preuves de livraison et la
passation sont des commits documentaires, sans rebuild. La validation locale/CI et les audits
des octets sont terminés ; la validation Galaxy reste explicitement ouverte. Le prochain travail
part du retour physique et du diagnostic minimal, sans recommencer le cycle ou modifier l’Assistant.

## 2026-10-04 — accès aux sources stable pendant la lecture du bilan

Les deux accès Samsung/HC du centre commun gardent leur position et leur identité de
composition pendant le chargement, la réussite ou l’échec des métadonnées locales. Les bilans
se mettent à jour sous ces accès. Le gate transversal avait révélé un appui perdu quand le
bouton du placeholder était remplacé par celui d’une carte. La correction concerne les deux
canaux ; l’ouverture d’une source ne dépend pas de la réussite du bilan. Les parcours existants
de reprise et de recréation vérifient la navigation sans attendre artificiellement ce chargement.

## 2026-10-04 — type personnel et point exclu sans réécriture de source

Le type personnel est une annotation de l’événement, distincte de la classification fournisseur
et des règles d’identité. Une exclusion ponctuelle porte sur une identité source et une empreinte
valeur/unité/temps ; une valeur corrigée par le fournisseur ne doit pas hériter silencieusement
de l’exclusion. Les originaux et résumés source restent consultables. Seuls les calculs locaux
concernés omettent le point ; réintégration et restauration restent auditables. Aucun effet sur
l’adaptation automatique du programme. Voir CORRECTIONS-ET-CONSULTATION-RUN50.


## 2026-10-04 — destinations partagées et Outdoor explicite

Réutiliser le centre et la fiche santé communs, sans multiplier des copies par fournisseur.
Les derniers bilans du centre proviennent du stockage local, sans lire le SDK à son ouverture.
Préparer les séries denses et tris hors du thread UI. Réutiliser Page/Panel et le thème existant.
Le profil de relief inspecte un échantillon existant ; le hors ligne distingue trace, fond,
position, guidage et recalcul. Aucun téléchargement régional sur les tuiles publiques OSMF,
aucun badge d’évitement de cimetière tant que les contraintes ne sont pas appliquées au calcul.
[Destination des fonctions, références et critères Outdoor](docs/samsung-health/UX-ET-OUTDOOR-RUN50.md).


## 2026-10-04 — continuité portable des sources santé

Conserver le chiffrement PSBACKUP existant, en parties bornées liées par un manifeste chiffré
et authentifié. Le journal sportif et les sources santé ont deux sauvegardes complémentaires
clairement affichées ; aucune promesse de transaction de remplacement entre deux bases.
La restauration santé est additive, vérifiée intégralement dans la transaction et privilégie
l’existant. Les décisions personnelles voyagent ; les permissions, jetons, auto-sync et clés
Keystore ne voyagent pas. Vérifier aussi les octets relus après export avant d’annoncer la réussite.
[Décision et preuves](docs/samsung-health/SAUVEGARDE-PORTABLE-RUN50.md).

## 2026-10-04 — corrections personnelles et consultation exacte

Les commandes personnelles s’appliquent au moteur existant, par identité source stable et
chemin de métrique. Elles ne réécrivent pas le fournisseur. Une préférence dont la source
disparaît reste explicite et ne bascule pas silencieusement vers une autre mesure. Annulation
par retour automatique et rétablissement sont journalisés dans SQLCipher. La fusion reste
complète par paires, sans pont transitif. Les tableaux et l’inspection utilisent les points
originaux, indépendamment de la décimation du dessin.
[Portée et limites](docs/samsung-health/CORRECTIONS-ET-CONSULTATION-RUN50.md).

## 2026-10-04 — directive Run49 et diagnostic de l’import réel

Le retour Galaxy invalide la lecture globale Samsung du run49 malgré le progrès de reprise.
La [directive fournie](docs/samsung-health/DIRECTIVE-MEGA-CYCLE-RUN49.md) autorise P0 puis la
consolidation, un seul APK substantiel, sans Assistant. Ne pas réécrire les lois permanentes.

Une page fournisseur et une page de stockage sont désormais des unités différentes. Une
réponse trop volumineuse peut être répartie entre records entiers, sous les bornes existantes,
avec transaction unique pour toutes les pages et le curseur fournisseur. Aucun échantillon
n’est tronqué ; un record individuel hors borne échoue explicitement.

Les erreurs portent étape, code fermé et raison fermée ; jamais le message SDK. Les résultats
sont par tâche. Les erreurs source isolées autorisent les lectures indépendantes ; stockage,
quota, problème global Samsung et révocation pendant lecture arrêtent le run. Une confirmation
partielle est explicite, reste partielle dans l’historique et ne fait pas avancer la synchro
automatique. Les anciens états et HC restent compatibles. Détails :
[REGRESSION-RUN49.md](docs/samsung-health/REGRESSION-RUN49.md).

## 2026-10-04 — priorité au blocage physique Samsung du run 48

Le retour utilisateur rapporte un import HC apparemment réussi, mais aucune possibilité de
lancer le gros import Samsung direct malgré les autorisations. Le méga-cycle est suspendu
pour ce correctif : séparation des imports en attente, restauration des états et annulation
strictement limitée au run non confirmé de la bonne source. Assistant, clé et version inchangés.
[Causes établies, incertitudes et recette](docs/samsung-health/REGRESSION-RUN48.md).
Les indications de livraison du run 48 plus anciennes ne valent pas validation Galaxy.

Correctif livré dans le seul APK du **run 49**, source `34604a7`, CI réussie ;
validation physique encore attendue. Manifeste complet en tête de HANDOFF.


> **Historique : méga-cycle multi-sources autorisé le 3 octobre 2026.**
> Le propriétaire constate une amélioration du blocage et autorise la reprise élargie.
> Ce retour ne valide pas tout le run 47 ; run 44 reste la référence physique des 17 éléments.
> Les gels ci-dessous sont historiques. État courant :
> [MEGA-CYCLE-MULTI-SOURCES.md](docs/samsung-health/MEGA-CYCLE-MULTI-SOURCES.md).


## 2026-10-03 — reconstruction multi-sources autorisée, sans Assistant

La directive du méga-cycle remplace le gel antérieur ; elle ne transforme pas l'amélioration
rapportée en validation générale. L'événement probable devient l'objet de lecture, avec
sources immuables et alternatives intactes. Copie de transport, observations complémentaires,
événements distincts et ambiguïtés ont des décisions séparées et versionnées.
Aucune priorité globale Samsung/HC ; qualité par métrique et contexte attesté. Le magasin est
commun aux deux canaux mais indépendant du journal sportif existant. Pas d'adaptation/LLM.
Session active = intention forte, pas preuve d'exécution. Prescrit/observé/inféré/confirmé restent
séparés. La sync automatique demeure opt-in, écran ouvert, jamais du faux temps réel.
[Contrats, règles, limites et preuves](docs/samsung-health/MEGA-CYCLE-MULTI-SOURCES.md).

### Reprise vérifiée et comparabilité des mesures

La reprise Work retrouve 54 fichiers non poussés dans le checkout du checkpoint GitHub
`dc8dc04c82753c2f64da6f01563edc3557afbe0e`, sans commit local supplémentaire. Ce lot est
conservé et vérifié ; ses anciens rapports ne valent pas un nouveau passage de tests.
Le même canal/application ne suffit pas à rendre deux capteurs comparables : courbes et
références descriptives incluent désormais les méthodes/appareils déclarés, sans priorité
fournisseur. Les métadonnées absentes restent inconnues. Aucun changement d’Assistant.

## Samsung — gel du chantier élargi et correction de la régression (3 octobre 2026)

**Le run 45 est non validé sur Galaxy / régression observée** : ouverture indisponible,
import désactivé et navigation perdue. Le run 44 reste la référence physique pour les
17 éléments. Les indications antérieures « prêt pour recette » ci-dessous sont historiques.
**Ne plus installer le run 45. Le gel du chantier élargi ci-dessous a été levé par la directive du méga-cycle.**

Branche `chatgpt/samsung-health-android-043`, base `84b4a4a1509d73ad72f97a1f251014c5c3c3a9a7`.
Correction de l’ouverture SQLite native, découplage du lecteur direct, restauration par
références chiffrées et tests avec MainActivity. Aucun Assistant, version ou clé changé.
[Diagnostic précis, preuves, limites et recette corrective](docs/samsung-health/REGRESSION-RUN45.md).

**Correctif livré : run 47 / 37127793434 réussi**, source exacte
`0cfaa633be7e1da91e57dcbe53bc7e93b52e7166` ; un seul APK correctif,
`Programme-Sport-0.43.0-Samsung-correctif-run47.apk` (0.43.0 / 53, clé Preview historique inchangée).
Codé ; **105 tests locaux distincts réussis** ; compilé et lint réussi ; **20 tests ciblés
passés en CI** ; APK signé, identité/source/DEX et audit **22/22** revérifiés après téléchargement.
SHA-256 APK : `e114616fd1e328c5f4c0339a3963a067078d5e0c3fc58346d5bc4eec6222ee56`.
Clé/AAR temporaires nettoyés par le runner ; seul pointeur SDK neutralisé, « Secret updated » constaté.
**Physiquement sur Galaxy : correctif non validé ; run 45 régression observée.**
Prochaine action : installer le correctif en mise à jour sans effacer les données et exécuter
la recette liée ci-dessus. **Cette attente a été levée par la directive explicite du méga-cycle ; la validation physique globale reste absente.**

---


## Samsung — épisodes et consentement d’import global (3 octobre 2026)

La nouvelle directive utilisateur remplace l’approbation de chaque page par un stockage
intermédiaire chiffré reprenable et une confirmation globale. La synchronisation ultérieure
sans nouvelle confirmation est facultative, limitée aux familles/GPS explicitement choisis,
et consentie lors de la confirmation initiale. Elle tourne à l’ouverture de l’écran Samsung,
pas en arrière-plan quand l’application est fermée. Les lois ne sont pas modifiées.

Le magasin santé est SQLCipher/Keystore indépendant, exclu des backups généraux. Les épisodes
sont des vues dérivées versionnées reconstruisibles, jamais des réécritures source. Identité
stricte, conflits/tombstones audités, aucune fusion par ressemblance. Absence de mesure ≠ zéro ;
FC seule ≠ effort/repos ; corrélation temporelle ≠ causalité. L’Assistant reste indépendant.
FLAG_SECURE conservé ; seule la perte de navigation confirmée lors d’un aller-retour est corrigée.
Architecture et bornes : [EPISODES-ET-IMPORT.md](docs/samsung-health/EPISODES-ET-IMPORT.md).


Les ADR fonctionnels et techniques existants restent dans [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md). Aucune décision historique n'est annulée par cette reprise.

## 2026-10-02 — L'Assistant converse sans agir : audit des garde-fous et consignes (cycle 0.43, loi XI)

**Contexte.** Directive « Recentrage fondamental » : E2B converse bien, mais l'application le
bride. Au banc réel de la 0.42, « comment améliorer ma foulée ? » devenait une proposition de plan
vers l'objectif 10 km, et une hypothèse prudente sur une douleur était retirée comme un diagnostic.
Règle d'audit imposée par la directive : *chaque règle protège-t-elle d'un danger réel, ou
empêche-t-elle seulement l'Assistant d'être intelligent ?*

**Audit, règle par règle.**

| Règle (0.42) | Danger réel ? | Décision 0.43 |
| --- | --- | --- |
| Consigne « une à trois phrases » | non — empêchait toute explication | **remplacée** : quelques phrases pour bavarder, l'essentiel en 150 mots pour expliquer, puis proposer d'approfondir (mesuré : sans plafond, 30 à 38 s et réponses coupées) |
| « Tu n'inventes jamais de séance, d'exercice… » | à moitié — la prescription chiffrée, oui ; l'exemple pédagogique, non | **précisée** : les chiffres d'une séance ou d'un plan pour la personne viennent des notes, du profil ou d'elle ; expliquer un exercice et donner des repères généraux est libre |
| « Ne propose rien d'autre » (liste des capacités) | non | **retirée** ; reste : ne proposer une écriture que si un bouton la fait |
| « Sans bouton, ne propose aucune action et n'invente aucun exercice » | à moitié — une écriture promise sans bouton est un faux succès | **réduite** à l'écriture ; proposer d'expliquer ou de creuser est libre |
| « Pas de diagnostic médical, reste prudent » | oui pour le diagnostic certain ; non pour l'hypothèse | **remplacée** par le triage : questions, hypothèses prudentes qui disent ce qui les fonde, quand consulter ; interdits précis : diagnostic certain, médicament ou dose, minimisation |
| Garde-fou `reply.medical-diagnosis` (toute lésion nommée) | idem | **resserré** : retiré seulement sans marque d'hypothèse ou avec une marque de certitude (« sûrement », « sans doute ») ; « probablement » seul ne suffit pas |
| — | médicament prescrit | **ajouté** `reply.medication` : un médicament avec prise ou dose, sauf renvoi vers pharmacien ou médecin |
| — | minimiser une douleur | **ajouté** `reply.minimisation`, actif seulement quand le tour parle d'une douleur |
| Garde-fou `reply.ungrounded-number` (tout chiffre absent des données) | oui pour un chiffre adressé à la personne ; non pour un repère général | **resserré** : contrôlé si la phrase s'adresse à la personne (tu, impératif, son objectif) ou a la forme d'une prescription (allure, charge, séries) ; « les tendons s'adaptent en 6 à 12 semaines » reste |
| `reply.claims-write` | **oui** (faux succès, loi X) | **gardé** tel quel |
| Nettoyage (JSON, Markdown, balises, écho des notes, répétition, phrase coupée, bouton recopié, référence orpheline) | oui (forme) | **gardé** ; listes et paragraphes désormais conservés |
| Un objectif enregistré dans chaque réponse (profil sans hiérarchie) | non — défaut de sélection | **remplacé** par la hiérarchie de pertinence : exclusion explicite du tour (« peu importe la distance ») qui domine, objectif « n'en parle que s'il sert » |
| Planificateur : « comment progresser / m'améliorer » = plan | non | **retiré** : seule une méthode POUR UN BUT désigné (« y arriver », « ce chrono ») demande un plan |
| Question hors sport → « je ne sais pas encore répondre » | non | **retiré** : réponse simple du modèle, sans consigne sportive |

**Ce qui a été ajouté au moteur** (lecture et analyse libres, aucune écriture) : états par domaine
(`CapabilityStates`), recalibrage dialogué (`Recalibration`), triage (`PainTriage`), observations
proactives filtrées (`AssistantNotices`), analyse personnelle avec données absentes dites absentes
(`PersonalAnalysis`), justification du tour précédent (« pourquoi »), définitions relues du
glossaire jointes au tour (« Référence »), et un aveu explicite quand l'écriture demandée
n'existe pas (« intègre-le dans mon programme »).

**Une règle antérieure modifiée.** `CalibrationPlanning` posait « aucune charge de départ n'est
déduite d'un ancien record ». Sur instruction explicite de l'utilisateur, `Recalibration` laisse
l'ancien record GUIDER la chauffe d'une reprise (50 % du 1RM estimé d'avant l'arrêt, jamais plus de
90 % pendant le recalibrage) ; c'est la mesure du jour qui décide de la suite. La prise de repères
construite à l'écran garde la règle d'origine.

**Outil de recherche donné au modèle : construit, mesuré, éteint.** `chercher_journal` (24 résumés
datés en lecture seule, transportés jusqu'au processus d'inférence, résultats dans le garde-fou et
« Voir pourquoi ») a été mesuré au banc 37032056871 : E2B ne l'a appelé à **aucun** des 64 tours,
y compris sur une comparaison construite pour l'y pousser, et sa description coûtait ~1 s de
préparation par conversation. Il est donc éteint (`JournalLookup.OFFERED_TO_MODEL = false`) ; la
recherche est faite par le moteur, qui anticipe les questions sur l'historique, les comparaisons
de périodes et les analyses. Le mécanisme reste, à remesurer avec un autre modèle.

**Modèle.** Pas de changement : E2B reste retenu. Au banc 37023778731, E4B a passé les mêmes
scénarios avec une qualité voisine mais un premier fragment de 2,7 à 13 s et des tours de 20 à 50 s
— environ deux fois plus lent. Les seuls défauts imputables au modèle (verbosité, une définition
fausse de la VMA) se corrigent par la consigne et par une référence relue, pas par un modèle plus
gros.

## 2026-10-02 — Gemma 4 E2B sur LiteRT-LM, conversation persistante, « le moteur calcule, le modèle explique »

**Contexte.** Galaxy 0.41 : Ministral 3B installé, plus d'une minute par réponse, des réponses
« refusées ». Mesure faite ensuite sur le vrai moteur (`litert-lm-api` / `litertlm-jvm` 0.16.0, vrais
`.litertlm`, CPU ARM de CI) : la minute avait deux causes multipliées l'une par l'autre — un modèle
lent à lire (Ministral : ~22 jetons/s de préremplissage, cinq fois moins que Gemma 4 E2B) et un
pipeline qui repréremplissait 1 000 à 1 800 jetons à chaque message (conversation neuve à chaque
tour). Les « refus » venaient d'un contrat JSON validé par des `require`, rangés sous une seule
étiquette.

**Décision.**

1. **Modèle : Gemma 4 E2B** (`gemma-4-E2B-it.litertlm`, 2,59 Go, Apache 2.0, téléchargeable sans
   compte, empreinte vérifiée contre celle publiée). Batterie de production : 114/117 verdicts,
   premier mot médian 2,0 s, réponse médiane 4,6 s. E4B : 116/117 mais 5,2 s / 9,3 s — gardé au
   catalogue, pas recommandé. Ministral 3B et Qwen 3 0.6B : comparaison seulement.
2. **Moteur d'inférence : LiteRT-LM 0.16.0**, déjà embarqué, processus isolé. GPU en
   « Automatique » : essayé, **vérifié par une vraie génération**, consigné ; tout échec — ou une
   mort du processus pendant l'essai — ramène au CPU sans nouvel essai sur ce fichier.
3. **Pipeline** : le moteur de l'application comprend la demande par classes de mots, calcule
   (allure, plan, séance du jour, adaptation) et propose les écritures ; le modèle reçoit ces faits
   (« NOTES DU COACH ») et rédige en texte simple, sans JSON. Conversation **persistante**,
   préparée à l'ouverture du fil ; réponse diffusée ; garde-fou qui retire une phrase (écriture
   affirmée, diagnostic, chiffre non fourni, référence orpheline) au lieu de refuser la réponse, et
   qui consigne chaque retrait avec sa cause.

**Alternatives écartées, et pourquoi.**

- **AICore / Gemini Nano** : non mesurable hors appareil, disponibilité variable selon le modèle et
  la version système, API Prompt de ML Kit limitée, nouvelles dépendances à vérifier. Rien ne
  montre qu'il ferait mieux que E2B mesuré ; à reconsidérer seulement si E2B échoue sur Galaxy.
- **llama.cpp (GGUF)** : le moteur n'était pas le goulot — le modèle choisi et le pipeline
  l'étaient. Changer de moteur aurait ajouté une bibliothèque native sans traiter la cause.
- **Garder Ministral 3B** : sa lecture lente rend le premier mot lent même avec une conversation
  persistante (5,6 s mesurés au banc, avant le moindre préremplissage de préface).

**Limite à dire à chaque fois.** Toutes ces mesures viennent d'un processeur ARM de serveur. Le
Galaxy tranche : la recette mesure le premier mot, la réponse entière, le processeur réellement
utilisé (Diagnostics bêta → « Diagnostic du tour ») et la stabilité.

## 2026-10-02 — Un modèle n'entre au catalogue qu'après avoir été téléchargé ET exécuté

**Contexte.** Le catalogue recommandait en premier essai un dépôt `gated` dont les poids rendent
HTTP 401 à toute requête anonyme. L'utilisateur a suivi cette recommandation sur son Galaxy et n'a
rien pu installer. Trois autres entrées portaient un nom de fichier faux (404), une variante
matérielle inadaptée au moteur, et une taille sous-estimée de 580 Mo.

Aucune de ces erreurs n'était visible à la relecture : elles portent sur des faits extérieurs que le
code prétendait connaître, et l'environnement de développement ne joint aucun hébergeur de modèles.

**Décision.** Une entrée installable du catalogue doit satisfaire deux mesures, faites en CI :

1. **Accès** — les poids descendent en 200/206 pour une requête **anonyme**, avec un `content-type`
   binaire et la bonne magie en tête de fichier. Un 200 qui rend du HTML est une page de connexion,
   pas un téléchargement. Une page de dépôt accessible ne prouve rien sur ses poids.
2. **Compétence** — le modèle est **exécuté** sur les instructions de production et la batterie
   imposée. Une taille annoncée et une fiche produit présélectionnent ; elles ne valident jamais.

Ce qui échoue l'une des deux est marqué non installable avec la mesure citée, et **conservé** comme
exclusion nommée : une entrée supprimée peut être réintroduite, une exclusion nommée non.

**Ce que la mesure ne peut pas couvrir, et qui doit être dit à chaque fois.** LiteRT-LM ne publie
aucun binaire Linux (macOS arm64 et iOS seulement) et les runners macOS facturent au décuple : la
compétence se mesure en GGUF sur x86. Le format `.litertlm` et le moteur restent non mesurés, et
cela s'écrit sur la carte du modèle. Un résultat d'ordinateur n'est jamais présenté comme une mesure
de l'appareil.

**Garde-fou.** Six tests dans `LocalModelsTest` : un recommandé toujours installable ; un repli vers
le moins cher et jamais vers le plus lourd ; un dépôt derrière une porte jamais installable ; un
blocage qui nomme sa cause et une solution de rechange ; tout fichier déclaré en `.litertlm` avec
dépôt, hôte et taille ; aucune variante matérielle déclarée.

## 2026-10-02 — L'intégrité se vérifie contre l'empreinte publiée, pas contre l'œil de l'utilisateur

**Contexte.** Pour un modèle sans empreinte épinglée, l'application affichait les 64 caractères
hexadécimaux du fichier reçu et demandait à la personne de les comparer à ceux publiés par le dépôt,
sur un téléphone. Personne ne fait cela sérieusement : c'était une signature en blanc déguisée en
contrôle d'intégrité, et elle bloquait l'activation du modèle jusqu'à un geste sans contenu.

**Mesuré.** L'API du dépôt publie, pour chaque fichier suivi par Git LFS, un bloc
`lfs: {sha256, size, pointerSize}`.

**Décision.** L'empreinte publiée est lue avec le listing et vérifiée **automatiquement** après
téléchargement. Aucune question n'est posée. La confirmation manuelle ne subsiste que pour un dépôt
qui ne publie aucune empreinte, et une empreinte épinglée dans le code garde la priorité.

**Ce que cela prouve, et pas plus.** L'empreinte vient du même hôte que le fichier : elle garantit
que le fichier reçu est celui que le dépôt annonce — contre une coupure, une troncature, un fichier
de remplacement, une erreur de nom. Elle ne prouve pas que le dépôt soit digne de confiance. C'est
strictement mieux qu'une comparaison à l'œil, et ce n'est pas présenté comme davantage.

## 2026-10-02 — Une règle de données appartient au moteur, pas à une consigne

**Contexte.** Le prompt d'extraction dit « report_pain : NOUVEAU signalement ». En exécutant
réellement un modèle, sur « Adapte ma séance », il émettait pourtant un `report_pain` recopiant la
douleur déjà présente dans le profil envoyé en contexte — à chaque tour.

**Décision.** Un `report_pain` est refusé quand le message ne contient **aucun** vocabulaire de
douleur **et** ne nomme **pas** la zone rapportée. Le refus est dit, jamais silencieux.

**Pourquoi la condition est double.** Perdre un signalement réel est plus grave que d'en garder un de
trop : le moteur adapterait autour d'une zone en programmant l'autre. « mal au tendon d'Achille »
passe par le vocabulaire, « mon genou me tire » par le nom de la zone.

**Portée générale.** Une consigne adressée à un petit modèle est une préférence, pas une garantie.
Dès qu'une règle décide de ce qui s'écrit dans le journal, elle appartient au moteur déterministe.

## 2026-10-01 — Une bêta se construit sur une référence dont la tête EST le commit à livrer

**Contexte.** Cinq runs ont été refusés en `HTTP 403` sur `POST /git/refs` en tentant de créer
`v0.40.0-beta` sur `dc30f0b`, alors que le build, la signature et tous les contrôles étaient
verts. Mesure faite, une variable à la fois : le nom de la référence n'y est pour rien, le jeton
n'y est pour rien — les deux jetons disponibles créent une référence en 201 sur la tête de la
référence exécutée, et échouent en 403 sur `dc30f0b`.

**Ce que GitHub exige**, d'après l'en-tête de sa réponse :
`x-accepted-github-permissions: contents=write; contents=write,workflows=write`. Or
`workflows=write` **n'est pas attribuable au jeton d'Actions** : aucun réglage du dépôt ne pouvait
débloquer ce chemin.

**Le mécanisme exact reste une inférence.** Rejouée après la publication, la sonde rend 201 sur
les huit essais, `dc30f0b` compris — la seule différence étant que le tag existe maintenant à ce
commit. L'hypothèse la mieux soutenue est que la permission est exigée quand la référence créée
exposerait à sa pointe des définitions de workflow absentes de la pointe de toute référence
existante. Elle est cohérente avec les trois mesures ; elle n'est pas prouvée, et la décision
ci-dessous ne dépend pas d'elle.

**Ce qui n'est pas la solution.** Tagger la tête de branche en déclarant `dc30f0b` comme source :
la provenance serait fausse, et une provenance fausse est pire qu'une absence de Release. Ni
donner à un jeton personnel la permission `Workflows` : elle autorise à réécrire les chaînes CI du
dépôt, ce qui est hors de proportion avec « publier une bêta ».

**Décision.** La publication se lance sur une référence dont la **tête est exactement le commit à
livrer** — une branche technique créée à ce commit quand il n'est plus la tête d'une branche
existante. Le tag pointe alors la tête de la référence exécutée, aucune divergence de workflow
n'est introduite, et le jeton d'Actions suffit.

**Effet de bord favorable.** La définition de workflow employée est celle du commit livré, donc
celle que le gate a validée — et non une version plus récente jamais passée par un gate.

**Garde-fou conservé.** Après publication, `targetCommitish` est relu et comparé au commit
construit. Vérifié pour la 0.40.0 : tag et `targetCommitish` valent tous deux `dc30f0b`.

**Rétrospective.** La 0.39.0 avait été publiée sans encombre parce qu'elle taggait la tête de sa
branche. Cette coïncidence avait été relevée dès le run 32 et avait produit un mécanisme faux
(`--target`, cli/cli#9514). L'indice était bon, le mécanisme non : une coïncidence de calendrier
est un indice, jamais une preuve, et seule la mesure tranche.

## 2026-10-01 — Un instrument de diagnostic ne doit pas pouvoir se déclencher lui-même

**Contexte.** La sonde de droits, déclenchée par `on: push` avec un filtre `paths`, créait des
références de tag pour mesurer. **Créer une référence de tag est un événement `push`** : chaque
essai relançait la sonde. 196 runs en six minutes.

Le filtre `paths` n'a rien retenu, et c'est le point raisonné au lieu d'être mesuré : sur un push
de tag, `paths` est évalué sur les fichiers du commit pointé, pas sur ceux du push.

**Décision, désormais inscrite comme règle permanente** dans `PROJECT-LAWS.md` (loi VIII,
points 16 à 20) et imposée mécaniquement par `tools/check_workflow_self_trigger.py`, câblé dans
les deux chaînes CI. Un workflow qui écrit dans le dépôt ne se déclenche jamais sur un
événement que ses propres écritures peuvent produire. En pratique : `workflow_dispatch`, ou `push` restreint par
`branches:` — un filtre `branches` exclut les pushes de tags, un filtre `paths` non.

**Deux faits acquis au passage, et qui valent d'être écrits.**

1. **La protection anti-boucle de GitHub ne couvre pas les jetons personnels.** Les références
   créées par le jeton d'Actions ne déclenchent rien ; celles créées par un PAT déclenchent un
   run. Toute la boucle a été alimentée par les écritures du secret.
2. **Une mesure prise pendant sa propre inondation ne vaut rien.** À 23:03 la sonde rendait
   201/403 selon le commit ; à 23:07, après des centaines d'écritures, 403 partout, témoin
   compris. Le second résultat aurait fait conclure l'inverse du premier. Un instrument qui
   perturbe ce qu'il mesure doit être lu avant d'avoir perturbé — donc daté, et borné.

**Dégâts.** Aucun : chaque référence jetable était supprimée par la sonde, le dépôt compte ses
références attendues, et les Releases antérieures sont intactes.

## 2026-10-01 — `PROJECT-LAWS.md` est l'unique source canonique des règles du projet

**Contexte.** Les règles permanentes de ce projet ont longtemps vécu dans des directives de
conversation, et secondairement dans une section de `HANDOFF.md` mêlée à l'état du cycle. Une
conversation se termine, un contexte se compacte, un agent est remplacé par un autre fournisseur
— et la règle disparaît avec, ou survit sous une forme que l'agent suivant ne distingue plus de
l'état passager auquel elle est collée.

**Ce qui n'est pas la solution.** Donner à chaque agent son propre fichier de règles complet —
`CLAUDE.md`, `GEMINI.md`, `AGENTS.md` portant chacun sa copie. Trois copies divergent : la
première correction apportée à l'une des trois crée deux versions obsolètes du projet, et chaque
agent appliquerait alors des lois différentes en croyant appliquer les mêmes.

**Décision.** `PROJECT-LAWS.md`, à la racine, est **normatif et unique**. Il contient les lois
permanentes (I à X) et les lois sportives, indépendantes du fournisseur, du modèle et du cycle.
Les fichiers d'entrée `CLAUDE.md`, `GEMINI.md` et `AGENTS.md` **ne recopient aucune loi** : ils
imposent un ordre de lecture (`PROJECT-LAWS.md` → `HANDOFF.md` → `DECISIONS.md` →
`KNOWN_ISSUES.md` → vérifier GitHub et le code réel) et conduisent au fichier canonique.
`HANDOFF.md` porte en première ligne le prérequis de sa lecture.

**Partage du contenu.** Une loi — permanente, indépendante du cycle — va dans `PROJECT-LAWS.md`.
Une décision de cycle va dans `DECISIONS.md` ou `HANDOFF.md`. Un état va dans `HANDOFF.md`. La
confusion entre les trois est exactement ce que ce fichier existe pour empêcher.

**Garde-fou.** Toute décision future déclarée « règle permanente » doit être ajoutée à
`PROJECT-LAWS.md`, commitée et poussée. Un agent recevant une instruction utilisateur qui
contredit une loi applique l'instruction (elle est plus récente), le signale, et propose la mise
à jour du fichier.

**Reprise.** Une nouvelle session, quel que soit l'agent, repart désormais de :
« Reprends Programme Sport depuis GitHub. Lis d'abord PROJECT-LAWS.md puis HANDOFF.md et continue
depuis le point de reprise. »

## 2026-10-01 — Un artefact de run ne tient pas lieu de Release

**Contexte.** Le run 35 s'est terminé **vert** sans rien publier. Le pas de vérification finale
que j'avais écrit acceptait « l'artefact de run existe » comme preuve de livraison, alors que
`publish_release` valait `true` et que la création du tag avait été refusée.

**Décision.** Quand `publish_release = true`, le run **échoue** si la Release n'a pas été créée,
quel que soit le sort de l'artefact. L'artefact est un moyen de récupération interne ; il n'est
pas le livrable utilisateur et ne peut pas en tenir lieu.

**Pourquoi c'est plus grave qu'un rouge.** Un run rouge fait regarder. Un run vert qui n'a rien
livré fait croire la livraison faite — et c'est exactement ce qui s'est produit.

**Jeton.** Le workflow lit `${{ secrets.RELEASE_TOKEN || github.token }}` : si l'utilisateur crée
un PAT fine-grained restreint à ce dépôt avec `Contents: Read and write`, il est utilisé ; sinon
le jeton d'Actions continue d'être employé. Aucun secret n'est requis pour que le workflow
fonctionne, et aucun n'est publié dans le dépôt.

## 2026-09-30 — Une Release se crée sur un tag posé d'avance, jamais avec `--target`

**Contexte.** `gh release create --target <empreinte>` poserait la Release sur la tête de la
branche si `--target` était simplement retiré, donc potentiellement sur autre chose que ce qui
vient d'être construit et signé.

> **Note ajoutée après coup.** Cette décision a d'abord été écrite comme le contournement d'une
> limite du jeton d'Actions sur `--target` (cli/cli#9514). C'était une erreur de diagnostic :
> le run 32 a montré que le refus tombe dès `POST /git/refs`, donc que le jeton n'a pas
> `contents: write` du tout. La décision reste bonne pour la raison de provenance ci-dessous,
> et elle a eu un mérite imprévu — séparer l'opération en deux appels a fait désigner la vraie
> cause par l'échec lui-même.

**Ce qui n'est pas la solution.** Retirer `--target` tout court : la Release pointerait sur la
tête de la branche par défaut, donc sur autre chose que ce qui a été construit et signé. Une
provenance fausse est pire qu'une absence de Release. Et ne construire que depuis la tête de
branche reviendrait à abandonner la règle — juste, et durement acquise — de ne publier que
depuis un commit dont le gate est vert.

**Décision.** Le tag est créé explicitement à l'empreinte exacte du commit construit
(`POST /git/refs`), puis la Release est créée **sur ce tag existant**, sans `--target`. La
provenance est conservée au commit près, le chemin refusé n'est plus emprunté, et la discipline
de construire depuis un ancêtre validé survit.

**Garde-fou.** Après publication, `targetCommitish` est relu et comparé à l'empreinte
construite. Une Release qui pointerait ailleurs fait échouer le build.

## 2026-09-29 — Le nom d'un fichier de modèle est une préférence, pas une certitude

**Contexte.** Une entrée de catalogue déclare un dépôt, une révision et un nom de fichier.
L'environnement de développement de ce projet ne joint aucun hébergeur de modèles : ni `curl`,
ni la récupération de page de l'agent. Seule la recherche web fonctionne, et elle rend des
titres, des URL et des extraits.

**Ce que cela autorise à affirmer.** Une URL rendue par un moteur de recherche atteste
l'existence d'un dépôt. Un nom de fichier cité dans un résumé n'atteste que lui-même. Un nom
faux ne se voit à aucune relecture, ne fait échouer aucun test, traverse le gate et le build
signé, puis rend un 404 sur l'appareil — et l'écran affiche « modèle non installé » pour
toujours sans jamais dire que le nom était le problème.

**Décision.** Le nom déclaré devient une **préférence**. L'application demande au dépôt sa liste
réelle depuis l'appareil — le seul endroit d'où le dépôt soit joignable — et choisit dedans :
le nom déclaré s'il existe, sinon le fichier de même extension dont la taille est la plus
proche de celle annoncée. La décision elle-même est une fonction pure et testée
(`RemoteModelListing`) ; seul l'appel réseau vit dans `app-ui`.

**Ce que cela ne change pas.** La vérification d'empreinte. Un fichier choisi ainsi reste soumis
au même contrôle : empreinte épinglée refusée si elle diffère, empreinte constatée montrée pour
confirmation. **Choisir un fichier n'est pas lui faire confiance.** Une carte à empreinte
épinglée est d'ailleurs exclue de la résolution : son empreinte porte sur un fichier précis.

**Corollaire, appliqué le jour même.** Un *dépôt* non confirmé n'entre pas au catalogue : aucune
résolution à l'exécution ne rattrape un dépôt qui n'existe pas. Qwen 3 1.7B, le candidat le plus
intéressant qui manque, est resté dehors pour cette seule raison, écrite en clair.

## 2026-09-29 — Le téléchargement d'un modèle appartient à l'application, pas à un écran

**Contexte.** Le téléchargement vivait dans le `rememberCoroutineScope()` d'une carte placée
dans un panneau repliable. Replier le panneau ou quitter l'écran annulait l'opération sans
trace. Le téléchargement lui-même était correct — reprise par `Range`, empreinte, plafonds,
`fsync` : aucune relecture de son code n'aurait trouvé le défaut, parce qu'il n'y était pas.

**Décision.** La portée vit dans `LocalAssistantRuntime`, donc dans le processus. Quitter
l'écran ne fait plus rien ; revenir retrouve la progression.

**Ce qui a été écarté, et pourquoi.** Un service de premier plan serait la réponse canonique
d'Android à un téléchargement long, mais le manifeste de ce projet retire délibérément
`FOREGROUND_SERVICE`, et il faudrait aussi `POST_NOTIFICATIONS`. Avec un candidat recommandé de
557 Mo au lieu de 3,66 Go, une portée de processus suffit et coûte zéro autorisation nouvelle.
Réversible : à rouvrir si la recette montre des installations tuées en arrière-plan.

## 2026-09-22 — Gemma E4B cesse d'être une contrainte produit

Plus d'une dizaine de bêtas ont été consacrées à faire fonctionner un modèle en particulier.
La recette 0.37 a établi qu'il génère correctement sur l'appareil ; les autopsies mémoire des
cycles antérieurs montrent qu'il meurt aussi. Les deux constats tiennent, et aucun des deux ne
justifie de continuer à le traiter comme la seule option.

Décision : **E4B devient un candidat historique et une référence de comparaison, pas une
dépendance.** Aucun cycle n'est désormais consacré à réparer spécifiquement ce modèle.
L'architecture de l'Assistant ne dépend d'aucun modèle : `LocalModels` est un catalogue de
données, le choix est persistant et lisible par le processus d'inférence isolé, et rien
au-dessus — conversation, moteur sportif, persistance, actions, interface — ne sait lequel
tourne. Ajouter un candidat est un ajout de donnée.

Corollaire de sélection : on cherche **le plus petit modèle suffisant**, pas le plus
impressionnant. Le rôle de l'IA locale est de comprendre, d'exploiter le contexte sportif, de
converser et d'appeler le moteur déterministe — qui reste la source de vérité de tout calcul.
Un modèle plus faible en culture générale est acceptable s'il est stable, rapide, peu gourmand
et capable d'exploiter le contexte injecté. Protocole de mesure : `docs/MODELES-LOCAUX.md`.

## 2026-09-22 — deux niveaux de confiance de provenance, dits explicitement

Le catalogue est resté à un seul modèle pendant trois cycles pour une raison réelle :
`huggingface.co` est hors de la politique d'égress de l'environnement de développement, donc
aucune empreinte SHA-256 n'y est calculable, et publier une empreinte non vérifiée en la
présentant comme vérifiée est une provenance fabriquée.

Décision : plutôt que de choisir entre mentir et rester bloqué, **l'application dit quel niveau
de confiance elle peut affirmer**. `ModelTrust.PINNED` — empreinte dans le code, vérifiée à
l'installation. `ModelTrust.OBSERVED_AT_INSTALL` — téléchargée depuis un dépôt et une révision
épinglés, empreinte calculée à la réception, **affichée**, et rien n'est activé tant que la
personne ne l'a pas comparée à celle publiée par le dépôt ; une fois confirmée elle est
épinglée localement et revérifiée à chaque démarrage.

La règle de provenance n'est pas assouplie, elle est rendue explicite : l'application
n'affirme jamais avoir vérifié ce qu'elle a seulement constaté.

## 2026-09-22 — le contexte sportif est choisi, compact et borné ; jamais la base entière

L'avantage décisif d'une IA locale est d'avoir les données sous la main. Le mode conversation
envoyait pourtant la date, le message et les quatre derniers tours — rien d'autre.

Décision : un **constructeur de contexte** (`AthleteContext`) choisit, pour chaque question, ce
qui sert à y répondre, et rien de plus. Le socle part toujours — état actuel, objectifs actifs,
douleurs ouvertes — parce que « qu'est-ce que tu me conseilles aujourd'hui ? » ne nomme aucune
de ces familles et en a pourtant besoin. Le reste est appelé par la question.

Deux règles qui en découlent :

- **Accès permanent ne veut pas dire tout envoyer.** Une invite énorme est exactement ce qui a
  empêché l'Assistant de répondre pendant trois cycles. Le budget est mesuré exactement, pas
  estimé.
- **Ce qui n'a pas tenu est nommé.** Un contexte amputé en silence ferait raisonner le modèle
  sur une semaine vide et présenterait le résultat comme complet — la version discrète du faux
  succès que ce projet corrige partout ailleurs.

## 2026-09-22 — toute action d'écran a une frontière ; aucun échec ne ferme l'application

Le Centre de synchronisation fermait l'application à chaque appui sur « Vérifier maintenant ».
La cause racine était une écriture invalide, mais le crash lui-même ne l'était pas : l'action
vivait dans un `scope.launch` de composition, dont le corps n'est protégé par rien.

Décision : une action d'écran passe par `launchGuarded` / `runGuarded`. Un échec produit une
phrase pour la personne et une trace bornée pour le mode développeur — jamais une fermeture,
jamais un silence. `VirtualMachineError` fait exception et n'est pas absorbée : prétendre
continuer après une `OutOfMemoryError` fausserait le diagnostic mémoire de l'IA locale.

Corollaire : **tout `kind` écrit au journal doit être déclaré dans `Journal.kinds`**, et
`tools/check_journal_kinds.py` le vérifie. C'est la quatrième famille de défauts par chaîne de
caractères fermée par un contrôle statique, après les destinations, les routes modales et les
références de workflow.

## 2026-09-22 — Strava sort de la feuille de route active

Les données qui nous intéressent arrivent déjà par Samsung Health et Health Connect. Ajouter
Strava apporterait des doublons, une seconde autorisation OAuth, des conflits de provenance et
une maintenance supplémentaire, pour des données déjà présentes.

Décision : **aucune nouvelle intégration Strava, aucun temps de cycle consacré à Strava.**
L'abstraction générique de connecteur est conservée — elle sert Health Connect et servira
Samsung. Le connecteur reste **listé** sous « Écartées par décision », avec la raison : le
supprimer ferait conclure à un oubli, et la demande reviendrait.

L'import de fichiers n'est pas concerné : un export Strava au format TCX s'importe, et c'est
l'indépendance vis-à-vis des services tiers qui compte.

## 2026-09-22 — une intégration Samsung directe ne se justifie que par deux données

Recherche menée ce cycle, consignée dans `docs/SAMSUNG-HEALTH.md` et en code testé
(`SamsungHealthMatrix`). Sur dix-neuf familles de données, six sont déjà lues via Health
Connect, neuf y sont accessibles sans rien demander à Samsung — dont la composition corporelle
— et quatre n'existent que dans Samsung Health, dont deux seulement ont une valeur sportive :
score de stress et VO2 max estimée.

Décision : **lire d'abord ce que Health Connect donne déjà**, et ne demander un partenariat
Samsung qu'une fois établi sur appareil que ces deux données changent quelque chose. Les
couches qui ne dépendent d'aucune autorisation sont construites : l'interface de connecteur
(`HealthGateway`, dont la substituabilité est désormais prouvée par les tests), le mapping, la
provenance, la priorité des sources, la gestion des conflits.

Aucune implémentation Samsung simulée : un connecteur qui renvoie des mesures inventées est ce
que la règle de provenance interdit, et ce que les recettes ont appelé « faux boutons ».

## 2026-09-22 — un réglage sans effet possible est un faux bouton, et se retire

L'écran cloud annonçait qu'aucun fournisseur n'était configuré, puis offrait quatre boutons et
un champ pour régler un plafond de dépense. Le montant partait dans un registre chiffré durable
que rien ne lisait : `configureCloud` n'a aucun appelant de production.

Décision : un contrôle dont l'effet est structurellement impossible **n'existe pas dans
l'interface**. Ce qui reste est ce que l'écran devait dire — ce qui est prêt, ce qui manque, et
qui peut l'apporter. Le registre, le portail et les réservations sont conservés : ils ne sont
pas décoratifs, ils attendent un transport.

Garde-fou : `tools/check_cloud_activation.py` fait échouer la CI si un appel d'activation
apparaît dans les sources de production. Le premier envoi de données de santé hors de
l'appareil doit être une décision visible en revue.

## 2026-09-22 — une mesure est un fait daté, pas un projet

Les mesures étaient créables, et ni modifiables ni supprimables à l'unité depuis le cycle 0.35.
Une valeur saisie de travers n'avait que deux issues : fausser toutes les tendances, ou effacer
la catégorie entière.

Décision : une mesure a **deux** actions, corriger et supprimer. Pas de pause, pas d'archive —
lui inventer le cycle de vie d'un objectif ajouterait deux gestes sans signification, et un
écran qui propose ce qui n'a pas de sens est aussi trompeur qu'un écran qui cache ce qui en a.

Corriger conserve l'identifiant : c'est une révision, pas un doublon. Et une mesure importée
corrigée à la main cesse de se présenter comme importée — le dire autrement ferait passer une
saisie pour une lecture d'appareil.

## 2026-09-22 — une source garde son historique, borné, dans son propre compte rendu

Une source ne gardait que sa dernière tentative. Une intégration qui échoue une fois sur deux
était donc indiscernable d'une intégration qui marche : le symptôme disparaissait à la
tentative suivante.

Décision : le compte rendu d'une source porte ses vingt dernières tentatives. **Dans** l'entrée
plutôt qu'à côté : la clé d'une entrée `sync_run` est l'identifiant du connecteur, ce qui
garantit que le journal ne grossit pas d'une ligne par appui ; un historique en entrées
distinctes annulerait cette propriété.

Rien n'y est agrégé. « 3 échecs sur 5 » invite à conclure là où il faut regarder.

## 2026-09-21 — ce qu'on envoie au modèle se budgète, et le budget est testé

L'Assistant a retombé sur le moteur déterministe pendant trois cycles pendant que le test brut
déclarait le modèle fonctionnel. La cause était que la fenêtre de contexte du profil par défaut
était plus petite que les seules instructions système. Rien ne l'interdisait, rien ne le
mesurait, et les deux mesures qui se contredisaient ne portaient pas sur la même chose.

Décision : la place disponible pour une requête se **calcule** à partir du profil actif et de la
taille réelle des instructions (`AssistantPromptBudget`), jamais d'un plafond écrit à la main ;
et un test porte sur les **vraies valeurs du produit**, pas sur des constantes recopiées, de
sorte que rétrécir un profil ou allonger un prompt fait échouer la suite.

Corollaire de méthode, à appliquer au-delà de ce cas : quand un symptôme résiste à plusieurs
cycles de corrections justes, soupçonner que la mesure qui disculpe un composant ne porte pas
sur la même chose que celle qui l'accuse.

## 2026-09-21 — le modèle parle, le moteur écrit

Le pipeline choisissait entre le modèle et le moteur déterministe : l'un ou l'autre répondait.
La recette demande l'inverse — le modèle comprend et converse, le moteur calcule et décide, le
modèle explique.

Décision : l'analyse déterministe tourne à **chaque** tour et porte **seule** les écritures
proposées. Ce que le modèle produit est du texte affiché, jamais un accusé d'exécution, y
compris quand sa phrase est reprise comme réponse. Une conséquence pratique : se tromper de mode
(conversation au lieu d'extraction) ne peut faire perdre aucune donnée, puisque le moteur a
analysé le message de toute façon.

## 2026-09-21 — une carte est une promesse

`Panel` rendait une `Card` grise et était appelé près de cent cinquante fois ; trois recettes
d'affilée ont décrit l'application comme « une succession de gros rectangles ». Une surface
annonce « ceci mérite son propre plan » ; quand tout en est une, plus rien ne l'est.

Décision : les groupes se posent sur le fond de la page, la surface est réservée à un élément
par écran (`elevated`), et l'espace sépare — ni carte, ni filet, qui laisserait un trait
orphelin en bas de chaque page et rétablirait l'empilement en creux.

## 2026-09-21 — deux listes qui doivent coïncider sont une seule liste, ou un contrôle

Les destinations étaient décrites deux fois : titres montrés à l'utilisateur d'un côté, branches
de routage de l'autre. Rien ne vérifiait l'accord, et le routage n'avait pas de branche `else` :
un identifiant inconnu ne produisait ni écran ni message. Trois occurrences de cette famille en
trois cycles, dont « Carte corporelle ouvre Parcours » et des Paramètres introuvables par la
recherche.

Décision : une liste unique dans le module déterministe, une branche `else` qui rend l'échec
visible, et un contrôle statique qui confronte la liste au routage réel. Un contrôle n'est
retenu que s'il **signale un défaut réel de l'historique du dépôt** — celui-ci en signale deux
sur l'arbre de la 0.36.

## 2026-09-21 — une valeur déduite n'est pas une valeur déclarée

Le formulaire de série demandait le RIR réel puis le RPE réel pour la même fin de série. La
relation `RPE ≈ 10 − RIR` permet de n'en demander qu'un.

Décision : l'équivalent est **affiché** et marqué comme déduit, et n'est **pas enregistré**. Le
champ reste vide au journal et le moteur applique la relation à la lecture, en préférant
toujours une valeur déclarée. Écrire une valeur déduite à la place d'une déclaration ferait
d'une donnée inconnue une mesure connue.


## 2026-09-20 — cycle 0.37

- **Un appel natif bloquant ne vit pas sur un dispatcher de coroutines.** `sendMessage` est un
  appel JNI que l'annulation coopérative ne peut pas interrompre : placé sous
  `withTimeoutOrNull` sur `Dispatchers.Default`, il rendait le délai inopérant, laissait le
  mutex pris et immobilisait un thread du pool. Le travail natif s'exécute désormais sur un
  exécuteur dédié, le budget s'applique à l'attente du résultat, et un dépassement **abandonne**
  le thread au lieu de l'attendre. Un processus isolé est fait pour être jetable ; c'est ce qui
  rend cet abandon acceptable.
- **Ne jamais fermer un moteur dont un appel natif est encore en vol.** Après abandon, la
  référence est lâchée et le processus recyclé ; appeler `close()` depuis un autre thread serait
  un plante natif.
- **Un verdict de diagnostic est calculé, jamais rédigé.** `InferenceDiagnosis.classify` est une
  fonction pure testée avec des chiffres réalistes : la règle qui décide « arrêter d'investir
  dans ce modèle » doit être reproductible, non rediscutée à partir d'une capture d'écran.
- **Un motif rendu par Android prime sur toute inférence de notre part.** L'autopsie de processus
  (`getHistoricalProcessExitReasons`) est la première source consultée ; nos propres déductions
  ne servent qu'à défaut.
- **Une mesure manquante ne doit jamais empêcher un rapport d'aboutir.** Chaque sonde rend une
  valeur neutre plutôt que de lever.
- **Toujours pas de second modèle au catalogue**, pour la raison inchangée depuis le cycle 0.35 :
  `huggingface.co` et le dépôt Maven de Google sont hors politique d'égress, donc aucune
  empreinte n'y est vérifiable. Le candidat est décrit comme non installable, avec son blocage
  exact — jamais avec une empreinte inventée.
- **Un conflit de synchronisation n'est jamais résolu automatiquement.** `SyncCore` sépare
  détection et arbitrage ; les deux versions sont conservées et l'arbitrage doit retenir l'une
  des deux. Un élément abandonné après reprises reste listé : le retirer perdrait silencieusement
  un fait que la source a bien proposé.
- **Un connecteur indisponible nomme son blocage et qui peut le lever.** « Non configuré » était
  vrai et inutile : une intégration bloquée par un tiers et une intégration qui attend un geste
  de l'utilisateur ne sont pas la même situation.
- **Le système de design est une décision unique, pas une suite de retouches.** Le thème ne
  portait qu'une palette ; typographie, formes et densité vivent désormais dans
  `DesignSystem.kt`. Corollaire assumé : aucune de ces décisions n'a pu être jugée à l'œil depuis
  cet environnement, et chacune a donc été choisie pour être vérifiable dans le code.
- **Une taxonomie se décide en engine-core, pas écran par écran.** C'est en la laissant à
  l'interface que deux destinations ont fini par se ressembler tout en faisant des choses
  différentes.
- **Un contrôle d'intégrité ne compare pas à une constante qu'il faut maintenir.** Les versions
  attendues sont lues dans `app-ui/build.gradle.kts` : une valeur recopiée passe en silence quand
  on oublie de la changer.
- **Un détecteur statique se valide contre un défaut réel de l'historique**, pas seulement sur
  des cas construits. Les trois contrôles ajoutés ce cycle l'ont été ; l'un d'eux a d'ailleurs
  laissé passer, dans sa première version, exactement le défaut qu'il visait.

## 2026-09-18 — historique Git et sauvegarde permanente

- GitHub doit être la source de vérité technique après synchronisation vérifiée. Le dépôt est privé. Les données de santé et les secrets restent hors dépôt.
- `main` contient uniquement l'état recommandé et validé selon le périmètre déclaré. Pas de branche `develop` par défaut. Une branche de lot est utile seulement pour un travail incomplet ou risqué.
- Les checkpoints 0.28.0/code37, 0.29.0/code38 et 0.29.1/code39 sont importés successivement. Ils n'avaient pas d'historique Git fourni. Les dates Git sont celles de l'import, sans fabrication d'ancien historique.
- Les sources importées conservent le code applicatif ; la signature est configurée par variables d'environnement privées. Les mots de passe littéraux sont absents de tous les commits. Les imports assainis ne sont pas présentés comme les archives compilées originales.
- Les archives originales privées ne sont jamais écrasées ni envoyées telles quelles sur GitHub. APK dans Releases ; code, Gradle, ressources, schémas, tests, outils et documentation dans Git. Annexes personnelles et diagnostics bruts hors Git.
- Commits par lots cohérents suffisamment testés ; push après chaque lot et avant interruption prolongée. Aucun force-push, amend ou rebase de l'historique partagé ; correction par nouveau commit ou `git revert` examiné.
- Tags immuables pour les bêtas importantes. Le dernier état stable est explicitement nommé dans `HANDOFF.md`, sans assimilation automatique au commit le plus récent.
- Aucun nouveau keystore pour contourner l'absence de la clé historique. La restauration du projet et les tests peuvent se faire depuis GitHub ; la fabrication d'une mise à jour signée exige en plus la clé privée conservée séparément.

Architecture préservée : Android natif Kotlin/Compose, moteur local déterministe, Room/SQLCipher local-first, Android 14 minimum. Pas de semaine fixe, de dette après repos/refus ni de données inventées.

## 2026-09-18 — programmes, Assistant et donnée canonique

- Un programme d’objectifs regroupe les objectifs canoniques existants ; il ne crée ni second moteur ni copie d’objectif. Les valeurs communes sont des défauts héritables, avec exceptions individuelles explicites.
- L’Assistant est une quatrième voie d’entrée. Après confirmation, ses mesures, douleurs et activités rejoignent le journal principal avec la provenance `ASSISTANT`. Il ne possède aucune base parallèle.
- Une activité prévue est persistée comme `PLANNED` et exclue de l’entrée du moteur jusqu’à sa réalisation explicite.
- Les observations brutes sont conservées séparément. Le rapprochement produit une activité canonique unique, enrichie champ par champ ; chaque champ retient sa source. Les contradictions significatives restent originales et placent l’événement `TO_REVIEW`, sans moyenne inventée.
- La chaîne appareil → application → relais reste descriptive. Plusieurs copies issues d’un même événement ou capteur n’augmentent ni volume, ni charge, ni niveau de confiance.
- Le parseur déterministe hors ligne reste toujours disponible. Une couche de langage éventuelle ne pourra que proposer une interprétation soumise aux mêmes contrôles et à la confirmation utilisateur.

## 2026-09-18 — règle normative d'interprétation des exemples utilisateur

Cette règle est **transversale à tout le projet** et s'applique à toutes les demandes présentes et futures.

- Tout élément introduit par « par exemple », « ex. », « comme », « notamment », « du style », « imaginons » ou formulation équivalente est une **illustration non exhaustive**, sauf si l'utilisateur précise explicitement qu'il s'agit d'une liste fermée/exhaustive.
- Ne jamais coder une fonctionnalité uniquement autour de l'exemple cité.
- Toujours identifier le **besoin générique** derrière l'exemple et l'implémenter de manière **extensible** pour toutes les valeurs pertinentes de la même catégorie.
- Un exemple sert de **cas de test**, jamais de limite fonctionnelle.
- Éviter les listes, combinaisons ou comportements codés en dur lorsqu'ils ne sont pas explicitement exigés.
- Avant de valider une implémentation issue d'un exemple utilisateur, vérifier : « si je remplace cet exemple par une autre valeur valide de la même catégorie, le système fonctionne-t-il sans modifier le code ? ». Si non, l'implémentation est trop spécialisée et doit être généralisée.

Exemples d'interprétation :
- « sélectionner plusieurs sports/compétences, par exemple tractions + grip » signifie : **sélection multiple générique** de sports, compétences, qualités physiques, zones/capacités et objectifs compatibles ; pas une combinaison spéciale `tractions + grip`.
- « autre sport, par exemple piscine, padel, escalade » signifie : système d'activités externes extensible ; pas une liste limitée à ces trois sports.
- « douleur au genou ou à l'épaule » signifie : gestion générique des zones corporelles ; pas seulement genou/épaule.
- « objectifs comme 5 km, tractions, grip » signifie : moteur multi-objectifs générique ; pas trois objectifs codés en dur.

Cette règle doit rester active dans toutes les futures conversations Work et ne doit être considérée comme supersédée que sur instruction explicite de l'utilisateur.

## 2026-09-18 — bêta 0.30 groupée

- Les onze lots Coach après 0.29 forment une seule bêta substantielle. Les corrections isolées découvertes par le gate ne créent pas de version supplémentaire.
- La reprise est pilotée par les expositions réellement enregistrées et pertinentes pour chaque objectif. Les prévisions, activités futures et autres sports sans transfert ne font jamais avancer un palier.
- La charge anatomique reste un indicateur logiciel conservateur. Une donnée commune « par côté » ne permet pas d'inventer une asymétrie ni de déclarer le côté opposé sûr.
- Les connecteurs non réellement configurés sont annoncés comme tels. Health Connect utilise l'état du framework sur l'appareil ; Samsung direct, Strava et le pack distant signé conservent leurs fallbacks existants.
- La bêta conserve l'identifiant `com.programmesport.adaptive.preview`, la signature d'essai historique et les formats persistants. Aucun changement destructif de schéma ou de données n'est introduit.

## 2026-09-18 — focus multi-objectifs et périodisation continue

- Une sélection explicite de plusieurs objectifs est stockée dans les préférences locales. `null` signifie « tous les objectifs actifs » pour préserver les anciens journaux ; l'ensemble vide signifie « entretien général uniquement ». Aucun objectif n'est supprimé ou mis en pause par le focus.
- Chaque objectif sélectionné conserve sa propre phase à l'intérieur d'une trajectoire commune. Les seuils d'échéance reprennent le cahier V1.9.1 : développement `>21 j`, spécifique `8–21 j`, allègement `4–7 j`, fraîcheur `1–3 j`, échéance le jour même, réexamen après la date.
- La phase ne fabrique aucune dose. Elle classe ou filtre seulement les prescriptions complètes déjà produites par le moteur et compatibles avec les données réelles. À 0–3 jours, seul le travail difficile servant directement l'objectif est bloqué dans ce premier lot ; les interférences anatomiques plus larges restent au lot fatigue/asymétries.
- Une échéance passée ne prouve ni réussite, ni échec, ni performance. L'objectif reste conservé jusqu'à une décision explicite.

## 2026-09-19 — architecture Assistant principal, sécurité et méga-bêta

- Le prochain grand cycle est régi par `docs/DIRECTIVE-MEGA-BETA-90.md`. La prochaine livraison vise un saut fonctionnel d'environ 55 % à ~90 % du projet et représente le volume de travail d'environ 8 à 15 grosses bêtas habituelles, sans gonflement artificiel des lots.
- L'Assistant principal est un LLM local orchestrateur. Son nom utilisateur est différé ; le code reste neutre. Il interroge des assistants/compétences spécialisés qui partagent une mémoire canonique commune.
- Le meilleur modèle local réellement adapté au projet doit être choisi par benchmark qualité/fiabilité/performance, pas par taille minimale. Le modèle doit rester interchangeable.
- Mémoire persistante locale sans limite temporelle arbitraire par défaut ; retrieval/indexation plutôt que chargement intégral dans le contexte LLM.
- Une instruction en langage naturel, un prompt, un document ou une donnée externe ne constitue jamais une autorisation de sécurité. Suppression/export de données sensibles et sorties cloud sensibles nécessitent une validation sécurisée indépendante du LLM.
- Le cloud IA est facultatif, désactivé par défaut, distinct de la synchronisation. Avant une requête cloud payante, le coût estimé doit être affiché et les plafonds de dépense respectés. Même activé, le cloud n'autorise pas implicitement l'envoi de données sensibles.
- Interface Simple / Avancée / Experte et profondeur d'analyse sont deux axes différents. Le moteur d'analyse s'adapte aux objectifs et à la qualité des données, sans créer trois moteurs.
- Priorité d'intégration données : Samsung Health direct si possible, Health Connect en complément/fallback, Strava, puis fusion canonique multi-sources. Les autorisations utilisateur réelles/partenariat ne doivent pas bloquer le développement réalisable sans elles.
- Knowledge Packs locaux : versionnés, sourcés, licenciés, signés, auditables et réversibles ; connaissance documentaire distincte des règles actives du moteur.

## Cycle méga-bêta — assistant, mémoire et connaissances (19 septembre 2026)

- La conversation utilise le journal chiffré canonique. L’index FTS4 externe référence ses révisions courantes ; aucune limite d’âge ne supprime les faits. Une recherche de 2018 reste possible, tandis qu’une valeur corrigée ne reste pas la vérité courante.
- Le modèle local produit des propositions JSON bornées. Il ne reçoit ni dépôt de données mutable, ni client réseau, ni outil d’export/suppression, ni autorisation. Les identifiants sont liés aux objets existants avant action ; les mutations passent par revue séparée. Le texte libre du modèle ne sert jamais de reçu d’écriture.
- LiteRT-LM Android 0.16.0 est épinglé et vérifié. Le premier candidat importable est Gemma 4 E4B, poids publics Apache 2.0 identifiés par révision et SHA-256. Le benchmark comparatif retient E4B pour la recette locale ; Qwen int4/int8 et Gemma E2B ne sont pas retenus sur le contrat testé. Ce choix ne prouve pas la performance Galaxy. Les poids sont privés à l’application, exclus des sauvegardes, et les logs natifs sont désactivés.
- Les connaissances documentaires sont un pack distinct du `Pack` de prescription : références, dates de revue, limites, licence et domaines. Son import ne peut pas contenir de règles actives ; intégrité SHA-256 et signature Ed25519 d’un éditeur préapprouvé sont exigées. L’import ne peut pas inscrire sa propre clé. Aucun éditeur distant n’est encore configuré. Les tests utilisent uniquement des clés éphémères sans rapport avec la signature Android historique.
- Simple/Avancé/Expert contrôlent la présentation, sans changer le moteur. Le défaut Avancé conserve l’affichage des installations existantes ; Simple garde les restrictions et permet de déplier les explications. Expert ajoute la traçabilité.
- Le brouillon de création d’un programme vérifie transactionnellement les objectifs rattachés avant écriture ; un changement concurrent ne peut pas être écrasé. Les valeurs individuelles explicites sont conservées.


## 2026-09-19 — cycle méga-bêta, mémoire portable et documentation scientifique

Les fonctions SQLite JSON1 ne sont pas une dépendance portable d’Android 14. Les parcours, fils de discussion et distances utilisent une projection reconstruisible dans la base chiffrée (schéma 18), mise à jour avec le journal dans la même transaction. Le journal reste la source canonique ; les sauvegardes reconstruisent cette projection.

La bibliothèque 1.1.0 sépare exigences du produit et synthèses scientifiques originales. La position ACSM 2026 est référencée avec sa population et ses limites ; elle ne remplace pas automatiquement les coefficients ni prescriptions existants. Les versions documentaires inférieures passent par le rollback explicite. Le canal distant signé reste non configuré, sans nouvelle clé d’éditeur créée.

## 2026-09-19 — clôture fonctionnelle du cycle Assistant/programmes

- Le programme en pause/terminé/archivé retire ses enfants de la vue d’entraînement, sans changer leur état canonique ni leur historique ; sa réactivation restaure leur participation. Une priorité choisie explicitement est une exception même si sa valeur égale l’ancienne valeur locale.
- Une création conversationnelle compose des objectifs libres et rattache uniquement des objectifs indépendants explicitement nommés. Aucun déplacement implicite d’un autre programme, aucune cible numérique inventée ; confirmation atomique avec contrôle de révision.
- Plusieurs activités compatibles exigent un arbitrage : ni l’Assistant ni le formulaire manuel ne choisissent arbitrairement la première. Aucun fait partiel n’est écrit.
- Le signal d’alerte sanitaire est déclaré dans une commande de revue indépendante ; le JSON du modèle ne peut pas le renseigner. Dates, unités et inconnus restent visibles avant confirmation.
- Les sorties réelles de modèle restent imparfaites. Les corpus bruts sont archivés et rejoués après les gardes canoniques ; une intention de pause doit aussi être demandée explicitement et non niée. Aucun taux de JSON valide ne tient lieu de validation de sécurité.
- Un gate archive son SHA effectivement extrait, les résultats de toutes les suites et les audits des dépendances runtime/outillage. La Release doit désigner le même commit que l’APK signé, avec empreinte publique et certificat historique. Les commits documentaires ultérieurs ne prétendent pas modifier ce binaire.

## 2026-09-19 — stabilisation du runtime IA local et robustesse absolue

- **Cycle de vie du moteur LiteRT-LM** : l'instanciation répétée de l'instance `Engine` à chaque tour de conversation provoquait des réallocations natives continues et des fuites mémoires conduisant à des fermetures intempestives sur smartphone. Le moteur est désormais un singleton mis en cache (`cachedEngine`) protégé par un verrou `Mutex`.
- **Réduction drastique du KV-cache** : `maxNumTokens` est réduit de 8 192 à 2 048 jetons. Cette modification divise par quatre l'allocation mémoire native du cache KV tout en couvrant amplement le contexte conversationnel borné des requêtes sportives.
- **Reçu d'intégrité persistant** : pour éviter un calcul d'empreinte SHA-256 en flux sur 3,66 Go à chaque sollicitation (générateur de latences > 30 s et de saturation I/O), un fichier de reçu cryptographique (`.receipt`) valide instantanément l'intégrité si la taille et l'horodatage du fichier de poids correspondent au SHA-256 initialement vérifié.
- **Encadrement par timeout et interception mémoire système** : chaque inférence est bornée par un `timeout` coroutine strict de 25 secondes. En cas d'alerte Android `TRIM_MEMORY_RUNNING_LOW`, le runtime libère immédiatement le moteur natif via `releaseEngine()`.
- **Fallback déterministe obligatoire** : toute anomalie (timeout, OOM, erreur native LiteRT) est capturée et bascule immédiatement sur le parseur déterministe `AssistantIntake.parse`. Aucune requête conversationnelle, même erratique, ne peut faire fermer l'application.

## 2026-09-19 — feuille de route adaptative universelle et centre de synchronisation

- **Moteur de feuille de route adaptative (`AdaptiveRoadmapEngine`)** : générique pour tout objectif (course, force, répétitions, masse, etc.) et tout programme d'objectifs composé.
- **Trajectoire explicable sans pourcentage illusoire** : évaluation qualitative transparente (`EN_AVANCE`, `CONFORME`, `MARGE_FAIBLE`, `INSUFFISANTE`, `DONNEES_INSUFFISANTES`) fondée sur la tendance réelle et la dispersion des mesures.
- **Qualités physiques et alertes de blocage** : identification explicite des qualités motrices en progression, stagnantes ou limitantes, et mise en évidence immédiate des risques anatomiques (douleurs actives, charge excessive).
- **Avancement anticipé des jalons** : si la trajectoire est constatée en avance, les jalons intermédiaires peuvent être validés ou avancés de manière anticipée.
- **Centre de synchronisation (Sync Hub)** : point d'entrée universel distinct du Cloud IA, accessible en 1 tap depuis la barre supérieure, garantissant une synchronisation manuelle transparente, locale et respectueuse de la confidentialité.

## 2026-09-19 — autorisation globale permanente de développement

Cette règle de gouvernance s’applique à tout le développement futur du projet, toutes les bêtas, tous les cycles et jusqu’à la version finale, sauf instruction contraire explicite de l’utilisateur.

Sont pré-approuvées toutes les actions techniques raisonnables, réversibles et nécessaires au développement, à la correction, à la validation, à la sécurisation et à la livraison de l’application, notamment :
- lancement de lots, sous-lots et cycles ;
- application et adaptation de plans techniques ;
- corrections de bugs et régressions ;
- refactorings réversibles ;
- optimisations performances/RAM/CPU/batterie/runtime IA ;
- refonte UX/UI ;
- ajout et modification de tests ;
- builds, lint, audits, benchmarks et relances ;
- migrations non destructives ;
- Git/GitHub : commits, push, branches de travail, GitHub Actions, Releases de travail et documentation, dans le respect des protections ci-dessous ;
- mise à jour de HANDOFF, CHANGELOG, DECISIONS, KNOWN_ISSUES et preuves ;
- dépendances nécessaires, raisonnables, vérifiées et auditées ;
- intégrations déjà prévues par le cahier des charges ;
- résolution autonome des erreurs, échecs de tests et problèmes techniques réversibles.

L’agent ne doit plus demander de validation pour approuver un plan, lancer un lot, passer au lot suivant, exécuter une correction, relancer des tests ou choisir entre plusieurs solutions techniques réversibles compatibles avec les décisions déjà validées.

Si un test échoue : diagnostiquer, corriger, relancer et continuer. Si une approche échoue : choisir une autre approche compatible et continuer. Si le plan doit évoluer : l’adapter de manière autonome tant qu’il reste conforme au cahier des charges, à HANDOFF.md, DECISIONS.md, KNOWN_ISSUES.md et aux invariants de sécurité.

GitHub reste l’unique source de vérité permanente du projet. Les avancées cohérentes et testées doivent être sauvegardées régulièrement ; HANDOFF.md doit rester exploitable par un autre agent ou une nouvelle session sans dépendre du fil de conversation.

## 2026-09-19 — isolation du moteur IA local dans un processus dédié

- Cause racine retenue pour les crashs constatés (« bonjour » avant même 12 Go, puis crash juste après une réponse complexe avec 12 Go) : le moteur natif LiteRT-LM tournait dans le processus applicatif principal. Un échec d'allocation native ou un arrêt mémoire du système (low-memory killer Android) ne sont jamais des exceptions JVM interceptables ; aucun `try/catch` Kotlin ne peut les empêcher de faire tomber tout le processus, quelle que soit la qualité de la gestion d'erreur applicative déjà en place.
- Le moteur natif (`NativeInferenceEngine`, ex-logique de `LocalAssistantRuntime`) s'exécute désormais exclusivement dans un processus Android isolé et dédié (`InferenceService`, `android:process=":inference"`), communiquant avec l'interface par `Messenger`/IPC (`RemoteInferenceClient`). Un crash natif ou un arrêt mémoire de ce processus se traduit côté interface par un simple `onServiceDisconnected`, intercepté comme n'importe quelle erreur applicative ; l'utilisateur ne perd que la réponse de l'Assistant, jamais l'application.
- Le téléchargement, l'import, la vérification d'empreinte et la suppression du modèle restent dans le processus principal (aucune manipulation native là-dedans) ; seule l'inférence proprement dite traverse la frontière IPC.
- Contrôle préalable de mémoire système (`ActivityManager.MemoryInfo`) avant de démarrer le processus d'inférence, distinct du contrôle de tas JVM existant : le risque réel est une expulsion par le système, pas un `OutOfMemoryError` Kotlin.
- Budget mémoire natif réduit (`maxNumTokens` 2048→1536, `maxOutputToken` 1024→768) : compromis assumé en faveur de la stabilité et de la soutenabilité thermique plutôt que de la sophistication, conformément à la priorité explicite de l'utilisateur (stabilité > thermique > latence > sophistication).
- Cette isolation ne prétend pas, à elle seule, garantir l'absence de surchauffe ou une latence acceptable sur un appareil réel : ce sont des mesures qui restent à faire sur Galaxy physique. Elle garantit en revanche qu'un échec du runtime local ne peut plus faire fermer l'application.

## 2026-09-19 — Assistant : fil de discussion persistant plutôt qu'échange isolé

- Le paradigme « 1 message → 1 réponse → carte archivée » est abandonné au profit d'un fil de conversation persistant façon messagerie : liste virtualisée (LazyColumn) de tous les échanges d'une conversation, scroll automatique intelligent qui ne force jamais l'utilisateur vers le bas s'il consulte l'historique, génération annulable, erreur affichée dans le fil avec renvoi immédiat, copie du texte, pagination des échanges anciens.
- Aucune migration Room n'était nécessaire : `AssistantTurn` (id, conversation, texte, réponse, confirmé) existait déjà et suffit à reconstituer un fil complet. Seule la présentation changeait.
- Renommage/archivage/suppression d'une conversation utilisent un nouveau type d'entrée de journal générique, `conversation_meta` (`ConversationMeta{title, archived}`), au lieu d'un nouveau schéma Room : conforme à la mécanique existante « kind » du journal append-only, réversible, sans migration.
- Une conversation archivée ou renommée ne modifie jamais ses échanges (`AssistantTurn`) ; la suppression tombstone chaque tour existant plus la métadonnée, jamais une réécriture destructive.
- Seul le tour de conversation produit dans la session en cours conserve son contenu structuré riche (navigation, analyse, insights, connaissances) : les tours historiques n'ont jamais persisté que leur reçu textuel. Ce n'est pas une régression introduite par cette refonte, c'est le comportement déjà existant, simplement mieux rendu.

## 2026-09-19 — allure chiffrée obligatoire sur les objectifs de course

- La feuille de route adaptative (`AdaptiveRoadmapEngine`) affiche désormais une allure cible chiffrée (`m:ss/km`) et une durée pour tout objectif de course chronométré, qu'il s'agisse d'une distance nommée du catalogue (5 km, 10 km, semi, marathon…) ou d'une distance totalement personnalisée. Une prescription de course ne doit jamais se limiter à « course facile ».
- Réutilise le résolveur existant `RunningGoals.protocol`/`customDistance` (déjà utilisé pour rattacher un objectif à son `TestProtocol`) plutôt que d'introduire une seconde logique de correspondance métrique → distance.

L’agent ne doit interrompre l’utilisateur que pour :
1. une authentification ou autorisation externe que seul l’utilisateur peut effectuer ;
2. un paiement, abonnement ou engagement financier ;
3. une suppression irréversible de données utilisateur ;
4. un export ou envoi de données sensibles hors de l’appareil ;
5. une création, exposition ou rotation de secrets/credentials nécessitant l’intervention de l’utilisateur ;
6. un changement de clé de signature Android ;
7. un force-push, une réécriture destructive de l’historique Git ou la suppression d’une Release/tag stable ;
8. une action juridique ou l’acceptation de conditions externes ;
9. un blocage réellement impossible à résoudre sans une information détenue uniquement par l’utilisateur.

Cette autorisation globale ne réduit aucune barrière de sécurité du produit : elle autorise l’autonomie de développement, pas le contournement des consentements, de l’authentification, de la confidentialité, de la provenance des données ou des protections contre les actions irréversibles.

## 2026-09-19 — écran Aujourd'hui, objectifs exploitables et périmètre du design system de ce cycle

- L'écran Aujourd'hui (`Today`) affiche désormais, pour la proposition du jour, les champs déjà calculés par `Coach.build` mais jusque-là non lus dans cette vue : priorité (couleur sémantique), intensité, durée estimée et objectifs servis. Actions rapides ajoutées : autre sport, douleur/restriction, sans matériel — ce dernier bascule réellement `Coach.build(..., withoutEquipment)`, jusqu'ici câblé uniquement dans le Coach multisport.
- Nouveau `Tokens.priorityColor` (fichier `DesignTokens.kt`) : une seule fonction de couleur sémantique de priorité, réutilisée par Aujourd'hui et le Coach multisport, plutôt qu'une couleur redécidée par écran. C'est un début de design system documenté, **pas** sa version complète : il reste à couvrir intensité, espacements et typographie de façon systématique sur le reste des écrans.
- Un bouton « Feuille de route » est ajouté directement sur chaque objectif de la liste du Coach multisport (déjà présent côté Programmes d'objectifs) : la trajectoire d'un objectif est atteignable en un geste depuis les deux écrans qui listent des objectifs.
- La navigation de l'Assistant vers un objectif (`AssistantNavigation("goal", id)`) ouvre désormais sa feuille de route (vue) au lieu du formulaire de modification : voir la trajectoire est plus utile que l'éditer immédiatement ; l'édition reste accessible depuis la liste.
- **Constat après audit du code existant** : l'affichage détaillé séries/répétitions/charge/repos/tempo/RIR pour les objectifs de force existait déjà (`Step.label()`, utilisé par `PlanDialog` pour toute séance prévisualisée, course ou force) — ce n'est pas une lacune introduite ni comblée par ce cycle, c'est un mécanisme préexistant confirmé complet. De même l'horizon des prochaines séances (Coach « Prochains entraînements » et feuille de route « Prochaines séances probables ») existait déjà.
- **Restent explicitement hors de ce cycle**, faute de pouvoir les vérifier de façon fiable sans compilation locale sur un périmètre aussi large : une refonte complète de la structure de navigation (onglets, barre supérieure) et un design system totalement documenté et appliqué systématiquement à l'ensemble des écrans. Ces deux chantiers représentent un risque de régression élevé sur une base de code de cette taille sans retour de compilation local ; ils ont été traités par des améliorations ciblées et vérifiées plutôt que par une réécriture large non vérifiable avant le prochain essai physique.

## 2026-09-19 — reprise après correction explicite : navigation et design system ne sont pas hors périmètre

- Correction reçue : le report ci-dessus d'une refonte complète de la navigation et d'une couverture systématique du design system ne constitue pas une clôture acceptable du cycle. Le principe retenu depuis lors : préférer des lots réels, bornés et vérifiés par CI plutôt qu'une réécriture totale non vérifiable, mais **continuer** activement ce chantier plutôt que le classer clos.
- Navigation : le Coach multisport (objectifs, trajectoires, priorités) n'était atteignable comme destination de premier niveau que via une tuile d'accès rapide sur Aujourd'hui, jamais depuis la barre de navigation elle-même. Ajout d'un sixième élément permanent « Objectifs » dans la `NavigationBar`, au même rang que Aujourd'hui/Progrès/Exercices/Carte/Profil, sans toucher aux index numériques `tab` existants (Coach reste, comme Assistant et Synchro, un état de recouvrement indépendant du système d'onglets — aucune régression sur la logique de retour existante). Les boutons « Synchro »/« Assistant » de la barre supérieure persistante, redondants une fois l'écran correspondant déjà ouvert, sont masqués dans ce cas précis.
- Design system : `Tokens.priorityColor`, jusque-là limité à Aujourd'hui et au Coach, est étendu à chaque endroit où une priorité d'objectif était affichée en texte simple non coloré : liste des objectifs du Coach multisport, programme d'objectifs (avec distinction visuelle héritage/exception), objectifs de course et écran Progrès. Couverture réelle mais toujours partielle : reste ouvert l'alignement de la typographie/des espacements sur le reste de l'application, et l'intensité/priorité n'apparaissent que là où le modèle de données les porte réellement (les séances prévisionnelles de la feuille de route adaptative n'ont pas ces champs).
- Densité : les trois panneaux empilés « Construire une référence », « Course à pied » et « Ce que vous avez fait » sur Aujourd'hui sont regroupés en un seul panneau « Plus d'outils » à sous-titres, sans changer un seul libellé de bouton ni une seule action (pas de régression attendue sur les parcours de test qui cliquent ces boutons).
- Audit complémentaire : la connexion de l'Assistant aux actions réelles du moteur (`AppModel.confirmAssistant` → `Repository.confirmAssistant`, écriture réelle dans le journal, pas un aperçu décoratif) et la généralisation des objectifs de force/capacité physique (HYROX, tractions lestées, trap bar, ruck, portage, force relative, etc., déjà couverts par le catalogue de contenu et le moteur depuis des cycles antérieurs) sont confirmées par lecture de code : ce ne sont pas des lacunes de ce cycle.

## 2026-09-20 — revue systématique finale, incident CI traité séparément, méga-bêta 0.33.0/code43

- **Revue systématique du produit** (hors dépendance au gate CI instable) : recherche ciblée de fonctionnalités décoratives non raccordées, d'échecs silencieux et d'incohérences de navigation. Trois défauts réels trouvés et corrigés : (1) le bouton « Synchroniser Health Connect » d'Aujourd'hui avalait toute erreur sans retour utilisateur et sans repropager `CancellationException`, corrigé pour s'aligner sur le comportement déjà correct du Centre de synchronisation ; (2) la barre de navigation inférieure ne désélectionnait l'onglet actif que pour Objectifs, laissant un onglet fantôme actif dès qu'Assistant/Tests/Programmes/Synchro/Programmes d'objectifs était ouvert ; (3) **le panneau « Relais Cloud IA facultatif » de l'Assistant affichait un bouton « Activer » et un choix de fournisseur (Gemini/OpenAI) entièrement décoratifs** — état Compose local sans aucun appel à `AssistantGateway.configureCloud`, affichant « Actif »/« Traitement distant » alors que rien ne changeait réellement. Remplacé par un état honnête, conforme à la convention déjà établie ailleurs dans le dépôt (`ConnectorStatus` : Samsung/Strava/mises à jour distantes sont explicitement `available=false` avec un message clair, jamais un faux succès).
- **Incident CI traité comme distinct, non bloquant** : onze puis douze gates consécutifs échouent sur le même motif Robolectric/Compose (`ComposeTimeoutException`), documenté en détail dans `docs/INCIDENT-CI-INSTABILITE-2026-09-19.md`. Reconfirmé une dernière fois que le motif précède ce cycle (présent dès `cad5c80`, avant toute modification de navigation/design system) et qu'aucun changement de code applicatif n'y est impliqué sur aucun des runs observés. Décision : ne pas modifier davantage les tests ou le code au hasard pour obtenir du vert artificiellement. Validation alternative apportée en complément (pas en remplacement) du gate principal : `benchmark-assistant-contract.yml`, qui exécute le vrai moteur LiteRT-LM avec le modèle de production sur 20 scénarios de contrat réalistes (création/pause de programme, mesure, navigation, ambiguïté, douleur, injection de prompt malveillante, refus d'export non sécurisé, non-invention d'effort) — entièrement indépendant de Robolectric puisqu'il ne l'utilise pas. Aucune suppression ni réduction de la couverture Robolectric existante.
- **Nouvelle version 0.33.0/code43** : `versionCode` 42→43, `versionName` 0.32.0→0.33.0, pour garantir une empreinte SHA-256 distincte de la bêta 0.32.0/code42 déjà publiée. `build-preview.yml` et `tools/package_delivery.py` mis à jour en conséquence (mêmes vérifications strictes, nouvelles valeurs attendues). Même certificat de signature Preview (`SPORT_PREVIEW_KEYSTORE_BASE64`), même `applicationId`.
- **Absence de migration destructive** : la table Room `journal` (schéma version 18, inchangé depuis le début de ce cycle) stocke tous les types d'événements de façon générique ; aucune nouvelle entité, colonne ou migration n'a été nécessaire pour ce cycle (y compris pour le type `conversation_meta`, déjà ajouté lors d'un cycle antérieur sans migration de schéma). L'installation de 0.33.0 par-dessus 0.32.0 ne doit provoquer aucune perte de données.

## 2026-09-20 — cycle de stabilisation 0.34 : six défauts structurels, pas dix correctifs

- **Méthode imposée avant toute modification** : les dix points du retour Galaxy ont d'abord été
  ramenés à six défauts structurels avec cause racine vérifiée dans le code
  (`docs/DIAGNOSTIC-RECETTE-0.33.md`). Les points 5 et 6 se sont révélés être **un seul** chaînon
  manquant ; les points 3, 7, 8 et 10 tenaient tous à des **primitives partagées**. Corriger écran
  par écran aurait reproduit les mêmes défauts au prochain ajout.
- **Banc de vérification local** (`tools/local-jvm-harness/`) : Maven Central étant accessible
  même si `dl.google.com` et `downloads.gradle.org` sont bloqués, les trois modules Kotlin purs se
  compilent et se testent hors Gradle en ~12 s avec `kotlin-compiler-embeddable`. Cela change la
  méthode de travail : la couche moteur se vérifie avant commit au lieu de coûter un run CI par
  hypothèse. **`app-ui` reste hors de portée** (SDK Android requis) : le gate demeure la seule
  validation de Compose/Robolectric et ne doit pas être présenté autrement.
- **Politique mémoire d'inférence** : un garde dimensionné sur la taille du fichier de poids est
  une erreur de catégorie, LiteRT-LM mappant ces pages au lieu de les allouer. La décision est
  extraite en fonction pure (`InferenceMemoryPolicy`) pour être testée avec des valeurs réelles,
  et calibrée sur le working set anonyme et `MemoryInfo.threshold`. Principe retenu : **puisque
  l'isolation du processus `:inference` contient déjà un échec, un garde paranoïaque n'achète
  aucune sécurité supplémentaire — il garantit seulement que le modèle ne sert jamais.**
- **Un repli n'efface jamais sa cause** : toute indisponibilité du modèle local passe par une
  exception typée portant une raison, propagée à travers l'IPC, persistée avec l'échange et
  affichée. Un message générique d'indisponibilité est désormais considéré comme un défaut.
- **Réponse et reçu sont deux choses distinctes**, séparées jusqu'au stockage. Le fil montre ce que
  l'assistant dit ; le compte rendu technique est secondaire et replié. Un reçu ne tient jamais
  lieu de réponse, y compris après confirmation et après réouverture d'une conversation.
- **Objectif de course canonique** : une distance devient une métrique en **un seul endroit**
  (`RunningGoals.timedGoal`), métrique du catalogue quand elle existe, personnalisée sinon.
  Conformément à la règle normative d'extensibilité, la détection est générique — par exclusion
  des autres sports plutôt que par liste de formulations — et « 23 km en 1 h 45 » est un cas de
  test, jamais une limite fonctionnelle. Aucun chrono n'est inventé ; une allure plus rapide que
  tout record du monde est signalée pour vérification, jamais corrigée ni rejetée silencieusement.
- **Aucun bouton essentiel désactivé sans raison affichée à côté de lui** : règle transverse,
  portée par une primitive partagée plutôt que par chaque écran.
- **Navigation mobile** : cinq destinations maximum dans la barre inférieure. Ce qui n'y tient pas
  va derrière un « Plus » explicite, jamais comprimé jusqu'à tronquer les libellés. Les indices
  numériques d'onglets sont restés inchangés pour que la refonte ne déplace aucune logique.
- **Incident CI clos** : cause racine `performClick()` sans `performScrollTo()`. Leçon retenue et
  applicable au-delà de ce cas : le dump de sémantique disait la vérité dès le premier jour
  (« écran de départ intact, tuile visible, aucune erreur ») ; il a été interprété comme un défaut
  du framework alors qu'il décrivait un clic qui n'atteignait pas sa cible. Les trois hypothèses
  d'infrastructure successives cherchaient une cause à un endroit que la preuve disponible
  n'accusait pas. **Ne pas retenir une cause qui n'explique pas la totalité du symptôme observé.**
- **Aucune migration destructive** : les nouveaux champs d'`AssistantTurn` (`receipt`,
  `engineReport`) ont des valeurs par défaut, donc les échanges déjà stockés se décodent sans
  changement de schéma Room (version 18 inchangée), selon la mécanique `kind` déjà en place.

## 2026-09-20 — publication automatique en prerelease GitHub pour toute bêta de recette utilisateur

- **Règle durable** : `build-preview.yml` distingue désormais explicitement deux usages par un input booléen `publish_release` (défaut `false`) :
  - `false` (builds internes/checkpoints) : comportement inchangé, seul l'Artifact de run (rétention 30 jours) est produit.
  - `true` (bêta explicitement destinée à la recette utilisateur) : une fois le build signé et **tous** les contrôles d'intégrité déjà en place réussis (empreinte de certificat, `applicationId`, versionCode/versionName, absence de contenu sensible dans l'archive, audit sécurité statique), une prerelease GitHub (`--prerelease`, tag `v<versionName>-beta`) est publiée automatiquement dans la même exécution.
- **Aucun second APK reconstruit pour la Release** : l'étape de publication réutilise exactement les fichiers déjà produits et vérifiés dans `build/beta/` (mêmes 3 noms d'APK, `SHA256SUMS.txt`, `apk-security.json`, `source-sha.txt`) — elle ne relance ni Gradle ni la signature.
- **Contenu de la Release** : APK signé vérifié, `SHA256SUMS.txt`, provenance exacte (commit source construit — vérifié par `git rev-parse HEAD` dans le job, pas seulement par le `head_sha` du déclenchement —, lien vers le run CI, empreinte du certificat, `applicationId`, version), et un changelog extrait automatiquement de la première section de `CHANGELOG.md` (pas de saisie manuelle répétée à chaque cycle).
- **Idempotence** : rejouer le workflow avec `publish_release=true` sur le même cycle remplace proprement la Release et son tag existants plutôt que d'échouer.
- **Permissions** : `contents: write` (au lieu de `read`), strictement nécessaire pour que le `GITHUB_TOKEN` du job crée la Release via `gh` CLI ; aucune élévation de portée au-delà de ce besoin.
- **Application immédiate à la 0.33.0/code43** : plutôt que de republier l'archive du run précédent ([35497052785](https://github.com/paulhug/programme-sport/actions/runs/35497052785), déjà entièrement vérifiée mais dont le fichier n'est pas récupérable depuis cet environnement de développement sandboxé — Azure Blob Storage hors politique d'égress), le workflow a été redéclenché une fois avec `publish_release=true` sur le même commit source : un seul build, immédiatement suivi de la publication de ce même binaire fraîchement vérifié, conformément à la contrainte « pas de second APK pour la Release ». Résultat exact (tag, empreinte SHA-256 de ce run) consigné dans `HANDOFF.md`.

## 2026-09-20 — cycle 0.35 : IA locale optionnelle plutôt que maintenue coûte que coûte

- **Le moteur déterministe est la source de vérité, l'IA locale une capacité optionnelle.** Après
  deux cycles où Gemma n'a produit aucune réponse exploitable sur Galaxy (`ENGINE_PROCESS_LOST`,
  `TIMEOUT`), la question posée n'était plus « comment le faire marcher » mais « ce modèle
  apporte-t-il assez, pour son coût, par rapport au moteur déterministe ». Réponse retenue :
  `Settings.localAssistantEnabled` fait de l'IA locale un choix de premier ordre côté utilisateur.
  Aucune régression de fonctionnalité n'en résulte, précisément parce que le chaînon manquant
  (suivi conversationnel) a été comblé côté déterministe dans le même lot — voir plus bas.
- **Ne pas fabriquer une seconde entrée de catalogue de modèle sans provenance vérifiée.** L'ajout
  d'un modèle plus léger a été envisagé (demande explicite), mais `LocalModelCatalogue` épingle un
  triplet dépôt/révision/SHA-256 que ce cycle ne peut pas vérifier : `huggingface.co` est hors de la
  politique d'égress de cet environnement de développement. Publier un second descriptif non vérifié
  violerait la règle déjà en place pour les dépendances et modèles (voir gouvernance permanente,
  plus bas). L'architecture reste prête (`candidates` est une liste) ; l'entrée elle-même attend un
  accès permettant de vérifier son empreinte.
- **Suivi conversationnel résolu depuis l'état, pas depuis le texte.** `FollowUpQueries` répond à
  « combien de temps pour atteindre cet objectif ? » en cherchant l'objectif de course actif le plus
  récemment modifié dans `state.goals`, jamais en relisant les tours précédents. Plus robuste (une
  conversation rouverte des jours plus tard résout toujours correctement), et cohérent avec le reste
  du moteur qui traite le journal, pas la prose, comme source de vérité.
- **Une réponse arithmétique, jamais une prévision d'entraînement.** La question du retour de
  recette peut se lire comme « combien de temps cette distance prendrait à cette allure » (calculable
  exactement) ou « combien de temps d'entraînement pour progresser jusqu'à l'allure cible »
  (une prévision, qui inventerait une probabilité de réussite — interdit par les invariants du
  produit). Seule la première lecture est implémentée ; la feuille de route reste le bon endroit pour
  la seconde, avec ses propres garde-fous déjà en place.
- **Contradiction de confirmation : ne remplacer que la clause devenue fausse.** `completeAssistantReply`
  préservait déjà la réponse en langage naturel pour éviter de la remplacer par un reçu à la
  réouverture d'une conversation (défaut D, 0.33). Mais quand cette réponse se terminait par « rien
  n'est enregistré tant que vous n'avez pas confirmé », la préserver intégralement après confirmation
  la rendait fausse. `AssistantReplyComposer.confirmed()` isole cette seule clause finale et la
  remplace ; le reste de la phrase — ce qui a été compris — n'est jamais touché.
- **Espace Paramètres construit comme un hub, pas une réécriture.** `SettingsScreen` réutilise les
  dialogues et callbacks déjà existants (`SettingsForm`, `modal="backup-password"`, etc.) plutôt que
  de dupliquer leur logique : il ajoute un point d'entrée cohérent, il ne remplace rien qui
  fonctionnait déjà. `ProfileScreen` reste inchangé par choix : dupliquer un raccourci vers les
  mêmes préférences est un moindre risque que retirer des chemins existants pendant un lot déjà
  large, et la consigne du cycle est explicite — simplifier l'accès, ne rien supprimer.
- **Suppression de programme : même primitive que la suppression d'objectif, pas un nouveau
  mécanisme.** `Repository.delete(kind, id)` est déjà générique et déjà utilisé pour `"goal"`,
  `"activity"`, `"route"` ; l'étendre à `"goal_program"` et `"pain"` ne demande aucun nouveau code de
  stockage. Un objectif dont le programme est supprimé redevient un objectif indépendant
  (`GoalPrograms.trainingGoals` traite déjà un `programId` orphelin ainsi) : vérifié par test, pas
  seulement supposé.
- **Primitives partagées plutôt qu'écrans retouchés un par un**, pour la même raison que la refonte
  de navigation 0.34.0 : `Tokens.Spacing` change `Panel`/`Page`, utilisées par la quasi-totalité des
  écrans, en un seul endroit. Une réécriture visuelle plus profonde (typographie, densité par écran,
  divulgation progressive fine) reste hors de portée d'un cycle sans accès à un rendu réel pour
  vérifier le résultat — honnêtement consigné comme tel plutôt que revendiqué sans preuve.

## 2026-09-20 — cycle 0.36 : mesurer Gemma directement plutôt que continuer à le deviner

Retour de recette Galaxy sur la 0.35 : les deux points ouverts par le cycle précédent
(valeur réelle de l'IA locale, niveau d'UX) restaient bloquants — « comment tu vas ? » et une
question de douleur produisaient toujours `Repli déterministe · délai dépassé` sur l'appareil.

- **Isoler la question « le modèle marche-t-il ? » de la question « notre pipeline marche-t-il ? »
  ».** Un smoke test (`NativeInferenceEngine.rawInfer`, `RawInferenceMetrics`/`RawInferenceReport`
  en engine-core) envoie l'invite directement au moteur natif — sans `AssistantIntake`, sans
  `FollowUpQueries`, sans écriture de journal, sans les refus mémoire/thermique de
  `interpret()` — avec un budget de 90 s (contre 28 s en production) pour distinguer un modèle
  lent d'un modèle réellement bloqué. Sans ce test, un échec reste ambigu entre « Gemma est
  inadapté » et « notre service/lifecycle/timeout l'empêche de répondre » ; avec lui, la
  prochaine recette peut trancher entre les deux au lieu de continuer à deviner.
- **Un rapport de mesures, jamais une décision produit.** Le smoke test ne décide rien lui-même
  (ne recommande pas d'abandonner ou de garder Gemma) : il rapporte des faits — durée de
  chargement, durée de génération, motif exact de terminaison, réponse brute, RAM système et PSS
  du processus avant/après/pic — pour que la décision A/B demandée par la recette (« corriger le
  pipeline » vs « arrêter de maintenir Gemma coûte que coûte ») se prenne sur un résultat de test
  réel sur Galaxy, pas sur une nouvelle hypothèse non vérifiée depuis cet environnement de
  développement (toujours sans accès à un appareil).
- **Réflexion, jamais un appel direct, pour le benchmark natif optionnel de litertlm-android.**
  La bibliothèque expose apparemment un accesseur `getBenchmarkInfo()` (temps d'initialisation,
  temps jusqu'au premier jeton, jetons/s) derrière un indicateur natif `enable_benchmark` non
  exposé par `EngineConfig` en Kotlin — constaté par recherche documentaire, jamais vérifié par
  compilation locale (aucun SDK Android dans cet environnement). Coder en dur contre une
  signature non vérifiée aurait risqué de casser le build signé, comme le bug d'import manquant
  du cycle 0.35. La réflexion isole ce best-effort : s'il existe, il enrichit le rapport ; sinon,
  le smoke test se rabat silencieusement sur ses propres mesures horloge murale et son estimation
  de jetons (≈4 caractères/jeton, explicitement labellisée comme approximation, jamais présentée
  comme une mesure exacte).
- **Timeout du smoke test : protège l'appelant, ne prétend pas interrompre l'appel natif bloquant.**
  `NativeInferenceEngine.interpret()` n'a jamais eu de mécanisme pour préempter un appel natif
  bloquant en cours ; seul l'appelant (côté UI, via IPC) cesse d'attendre après son propre délai.
  `rawInfer()` hérite délibérément de la même limite plutôt que d'en prétendre une plus forte : le
  budget de 90 s protège l'écran (délai raisonnable avant d'afficher un échec), pas le processus
  `:inference` lui-même. Documenté explicitement dans le code pour qu'un futur cycle ne présente
  pas ce budget comme une garantie qu'il n'est pas.
- **IA locale diagnostiquée sans redevenir la voie par défaut de découverte.** Le smoke test est
  volontairement dans Paramètres → Assistant et IA, jamais dans le fil de discussion normal : il
  sert à mesurer, pas à converser, et ne doit pas redevenir une nouvelle façon d'exposer un badge
  technique à un utilisateur qui n'a rien demandé.
- **`assistantDiagnosticsVisible` : le défaut change, le mécanisme non.** Affiché par défaut depuis
  le cycle 0.35, le badge moteur a été signalé une deuxième fois comme faisant toujours partie de
  l'expérience normale plutôt que d'être un diagnostic bêta secondaire. Le réglage lui-même
  (bascule dans Paramètres, repli dans « Détail ») fonctionnait déjà comme prévu ; seul son défaut
  était mal choisi. Corrigé sans toucher au mécanisme : un utilisateur qui veut voir le badge le
  réactive en un tap, mais ne le voit plus sans l'avoir demandé.
- **Densité des actions repliée par primitive partagée, pas par écran.** Les six actions par carte
  objectif (feuille de route, historique, analyser, modifier, pause/réactiver, supprimer) sont
  repliées derrière un bouton « Autres actions : nom » par carte — même geste que le bouton
  « Détail » déjà en place dans l'Assistant (0.33) et « Pourquoi cette séance ? » déjà en place
  dans le Coach : la divulgation progressive de ce cycle réutilise un motif déjà validé plutôt que
  d'en inventer un nouveau. Rien n'est supprimé ; les quatre parcours Robolectric qui cliquaient
  ces actions directement ont été mis à jour pour d'abord déplier la carte.
- **La feuille « Plus » se hiérarchise par regroupement, pas par suppression.** Neuf destinations à
  poids visuel identique (point 2 de la recette 0.36) deviennent Paramètres isolé au-dessus d'un
  séparateur, puis trois groupes étiquetés (Entraînement, Corps et suivi, Système). Mêmes
  `testTag`, même nombre de destinations, un tap de plus nulle part.
- **Limite honnête inchangée depuis le cycle 0.35** : cet environnement de développement ne peut
  toujours ni rendre ni photographier l'application. Les changements de ce cycle sont donc choisis
  pour être vérifiables dans le code (regroupement, repli, changement de défaut) plutôt que pour
  une refonte visuelle (typographie à plusieurs échelles, système de couleurs, animations) qui ne
  pourrait pas être vérifiée avant publication — la demande explicite d'un système de design
  cohérent avant tout reste donc un chantier ouvert, pas traité par ce cycle, et consigné comme
  tel dans `HANDOFF.md` plutôt que revendiqué à tort.

## 2026-09-21 — un workflow ne prend plus de référence par défaut

**Constat.** `validate-cycle.yml` et `build-preview.yml` portaient `default: cycle/mega-beta-90`
sur leur entrée `source_ref`. `required: true` n'empêche rien lorsqu'une valeur par défaut existe :
un dispatch qui omet l'entrée valide cette branche. Elle n'avait pas bougé depuis le 19 septembre
et portait encore `versionName = "0.32.0"`.

**Décision.** Aucune valeur par défaut sur une entrée qui désigne un arbre. Un dispatch incomplet
doit échouer, pas choisir à notre place. `tools/check_workflow_refs.py` fixe la règle pour les
workflows à venir.

**Corollaire.** Ce qu'un run a réellement extrait doit être lisible là où on lit son résultat —
dans le log et le résumé du run — et non déposé dans un artifact que personne n'ouvre. C'est la
seule raison pour laquelle deux cycles ont pu conclure à une « divergence Debug/Preview »
inexistante : l'information qui l'aurait démentie existait déjà, dans
`build/reports/validation/source-sha.txt`, et n'a jamais été regardée.

**Ce que cela ne change pas.** Un gate et un build signé restent deux exécutions distinctes, et
c'est le build signé qui produit l'APK livré : la règle « ne jamais publier une prerelease sur la
seule foi d'un gate vert » demeure, avec une justification différente.

## 2026-09-21 — le vocabulaire des zones corporelles appartient au moteur déterministe

**Constat.** L'appel d'outil `report_pain` écrivait dans le journal la zone telle que le modèle
l'avait orthographiée. La silhouette, la table des zones adjacentes et les libellés sont tous
indexés sur les clés de `BodyLocation` : une douleur enregistrée sous « épaule » plutôt que
`epaule` existait, mais ne se retrouvait jamais.

**Décision.** Une seule fonction, `PainPhrases.zoneOf`, ramène une zone écrite librement à sa clé
canonique, et le parseur déterministe comme l'appel d'outil du modèle y passent. Une zone non
reconnue ne produit aucune intention : elle produit un avertissement affiché avant confirmation.
Le modèle ne peut donc pas introduire une zone dans le journal en l'écrivant autrement — même
règle que partout ailleurs dans ce projet : aucune donnée inconnue transformée en mesure connue.

## 2026-09-21 — un routage par chaîne doit échouer ou être vérifié, jamais se taire

**Constat.** `MainActivity` ouvre ses écrans superposés par une chaîne : `modal = "pain"` d'un
côté, `when (modal) { "pain" -> … }` de l'autre. Ce `when` est une instruction, donc Kotlin
n'exige aucune exhaustivité. Le Centre de synchronisation posait `modal = "health-connect"` et
`modal = "file-import"` ; aucune des deux valeurs n'était traitée. Ses deux seules actions
refermaient l'écran courant sans en ouvrir aucun, pendant tout le cycle 0.37, sans erreur de
compilation, sans test rouge, sans message à l'écran.

C'est la troisième occurrence de la même famille en trois cycles : « running-program » ouvrait
autre chose que ce qu'il annonçait, « settings » était routé sans être déclaré, et maintenant
deux valeurs routées vers rien. La constante n'est pas l'inattention : c'est qu'un identifiant
textuel non traité est, en Kotlin, un silence parfaitement légal.

**Décision.** Tout routage par chaîne de ce projet est soit exhaustif par construction, soit
couvert par un contrôle statique qui compare les valeurs émises aux valeurs traitées.
`tools/check_destinations.py` le fait pour les destinations, `tools/check_modal_routes.py` pour
les écrans superposés. Chacun est validé sur le défaut réel qu'il aurait attrapé, reproduit tel
quel dans ses tests — un contrôle écrit sur un cas imaginaire ne prouve pas qu'il attrape le cas
réel.

**Corollaire.** Un `when` de routage sans branche `else` est traité comme un défaut en soi, même
quand toutes les valeurs connues sont couvertes : l'absence d'`else` transforme la prochaine
valeur oubliée en silence plutôt qu'en message.

## 2026-09-21 — un écran n'affirme que ce qui a été mesuré, et s'en souvient

**Constat.** Le Centre de synchronisation affichait « Synchronisation terminée avec succès » dès
la pression du bouton, quel que soit le résultat : autorisation manquante, Health Connect absent
de l'appareil, lecture sans le moindre élément nouveau. La date venait d'une variable locale à
l'écran, donc disparaissait à sa fermeture — rouvrir le centre affichait « Prêt à synchroniser »
une minute après.

Les deux défauts n'en font qu'un. Affirmer un succès non mesuré et oublier ce qui a été mesuré
sont les deux faces du même choix : l'état affiché n'était pas dérivé de ce qui s'était produit.

**Décision.** Ce qu'une tentative a produit est calculé par une fonction pure, à partir des seuls
faits observés (`SyncRuns.outcomeOf`), et consigné dans le journal local (`kind = "sync_run"`),
qui est déjà la mémoire durable de l'application. Une simple vérification ne peut
structurellement pas produire « terminée » : elle regarde, elle n'importe rien. « Terminée » est
réservé au chemin qui fait réellement entrer des éléments au journal, après relecture.

**Ce que cela généralise.** La règle de provenance du projet — aucune donnée inconnue
transformée en mesure connue — ne s'applique pas qu'aux mesures de santé. Une phrase d'interface
qui affirme un résultat est une donnée comme une autre, et doit avoir une provenance.

**Corollaire.** Un compte rendu de synchronisation est un état d'intégration, pas une donnée
personnelle : il rejoint les `kind`s préservés par l'effacement par catégorie, sans quoi effacer
ses parcours ferait réapparaître « jamais synchronisé » sur une source à jour.

## 2026-09-21 — un test qui modifie un réglage d'appareil le remet comme il l'a trouvé

**Constat.** `AppLockJourneyTest` active le verrouillage de l'application — c'est son sujet — et
laissait la préférence `device-lock` active en partant. Cette préférence survit d'une classe de
test à l'autre dans une même JVM, et `AppLockController` est délibérément défensif : au moindre
doute il verrouille. Tout ce qui tournait ensuite dans le même lot démarrait donc sur l'écran
« Programme Sport verrouillé » et attendait quinze secondes une barre de navigation qui
n'existait pas.

Le symptôme avait l'air aléatoire, et c'est ce qui l'a rendu coûteux : `forkEvery = 40` fait
repartir une JVM neuve toutes les quarante classes, donc seules les classes du même lot étaient
touchées — et lesquelles dépendait du **nombre** de classes, c'est-à-dire de ce qu'on venait
d'ajouter. Les suites qui « échouaient au hasard » tombaient en réalité du mauvais côté d'une
frontière déplacée à chaque commit. Six tours de CI pour la nommer.

**Décision.** Un test qui modifie un réglage d'appareil — préférence partagée, verrou, mode,
autorisation simulée — le remet comme il l'a trouvé, dans un `@After`, et de préférence aussi
dans un `@Before`. La règle vaut pour tout état qui n'est pas porté par le journal local, lequel
est déjà réinitialisé par `repo.reset()` au début de chaque parcours.

**Corollaire, qui a autant compté.** Une attente de test qui échoue doit dire **ce qu'il y avait
à l'écran**. `ComposeTimeoutException` seul ne dit rien, et treize échecs identiques à la lecture
ne se distinguent pas. `JourneySupport.awaitOrDump` joint les textes et les repères de test de
toutes les fenêtres, dialogues et feuilles modales compris — sans quoi l'outil échoue lui-même
dès qu'un dialogue est ouvert, et masque ce qu'il devait diagnostiquer.
