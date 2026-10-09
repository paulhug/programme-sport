La 0.46 est un socle fonctionnel validé, pas la cible UX. L’Experience Layer actuelle est réécrivable.

## Checkpoint relais Claude → Work

Branche Work `chatgpt/samsung-health-android-043` : HEAD = commit contenant cette passation,
base **1e10499e366ca2cd1e80a44a94ac0738c5d6c368**. Local/distant vérifiés avant modification,
espace initial propre ; aucune modification non poussée supprimée.
Claude début/mi-lot/avant checkpoint : **125f1e0c970a0e7105e26ba723cdece47fa11ed1**, inchangé.
147 blobs vérifiés, 21 contrats/rapports recherchés. [Inventaire et raccords](docs/PLATFORM-2027-CLAUDE-RELAYS.md).

Editorial : API suspend indépendante du store, snapshot immutable pour Claude, sélection engagée
retournée exactement, référence absente explicite ; migration stricte de l’intérim en une transaction,
source retirée après commit, conflits/corruption/tombstones gardés pour résolution. AppModel export/
restore/effacement raccordés. Journal format 1 et Room 18 conservés, corpus séparé ; aucun schéma neuf.
**Stopper l’ancien writer preferences lors du cutover.** Données non importables jamais remplacées
par un historique vide. Aucun historique Assistant/Santé ajouté aux preferences.

Today : patch plateforme isolé, état v1 jour/page logique/plan/focus/fiche, frises accessibles,
texte ×2, motion et effets liés à RESUMED. « Ensuite » sauvegardé attend le recalcul sans effets
de swipe ; animation de tab annulée/snap en background. Aucun accès Santé nouveau ou donnée démo.
Explorer : clé exercice/guide/timeline, reprise pausée, sélection validée, horloge sans rattrapage,
effets Android live opt-in, scène worker liée au guide/état exact, inverse geste et gardes natives.
Replay vérifié dans un vrai Canvas Compose ; visuels/pédagogie/prescriptions Claude intacts.

**Preuves locales** : 26 exécutions ciblées vertes sur overlay relu + 2 nouvelles gardes API34/36
sur les cinq guides/deux thèmes ; 11 tests de données aussi verts sur le seul graphe Work,
sans les recompter dans les 28. Contrôle d’overlay positif + quatre altérations refusées.
[Preuves](tools/platform-2027/evidence/relays-android.json), [Work](tools/platform-2027/evidence/relays-work.json),
[gardes](tools/platform-2027/evidence/relays-native-guards.json), [banc](tools/platform-2027/README.md).
Framework SQLite/Robolectric/SavedState/lifecycle simulé ≠ vraie mort de processus, SQLCipher
natif, TalkBack physique, GPU ou Galaxy. Aucun gate, workflow, APK, Release ou micro-bêta lancé.
Bindings/patch dans tools ; **aucun module Claude ajouté au graphe produit, aucun merge Experience**.

## Acquis à ne pas recommencer

[Pause précédente](docs/PLATFORM-2027-CLAUDE-PAUSE.md) : workflow `37846584822` rouge sur attentes
Today anciennes et ZIP historique illisible ; attentes corrigées dans 1e10499, neuf cas verts
Work et overlay exact. Diagnostic/CI/compilation Today seule non refaits pour ce lot.
[Lot 3](docs/PLATFORM-2027-LOT3-VALIDATION.md) : Editorial OWN 10k/25k, index froid 655/1 043 ms,
chaud 1,3…41,9 ms, heap JVM ~91 Mo ; 134 scènes natives CPU/Skia. Benchmarks non relancés.
[Lot 2](docs/PLATFORM-2027-LOT2-VALIDATION.md) : audit scroll, Assistant/Outdoor/confidentialité,
Santé 179 records/37 020 points, 921,5→158,6 ms synthétiques ; pas d’index expérimental produit.
HumanDuration, RouteWaypointEdits, MapLibre, corpus/direction créative et architecture conservés.

## Prochaine convergence

Cycle Claude encore incomplet. Host Explorer/typographie des labels, graphe produit et parcours
éditoriaux restent à consolider avec Claude ; coût ponctuel de validation de visibilité dans
Saver.restore à profiler, pas de promesse de fluidité Galaxy. Contrats Pain V2/restrictions et
signalements Outdoor seulement inventoriés/préparés, aucune règle clinique/collecte ajoutée.
Fetch, deux refs réelles, préserver workspace, nouveaux commits/contrats, tests frontières touchées.
[Matrice](docs/REVUE-INTEGRATION-CLAUDE-V2.md), [backup](docs/PLATFORM-2027-PERSISTENCE-MATRIX.md).
Work : Android/données/sécurité/Compose/performance ; Claude : produit/UX/motion/visuels/pédagogie/éditorial.
Pas de fusion automatique. Lot arrêté après cet unique checkpoint poussé.

## Dernière APK réelle

0.46.0/code 56, `Programme-Sport-0.46.0-Samsung-recette.apk`, produit
`a5616c75f26888676e8d61477f66e70edfdee46c`, Run57 `37698230808` vert (2 015 tests).
SHA-256 `5aa83527739ca293364ec15001ef7e9162edb806f9a61e27849489fad9de0fc3`,
[preuves](docs/GATE-V2-RUN53.md). Ce lot n’y figure pas. [P46-01…10](KNOWN_ISSUES.md) ouverts physiquement.
Transport Git natif sans auth : objets GitHub autorisés, sans force-push ; originaux sur refs recovery.
