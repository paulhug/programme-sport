> **ARCHIVE — SUPERSEDED comme guide de développement actuel.** Les preuves datées et contrats utiles restent consultables ; appliquer les lois et BOUNDARIES 2027 du dépôt courant. Cette archive ne réactive aucun gel ni aucune ancienne UI.
>
> Copie intégrale de `docs/RECETTE-V2-GALAXY.md` au HEAD `8fd0a2d8917cb37748faee36876e7b2930fd52b4`, blob `1270b09bc78514ae5664a4bd9acef066eefde7b5`. Le corps original commence après le séparateur ; il est conservé sans modification. Les liens relatifs historiques se résolvent dans [le document du snapshot source](https://github.com/paulhug/programme-sport/blob/8fd0a2d8917cb37748faee36876e7b2930fd52b4/docs/RECETTE-V2-GALAXY.md), pas depuis ce dossier d’archive.

---

# Recette unique V2 — Galaxy

Cette recette couvre les **23 missions** de [REFONTE-RADICALE-V2](REFONTE-RADICALE-V2.md#52-missions-finales-de-recette)
et conserve les contrôles [Run51](samsung-health/RECETTE-RUN51.md) et
[Run52](samsung-health/RECETTE-RUN52.md). Elle décrit un essai à faire ; aucun résultat physique,
GPU, accès Samsung privé ou état des chemins n'est présumé. L'identité de l'unique APK signé
et ses preuves doivent être renseignées dans HANDOFF après le gate complet, avant livraison.
Candidate **0.46.0 / code 56**, construite et contrôlée par **Run57 / 37698230808** sur
`a5616c75f26888676e8d61477f66e70edfdee46c` : **2 015 tests réussis**, APK signé avec le
certificat Preview historique, 23 audits de sécurité et contenu V2 vérifiés en CI.
L’artefact privé existant a été récupéré le 8 octobre ; ZIP/APK, signature v3, certificat,
identité du manifeste compilé et contenu Samsung/V2/MapLibre arm64 vérifiés localement.
L’APK exact est prêt à la remise, sans nouveau build. Aucun essai physique n’est acquis.
Preuve : [run57-local-delivery.json](evidence/v2/run57-local-delivery.json).
Identité, empreintes et action de reprise : [GATE-V2-RUN53](GATE-V2-RUN53.md).

## Préparer la recette

Installer en **mise à jour** de la Preview existante, sans désinstallation ni effacement.
Garder archives, corrections, objectifs, séances et zones déjà enregistrées. Relever version,
code, SHA source, modèle Galaxy, version Android et moteur Assistant utilisé. Employer les
données réellement présentes ; une métrique absente est un résultat utile, pas une invitation
à créer de fausses mesures. Une restauration destructive reste réservée à une installation
de test distincte.

## 1. Ouvrir la journée, puis traverser l'application — missions 1, 19, 22

- Dès l'ouverture, juger l'impression de nouvelle génération, puis lire ce qui compte et la
  prochaine action. Ouvrir un signal Santé présent et revenir ; une durée absente, une activité
  à relire ou un score non fourni ne doivent pas devenir des valeurs rassurantes.
- Déplier la semaine, toucher un jour et lire les résultats exacts. Vérifier le lien avec le
  journal, les dates connues et les heures explicitement inconnues.
- Entraînement → prochaine séance → **Pourquoi cette séance ?** : retrouver les raisons du
  moteur et les quatre suivantes lorsqu'elles existent. Consulter une prescription : charge
  ou poids du corps, séries/répétitions, tempo, repos, RPE/RIR et allures numériques pertinentes.
  Consulter ne démarre pas une séance.
- Parcourir Programmes, objectifs, calendrier, matériel, profil, paramètres, recherche, filtres,
  dialogues et formulaires. Modifier un brouillon puis revenir : conserver/abandonner selon
  le choix annoncé. Une annulation ou un échec ne doit pas enregistrer ni fermer comme un succès.
  Les suppressions doivent conserver leurs confirmations et expliquer leur portée.

## 2. Explorer une mesure et trois mois de sommeil — missions 2 à 7

- Santé → **Fréquence cardiaque**, si reçue : passer Heures → Jour → Semaine → Mois, puis une
  période ancienne. Toucher/glisser le graphe ; lire valeur exacte, date/heure source, unité,
  dernière mesure, min/max et moyenne. Toucher un extrême d'une longue période : retrouver sa
  mesure originale, même après avoir utilisé une fenêtre de 15 minutes.
- Inspecter le contexte : une activité ou nuit réellement associée doit être ouvrable ; une
  simple valeur basse ne doit jamais se transformer en repos. Filtrer un contexte disponible,
  changer de période et vérifier qu'un contexte devenu absent ne laisse pas une page vide bloquée.
- Lire la comparaison précédente et la plage habituelle uniquement lorsque les observations
  comparables permettent leur calcul. Une moyenne par jour n'est pas une mesure originale ;
  une moyenne globale utilise les nombres réels d'échantillons. Les lacunes restent visibles.
- Ouvrir **Toutes les données**, puis **Sources et diagnostic** depuis le point ou la fiche.
  Comparer un détail choisi avec Samsung/Health Connect sur l'appareil, sans confondre import
  et mesure. Ouvrir ensuite, selon présence, SpO₂, VFC, énergie, températures, poids/graisse/
  muscle/eau, pas, cadence, puissance et vitesse : chaque résumé mène au détail ou à une
  absence/limite explicite ; les unités et sources restent séparées.
- Sommeil → **3 mois** : observer les nuits reçues, tendance et période précédente ; ouvrir
  un jour, les phases et une source lorsqu'elles existent. **Durée de sommeil fournie** et
  **Fenêtre de sommeil · calcul** restent distinctes : la seconde inclut les réveils entre
  début et fin de session et ne prouve pas une durée réelle. Aucun score ni phase ne doit être créé.

## 3. Vérifier Samsung et retrouver l'histoire — missions 8, 12 à 14

- Sans relancer d'import, retrouver une activité ancienne connue, par exemple « vélo mars
  2024 » en adaptant l'année disponible. Ouvrir son événement et sa source : réalisation,
  année, révision/import et contradictions éventuelles doivent rester compréhensibles.
- Santé → **État de mes données** : choisir Samsung direct puis Health Connect, changer de
  mois et de catégorie. Lire dernière tentative/lecture, fenêtre demandée, période reçue,
  quantités, erreurs et état partiel ou non vérifiable. Une lecture terminée n'est pas une
  preuve de « 100 % synchronisé ».
- Toucher un jour du calendrier, comparer un mois connu à Samsung et repérer les jours sans
  enregistrement reçu. Une session traversant minuit ne doit pas inventer des observations
  pour tous les jours de son enveloppe.
- Dans Health Connect, distinguer Samsung, une autre application réellement présente et
  producteur non fourni. Un classement encore incomplet doit rester distinct de provenance
  absente ; il ne doit pas être attribué à Samsung. Ouvrir le diagnostic seulement pour les
  identités et détails techniques.
- Si un nouvel import est souhaité, lire ses capacités/fenêtres puis confirmer volontairement
  sa conservation. Retour arrière, refus d'autorisation, erreur et reprise ne doivent pas
  faire disparaître l'archive antérieure. Ouvrir Santé seul ne lance pas d'import.

## 4. Comprendre la progression — missions 9 à 11

- Progrès → Endurance → comparaison : retrouver récente et meilleure historique ; distance,
  contexte et charge portée doivent être compatibles. Les activités futures, inachevées ou
  à relire ne constituent pas une performance acquise.
- Ouvrir **Forme et capacités**, puis Corps, Cardio, Force, Endurance, Souplesse et Tests.
  Chaque axe mène à ses faits datés/historiques. Aucun indice global ni score de souplesse
  n'est fourni lorsqu'il n'est pas vérifiable ; une pratique de mobilité n'est pas un test d'amplitude.
- Force et technique → exercice pratiqué : consulter dernier/précédent, records, charge,
  répétitions, marge, volume et séances liées. Les matériels, conventions de charge, côtés,
  techniques et sources incompatibles restent distincts. Une correction volontaire doit se
  retrouver dans l'historique sans doublon ; la source conservée reste joignable.

## 5. Préparer un vrai parcours, avec carte et profil — missions 15 à 18

- Première entrée Outdoor sans activation : aucun dialogue de localisation. Activer **Ma
  position**, essayer Refuser, approximative puis précise dans les réglages ; le marqueur,
  l'incertitude et les états doivent correspondre à Android. Éteindre la localisation système,
  vérifier l'indisponibilité, réactiver ; aucun point ancien présenté comme live.
- Suivre un parcours enregistré : distance au tracé, progression et prochaine étape uniquement
  lorsque fiables. Sur boucle/aller-retour/intersection ambiguë ou précision dégradée, lire
  l'indisponibilité. Le profil suit un vrai échantillon source, sans altitude GPS inventée.
- Glisser la carte pendant le suivi : caméra libre, marqueur toujours actualisé. **Recentrer
  sur moi** agit une fois ; **Suivre ma position** réactive le suivi. Vérifier les retours
  visuels/haptiques, l'arrêt manuel, la sortie Outdoor, écran éteint et passage en arrière-plan.
  Au retour après processus détruit, aucun suivi restauré sans activation.
- Sans accord réseau live, fonds IGN/OSM suspendus, y compris après arrêt à la dernière position.
  Carte téléchargée, tracé et position Android restent locaux ; approximation peut être espacée
  par Android. Tester l'accord explicite aux tuiles et la confirmation d'ouverture Topo25.

- Entraînement → Outdoor : **Boucle**, **A → B**, **Trek multiétapes** doivent être compris
  immédiatement. Essayer A → B pour vérifier que l'arrivée ne revient pas automatiquement au départ.
- Trek : rechercher les lieux et vérifier les homonymes. Reprendre le parcours public Run52
  Guillestre → Ceillac → Lac Miroir → Lac Sainte-Anne → Saint-Véran → Ceillac, ou des lieux connus.
  Ajouter, supprimer, inverser et réordonner par poignée puis boutons. Les cinq tronçons sont
  calculés séparément ; une erreur nomme son segment, garde les bons et ne trace pas une liaison droite.
- Boucle : examiner culs-de-sac et retracements ; comparer avec un aller-retour explicitement
  choisi, qui reste autorisé. Un accès au réseau non calculé ne devient pas un chemin fictif.
- Manipuler le fond natif : pan/zoom, caméra, couches, POI, ouverture/fermeture des feuilles,
  rotations de l'appareil et retour après arrière-plan. Lire les erreurs de fond et de couverture.
  Juger chaleur, lisibilité, stabilité des labels et fluidité sur **ce GPU Galaxy**.
- Toucher/glisser le profil : le point correspond à une altitude réellement fournie et à son
  segment. Inspecter le parcours sur la carte puis vérifier le profil correspondant. Aucun
  profil ne relie deux segments séparés. Les surfaces/POI décrivent la carte, pas l'ouverture
  ou la praticabilité actuelles du terrain ; constater ces dernières sur un trajet connu.
- Télécharger volontairement une zone autorisée, attendre sa fin, fermer l'application puis
  ouvrir en mode avion. Pan/zoom et objets disponibles restent lisibles dans la couverture ;
  sortir de la zone annonce l'absence. Ni recalcul hors ligne ni relief non téléchargé ne sont
  promis. Une interruption de remplacement conserve l'ancien paquet complet ; supprimer une
  zone par action confirmée ne supprime pas le parcours.

## 6. Localiser une zone et apprendre un exercice — missions 20, 21

- Ouvrir la carte du corps face/dos. Sélectionner épaule, hanche, genou puis une zone arrière,
  avec droite/gauche/bilatéral ; vérifier correspondance des libellés, précision et lisibilité.
  Le signalement n'est enregistré qu'après confirmation.
- Fiches squat, pompes, traction, presse et équilibre sur les mains : regarder les positions,
  posture, amplitude/trajectoire, alignements, consignes et erreurs ; agrandir l'atelier puis
  revenir à la même phase. Juger la crédibilité et la valeur pédagogique des illustrations.
  Les aperçus sont originaux et disponibles hors ligne ; les références externes s'ouvrent
  explicitement au navigateur, sans prétendre intégrer une vidéo non fournie.

## 7. Converser, puis choisir volontairement des données — mission 23

- Dans un nouveau fil, enchaîner « Pourquoi le ciel est bleu ? », « Explique plus simplement »,
  « Quelle est la capitale de l'Irlande ? » et une question pratique générale. Répondre à la
  question sans retour automatique santé/programme. Copier/partager/capturer le fil ordinaire.
- Demander « As-tu accès à mes données Samsung ? » : réponse courte sur la capacité réelle.
  Joindre ensuite un objectif/activité/période ; ouvrir sa citation. Le contexte ne doit
  s'appliquer qu'au message choisi, ni compter une activité future comme réalisée.
- Depuis une fiche Santé, **Comprendre avec l'Assistant** : vérifier métrique/source/unité/
  période choisies, retrait possible, réponse fondée sur les corrections actuelles. Le fil
  contenant ces données est protégé. Désactiver l'accès local Santé et recommencer : aucune
  lecture ni valeur supposée. Essayer aussi « J'ai mal à l'épaule » avec contexte joint :
  reprendre le triage, pas une synthèse de BPM. Aucune écriture métier sans revue et confirmation.
- Fermer/revenir au fil, retrouver un ancien mot, ouvrir un objet volontairement enregistré,
  puis ouvrir une conversation générale distincte : confidentialité ciblée et aucun doublon.

## 8. Contrôles transversaux Run51/Run52

Répéter les parcours importants en clair/sombre, grands caractères (130 % ou plus), réduction
des animations activée puis désactivée, avec haptique activée/désactivée et TalkBack. Toutes
les actions doivent rester accessibles, les valeurs exactes consultables et les états vide,
chargement, erreur et limite explicites.

Mettre une séance de test en pause, quitter/recréer puis reprendre : même séance, prescription,
résultats, tempo/RIR et historique. Sur l'archive pluriannuelle, alterner famille/période,
recherche, détail/courbe/source et relance ; réduire une fenêtre dense si demandé, sans total
partiel ni perte d'accès aux champs paginés. Vérifier verrouillage/authentification et accès
aux sauvegardes ; ne pas restaurer ni réinitialiser les données réelles pour cette recette.

## Retour unique

Pour chaque parcours : **réussi / défaut / non exercé faute de données**, identité du build,
action et résultat. Distinguer défaut fonctionnel, rupture visuelle et comportement matériel.
Pour une fermeture, préciser liste/détail/courbe/source et si réduire la fenêtre aide. Ne pas
joindre base privée, identifiants, phrase de sauvegarde, jeton ou log SDK contenant la santé.
Les écrans protégés peuvent être décrits en texte ; aucun contournement de leur protection.
