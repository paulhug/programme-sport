# Cooper + Galaxy Watch — mesure propriétaire minimale V1

Statut : **PRÉPARÉ, NON EXÉCUTÉ**. La [dernière directive propriétaire](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6642629862) prime les précédentes : **D51, Claude `0c917f839`, V1 Health Connect minimale**. Le SDK Samsung direct et l’intégration Wear sont strictement V2 ; aucune lecture SDK direct n’est exigée ici. La recette antérieure reste conservée dans le commit `8892f456`.

## Une mesure, avec les accès réels disponibles

Le propriétaire ou Codex Test Local observe une seule course avec une vraie Watch appairée, Samsung Health et le téléphone réel, uniquement avec accès et consentements effectivement disponibles. Sinon `BLOCKED_ACCESS` ou `NOT_OBSERVABLE`, sans nouvelle campagne. Aucune nouvelle app montre, signature, ADB, modification d’horloge, révocation ou effacement pour cette recette.

Noter versions Android/One UI, Wear OS/One UI Watch, Samsung Health montre/téléphone, Health Connect et application testée ; modèles sans identifiants personnels. Relever les consentements HC aux catégories réellement lues, Bluetooth/appairage, Wi-Fi/cellulaire, connectivité et restrictions d’arrière-plan visibles. Heure automatique, fuseau, résolution et éventuel écart des horloges restent explicites ; `UNKNOWN` si non mesurables. Ne pas supposer que les horloges de deux appareils sont identiques ni soustraire leurs temps monotones.

Choisir le cas réellement effectué, **sans imposer deux essais** : course courte cible 12 minutes, ou course longue cible ~30 minutes comprenant l’échauffement. L’ouverture du test et l’échauffement ne sont pas le début Cooper : conserver le repère réel `BEGIN` / `BenchmarkRun.effortClock` et ses 720 secondes d’effort. Noter les écarts de démarrage/arrêt constatés ; une UI «12:00» ne prouve pas des bornes identiques. **La distance totale de 30 minutes ne devient jamais la distance Cooper.** Sans mesures suffisamment horodatées pour isoler la fenêtre, attendre un refus explicite de distance non déterminable, sans extrapolation. Les prérequis et arrêts du protocole existant restent applicables.

## Cinq observations distinctes

| Événement | Observation effective |
|---|---|
| `WATCH_END` | Geste d’arrêt puis enregistrement confirmé sur la Watch. |
| `SAMSUNG_PHONE_VISIBLE` | Course correspondante visible dans Samsung Health téléphone, contrôlée en privé. |
| `HC_VISIBLE` | Séance effectivement visible par HC autorisé ; présence de séance et disponibilité des mesures distinguées. |
| `APP_DETECTED` | Candidat du Cooper courant reconnu par l’app avec sa provenance et sa fenêtre, pas une activité quelconque du journal. |
| `APP_PROPOSAL` | Proposition mesurée à confirmer, ou refus explicite pour données insuffisantes/ambiguës ; ni saisie manuelle ni résultat automatiquement confirmé. |

Pour cette unique mesure, noter les cinq instants ou intervalles observables sur une référence téléphone, avec leur incertitude. Aucun ordre d’arrivée n’est supposé entre Samsung, HC et l’app. Si une étape n’est pas exposée par l’interface ou un diagnostic déjà autorisé, inscrire `NOT_OBSERVABLE` : ne pas installer de collecteur pour la rendre observable. Ne pas confondre première séance partielle et mesures suffisantes pour les douze minutes.

Si des vérifications répétées sont nécessaires, noter la cadence **réelle**, le dernier négatif valide et le premier positif par étape, et arrêter au budget choisi par le propriétaire ; aucun délai fournisseur n’est présumé. Une lecture en erreur, incomplète, bloquée ou sans permission est `UNKNOWN`, pas un négatif. Sans négatif préalable ou sans positif final, conserver la censure correspondante. Documenter ouverture/rafraîchissement manuel : ces gestes peuvent déclencher la synchronisation, leur délai n’est pas une latence automatique démontrée. Pas d’appels concurrents ni contournement de throttle.

Pour A dans `[a0,a1]` et B dans `[b0,b1]`, la différence observée est `[b0-a1,b1-a0]`, avec les incertitudes d’horloge ; ni milieu présenté comme exact, ni valeur négative remplacée artificiellement par zéro. Relever séparément Watch→Samsung, Watch→HC, HC→détection et détection→proposition lorsque ces étapes sont observables. Une seule course ne garantit aucune latence future.

## Reçu et confidentialité

Utiliser [le reçu vierge](cooper-watch-latency-receipt.template.json), `NOT_RUN` par défaut, pour un seul cas. Vérifier en privé que source, unités, fenêtre, séries et éventuelles ambiguïtés justifient la proposition ; absence de FC reste absence, jamais zéro. Aucune confirmation implicite ni doublon de résultat : confirmer seulement par l’action normale si cette vérification fait partie de l’observation, sinon `NOT_OBSERVABLE`.

Git reçoit uniquement versions, consentements agrégés, états et latences relatives bornées. Données santé, distance/FC/allure exactes, heures absolues d’activité, route, captures non expurgées, UID/tokens/IDs source/compte/appareil/Bluetooth restent sur le support privé autorisé. Aucun hash stable d’identifiant personnel, dump santé ou logcat n’est demandé. Cette recette ne vaut ni mesure exécutée, ni visa physique, ni disponibilité SDK direct V2.
