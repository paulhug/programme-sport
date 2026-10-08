La 0.46 est un socle fonctionnel validé, pas la cible UX. L’Experience Layer actuelle est réécrivable.

## HEAD et lot terminé

Work `chatgpt/samsung-health-android-043` : HEAD = commit contenant cette passation ; vérifier
local/distant. Base **fa68e0aa4b5b1c56f1c691d25f273cd54c754921**, lot 1 conservé.
Lot plateforme n°2 : [preuves](docs/PLATFORM-2027-LOT2-VALIDATION.md),
[audit scroll global](docs/PLATFORM-2027-SCROLL-AUDIT.md). Offset/recréation/longue réouverture
Assistant durcis ; profil Outdoor laisse passer les drags verticaux. Étapes/IDs/undo périmé,
géométrie tardive et propriétaires de confidentialité contre-testés. Santé : fixture mixte
179 records / 37 020 points, corrections après révisions, DST, sources/dates exactes.
Framework SQLite synthétique : médiane tableau 921,5 → 158,6 ms ; pas une mesure SQLCipher/Galaxy.
Coûts restants : redécodage fin de pages, parcours heads ; index expérimental uniquement en test.
43 cas locaux ciblés. **Pas de CI complète, APK, micro-bêta ou refonte créative. Lot arrêté.**

## Dernière APK réelle

0.46.0 / code 56, `Programme-Sport-0.46.0-Samsung-recette.apk`, produit
`a5616c75f26888676e8d61477f66e70edfdee46c`, Run57 `37698230808` vert (2 015 tests).
SHA-256 `5aa83527739ca293364ec15001ef7e9162edb806f9a61e27849489fad9de0fc3`,
[preuves](docs/GATE-V2-RUN53.md). Les correctifs plateforme n’y figurent pas.
[P46-01…10](KNOWN_ISSUES.md) restent ouverts physiquement, aucune acceptation Galaxy globale.

## Invariants et frontière

Données/signature/SQLCipher/migrations/restauration inchangés ; provenance, précision,
source ≠ import, absence ≠ zéro, consentement, aucune géométrie fictive.
[Lois](PROJECT-LAWS.md), [BOUNDARIES](docs/BOUNDARIES-2027.md),
[contrats](docs/contracts/WORK-PLATFORM-2027.md), [confidentialité](docs/PLATFORM-PRIVACY-2027.md).
Claude : UX/motion/Today/anatomie/exercices/pédagogie/éditorial. Work : Android/données/sécurité/
Compose réel/MapLibre/GPS/offline/performance/tests/build. Aucun chantier concurrent ni module
Claude ajouté au graphe produit. Recréation/rotation Robolectric ≠ mort de processus ou Galaxy.

## Claude et prochaine convergence

Début : **a6354641e9225fc9033b9c8be5e9d216709b539c** ; avancée pendant le lot, dernier HEAD observé :
**98708d2606afeece9120f73c315be4712c729eab**. Nouveau contrat/cinq guides lus ; snapshot 89 blobs,
24 tests Exercise contre Work + 2 probes Android ciblés ; PRIMARY peint/dépendance catalogue
corrigés upstream, ressources/reduced motion compatibles. [Matrice](docs/REVUE-INTEGRATION-CLAUDE-V2.md).
Les quatre modules inchangés gardent leurs preuves lot 1 ; aucune fusion Experience.
Cycle Experience inachevé. Attendre une nouvelle avancée substantielle, puis fetch Work/Claude,
conserver les modifications locales, lire tous nouveaux contrats/commits et tester uniquement
les frontières pertinentes avant intégration sélective. Gate final/APK unique seulement pour
une vraie candidate consolidée. Transport Git natif sans authentification : transfert par
objets GitHub autorisé, sans force-push, commits originaux conservés sur refs recovery.
