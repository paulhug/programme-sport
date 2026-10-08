La 0.46 est un socle fonctionnel validé, pas la cible UX. L’Experience Layer actuelle est réécrivable.

## HEAD et lot terminé

Work `chatgpt/samsung-health-android-043` : HEAD = commit contenant cette passation ; vérifier
local/distant. Base **2a8ad9ff830b7c14f4a543f04182897f2d95e2f2**, lots 1/2 conservés.
Lot plateforme n°3 : [preuves](docs/PLATFORM-2027-LOT3-VALIDATION.md),
[contrat Editorial](docs/contracts/WORK-EDITORIAL-PERSISTENCE-2027.md),
[matrice reprise/backup](docs/PLATFORM-2027-PERSISTENCE-MATRIX.md).
Historique/favoris/sélection engagée dans le journal existant, format 1, sans migration ;
adapter Claude uniquement de test, aucun rendu branché. Synthétique OWN 10k/25k : parsing
111/169 ms, premier index 655/1 043 ms ; à 25k heap JVM approx. 91 Mo, recherche chaude
1,3…41,9 ms selon requête. Hors main obligatoire ; préfixes limités à 64 tokens à discuter.
19 cas Work + 28 cas Editorial/Experience upstream + 5 probes Claude verts, 4 cas planner Python.
Cold repository/backup/SavedState/Activity Robolectric ≠ vraie mort de processus/Galaxy.
Streaming non engagé et brouillon sans Bundle peuvent disparaître ; aucune donnée Santé
en preferences. 134 scènes natives Android mesurées, pas de certification GPU/60 fps.
**Pas de CI complète, APK, micro-bêta ou refonte créative. Lot arrêté après checkpoint.**
Le [lot 2](docs/PLATFORM-2027-LOT2-VALIDATION.md) et l'[audit scroll](docs/PLATFORM-2027-SCROLL-AUDIT.md)
restent acquis ; benchmark Santé 179 / 37 020 (921,5→158,6 ms) non relancé. Coûts restants :
redécodage fin de pages/heads ; aucun index expérimental ajouté au produit.

## Dernière APK réelle

0.46.0 / code 56, `Programme-Sport-0.46.0-Samsung-recette.apk`, produit
`a5616c75f26888676e8d61477f66e70edfdee46c`, Run57 `37698230808` vert (2 015 tests).
SHA-256 `5aa83527739ca293364ec15001ef7e9162edb806f9a61e27849489fad9de0fc3`,
[preuves](docs/GATE-V2-RUN53.md). Les correctifs plateforme n’y figurent pas.
[P46-01…10](KNOWN_ISSUES.md) restent ouverts physiquement, aucune acceptation Galaxy globale.

## Invariants et frontière

Données existantes/signature/SQLCipher/migrations/restauration inchangés ; deux kinds Editorial
personnels ajoutés, export et effacement intégrés ; provenance, précision,
source ≠ import, absence ≠ zéro, consentement, aucune géométrie fictive.
[Lois](PROJECT-LAWS.md), [BOUNDARIES](docs/BOUNDARIES-2027.md),
[contrats](docs/contracts/WORK-PLATFORM-2027.md), [confidentialité](docs/PLATFORM-PRIVACY-2027.md).
Claude : UX/motion/Today/anatomie/exercices/pédagogie/éditorial. Work : Android/données/sécurité/
Compose réel/MapLibre/GPS/offline/performance/tests/build. Aucun chantier concurrent ni module
Claude ajouté au graphe produit. Recréation/rotation Robolectric ≠ mort de processus ou Galaxy.

## Claude et prochaine convergence

Début/mi-lot : **be496c88fc0a6d2fd4d3f16acb6169a0d58a9f39** ; dernier HEAD :
**125f1e0c970a0e7105e26ba723cdece47fa11ed1**.
Depuis 98708d2 : Editorial `3e4d3e3`, puis fusion Work 2a8 dans Claude ; pas 17 nouveaux chantiers.
Snapshot final 147 blobs vérifiés dont 21 contrats ; les 89 anciens blobs des cinq modules inchangés.
Editorial compile/teste séparément ; Anatomy/Exercise ont une nouvelle preuve de budget, pas
de modification créative. [Matrice](docs/REVUE-INTEGRATION-CLAUDE-V2.md),
[banc rapide](tools/platform-2027/README.md) et manifeste 125f1e0 pour prochaine comparaison.
Nouveau Today : 14 tests purs et compilation Compose sur overlay Work verts, aucune fusion.
Intérim Editorial SharedPreferences à migrer si utilisé ; typer le store par interface et
sortir favorites/QuoteSheet des appels main avant raccord à Room. NativeDrawOps testé séparément,
garde dimensions/bounds non finis encore à prévoir lors du vrai branchement.
Avant branchement : sélection engagée retournée par adapter, références corpus absentes,
synchrone EditorialStore hors main et stabilité d'IDs à convenir avec Claude. Aucune fusion Experience.
Cycle Experience inachevé. Attendre une nouvelle avancée substantielle, puis fetch Work/Claude,
conserver les modifications locales, lire tous nouveaux contrats/commits et tester uniquement
les frontières pertinentes avant intégration sélective. Gate final/APK unique seulement pour
une vraie candidate consolidée. Transport Git natif sans authentification : transfert par
objets GitHub autorisé, sans force-push, commits originaux conservés sur refs recovery.
