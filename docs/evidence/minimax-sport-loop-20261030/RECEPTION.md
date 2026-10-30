# MiniMax — Boucle sportive complète : dossier de réception (30 octobre 2026)

Lot d'exécution du mandat « GRAND CHANTIER AUTONOME : BOUCLE SPORTIVE COMPLÈTE ».
Dossier court, factuel, vérifiable. Chaque affirmation renvoie à une commande rejouable
ou à un fichier du dépôt.

## 1. Base, branche, provenance

| Élément | Valeur |
|---|---|
| Base (convergence) | `codex/integration-experience-190-20261027` @ `21e629feeecd71e37036f60b94690ab37b106e4e` |
| Branche du lot | `minimax/sport-loop-autonomous-20261030` (créée depuis cette base) |
| Cible de la PR | la branche de convergence — **jamais `main`** |
| Copie locale | `/opt/ps2027/programme-sport`, arbre `8fbc41b0c1362dde72fb99bb6b2af431745b37cb` |

Provenance vérifiée : l'arbre local a été soumis à l'API GitHub et **accepté tel quel**
(un arbre falsifié de contrôle a été rejeté) → la copie est bit-à-bit identique à la
convergence : 8612 blobs, 0 écart de SHA-1, 0 fichier en trop, modes restitués (dont
`gradlew` en 100755). `main` n'a pas été touché.

## 2. Ce qui était déjà fonctionnel (constaté par lecture, pas reconstruit)

Avant d'écrire la moindre ligne, le chemin canonique de la boucle a été lu et vérifié :

- **Séance** — `SessionReducer` / `ActiveSessionRuntime` / `SessionCommands` : un seul
  chemin canonique, `awaitPublished`, révision dérivée de l'identifiant d'action (pas de
  second compteur), propriétaire détaché, statut « données invalides ».
- **Prescription** — `Prescription` (dose, séries, charge avec convention « barre
  comprise » / « par main », pace chiffrée et sa provenance, repos, tempo, RIR, champs
  `issues` qui disent ce qui manque, `estimatedSeconds` explicitement estimé) et
  `StepPrescriptions` (rôle, effort, type de travail dont `SHORT_INTERVALS`/`VMA`,
  `LoadConvention`, `LoadBasis`, `PaceBasis`, `CarriedLoad`).
- **Bilan** — le rapport distingue déjà réalisé / partiel / abandonné, compte les
  interruptions déclarées (`interruptionsFr`) et marque les séries corrigées.
- **Écran d'accueil** — les 5 prochaines séances sont déjà proposées (héros + 4).
- **Coach** — la consigne « aucune dette » est déjà présente (`Coach.kt:176`).
- **Continuité** — aucune validation automatique depuis un minuteur : `VALIDATE` passe
  uniquement par une commande utilisateur ou une sonde de sécurité ; aucune progression
  de charge sans preuve (`HyroxPrograms` exige `proven`).

Ces éléments n'ont **pas** été réécrits.

## 3. Lacune corrigée : le bilan confondait « ignoré », « reporté » et « interrompu »

**Constat.** `TrainingReports.of` ramenait trois réalités distinctes à un seul état,
`LineStatus.NOT_DONE` :

- l'étape **ignorée** par l'utilisateur (`s.skipped`) ;
- l'étape **reportée** — matériel occupé (`s.pending`, `ActionKind.OCCUPIED`) ;
- l'étape **jamais atteinte** parce que la séance s'est arrêtée avant elle
  (`ActionKind.ABORT` → `Stage.ABORTED`).

Le mandat exige que le bilan distingue *prévu / réalisé / modifié / ignoré / interrompu /
inconnu*. L'écran affichait donc « Non fait » pour une étape que l'athlète avait
sciemment écartée — information fausse dans le bilan sportif.

**Correction** (`experience-2027/.../training/TrainingReport.kt`) :

- `LineStatus` gagne `SKIPPED`, `DEFERRED`, `INTERRUPTED` ;
- le calcul utilise `closed = s.finished != null` et `stopped = closed && s.stage != Stage.COMPLETE` ;
  l'ordre de décision devient : retiré → réalisé → ignoré → reporté → partiel → en cours →
  à venir → **interrompu** (séance arrêtée) → non fait (séance terminée normalement) ;
- libellés français : « Ignoré · aucune série faite », « Remis à plus tard, non fait »,
  « Interrompu · la séance s'est arrêtée avant cette étape ».

**Effet de bord assumé** : une étape jamais atteinte dans une séance **arrêtée** passe
de « Non fait » à « Interrompu » ; dans une séance **menée à son terme**, elle reste
« Non fait ». L'assertion existante du dépôt
(`TrainingEngineTest.finishingSaysWhatWillCountAndTheReportComparesPlannedAndDone`,
qui vérifiait `NOT_DONE` pour `m3`) a été mise à jour en conséquence : elle décrit
maintenant l'interruption, pas une absence de décision.

