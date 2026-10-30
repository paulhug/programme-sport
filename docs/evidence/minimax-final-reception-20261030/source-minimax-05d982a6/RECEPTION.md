# Programme Sport 2027 — continuité de l'entraînement, lot MiniMax

Reçu du 30 octobre 2026. Branche de mission : **`minimax/training-continuity-20261030`**, issue de
la branche de convergence **`codex/integration-experience-190-20261027`**.

## 1. Point de départ vérifié

| Élément | Valeur |
| --- | --- |
| Base (convergence) | `codex/integration-experience-190-20261027` @ `21e629feeecd71e37036f60b94690ab37b106e4e` |
| PR de convergence | #209 (brouillon, HEAD de réception identique au SHA ci-dessus) |
| Branche de mission | `minimax/training-continuity-20261030`, créée **depuis** le SHA de réception |
| Cible de la PR | `codex/integration-experience-190-20261027` — jamais `main` |

Le HEAD de la branche de convergence a été relu avant toute écriture : `21e629feeecd71e37036f60b94690ab37b106e4e`,
identique au SHA de réception de la PR #209. `main` (`6ee2667334388ebfe9e76425cd7f994ee133f715`) n'a
servi qu'à l'amorçage du banc et n'a reçu aucune modification.

### Provenance exacte de la source locale

Le transport Git natif n'ayant aucune authentification dans cet environnement, la source a été
reconstituée par l'App GitHub (lecture seule) puis **vérifiée blob par blob** :

* **8 612 blobs** énumérés, **8 612 téléchargés**, **8 612/8 612 SHA-1 git identiques** à l'API, zéro écart, zéro fichier surnuméraire ;
* modes de fichiers repris de l'arbre amont (33 exécutables) ;
* l'arbre reconstruit `8fbc41b0c1362dde72fb99bb6b2af431745b37cb` **existe dans le dépôt amont** (un SHA fictif est refusé par l'API) : contenu, modes et ensemble de fichiers sont donc **bit-identiques** à l'arbre de la convergence.

Le commit local ne porte pas le SHA amont parce que l'API n'expose pas les en-têtes complets du commit
(parent, signature) ; l'**arbre** est identique, c'est ce qui est vérifié et Published.

## 2. Défaut corrigé — un tronçon indisponible effaçait les tronçons suivants

### Constat

`RouteOrderedServiceTest.aSuccessfulLaterLegRemainsAPartialRouteWithItsOwnOrigin` est **rouge** sur
la branche de convergence :

```
expected:<READY> but was:<FAILED>
connectors/src/test/kotlin/com/programmesport/RouteOrderedServiceTest.kt:91
```

Le test est **synthétique** (service de cartographie simulé, aucun réseau) : l'échec ne vient donc pas
de l'environnement. Il est **déterministe** : 6 cas de la classe, 1 rouge, reproduit à l'identique.

### Cause racine

`RouteAlternativeSearch.Budget` portait un drapeau `stopped` unique, partagé par tous les tronçons
d'un itinéraire. Dans `RouteService.variants()`, ce drapeau **refusait le tronçon lui-même** :

```kotlin
if (alternativeBudget.stopped) return RouteVariantSearch.interpret(
    request, plan, emptyList(), at, RouteVariantSearch.Stop.INTERRUPTED,
)
```

Or le tronçon dont la requête primaire est indisponible appelle `alternativeBudget.stop()`. Conséquence :
**le premier tronçon en échec rendait tous les suivants incalculables, sans même une tentative.**
Un itinéraire partiellement servi perdait ses tronçons réussis — exactement ce que le contrat du
30 octobre décrit : « un tronçon ultérieur réussi reste une route partielle avec sa propre origine ».

### Origine

* `5f1fcaf8` (20 octobre 2026, « Fix partial itinerary publication ») : le test qui fixe ce contrat.
* `bd5158410` (26 octobre 2026, « feat(routes): receive bounded L6 alternatives with shared transport
  guards ») : introduction du budget partagé et du refus précoce — **régression** du comportement du 20 octobre.
