La 0.46 est un socle fonctionnel validé, pas la cible UX. L’Experience Layer actuelle est réécrivable.

## Checkpoint host Android candidat

Work `chatgpt/samsung-health-android-043` : HEAD = commit contenant cette passation, base
**57467b9d0e0eca24cfe8b3ad6108391bfe796133**, HEAD distant réel vérifié.
Ancien checkout absent du runtime : première tentative fetch impossible ; dépôt restauré depuis
bundle/payloads conservés, les cinq arbres de checkpoints vérifiés exactement. Fetch effectué ensuite,
auth Git native absente ; refs/objets via connexion GitHub. Workspace restauré propre, aucune trace
locale existante écrasée. Claude initial/final **125f1e0c970a0e7105e26ba723cdece47fa11ed1**, inchangé.
[Rapport, inventaire et statuts](docs/PLATFORM-2027-EXPLORER-HOST.md),
[contrat candidat/graphe](docs/contracts/WORK-EXPLORER-HOST-CANDIDATE-2027.md).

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

## Capacité préparée / preuves

Host/assets/entry : **PRÉPARATION PLATEFORME — NON NORMATIVE**. Scènes/DrawOps/bounds/key workers,
Canvas Compose réel, labels/badges complets, repli texte, légende non exclusivement colorée, thèmes,
phase/scrub/couches/rôles, transform commun et hit-test exact. Styles/modifiers/slots et chargement
appartiennent au caller ; aucun point d’entrée produit choisi, aucun ancien écran remplacé.
Bridge SelectTarget : **CANDIDAT — NON INTÉGRÉ**, proposition pure à Claude, reducer intact.
Saver v1 sans scene sur main : clé exercice/guide exact/timeline, pause/scrub relâché ; visibilité
résolue par le worker avant gestes, correction conditionnée à l’état demandé. Frame précédente peut
rester peinte pendant préparation ; aucun hit-test stale/ancien guide. Lifecycle sans rattrapage,
première frame delta nul, effets live seulement ; scroll parent conservé au zoom ×1.

Host **VALIDÉ TECHNIQUEMENT — DÉCISION PRODUIT OUVERTE** : 19 exécutions Android ciblées vertes
SDK34/36 + 4 planner Python ; 120 combinaisons typographie par SDK, quatre captures natives inspectées.
Corps de Saver.restore sur main : médiane chaude **3,038→0,076 ms**, allocation JVM approximative
**1 701 296→3 552 octets**. Scène déplacée, pas supprimée : worker round-trip médian **15,093 ms** ;
20 fixtures/cinq guides, premier decode ≠ process neuf. [Preuves et limites](docs/PLATFORM-2027-EXPLORER-HOST.md).
Robolectric/StateRestorationTester/lifecycle simulé ≠ mort OS de processus, TalkBack parlé, ART/GPU,
Galaxy physique. Preuves de typographie locales ≠ approbation créative. Tests verts ≠ à intégrer.
Bindings uniquement dans tools et overlay vérifié ; **aucune fusion Experience, aucun module Claude
au graphe produit**, aucune UI concurrente/pédagogie/prescription/visuel/corpus modifiés.
Aucun gate complet, workflow, APK, Release ou micro-bêta. Lot arrêté après unique checkpoint poussé.

## Acquis à ne pas recommencer

[Relais 57467b9](docs/PLATFORM-2027-CLAUDE-RELAYS.md) : Editorial suspend/journal/cutover strict,
backup/restore/effacement, gagnant exact, référence absente ; Today SavedState/motion/gestes/IO,
28 exécutions ciblées + mêmes 11 sur Work seul. Préparations requalifiées **non normatives**.
Stopper l’ancien writer preferences au cutover ; aucune liste vide si source invalide. Room18,
journal format1, corpus séparé, aucun historique Assistant/Santé dans preferences.
[Pause 1e10499](docs/PLATFORM-2027-CLAUDE-PAUSE.md) : diagnostic 37846584822/attentes Today acquis.
[Lot3](docs/PLATFORM-2027-LOT3-VALIDATION.md) : OWN Editorial 10k/25k, 134 scènes CPU/Skia.
[Lot2](docs/PLATFORM-2027-LOT2-VALIDATION.md) : Santé 179 records/37 020 points, 921,5→158,6 ms
synthétiques ; scroll/recréation/confidentialité. Benchmarks non refaits. HumanDuration, étapes et
MapLibre conservés ; [P46-01…10](KNOWN_ISSUES.md) restent ouverts physiquement.

## Prochaine convergence

Claude conserve produit/UX/visuels/pédagogie/éditorial ; Work Android/données/sécurité/performance.
Adoption host/slots/styles/SelectTarget/graphe ouverte ; Pain/restrictions/signalements/corpus et
extension des guides attendent contrats/décisions Claude. Galaxy/GPU/TalkBack/OS process death
restent à valider ultérieurement. Fetch, deux refs réelles, préserver local, lire nouveaux deltas,
réévaluer les candidats devenus inutiles, tester seulement frontières touchées. Aucun sunk cost.

## Dernière APK réelle

0.46.0/code56, `Programme-Sport-0.46.0-Samsung-recette.apk`, produit
`a5616c75f26888676e8d61477f66e70edfdee46c`, Run57 `37698230808` vert (2 015 tests),
SHA-256 `5aa83527739ca293364ec15001ef7e9162edb806f9a61e27849489fad9de0fc3`.
[Preuves](docs/GATE-V2-RUN53.md). Ce checkpoint n’y figure pas. Version/signature inchangées.
