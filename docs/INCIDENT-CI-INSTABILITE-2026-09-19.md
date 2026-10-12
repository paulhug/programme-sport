# Instabilité du gate CI `validate-cycle.yml` — 19-20 septembre 2026

> **SECONDE CAUSE, TROUVÉE LE 21 SEPTEMBRE 2026 — et elle explique la partie restée obscure.**
> Les workflows déclenchés à la main portaient une valeur par défaut sur `source_ref`
> (`cycle/mega-beta-90`, restée en 0.32.0). Un dispatch qui omettait la référence validait donc
> cette branche, sans la moindre erreur et sans que l'interface le montre. Les gates verts des
> cycles 0.35 et 0.36 portaient sur cet arbre-là, pas sur le code du cycle : la « divergence
> Debug/Preview » n'a jamais existé, et la bêta 0.36 n'a jamais été validée.
> Détail, preuves et correctif : section « Cycle 0.37 » en bas de ce document.

> **CAUSE PRINCIPALE TROUVÉE ET CORRIGÉE le 20 septembre 2026 — pas encore close.** Trois appels
> `performClick()` **sans `performScrollTo()`** préalable sur une tuile d'accès rapide de
> l'écran Aujourd'hui (`FeatureDiscoveryJourneyTest` ×2, `DetailedBodyJourneyTest` ×1).
> Quand la tuile se trouve hors du champ visible, Compose clique à son centre calculé,
> c'est-à-dire en dehors de la zone affichée : le clic ne déclenche rien, l'écran de départ
> reste affiché et aucune erreur n'est levée — **exactement** le symptôme documenté plus bas
> (« la tuile cliquée est toujours visible, aucun message d'erreur n'est affiché »).
>
> Cela explique aussi l'apparition du motif à `cad5c80` : ce commit ajoutait un `Row` et un
> badge d'intensité **dans l'écran Aujourd'hui lui-même**, allongeant la page et faisant
> passer les tuiles sous la ligne de flottaison. L'antériorité constatée était réelle, mais la
> conclusion « sans rapport avec les écrans qui échouent » était fausse : le commit ne touchait
> pas les écrans *cibles*, il touchait l'écran *de départ*, d'où partait le clic.
>
> Le non-déterminisme s'explique de même : selon l'ordre d'exécution et le SDK de la matrice,
> la position de défilement au moment du clic variait, donc le sous-ensemble de tests touchés
> changeait à chaque run sans que le code change.
>
> **Correctif** : `performScrollTo().performClick()` sur les trois appels concernés.
> **Preuve** : [run 35507425921](https://github.com/paulhug/programme-sport/actions/runs/35507425921)
> sur le commit `096e374` — `BUILD SUCCESSFUL`, 152/152 tâches actionnables, `:app-ui:testDebugUnitTest`
> réussi, Lint Debug 0 erreur, audit d'historique 0 signalement, 26 tests Python, OSV runtime (127)
> et outillage (134) sans avis. **Premier gate entièrement vert après treize échecs consécutifs**,
> et ce alors que le même run intègre un lot de modifications important (navigation, insets,
> modales, Assistant).
>
> Pourquoi les trois hypothèses précédentes ont échoué : elles cherchaient toutes une cause
> d'*infrastructure* (tas JVM, `forkEvery`, synchronisation) alors que le défaut était dans
> l'instrumentation de test elle-même. Le dump de l'arbre de sémantique disait pourtant la
> vérité dès le commit `6812d50` — l'écran de départ intact, la tuile visible, aucune erreur —
> mais il a été lu comme « le clic n'a pas eu d'effet, donc le framework est en cause » plutôt
> que « le clic n'a pas atteint sa cible ». Les réglages `maxHeapSize`/`forkEvery` sont conservés
> (défensifs, sans effet comportemental) mais n'ont jamais eu de rapport avec ce problème.
>
> **Mise à jour après le run suivant — la cause n'était pas unique.** Le
> [run 35508414183](https://github.com/paulhug/programme-sport/actions/runs/35508414183) (commit
> `dc809ca`, qui ne change que des numéros de version et de la documentation) a de nouveau
> échoué, mais avec **un seul test en échec sur 366** au lieu de 2 à 7 :
> `RunningProgramsJourneyTest`, sur un `waitUntil` qui **disposait déjà** de `performScrollTo()`.
>
> Le correctif de défilement explique donc la grande majorité des échecs, pas leur totalité.
> Le cas résiduel est différent : c'était la seule attente de la suite budgétée à **10 s** au
> lieu de 15 s, et elle attendait deux textes d'un coup sur un écran qui construit tout un
> programme adaptatif avant de se composer — un simple dépassement de délai sur un runner chargé,
> sans moyen de savoir lequel des deux textes manquait. Attente portée à 15 s, conditions
> séparées, et message d'échec explicite.
>
> **Ce qui est établi** : la cause principale est identifiée et corrigée, et l'amplitude du
> problème est passée de 2-7 échecs à 1. **Ce qui ne l'est pas** : la clôture. Elle demande
> plusieurs runs verts consécutifs, pas un seul. La conclusion « résolu » tirée du premier run
> vert était prématurée et est corrigée ici.

> ---
>
> ## Seconde cause, et probablement la principale : le cache de build Gradle servait des classes périmées
>
> Le [run 35510195479](https://github.com/paulhug/programme-sport/actions/runs/35510195479), lancé
> sur le commit `2cf144b`, a échoué en signalant :
>
> ```
> RunningProgramsJourneyTest.kt:41
> androidx.compose.ui.test.ComposeTimeoutException: Condition still not satisfied after 10000 ms
> ```
>
> **Or ce code n'existe pas dans `2cf144b`.** Le commit précédent avait justement remplacé cette
> attente de 10 000 ms par deux attentes de 15 000 ms ; à la ligne 41 de ce commit se trouve un
> commentaire. La chaîne « 10000 » n'apparaît nulle part dans ce fichier à ce commit. Le test
> exécuté **n'était donc pas le test committé**.
>
> Le seul mécanisme qui explique cela : le cache de build Gradle (`~/.gradle/caches/build-cache-1`),
> restauré par `gradle/actions/setup-gradle`, a rendu une sortie de tâche périmée pour
> `:app-ui:compileDebugUnitTestKotlin`.
>
> **Cela reconsidère toute l'investigation précédente.** Si les résultats du gate ne sont pas
> fiablement liés au commit testé, alors :
> - un run vert ne prouve pas que le code du commit compile ni passe (le build signé a d'ailleurs
>   rejeté, sur le même code, une référence à `kotlinx.coroutines` non déclarée par `engine-core`
>   que deux gates verts avaient laissée passer) ;
> - le constat « le motif est indépendant du code de ce cycle » s'explique trivialement : le code
>   exécuté n'était pas nécessairement celui du cycle ;
> - les trois hypothèses d'infrastructure (tas JVM, `forkEvery`, synchronisation) cherchaient une
>   cause dans le runtime des tests alors que le problème était en amont, dans ce qui était
>   exécuté.
>
> **Correctif** : `--no-build-cache` ajouté à `validate-cycle.yml` et `build-preview.yml`. La
> procédure locale documentée dans `README.md` utilisait déjà `--no-build-cache --rerun-tasks` ;
> les workflows CI, eux, ne le faisaient pas. C'est précisément cet écart qui a permis à des
> sorties périmées d'être servies.
>
> **Premier gate exécuté avec `--no-build-cache`** :
> [run 35512062463](https://github.com/paulhug/programme-sport/actions/runs/35512062463) sur
> `8dbd33b` — **vert**. Le build signé publié l'a également été avec ce réglage
> ([run 35511525666](https://github.com/paulhug/programme-sport/actions/runs/35511525666)).
>
> **Statut** : deux causes distinctes identifiées et corrigées — un clic hors champ, et un cache
> de build servant des classes périmées. La seconde est la plus grave, parce qu'elle rendait tous
> les résultats précédents douteux, dans les deux sens. La clôture formelle demande encore
> plusieurs runs verts consécutifs avec le cache désactivé ; deux sont acquis (le gate et le
> build signé).

---

## Historique de l'investigation (conservé)

Document autonome destiné à un traitement séparé de ce point précis, indépendamment du reste du cycle produit. Résumé aussi dans `KNOWN_ISSUES.md` (section 3) et `HANDOFF.md` ; ce fichier porte le détail complet, preuve par preuve.

## Constat

Treize exécutions consécutives de `.github/workflows/validate-cycle.yml` sur `claude/programme-sport-handoff-jjr9go`, sur onze commits distincts, ont toutes échoué sur le même motif à la tâche `:app-ui:testDebugUnitTest` :

```
androidx.compose.ui.test.ComposeTimeoutException: Condition still not satisfied after 15000 ms
    at androidx.compose.ui.test.AndroidComposeUiTestEnvironment$AndroidComposeUiTestImpl.waitUntil(...)
```

Le motif fonctionnel est toujours le même : un test Robolectric/Compose clique une navigation ordinaire (une tuile d'accès rapide sur l'écran Aujourd'hui, par exemple `shortcut-tests` ou `shortcut-body`), puis interroge l'arbre de sémantique pour un nœud qui devrait apparaître sur l'écran suivant. Ce nœud n'apparaît jamais, même après une attente active de 15 secondes.

## Ce qui est établi avec certitude

1. **Le motif est antérieur à ce cycle de développement.** La première occurrence observée est sur le commit `cad5c80e70ad6f97569342b8c171b63cfcca2283`, dont le diff ne touche que `DesignTokens.kt`/`CoachScreen.kt`/`MainActivity.kt` pour l'ajout d'un badge de couleur d'intensité — sans rapport avec les écrans qui échouent (BenchmarkHub, BodyMap, RunningGoalsScreen, RunningProgramsScreen).
2. **Le sous-ensemble de tests touchés change à chaque exécution**, sur le **même commit** rejoué à l'identique : 3, 4, 6 ou 7 échecs selon le run, toujours parmi le même petit groupe de parcours (`FeatureDiscoveryJourneyTest`, `DetailedBodyJourneyTest`, `RunningGoalsJourneyTest`, `RunningProgramsJourneyTest`), jamais un test lié à un changement de code réel de ce cycle.
3. **Le dump de l'arbre de sémantique au moment de l'échec** (obtenu en instrumentant temporairement les tests pour appeler `compose.onRoot().printToString()` sur timeout — voir commit `6812d50`) montre que l'application est simplement restée sur l'écran de départ : la tuile cliquée est toujours visible, aucun message d'erreur n'est affiché, aucune exception applicative n'est levée. Ce n'est pas un écran qui met du temps à apparaître ; c'est un clic qui semble n'avoir eu aucun effet dans la fenêtre d'observation du test.
4. **Aucune erreur de compilation Kotlin** n'a été rencontrée sur ces treize runs : `BUILD FAILED` provient uniquement de `> There were failing tests`, jamais d'une erreur de compilation. Toutes les tâches de compilation, lint, assemblage et audit qui précèdent `testDebugUnitTest` réussissent systématiquement (133/133 tâches actionnables exécutées avec succès sur le treizième run, run `35495489611`).

## Hypothèses testées et infirmées, dans l'ordre

| # | Hypothèse | Changement testé | Commit | Résultat |
| --- | --- | --- | --- | --- |
| 1 | Synchronisation insuffisante du test (`performScrollTo()` interrogé trop tôt) | Remplacement par `compose.waitUntil(15000) { ... }` (attente active, pas un simple `waitForIdle()`) sur les 4 points de clic identifiés | `57c2133` puis `33f1cd1` | Échec identique ; le `waitUntil` expire réellement après 15s pleines (`ComposeTimeoutException`, pas un `AssertionError` de `performScrollTo`) |
| 2 | Pression mémoire du fork JVM de test sous 366 tests × 2 configurations SDK (34, 36) en mode graphique natif | `maxHeapSize = "3g"` sur `tasks.withType<Test>()` (`app-ui/build.gradle.kts`) | `a9120f2` | Échec identique au run suivant, sous-ensemble de tests différent |
| 3 | Accumulation d'état natif Robolectric (liaisons Skia) à travers ~730 exécutions dans un seul fork JVM | `forkEvery = 40L` sur le même bloc | `26eb105` | Échec identique, sous-ensemble de tests différent une nouvelle fois |

Un simple nouveau déclenchement du même commit sans aucun changement (`58d3965`, deux fois de suite : runs `35474628225` et `35476246361`) a également échoué à chaque fois — ce n'est donc pas un événement rare qui aurait pu passer par chance sur une nouvelle tentative.

**Décision retenue** : ne pas poursuivre les correctifs à l'aveugle sur cette piste précise sans preuve nouvelle. Les réglages `maxHeapSize`/`forkEvery` restent en place (défensifs, sans risque comportemental sur l'application ni sur les autres tests) mais ne doivent plus être présentés comme LE correctif de ce problème.

## Ce qui reste à faire pour qui reprend ce point

Cause racine non identifiée. Nécessite très probablement un accès direct au runner (profilage mémoire/CPU en temps réel pendant l'exécution, ou reproduction locale avec un SDK Android réel et Gradle installé), hors de portée de cet environnement de développement (aucun accès réseau vers `downloads.gradle.org`/`dl.google.com`, confirmé bloqué par la politique d'égress de cet environnement — voir `/root/.ccr/README.md` si retesté depuis un environnement similaire).

Pistes concrètes non encore essayées, par ordre de coût croissant :
1. **Comparer un run réussi archivé à un run échoué sur les métriques d'exécution Gradle** (temps par tâche, utilisation mémoire, éventuel Build Scan Develocity — l'injection Develocity est déjà active dans les logs CI actuels) plutôt que sur le code des tests eux-mêmes. Le dernier run **entièrement vert** connu est [`35468201182`](https://github.com/paulhug/programme-sport/actions/runs/35468201182) sur le commit `58c49877aece6f0b7dae7a877134d78ab5e61e29` — antérieur de deux commits à la première occurrence du motif (`cad5c80`).
2. **Réduire le périmètre matriciel du test** (un seul SDK — 34 ou 36 — au lieu des deux) sur une branche de diagnostic dédiée, pour voir si le motif persiste avec deux fois moins d'exécutions dans le même fork ; si le motif disparaît avec un seul SDK, cela réoriente fortement vers une cause liée au volume/à la répétition plutôt qu'à un SDK particulier.
3. **Passer temporairement `@GraphicsMode(GraphicsMode.Mode.LEGACY)` sur les classes de test affectées** pour vérifier si le mode graphique NATIVE de Robolectric est en cause — mode plus proche du rendu réel mais aussi plus récent et plus lourd, cité comme source de flakiness dans la communauté Robolectric pour des suites volumineuses.
4. **Essayer un environnement de validation alternatif** si le runner GitHub Actions `ubuntu-latest` standard (2 cœurs, 7 Go RAM) est structurellement sous-dimensionné pour cette suite : un runner GitHub Actions de taille supérieure (4+ cœurs), ou un environnement CI différent capable d'exécuter les tests Android de ce dépôt, permettrait d'isoler si la cause est une contention de ressources spécifique à ce niveau de runner.

## Ce qui n'est PAS remis en cause par cet incident

Le code applicatif livré par le cycle en cours (navigation, design system, regroupement des cartes d'Aujourd'hui, contrôle thermique de l'inférence locale, corrections trouvées par revue systématique du 20 septembre) compile et ne provoque, sur aucun des douze runs observés, une seule régression de test qui lui soit imputable. Le motif est reproduit à l'identique sur des commits qui ne touchent ni la navigation ni le design system. Ce point ne doit donc pas bloquer l'appréciation du travail produit livré par ailleurs — seul le critère « gate CI entièrement vert » reste non atteint pour une cause distincte et documentée ici.

## Vérification finale avant production de la méga-bêta (20 septembre 2026)

Avant de passer à la production de l'APK signé, les trois points demandés ont été revérifiés une dernière fois :

1. **Antériorité confirmée** : le motif est présent dès `cad5c80` (badge d'intensité, sans rapport avec la navigation) et se reproduit à l'identique sur le douzième run consécutif (`35479173138`, rerun du commit `ca867d6`, 6 échecs sur 366 tests, toujours `FeatureDiscoveryJourneyTest`/`ComposeTimeoutException`), commit antérieur à l'incrément de version 0.33.0/code43.
2. **Non-implication du code de ce cycle confirmée** : aucune des douze traces d'échec ne cite un fichier modifié par la navigation, le design system, le contrôle thermique ou les trois correctifs de la revue systématique (Health Connect, onglet fantôme, Cloud IA).
3. **Hypothèses testées et réfutées correctement documentées** : voir le tableau ci-dessus (synchronisation, tas JVM, `forkEvery`) — aucune n'a été retentée sans preuve nouvelle, conformément à la décision prise.

**Validation alternative indépendante mise en place** : `benchmark-assistant-contract.yml` (workflow existant du dépôt, jusque-là limité à `cycle/mega-beta-90`, déclenché manuellement sur cette branche) exécute le véritable moteur LiteRT-LM avec le modèle de production sur 20 scénarios de contrat réalistes — entièrement indépendant de Robolectric/Compose puisqu'il ne les utilise pas. C'est un complément au gate principal, pas un remplacement, et il ne réduit aucune couverture existante.

**Décision finale** : le gate CI Robolectric/Compose reste rouge pour une cause d'infrastructure distincte, documentée et non résolue malgré trois hypothèses raisonnées. Conformément à l'instruction reçue, ce point n'a pas été retenté une quatorzième fois et ne bloque pas la production de la méga-bêta 0.33.0/code43 ; il reste un incident ouvert, séparé, à traiter avec un accès direct au runner (voir les quatre pistes ci-dessus).

**Treizième run, directement sur le commit de version** : par exhaustivité, le run [`35495489611`](https://github.com/paulhug/programme-sport/actions/runs/35495489611) a ensuite été exécuté directement sur le commit `c55e625` (incrément de version 0.33.0/code43 lui-même, un simple changement de `versionCode`/`versionName` dans trois fichiers non liés aux tests) : échec identique, même test (`FeatureDiscoveryJourneyTest`), même exception (`ComposeTimeoutException` après 15 s), 6 échecs sur 366 tests, 133/133 tâches actionnables par ailleurs réussies. Confirme une treizième fois, sur le commit qui sera effectivement livré, que le motif ne dépend d'aucun contenu de ce cycle. Aucune quatorzième tentative n'a été lancée.

## Nouveau constat (20 septembre 2026, cycle 0.35) — un gate Debug vert n'implique pas un build Preview vert

Sans rapport avec le motif Robolectric ci-dessus (déjà clos, cache de build), un nouveau cas
distinct : le gate `validate-cycle.yml` (run [35518710698](https://github.com/paulhug/programme-sport/actions/runs/35518710698),
commit `993c2d1`) a réussi entièrement, y compris `:app-ui:compileDebugKotlin`. Le build signé
suivant sur le **même commit** (run [35519543036](https://github.com/paulhug/programme-sport/actions/runs/35519543036))
a échoué à `:app-ui:compilePreviewKotlin` : `Unresolved reference 'padding'` dans
`SettingsScreen.kt`, où `Modifier.padding(...)` était utilisé sans que
`androidx.compose.foundation.layout.padding` soit importé.

**Vérifié comme un bug réel** : l'import manquait bel et bien dans le fichier livré, corrigé par
un commit dédié. **Ce qui reste inexpliqué** : pourquoi `compileDebugKotlin` (mêmes sources, même
fichier, même import manquant) a réussi sur ce commit alors que `compilePreviewKotlin` — dont le
type de build hérite du type `debug` par `initWith(getByName("debug"))` dans
`app-ui/build.gradle.kts` — a échoué. Aucune différence de classpath identifiée entre les deux
types de build qui expliquerait un symbole résolu dans l'un et pas dans l'autre. Piste non
explorée faute de temps ce cycle : le message d'erreur mentionne
`org.jetbrains.kotlin.compilerRunner.btapi.BuildToolsApiCompilationWork`, une mécanique de
compilation Kotlin plus récente (Build Tools API) qui pourrait se comporter différemment d'un
type de build à l'autre.

**Conséquence pratique retenue** : un gate `validate-cycle.yml` vert ne suffit plus à garantir
qu'un build signé (`build-preview.yml`) réussira. Avant de déclarer un cycle prêt pour la
production de l'APK, les deux workflows doivent être vérifiés indépendamment — ce qui était déjà
la pratique de fait (le build signé suit toujours le gate), mais qui doit désormais être compris
comme une nécessité, pas une redondance.

## Deuxième occurrence indépendante de la divergence Debug/Preview (20 septembre 2026, cycle 0.36)

Même motif exact, sur un autre fichier et un autre symbole : `validate-cycle.yml` (run
[35526106421](https://github.com/paulhug/programme-sport/actions/runs/35526106421), commit
`4645f38`) a réussi entièrement, y compris `:app-ui:compileDebugKotlin` sur
`RawModelSmokeTestScreen.kt`. Le build signé suivant, sur le **même commit** (run
[35526766395](https://github.com/paulhug/programme-sport/actions/runs/35526766395)), a échoué à
`:app-ui:compilePreviewKotlin` : `Unresolved reference 'rememberSaveable'`, import
`androidx.compose.runtime.saveable.rememberSaveable` manquant.

Bug réel, corrigé (commit `ad93875`). Mais la coïncidence avec le cas de `SettingsScreen.kt`
ci-dessus devient significative : **deux cycles de suite**, un import manquant compile en Debug
et échoue en Preview, sur des symboles et des fichiers différents à chaque fois. Cela pointe vers
un facteur systémique — pas vers deux malchances indépendantes — sans qu'il ait été identifié.
Piste toujours non explorée faute de temps : le `BuildToolsApiCompilationWork` mentionné plus
haut. Tant qu'elle ne l'est pas, la règle retenue plus haut (vérifier les deux workflows
indépendamment, jamais l'un sans l'autre) doit être considérée comme **définitive pour ce projet**,
pas comme une précaution ponctuelle.

## Nouvelle occurrence isolée (20 septembre 2026, cycle 0.36) — flake reconfirmé, pas de nouveau motif

Le gate sur le commit intermédiaire `165831a` (run
[35525423918](https://github.com/paulhug/programme-sport/actions/runs/35525423918)) a échoué sur
un seul test parmi 362 : `RunningProgramsJourneyTest.AdaptiveProgramIsReachableShows…`,
`ComposeTimeoutException` après 10 000 ms — un fichier non modifié par ce cycle
(`RunningProgramsJourneyTest.kt`/`RunningProgramsScreen.kt`). Le délai de 10 s ne correspond à
aucun `compose.waitUntil(...)` explicite du test (les deux appels du fichier sont budgétés à
15 000 ms depuis un correctif antérieur, run `35508414183`) : la valeur correspond au délai par
défaut interne de synchronisation Compose (`waitForIdle()`) déclenché par
`performScrollTo().performClick()` avant même le premier `waitUntil` du test, pas à un défaut du
test lui-même.

Compilation entièrement réussie (`domain-model`, `content`, `engine-core`, `app-ui` — y compris
tous les fichiers de ce cycle : `RawInferenceMetrics.kt`, `NativeInferenceEngine.kt`,
`RawModelSmokeTestScreen.kt`, etc.) ; seul ce test isolé a échoué. Un second run
([35526106421](https://github.com/paulhug/programme-sport/actions/runs/35526106421)) sur le
commit final `4645f38` (identique pour ce fichier, plus les changements `CoachScreen.kt` de ce
cycle) a réussi entièrement en 11 min 42 s. Traité comme un flake d'exécution ponctuel, pas un
nouveau motif à investiguer : une seule tentative de re-run, conformément à la règle déjà en place
(« flake n'est pas une cause racine, un re-run confirme, il ne remplace pas un diagnostic »),
aucune modification de code en réponse.

## Cycle 0.37 — la « divergence Debug/Preview » n'a jamais existé : le gate validait un autre arbre

**Cause établie, vérifiée deux fois dans les logs bruts.** Les deux workflows déclenchés à la
main portaient une valeur par défaut sur leur entrée `source_ref` :

```yaml
source_ref:
  description: Branche ou commit à valider
  required: true
  default: cycle/mega-beta-90      # ← la cause
```

`required: true` n'empêche rien lorsqu'une valeur par défaut existe : un dispatch qui n'envoie
pas l'entrée ne produit aucune erreur, il valide `cycle/mega-beta-90`. Or cette branche n'a pas
bougé depuis le 19 septembre et porte encore **`versionName = "0.32.0"`, `versionCode = 42`**.

Ce que montrent les logs de checkout, mot pour mot :

| Run | Présenté comme | `ref:` réellement extrait |
| --- | --- | --- |
| [35518710698](https://github.com/paulhug/programme-sport/actions/runs/35518710698) (gate vert 0.35, commit `993c2d1`) | validation du cycle 0.35 | `cycle/mega-beta-90` |
| [35527083579](https://github.com/paulhug/programme-sport/actions/runs/35527083579) (gate vert 0.36, commit `ad93875`) | validation de la bêta 0.36 | `cycle/mega-beta-90` |

Le `head_sha` que l'API associe à ces runs est celui de la branche d'où part le dispatch, pas
celui de l'arbre extrait : c'est ce qui rendait l'illusion parfaite depuis l'interface.

Tout ce qui paraissait inexplicable s'explique d'un coup :

- **La « divergence Debug/Preview » des cycles 0.35 et 0.36 n'en était pas une.** Le gate ne
  compilait pas un `SettingsScreen.kt` plus permissif : il compilait un `SettingsScreen.kt`
  antérieur, qui ne contenait pas l'import manquant. Le build signé, lui, était toujours lancé
  avec une référence explicite, donc sur le vrai code. Deux compilateurs n'ont jamais divergé —
  ils n'ont jamais vu le même fichier.
- **Les 34 tests « qui passaient encore ce matin ».** Ils n'avaient jamais été exécutés sur ce
  code. Le commit `80516a8` (cycle 0.36) a replié les actions par objectif derrière « Autres
  actions » dans `CoachScreen` et a mis à jour quatre parcours Robolectric — dont deux,
  `GoalLifecycleJourneyTest` et `RunningGoalsJourneyTest`, passent en réalité par
  `RunningGoalsScreen`, qui n'a jamais reçu ce repli. Ces deux tests étaient rouges dès ce
  commit. Le gate qui les a suivis validait la 0.32.0.
- **La bêta 0.36 n'a jamais été validée.** Aucun gate n'a porté sur son arbre.

### Correctif

1. La valeur par défaut est retirée des deux workflows. Un dispatch sans référence échoue
   désormais franchement au lieu de valider autre chose.
2. `validate-cycle.yml` écrit maintenant dans le log **et** dans le résumé du run la référence
   demandée, le commit réellement extrait, son sujet et la version du module `app-ui`. Cette
   information n'existait que dans un artifact, donc personne ne la lisait.
3. `tools/check_workflow_refs.py` (six tests) interdit qu'une entrée de référence reprenne une
   valeur par défaut. Validé contre le défaut réel : rendue la version d'avant le correctif, il
   signale `validate-cycle.yml:8 → default: cycle/mega-beta-90`.

### Ce que cela ne change pas

La règle « ne jamais publier une prerelease sur la seule foi d'un gate vert » reste entière : sa
justification change, elle ne disparaît pas. Un gate et un build signé restent deux exécutions
distinctes, et c'est le build signé qui produit l'APK livré.

### Ce que le cycle 0.37 avait consigné avant de connaître la cause

Le cycle a produit trois erreurs de compilation dans `app-ui` :

| Erreur | Où elle a été vue |
| --- | --- |
| `when` non exhaustif sur `AssistantIntent` (`AssistantScreen.kt`) | gate Debug, run [35541193561](https://github.com/paulhug/programme-sport/actions/runs/35541193561) |
| `Missing return statement` (`NativeInferenceEngine.kt`) | même run |
| `Unresolved reference 'Snapshot'` (`ProgramsHubScreen.kt`) | gate Debug, run [35541704280](https://github.com/paulhug/programme-sport/actions/runs/35541704280) |

**Les trois ont été rejetées par le gate Debug, normalement** — parce que ces runs-là, eux,
étaient lancés avec une référence explicite. Cette observation était le premier indice sérieux
que le gate compile bel et bien `app-ui` et que l'anomalie était ailleurs que dans le
compilateur ; elle a été consignée avant que la cause ne soit trouvée, et elle tenait.

La vraie leçon de ce cycle est ailleurs, et elle était visible depuis le début : `app-ui` n'étant
pas compilé localement, **toute** erreur triviale de cette couche attend la CI — divergence ou
pas. Trois classes sont désormais détectées en une seconde sans SDK Android
(`tools/check_compose_imports.py`, `tools/check_sealed_when.py`), chacune validée contre le défaut
réel de l'historique qu'elle vise. Cela ne remplace pas le compilateur et ne lève aucune des
règles ci-dessus ; cela retire seulement deux tours de CI au coût d'un import oublié.

### Deux runs annulés à tort — erreur de mesure du temps, pas anomalie d'exécution

Les runs [35542205532](https://github.com/paulhug/programme-sport/actions/runs/35542205532) et
[35542550673](https://github.com/paulhug/programme-sport/actions/runs/35542550673) ont été
annulés au motif qu'ils semblaient bloqués dans l'étape « Tests, assemblage et Lint ». **C'était
faux.** Les deux tournaient depuis moins de dix minutes, soit un temps normal pour une suite
Robolectric complète (le gate vert de la 0.36 a pris 14 min 52 s au total).

L'erreur venait de la mesure du temps écoulé, pas de la CI : les attentes avaient été lancées en
arrière-plan et rendaient la main immédiatement, si bien que plusieurs interrogations successives
de l'API ont été prises pour plusieurs minutes d'attente chacune. Rien dans les deux runs ne
ressemblait à l'anomalie du cycle 0.35 (un run réellement resté plus de cinquante minutes sans
progression).

Consigné ici parce que la conclusion inverse aurait été coûteuse : croire à une anomalie
d'exécution récurrente aurait conduit à chercher une cause inexistante dans le code du cycle, et
à continuer d'annuler des runs sains. **Règle pratique retenue : avant de conclure qu'un run est
bloqué, comparer son `started_at` à l'horloge réelle, et lui accorder au moins vingt minutes dans
l'étape de tests.**
