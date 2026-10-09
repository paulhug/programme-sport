## Checkpoint Work — runtime Android de séance active — 9 octobre 2026

Branche `chatgpt/samsung-health-android-043`, HEAD = commit contenant cette passation ;
base **1947eac57ea3696c3811ba6d10c796fdc262690d**. Fetch natif tenté en premier,
auth Git indisponible ; refs/sources Work exactes récupérées via GitHub, aucun travail
local antérieur écrasé. Aucun nouveau commit Claude intégré, compilé ou modifié.
Claude initial **988cbdc95942db39157caa4a130b3810e56b6fee** ; dernier observé
**8d7bdb32ee3f60441d346e858ab05e5294340935** : trois commits/six chemins Santé et
banc de démonstration, noms seulement, aucun runtime/service/horloge commun.

[Capacité et preuves](docs/ACTIVE-SESSION-RUNTIME-2027.md),
[contrat candidat court](docs/contracts/ACTIVE-SESSION-RUNTIME-2027.md),
[tests locaux](docs/evidence/active-session-runtime-2027/local-tests.json).
**VALIDÉ TECHNIQUEMENT — DÉCISION PRODUIT OUVERTE** : raccord réel à la séance Work,
aucune nouvelle UX ni décision Experience. Claude peut adopter, adapter ou rejeter librement.

Runtime Application UI-agnostique : attach/detach, restauration, commandes et cues volatils.
Un seul journal/writer/reducer ; révision dérivée des Action.id, contrôlée dans transaction
Room avec restrictions actuelles. Rejeu/état demandé/périmé/clos explicites. Double tap,
écran + notification, deux runtime/repository et fin concurrente ne dupliquent pas le réalisé.
Édition live/undo délégués au contrat existant ; données confirmées et corrections conservées.
Commandes acceptées indépendantes de l’annulation Activity ; anciens owners/callbacks refusés.

Temps monotone elapsedRealtime : total et stages persistés dans le snapshot JSON existant,
fractions conservées, aucune seconde civile substituée. Reboot/origine inconnue/régression
explicitent l’incertitude ; jamais de série validée à zéro. Fin immédiate : ms exactes
conservées, durée Activity absente si aucune seconde entière positive. Aucun nouveau store.
Service explicite privé specialUse pour minuteur/commandes, sans capteur/GPS, NOT_STICKY.
Notification privée/publique générique, ouvrir/pause/reprendre, PendingIntent immuables
par révision. Pause : notification ordinaire et arrêt service ; fin/abandon : retrait.
Pas de wake lock ni polling background ; au plus une échéance d’affichage opportuniste.

**108 exécutions ciblées vertes** : 38 métier, 64 Room/Robolectric API 34/36, six contrôles
négatifs manifeste ; compilation Android ciblée, 24 checks du vrai manifeste preview fusionné.
Gate étendu strictement aux trois permissions et à ce seul service/type/justification.
Mesure simulée cinq minutes : 1 000 projections, zéro écriture/tick/réécriture notification,
un observer et une échéance au plus ; heap approximatif delta 0, aucune preuve batterie.
Diagnostic local existant : compteurs/categories uniquement, pas de données personnelles.

**À prouver Galaxy** : écran verrouillé/éteint, Doze, Task Manager, révocation notification,
retours icône/notification, vraie mort OS/reboot et arrêts service. **À prouver SQLCipher/
Keystore natif** : clé indisponible, fermeture/reopen JNI et reprise réelle. SQLite JVM
réouvert et nouveaux objets ne sont pas une preuve de mort OS ; aucun P46 fermé.
Type specialUse techniquement déclaré ; approbation de distribution Play non prouvée.
Aucun APK, Release, changement version/signature ou CI complète. Aucun audit ancien repris.

[Lot CI précédent](docs/CI-SUPPLY-CHAIN-2027.md) et [sécurité](docs/SECURITY-2027-AUDIT.md)
conservés : **full-history Git réel toujours NON VALIDÉ**, prochaine CI complète seule peut
produire la preuve sur tous les objets. Exception ZIP exacte/historique/scan brut inchangée.
Risques précédents de bancs non verrouillés et SEC-O1/O2 restent ouverts ; aucune nouvelle
validation supply-chain, Galaxy ou native revendiquée.

## Règle canonique permanente

**Toute préparation Work destinée à Claude est candidate et non normative jusqu’à adoption explicite
par Claude. Claude peut l’utiliser, la modifier ou la rejeter sans considération du coût déjà engagé.**
Primitives/interfaces/adaptateurs paramétrables tant que la solution est ouverte ; ne jamais figer
une hypothèse ni invoquer tests verts, finition, performances ou heures investies pour imposer adoption.
Statuts : CANDIDAT — NON INTÉGRÉ ; PRÉPARATION PLATEFORME — NON NORMATIVE ; VALIDÉ TECHNIQUEMENT —
DÉCISION PRODUIT OUVERTE ; ADOPTÉ PAR CLAUDE ; ADAPTÉ PAR CLAUDE ; REJETÉ / SUPERSEDED.

> Les éléments Work préparés pendant ta pause sont des capacités candidates et non des décisions déjà prises. Audite-les avant utilisation. Tu es libre de les adopter, adapter ou rejeter entièrement. Leur existence ne constitue pas une contrainte d’architecture.

À la reprise Claude : lire le nouveau HEAD Work, identifier les préparations, vérifier correspondance
à son architecture actuelle et absence d’hypothèse ouverte figée, accepter/adapter/rejeter librement,
documenter l’arbitrage. Aucun composant de ce lot n’est réputé adopté par sa seule présence.

## Reprise suivante

Lot arrêté après ce checkpoint unique poussé. Fetch, deux refs réelles et préservation locale ;
respecter l’activité Experience de Claude. Work garde Android/données/sécurité/build/outillage.
Préparations candidates réévaluables ; aucun nouveau lot, release, version, signature ou CI
complète déclenchés par cette passation. Le scan historique complet reste préalable au gate.

## Dernière APK réelle

0.46.0/code56, `Programme-Sport-0.46.0-Samsung-recette.apk`, produit
`a5616c75f26888676e8d61477f66e70edfdee46c`, Run57 `37698230808` vert (2 015 tests),
SHA-256 `5aa83527739ca293364ec15001ef7e9162edb806f9a61e27849489fad9de0fc3`.
[Preuves](docs/GATE-V2-RUN53.md). Ce checkpoint n’y figure pas. Version/signature inchangées.