* La CI active de la branche (`codex-convergence-candidate.yml`) n'exécute que
  `:domain-model:test --tests 'com.programmesport.healtharchive.*'` : le gate `:connectors:testDebugUnitTest`
  n'y passe pas. Le rouge est donc resté invisible depuis le 26 octobre.

### Correctif

Deux portées sont désormais distinctes dans `RouteAlternativeSearch.Budget` :

* `stopped` — **global** : plus aucune demande d'alternative pour ce calcul ; la deadline partagée reste close.
* `legRefused` — **borné au tronçon** : le tronçon qui a observé la réponse hostile refuse sa propre requête.

`computeItinerary` appelle `beginLeg()` avant chaque tronçon : un tronçon suivant tente sa propre
requête primaire, tandis que le budget d'alternatives (nombre de demandes et deadline) reste partagé
et fermé. Les garde-fous existants sont inchangés : une géométrie refusée n'est jamais publiée,
une réponse hostile (timeout, 429, 5xx) ferme la recherche d'alternatives pour tout le calcul.

### Tests

| Test | Avant | Après |
| --- | --- | --- |
| `RouteOrderedServiceTest.aSuccessfulLaterLegRemainsAPartialRouteWithItsOwnOrigin` | **rouge** | vert |
| `RouteAlternativeIntegrationTest.aHostileLegClosesTheAlternativeSearchWithoutRefusingTheNextLegPrimaryRequest` (nouveau) | — | vert |
| `RouteAlternativeIntegrationTest` (8 cas, dont `hostileAlternativeStopsAllLaterLegSearches`, `threeAdditionalRequestsAreSharedAcrossLegs`, `sharedTwentySecondDeadlineCannotRestartForAnotherLeg`, `interruptedPrimaryProbeNeverRestartsAsAnAlternative`) | vert | vert |

Le nouveau test verrouille les deux propriétés à la fois : le tronçon suivant émet **sa** requête
primaire, et **aucune** requête d'alternative (`alternativeidx=1`, `nogos=`) n'est envoyée après la
réponse hostile.

## 3. Second constat — un test rouge dans le gate `app-ui`, porté par le fuseau de la machine

### Constat

`app-ui/src/test/kotlin/com/programmesport/adaptive/ConvergenceBindingsTest.kt` —
`planningAdapterKeepsEngineReportAndJournalExactly` est **rouge** sur la branche de convergence :

```
expected:<SimulationReport(now=…, zoneId=UTC, …)> but was:<SimulationReport(now=…, zoneId=Etc/UTC, …)>
```

La seule différence entre les deux rapports est l'**alias de fuseau** : `UTC` et `Etc/UTC` désignent le
même décalage, mais pas le même `ZoneId`.

### Attribution — ni le banc, ni le correctif des routes

1. Le diff de la mission (`git diff 86283bd..HEAD --name-only`) ne touche ni `ConvergenceBindings.kt`,
   ni `TrajectorySimulator.kt`, ni ce test : aucun chemin de fuseau n'est modifié.
2. Le même test **passe** quand la JVM de test reçoit `-Duser.timezone=UTC` (`BUILD SUCCESSFUL`,
   4 cas de la classe exécutés) : l'échec est entièrement porté par la **zone par défaut de la machine**.
3. Le conteneur du banc a `Etc/UTC` comme zone par défaut. Une machine de développement en
   `Europe/Paris` échouerait de la même façon (alias différent) ; un conteneur `TZ=UTC` Exposant
   l'alias `Etc/UTC` échoue aussi. Le rouge ne dépend pas du code modifié.

### Cause racine — deux conventions de repli distinctes, comparées à tort

