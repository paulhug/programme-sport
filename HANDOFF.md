La 0.46 est un socle fonctionnel validé, pas la cible UX. L’Experience Layer actuelle est réécrivable.

## HEAD et lot court terminé

Work `chatgpt/samsung-health-android-043` : HEAD = commit contenant cette passation ; vérifier
local/distant. Base **fb03495434c157d0f56c2571478774af042c65dc**, lots 1/2/3 conservés.
[Lot pendant la pause Claude](docs/PLATFORM-2027-CLAUDE-PAUSE.md) : diagnostic du workflow,
compatibilité des attentes de tests Today, preuves ciblées et contrats Android encore requis.
Seuls les tests/documents changent ; aucune source produit Claude fusionnée, API produit ou UX refaite.

Claude observé début/mi-lot/avant checkpoint : **125f1e0c970a0e7105e26ba723cdece47fa11ed1**, inchangé depuis lot 3.
[Workflow 37846584822](https://github.com/paulhug/programme-sport/actions/runs/37846584822),
tentative 1, terminé **failure** : 73/619 exécutions app attendent l'ancien titre Today dans
neuf suites. Compilation passée ; verdict final assemblage/Lint non atteint. Audit `--history`
rouge séparément sur le ZIP de références illisible déjà connu ; tests d'outillage suivants non exécutés.
Un échec initial reproduit localement ; helper commun ancien Today/tag `today-2027`, assertions
métier et absence de Today après navigation conservées. Neuf cas ciblés verts sur overlay exact
et neuf sur Work actuel, API34/35/36 ; retour depuis Entraînement recontrôlé séparément,
sans double-compte. [Preuves](docs/PLATFORM-2027-CLAUDE-PAUSE.md).
Aucune relance du workflow, CI complète supplémentaire, APK, Release ou candidate. Lot arrêté après checkpoint.

[Lot 3](docs/PLATFORM-2027-LOT3-VALIDATION.md), [Editorial durable](docs/contracts/WORK-EDITORIAL-PERSISTENCE-2027.md),
[matrice reprise/backup](docs/PLATFORM-2027-PERSISTENCE-MATRIX.md) conservés : journal
historique/favoris/sélection, format 1 sans nouveau schéma ; round-trips/backup chiffré, adapter
Claude de test hors main. Synthétique OWN 10k/25k : index froid 655/1 043 ms, chaud 1,3…41,9 ms,
heap JVM approx. 91 Mo à 25k ; expansion de préfixe limitée à 64 tokens. 134 scènes natives
Android mesurées, aucune preuve GPU/60 fps. Benchmarks non relancés.
[Lot 2](docs/PLATFORM-2027-LOT2-VALIDATION.md), [scroll](docs/PLATFORM-2027-SCROLL-AUDIT.md) acquis :
Santé 179 records / 37 020 points, 921,5→158,6 ms synthétiques ; coûts restants redécodage fin/heads,
aucun index expérimental ajouté au produit. Recréation/SavedState/repository reopen Robolectric
≠ vraie mort du processus/Galaxy/SQLCipher natif.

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

Dernier HEAD observé **125f1e0c970a0e7105e26ba723cdece47fa11ed1**, inchangé depuis lot 3.
147 blobs vérifiés, sept modules connus, quatre sources Today exactes en overlay externe.
[Matrice](docs/REVUE-INTEGRATION-CLAUDE-V2.md), [banc rapide](tools/platform-2027/README.md).
Today compile contre Work ; cette preuve ne vaut ni merge, ni suite UI complète verte.
Avant raccord Editorial : interface à la place du store concret, lectures/favoris/QuoteSheet hors
main, sélection engagée retournée, référence corpus absente explicite ; si intérim preferences
utilisé, validation/commit/vérification avant suppression, jamais perte silencieuse.
Avant explorateur Compose : SavedState versionné, clé exercice/guide/tempo, reprise pausée,
sélection valide, pause lifecycle et horloge sans rattrapage background ; effets opt-in sans replay.
Actions sémantiques des frises/labels, reduced motion système, bounds/dimensions/offsets natifs
finis et mapping inverse des gestes restent à éprouver au vrai raccord. Aucune décision UX Claude.
Cycle Experience encore incomplet. Prochaine convergence : fetch, refs réelles Work/Claude,
workspace conservé, nouveaux commits/contrats puis tests des seules frontières touchées.
Pas de fusion automatique. Gate final/APK unique seulement pour une vraie candidate consolidée.
Transport Git natif sans auth : objets GitHub autorisés, sans force-push, commits originaux sur refs recovery.
