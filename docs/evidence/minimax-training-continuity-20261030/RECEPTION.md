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

## 3. Fichiers de production modifiés

| Fichier | Nature |
| --- | --- |
| `engine-core/src/main/kotlin/com/programmesport/RouteAlternativeSearch.kt` | `Budget` : `stopped` global, `legRefused` borné au tronçon, `beginLeg()` |
| `connectors/src/main/kotlin/com/programmesport/RouteService.kt` | `variants()` refuse le tronçon (`legRefused`), plus le calcul entier ; `computeItinerary` ouvre chaque tronçon (`beginLeg()`) |
| `connectors/src/test/kotlin/com/programmesport/RouteAlternativeIntegrationTest.kt` | test de non-régression |

Aucun écran, aucun composant, aucune couleur, aucune police, aucun schéma, aucune politique de
sauvegarde, aucune permission, aucun paramètre de signature, aucune clé : **hors de ces périmètres**.

## 4. Limites explicites

* **Aucun émulateur** : le sandbox n'a pas de `/dev/kvm` (0 drapeau de virtualisation). Les tests
  instrumentés (`androidTest`) sont **non exécutés** ; seule la famille hôte (JVM + Robolectric) est qualifiée.
* **Aucun appareil physique, aucun Galaxy, aucun TalkBack réel** : rien de physique n'est revendiqué.
* **Aucune APK, aucune Release, aucune fusion `main`, aucune signature, aucun secret** : hors mandat.
* **Les tests instrumentés ne sont pas rejoués** ; leur compilation n'est pas qualifiée ici non plus.
* Le seul correctif livré est celui démontré ci-dessus : un seul défaut reproduit, un seul correctif,
  une preuve avant/après. Aucun chantier parallèle n'a été ouvert.

## 5. Documents de reprise

* [SHAS.json](SHAS.json) — base, branche, SHA, arbre, empreintes des fichiers modifiés.
* [TESTS.json](TESTS.json) — tests réellement exécutés, compte par module, avant/après.
* [REPRODUCTION.md](REPRODUCTION.md) — commandes exactes.
* [PERFORMANCE.md](PERFORMANCE.md) — ressources du banc et limites mémoire rencontrées.