* Le moteur : `TrajectorySimulator.Settings.planningZoneId()` → `timeZoneId ?: "UTC"`. Ce repli est
  **voulu et verrouillé** par `TrajectorySimulatorV2Test` (`assertEquals("UTC", emptyReport.zoneId)`) :
  le moteur reste déterministe, indépendant de l'appareil.
* L'adaptateur applicatif : `TrajectoryBinding.facts()` → `timeZoneId ?: ZoneId.systemDefault().id`.
  C'est la convention de l'application, appliquée à dix endroits (`Timeline2027`, `SelfHost2027`,
  `HomeWidget2027`, `SportPlanningBinding`, `SessionSwitchHost`, `TrajectorySimulationPanel`, …) :
  le jour civil est celui de l'écran.

Le test comparait le moteur appelé **avec** `timeZoneId = null` à l'adaptateur appelé **avec** la zone
résolue de l'écran : il comparait deux entrées différentes. Le rouge ne signalait pas une régression
du portage, mais l'absence de zone déclarée dans la base en mémoire du test.

### Correctif

Le test compare maintenant le moteur et l'adaptateur **sur les mêmes faits** :

```kotlin
val facts=TrajectoryBinding.facts(snapshot)
val direct=TrajectorySimulator.simulate(pack,SimulationRequest(facts,hypotheses,now,14))
val bound=TrajectoryBinding.simulate(pack,snapshot,now,hypotheses)
assertEquals(direct,bound)
```

`SimulationFutureAdapter.read` est relu avec ces mêmes faits, pour que la comparaison des bras et des
objectifs porte sur le même rapport.

**Aucun code de production n'est modifié** : ni le repli du moteur, ni celui de l'application, ni
aucune donnée, aucune garantie, aucun écran, aucun composant. Le test redevient vert **sur toute
machine**, quel que soit son fuseau par défaut.

## 4. Troisième constat — le Copilote perdait le retour vers l'objet qu'il venait de questionner

### Constat

Sur la branche de convergence, `IntelligenceJourneyTest` est **rouge sur 4 cas** :

```
IntelligenceJourneyTest > aMuscleIsQuestionedInPlaceAndTheCopilotReturnsToIt FAILED
    java.lang.AssertionError: assistant-origin-back : toujours faux après 30000 ms.
```

Les variantes `darkLens` et `largeLens` exécutent le même parcours et échouent de même, plus :

```
IntelligenceJourneyTest > anEmptyJournalKeepsTheBriefQuietAndTheOrbCalmWithoutAnyModel FAILED
    java.lang.AssertionError: Failed: assertExists.
    Reason: Expected exactly '1' node but could not find any node that satisfies: (TestTag = 'timeline-futures-pending')
```

### Attribution — deux régressions de la convergence, pas des artefacts du banc

1. **Elles étaient vertes au SHA de réception.** `docs/evidence/functional-convergence-20261027/qualification-final.json`
   enregistre `IntelligenceJourneyTest` : **9 tests, 0 échec, 0 erreur**, avec
   `aMuscleIsQuestionedInPlaceAndTheCopilotReturnsToIt` et
   `anEmptyJournalKeepsTheBriefQuietAndTheOrbCalmWithoutAnyModel` en `passed`. La réception le formule :
   « Gastrocnémien → Demander → calcul → Copilote → source | `IntelligenceJourneyTest`, modèle absent,
   **identité et retour contrôlés** ».
2. **Elles sont rouges au HEAD de convergence** `21e629f`. L'écart est donc introduit **entre le SHA de
   réception et le HEAD de convergence**.
3. **Déterministes et hors réseau** : reproduits à l'identique sur JVM neuf, isolément, sans aucune
   activité réelle — aucun timeout réseau, aucun `OutOfMemoryError` dans ces cas.

### Cause racine n°1 — le bandeau d'origine est devenu un élément de liste paresseuse

`AssistantOriginBanner` porte le bouton « Revenir » vers l'objet questionné (muscle, exercice, série,
séance, itinéraire). Le refonte de la zone de conversation a déplacé ce bandeau de la zone statique
vers l'**en-tête lazy** du fil :