**Écran** : les trois nouveaux états s'affichent avec leur libellé ; la table de couleurs
existante de l'écran s'applique (couleur d'attention, comme « En cours » et « Partiel »).
**Aucune modification d'écran n'est publiée dans ce lot** — voir §5 : le module `app-ui`
ne peut pas être compilé dans ce banc, et rien n'est publié sans avoir été exécuté.

**Rail de la séance en direct** (`StepStatus.SKIPPED`, « Non effectuée ») : volontairement
inchangé — le rail décrit la séance en cours, pas le bilan.

## 4. Qualification

Toutes les commandes sont rejouables depuis `/opt/ps2027/programme-sport`.

| Étape | Commande | Résultat |
|---|---|---|
| Ligne de base | `gradlew-compile.sh :experience-2027:compileTestKotlin` puis `jvm-test.sh :experience-2027:test` | **466 tests, 1 échec** : `HealthUniverseTest.aHugeHistoryNeverDrawsMoreThanTheBudgetAndKeepsExtremes` |
| Après correctif | `gradlew-compile.sh :experience-2027:compileTestKotlin` puis `jvm-test.sh :experience-2027:test` | **467 tests, 0 échec** (79 classes) |
| Compilation `app-ui` | `gradlew-compile.sh :app-ui:compileDebugUnitTestKotlin` | **non terminable ici** (voir §5) |

Le test Santé rouge de la ligne de base appartient au périmètre **Santé (GLM)** : il n'a
pas été touché. Il est **revenu vert** au passage suivant sans aucune modification —
`HealthUniverseTest` est donc **instable** (flake), pas cassé par le lot. Ce point est
documenté comme tel, pas présenté comme une correction.

Le nouveau test `theReportDistinguishesSkippedDeferredAndInterruptedSteps` couvre les
quatre situations : ignorée, jamais atteinte (interrompue), reportée, et « non fait »
dans une séance menée à son terme.

## 5. Limites réelles (aucune n'est maquillée en succès)

- **`app-ui` n'a pas pu être compilé dans ce banc, et la qualification n'a pas pu être
  déléguée.** Le sandbox est plafonné à 3 Go (2 vCPU) : la compilation Compose de
  `app-ui` déclenche soit un `OutOfMemoryError` du back-end Kotlin sur
  `RoutePlannerScreen` (Composable géant, fichier non touché par ce lot), soit la mort
  du démon Gradle tuée par le cgroup — **4 tentatives, 3 profils mémoire différents
  (démon unique 1 500 Mo, démon allégé 1 100 Mo, démon Kotlin séparé), 8 OOM cumulés**,
  dont un démon résiduel de 1 Go laissé par un échec précédent (dégagé avant le dernier
  essai). La délégation au runner GitHub Actions, prévue par le mandat, **n'a pas pu
  être réalisée** : dans ce dépôt aucun workflow ne se déclenche sur `pull_request`
  (tous sont en `push` sur liste blanche de branches), le déclencheur manuel prévu
  (`build-preview.yml`, `workflow_dispatch` avec `source_ref`) exige un dispatch depuis
  `codex/studio-coach-20261020`, et l'installation GitHub de l'agent **ne dispose pas du
  droit `actions: write`** : deux tentatives de dispatch, refus immédiat.
  **Conséquence directe et assumée : ce lot ne publie aucune modification d'écran.** Le
  changement de couleur des trois nouveaux états (vers `onSurfaceVariant`, la couleur
  neutre de « Non fait » et « Retiré ») est **préparé localement et documenté, mais pas
  publié** — il rejoint les chantiers non livrés du §6. Le reste du lot (couche
  `experience-2027`) est compilé et exécuté : 467 tests, 0 échec.
- **Pas d'émulateur** (`/dev/kvm` absent) : aucun test instrumenté Android, aucun APK
  produit. Aucun APK intermédiaire n'est demandé ni fabriqué.
- **PR #242 non touchée.** Les correctifs du lot précédent restent sur
  `minimax/training-continuity-20261030` ; Codex a reçu le commit `731429d8` sur son
  `codex/cross-integration-reception-20261030` (PR #243) et recevra ce lot séparément.
- **Les branches de Codex, Claude et GLM ne sont pas modifiées.**

## 6. Chantiers non livrés dans ce lot (dits franchement)

- **Couleur des trois nouveaux états dans l'écran.** Le code est écrit et vérifié
  statiquement (`LineStatus` n'est référencé que dans trois endroits de production ; le
  seul `when` sur ce type comporte une branche `else`, donc pas d'exhaustivité à casser ;
  les deux autres usages sont des filtres) — mais il **n'est pas publié**, parce que le
  module `app-ui` ne peut pas être compilé dans ce banc (§5). Il sera repris dans le lot
  suivant, sur un banc capable de compiler l'écran, ou par le runner GitHub Actions.
- **Chantier B — provenance de la charge dans l'écran.** L'écran sait dire qu'une
  prescription *contient* une charge, mais ne sait pas encore montrer d'où vient la
  charge affichée (elle est affichée au-dessus du nom de l'exercice). Correctif
  d'interface, non fait ici : il demanderait une seconde compilation `app-ui`, non
  terminable dans cette boîte.
- **Chantier E — révision expliquée.** `SelfModel.revise` / `chain` existent mais ne sont
  appelés par aucun chemin de production : la boucle ne sait pas encore *expliquer* ce
  qu'elle change d'une proposition à l'autre. C'est le prochain lot, il mérite son propre
  test de non-régression.

Aucun de ces deux chantiers n'est présenté comme fait.
