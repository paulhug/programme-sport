# Causes vérifiées pendant la réception

## Routage MiniMax

Le delta publié contient **deux fichiers de production**, un test et quatre fichiers de preuve (le texte de PR annonce trois fichiers de production). Aucun travail d'entraînement local non publié n'est reçu. `RouteService.kt`, `RouteAlternativeSearch.kt` et le test d'intégration sont identiques au checkpoint `731429d8`.

Le budget distingue arrêt global des alternatives et refus du tronçon courant. `beginLeg()` ne rétablit ni demandes restantes ni échéance partagée ; il autorise seulement la requête primaire du tronçon suivant. Les géométries refusées restent refusées. Les tests du plafond de trois demandes supplémentaires, de l'échéance partagée de vingt secondes et des réponses hostiles sont conservés et passent. Le cas `aSuccessfulLaterLegRemainsAPartialRouteWithItsOwnOrigin`, précédemment rouge sur la centrale, passe dans les 199 tests connectors. Son ancien rouge reste dans le dossier Outdoor importé sans modification et dans le journal CI GLM référencé ici.

## Équivalence GLM : recul de minuit

L'objet `ReferenceChapters` est identique octet pour octet à l'objet `Chapters` de la centrale, après le seul renommage. Les quatre fichiers de tests/oracle GLM restent identiques à `4dc973e8`.

Contre-exemple indépendant : `America/Goose_Bay`, 1er novembre 2009, instants UTC 02:50, 03:00, 03:30 et 04:30. Les dates locales sont successivement **31 octobre, 1er novembre, 31 octobre, 1er novembre**. Les instants triés n'impliquent donc pas des jours locaux ordonnés. La recherche binaire publiée attribuait trois faits à octobre et un à novembre ; le filtre historique en attribue deux à chaque mois. Distances et durées mensuelles divergeaient également, tandis que le total annuel restait quatre : une vérification du seul total aurait manqué ce défaut.

Le XML rouge est conservé dans `development/RED-midnight-rollback.xml`. Le correctif garde l'indexation GLM lorsque `daysIncreasing` est vrai et reprend le filtre stable historique sinon. Même ordre des faits, aucun changement de politique des chapitres, du corps estimé, des seuils ou des textes ; oracle et assertion entière inchangés. La nouvelle contre-épreuve puis les 484 tests experience-2027 passent.

## CI GLM : checkout, test et heuristique distincts

- Run 41073613986 : échec de checkout, le SHA abrégé `4dc973e8` n'était pas une branche/tag résoluble par l'action. Aucun test ni build exécuté. La réception utilise le SHA complet et vérifie le checkout exact.
- Run 41074194073 : checkout du bon SHA, puis ancien échec de route partielle. L'assemblage app-ui et Lint n'étaient pas reçus. Le contrôle d'imports exécuté ensuite signale trois formes présentes sur la centrale et non introduites par le delta GLM.
- `Ask2027.kt` utilise le membre `AwaitPointerEventScope.withTimeoutOrNull`, sans import de coroutine requis. `this.` explicite le même récepteur de geste ; un import de l'extension coroutine ne serait pas une réparation équivalente du scope de suspension restreint.
- `HealthArchiveBackfill.kt` appelle les méthodes membres `Json.decodeFromString(serializer, value)` et `encodeToString(serializer, value)`. Le fichier de production reste inchangé. Le contrôle reconnaît seulement ces formes avec type `Json` importé et sérialiseur explicite suivi d'une virgule. Il n'exempte pas tous les appels Json ni les appels de coroutine non qualifiés. Les signatures API inspectées sont dans `development/api-member-signatures.txt`.

Les 24 tests du contrôle, dont cinq nouveaux, passent : faux positif du membre, formes à un argument toujours signalées de manière conservatrice, récepteurs distincts et seconde utilisation invalide après un membre valide. Le scan complet passe sur 760 fichiers/392 symboles. La compilation Kotlin app-ui et les tests Robolectric de la candidate passent également : aucune erreur de compilation correspondant à ces trois alertes n'est démontrée.

## Complément de fixtures après Android Lint

Le premier `:app-ui:lintDebug` sur la combinaison signale cinq erreurs `StateFlowValueCalledInComposition` : deux lectures dans `MapFundDiagnosticsTest` et trois dans `OutdoorRecordingOpenJourneyTest`. Les deux fichiers et les expressions en cause étaient identiques à la centrale ; les sources de production et la configuration Lint concernées ne changent pas ce contrat. Le XML rouge complet est conservé dans `development/lint/RED-lint-results-debug.xml`.

Le complément **uniquement de tests** `8459bcb9f8fdcfd6acdc8672f88c22d12dc8c190` collecte les StateFlow avec `collectAsState` dans les compositions. Aucune suppression Lint, baseline régénérée, méthode supprimée, assertion ou tolérance changée. Revenir sur ces seules liaisons reconstruit exactement les deux anciens fichiers, vérification dans `UNIT-FIXTURE-FOLLOWUP.json`. Le rejeu reçoit leurs six cas et Lint : zéro erreur, 74 avertissements et sept informations non bloquants. Aucune addition de six nouvelles identités au total hôte.

La production, les sources AndroidTest, le banc et les workflows restent identiques à la source native figée `1d8d3c15`. Ces deux fichiers appartiennent exclusivement à `app-ui/src/test`, pas aux source sets de l'application ou d'AndroidTest. La campagne native reçue n'est donc ni remplacée ni réinterprétée comme une instrumentation de nouvelles fixtures unitaires.