```kotlin
header = {
    if (scrollingNavigation) navigation()
    WeekReviewEntry()
    origin?.let { AssistantOriginBanner(it) }      // élément de la LazyColumn
    ...
}
```

Un en-tête de liste paresseuse est **disposé** dès que la réponse fait défiler la liste. Le bouton
« Revenir » disparaît alors de l'arbre de sémantique : **l'utilisateur perd le retour vers l'objet qu'il
vient de questionner** — la continuité même du questionnement.

Les auteurs avaient anticipé exactement ce cas pour la mesure de santé, dans le même écran :

```kotlin
// Returning to the source is navigation, not conversation content. Keep the
// existing action available when a long answer disposes the lazy header.
if (initialContext?.healthMetric != null) TextButton(dismiss, Modifier.testTag("assistant-return-health")) {
    Text("Retour à la mesure et à sa source")
}
```

…mais **le repli n'a pas été fait pour l'origine générique**.

**Commit responsable** : `b044e97b1f37fbdfa88a27c11074bf18b6f1797c` (28 octobre 2026, « fix(android): keep
Copilot composer above IME and retain conversation »). Vérifié par relecture de la source à chaque
SHA : à `e26c1a5e3f` (28 octobre, 10 h 56) le bandeau est encore hors de l'en-tête ; à `b044e97b1f`
(28 octobre, 16 h 16) il est dedans. Le reçu P6 confirme que `AssistantScreen.kt` est resté hors de
son propre delta : la régression vient bien de cette refonte de zone de conversation.

### Correctif n°1

Le bandeau d'origine remonte dans la lambda `navigation`, rendue **exactement une fois** — statiquement
en portrait, dans l'en-tête en paysage court :

```kotlin
origin?.let { AssistantOriginBanner(it) }
```

Un seul nœud, toujours composé, toujours atteignable : la disposition retrouve celle qualifiée au SHA
de réception. Aucun changement de garantie, de donnée, de palette ni de parcours.

### Cause racine n°2 — une attente de test devenue obsolète après le raccordement P6

Le nœud `timeline-futures-pending` portait le texte « Le simulateur « Et si » n'est pas encore relié à
cette version : aucune trajectoire hypothétique n'est dessinée. » Il n'apparaît plus, parce que le
simulateur **est** maintenant relié (P6) : la section AVENIRS affiche le panneau de simulation, et
`Futures` ne réserve ce texte qu'à l'absence de tout contenu de simulation :

```kotlin
if(simulationContent!=null) simulationContent()
else if (arms.size >= 2) FuturesCompare2027(arms)
else if (scene.projections.isEmpty()) Text(LifeTimeline.P6_PENDING_FR, … testTag("timeline-futures-pending"))
```

Le reçu P6 atteste le raccordement : « La chaîne intention typée → SimulationRequest →
TrajectorySimulator → SimulationReport → SimulationFutureAdapter → FutureArm → FuturesCompare2027 est
raccordée dans les deux vrais hôtes. »

La garantie que ce texte portait — *aucune trajectoire hypothétique n'est dessinée* — est désormais
portée par le panneau lui-même : « Choisissez des hypothèses puis lancez le calcul. **Aucun avenir n'est
calculé automatiquement.** »

### Correctif n°2

L'assertion vise désormais la surface réelle, et **elle est renforcée** — deux nœuds au lieu d'un, dont
la garantie « rien n'est calculé automatiquement » :

```kotlin
compose.onNodeWithTag("simulation-panel").assertExists()
compose.onNodeWithTag("simulation-idle").assertExists()
```

Aucune assertion métier n'est retirée : l'ancien texte n'était plus atteignable parce que le produit a
progressé, et la garantie qu'il portait est désormais vérifiée à l'endroit qui l'exprime.

## 5. Fichiers modifiés

### Code de production

