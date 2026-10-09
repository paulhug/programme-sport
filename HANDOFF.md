## Checkpoint Work — relais plateforme Santé 2027 — 9 octobre 2026

Branche `chatgpt/samsung-health-android-043`, HEAD = commit contenant cette passation ;
base **ed3ecdec4d9e77320ad8e9c3366c69cfc052f62b**. À la reprise : HEAD local et distant
identiques, 18 fichiers de ce lot non poussés préservés ; aucune modification locale jetée.
Code et tests déjà terminés reconnus depuis leurs fichiers/logs, sans nouveau chantier ni
réexécution à la reprise. Auth Git native indisponible ; publication GitHub avec parent et
comparaison atomique de ref, uniquement Work. Aucun nouveau commit Claude intégré/compilé.
Claude initial **8d7bdb32ee3f60441d346e858ab05e5294340935** ; dernier observé
**4bafe769123ff559da0c8ff6a0045ab0b7f9d77d**. Six nouveaux commits/12 chemins :
Santé Experience/tests/outils et contrats ; aucun chemin de données du lot en chevauchement.
HEALTH-2027 §10 et registre CLAUDE-WORK-RELAYS relus à ce dernier SHA.

[Capacités, statuts et preuves](docs/HEALTH-PLATFORM-FACTS-2027.md),
[contrat candidat court](docs/contracts/HEALTH-PLATFORM-FACTS-2027.md),
[tests et mesures exactes](docs/evidence/health-platform-facts-2027/local-tests.json).
**PRÉPARATION PLATEFORME — NON NORMATIVE** ; réponse CW-HEALTH-001 à 006 :
**LIVRÉ PAR WORK — À ARBITRER**. Aucune nouvelle primitive Santé réputée adoptée.
Le registre canonique reste tenu par Claude ; sa copie n’est pas modifiée par Work.

- CW-HEALTH-002 : relations exactes d’intervalles et total vérifié par métrique/unité/source,
  ou incertitude explicite. Overlap/inclusion/doublon distinct, invalidité et limites refusent
  le total ; nuit/minuit et DST sans prorata. Scope = intervalles reçus, couverture distincte
  de l’exhaustivité source/import. Aucun faux zéro ni cumul de producteurs.
- CW-HEALTH-004/003 : clé/provenance/version actuelle conservées ; révision fournisseur
  prouvée par versions acceptées, jamais correction/import tardif. Détection bornée à 101
  décisions/clé, trop d’historique sans preuve → inconnu. Comptages exclus/réactivés par
  fenêtre/série, scopes en-têtes vs observations fines, sans contenu de corrections.
- CW-HEALTH-005 : identité et candidats déjà résolus exposés sans nouvelle heuristique ni
  rapprochement ; observations source conservées. CW-HEALTH-001 : résumé sommeil par source,
  totaux/couverture/states/avertissements dans le cache chiffré reconstructible existant ;
  non lu ≠ absent, sources non moyennées. Pas de timeline comprimée trompeuse.
- CW-HEALTH-006 : projection dernière valeur dans la fenêtre ~0,03–1 ms ; index/table
  « latest » non nécessaire sur ce chemin. Lectures groupées 107 → 9–11 requêtes, fallback
  journalier exact testé sur 2 100 records. Plan SQL ancien : tous les débuts antérieurs
  possibles ; index dérivé sur fin d’intervalle justifié, créé atomiquement hors Main,
  reconstructible/échec retryable. Aucune nouvelle table/version de schéma/clé/format brut.
  Reçus avant/après fenêtre : changement concurrent → résultat entier limité.

**96 exécutions ciblées vertes** : 78 métier, 18 framework SQLite/Robolectric API 34,
44 nouvelles méthodes et 52 contre-vérifications existantes. Compilation Android ciblée ;
ni test des nouveaux écrans Claude ni CI complète. Overlaps 1/50/100 %, doublon transport,
révision/correction/replay/restore/effacement, DST, import tardif, données invalides/limites,
annulation/changement en cours de lecture, échec/reconstruction index. Anciens faits et
sommeil détaillé exactement égaux dans les comparateurs.
Mesures synthétiques : cinq ans/73 000 révisions, 314 → 35 ms pour lecture récente ;
sept nuits/14 000 phases, 435 → 22 ms, 7 → 0 lectures brutes à chaud.
Clairsemé : 7,67 → 8,05 ms (reçus supplémentaires), pas de gain universel revendiqué.
Index froid : 0,67–86,26 ms, 1–550 pages SQLite, métadonnées parcourues une fois ;
limites/backfill froid et coûts SQLCipher physiques explicitement ouverts.

**À prouver Galaxy / SQLCipher / Keystore natif** : archive privée, coût froid/chaud réel,
P46-08, fonctionnement chiffré natif. SQLite JVM/crypto portable ≠ ces preuves.
CW-GEN-001/002, CW-HEALTH-007 (compiler/converger nouveaux écrans, recette Galaxy), autres
relais Today/Explorer/Editorial/Assistant et CW-TRAINING-002/003 : reçus pour d’autres lots,
aucun nouveau chantier. CW-TRAINING-001 désormais arbitré par Claude : timing/runtime/
commandes/révisions/SessionActionSafety adoptés, cues adaptés, LiveScreen non retenu comme
écran. [Runtime précédent](docs/ACTIVE-SESSION-RUNTIME-2027.md) inchangé dans ce lot.

Aucun APK, Release, changement version/signature, écran/graphe/UX ou CI complète.
[CI précédente](docs/CI-SUPPLY-CHAIN-2027.md) et [sécurité](docs/SECURITY-2027-AUDIT.md)
conservées : **full-history Git réel toujours NON VALIDÉ** ; exception ZIP exacte,
historique uniquement et scan brut de secrets inchangés. Anciennes preuves non rejouées.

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