| Fichier | Nature |
| --- | --- |
| `engine-core/src/main/kotlin/com/programmesport/RouteAlternativeSearch.kt` | `Budget` : `stopped` global, `legRefused` borné au tronçon, `beginLeg()` |
| `connectors/src/main/kotlin/com/programmesport/RouteService.kt` | `variants()` refuse le tronçon (`legRefused`), plus le calcul entier ; `computeItinerary` ouvre chaque tronçon (`beginLeg()`) |
| `app-ui/src/main/kotlin/com/programmesport/adaptive/AssistantScreen.kt` | bandeau d'origine hors de l'en-tête paresseuse du fil : le bouton « Revenir » reste atteignable |

### Tests

| Fichier | Nature |
| --- | --- |
| `connectors/src/test/kotlin/com/programmesport/RouteAlternativeIntegrationTest.kt` | test de non-régression (tronçon suivant) |
| `app-ui/src/test/kotlin/com/programmesport/adaptive/ConvergenceBindingsTest.kt` | comparaison moteur / adaptateur sur les mêmes faits (fuseau) |
| `app-ui/src/test/kotlin/com/programmesport/adaptive/IntelligenceJourneyTest.kt` | surface « Et si » du Fil : le panneau réel et la garantie « rien n'est calculé automatiquement » |

Aucun écran, aucun composant, aucune couleur, aucune police, aucun schéma, aucune politique de
sauvegarde, aucune permission, aucun paramètre de signature, aucune clé : **hors de ces périmètres**.
Aucun workflow de CI n'est modifié.

## 6. Limites explicites

* **Aucun émulateur** : le sandbox n'a pas de `/dev/kvm` (0 drapeau de virtualisation). Les tests
  instrumentés (`androidTest`) sont **non exécutés** ; seule la famille hôte (JVM + Robolectric) est qualifiée.
* **Aucun appareil physique, aucun Galaxy, aucun TalkBack réel** : rien de physique n'est revendiqué.
* **Aucune APK, aucune Release, aucune fusion `main`, aucune signature, aucun secret** : hors mandat.
* **Les tests instrumentés ne sont pas rejoués** ; leur compilation n'est pas qualifiée ici non plus.
* **Trois constats, chacun reproduit et attribué avant/après.**
  1. **F1 — correctif de production** : un tronçon indisponible effaçait les tronçons suivants
     (continuité de l'itinéraire).
  2. **F2 — correction de test** : aucun défaut produit démontré ; le test comparait deux entrées
     différentes et échouait selon le fuseau par défaut de la machine.
  3. **F3 — correction de production et de test** : le Copilote perdait le bouton « Revenir » vers
     l'objet questionné dès que la réponse était longue (le bandeau d'origine était devenu un élément
     de liste paresseuse), et une attente de test avait été dépassée par le raccordement P6.
* Le correctif F1 touche le moteur d'itinéraire ; F3 touche la seule disposition d'un bandeau de
  l'Assistant, restituée à l'identique de l'état qualifié au SHA de réception. Aucun écran, aucune
  palette, aucune typographie, aucun parcours, aucune donnée, aucune garantie n'est redessiné.
* Aucun chantier parallèle n'a été ouvert : ni nouvelle fonctionnalité, ni refonte d'interface, ni
  changement de convention de fuseau dans le moteur ou dans l'application.
* **La disposition du bandeau d'origine reste une décision d'Experience** : le correctif F3 ne fait que
  restaurer l'emplacement qualified au SHA de réception, pas en choisir un nouveau.

## 7. Documents de reprise

* [SHAS.json](SHAS.json) — base, branche, SHA, arbre, empreintes des fichiers modifiés.
* [TESTS.json](TESTS.json) — tests réellement exécutés, compte par module, avant/après.
* [REPRODUCTION.md](REPRODUCTION.md) — commandes exactes.
* [PERFORMANCE.md](PERFORMANCE.md) — ressources du banc et limites mémoire rencontrées.
