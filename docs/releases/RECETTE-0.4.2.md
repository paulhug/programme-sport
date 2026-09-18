# Recette de l’incrément 0.4.2

La recette 0.4.1 et ses 118 tests sont archivés dans `releases/RECETTE-0.4.1.md`. Ils ne sont pas utilisés comme preuve d’exécution de cette version.

## Porte de construction

```
:engine-core:test
:connectors:testDebugUnitTest
:app-ui:testDebugUnitTest
:app-ui:assemblePreview
:app-ui:lintPreview
```

La variante livrée est `preview`, identifiant `com.programmesport.adaptive.preview`, code 6, nom 0.4.2. Elle a une identité distincte de l’ancien debug. La clé de développement est fournie hors des sources par `SPORT_PREVIEW_KEYSTORE`. L’empreinte attendue est dans `preview-signing.json`.

**128 tests réussis**, aucun échec ni test ignoré : 90 tests du moteur, 7 tests du contrôleur et du service cartographique, 31 tests Android locaux. Android Lint ne signale aucune anomalie. Les rendus contiennent 650 positions des 200 exercices et 15 captures d’interface, dont le contrôle de recherche testé isolément avec le vrai contrôleur et des réponses enregistrées. La lecture du tracé réel de 210 354 m et son export/import GPX sont vérifiés. Ces contrôles sont exécutés localement, sans téléphone physique.

Les résultats machine sont dans `evidence/verification.json`, les résultats JUnit dans `evidence/TEST-*.xml`, le rapport Lint dans `evidence/lint-results-preview.xml`, et le journal de construction dans `evidence/current-build/`. Le paquetage refuse une porte incomplète, un test échoué/ignoré, des erreurs Lint, un APK d’un autre identifiant, une autre signature ou une modification du code après la construction contrôlée.

## Nouveaux risques vérifiés

| Risque | Contrôle |
| --- | --- |
| Attente de toutes les boucles avant de voir un résultat | `partialResultsStaySelectableWhileTheNextLoopIsPending` |
| Le tri remplace la sélection du lecteur | Même scénario, deuxième résultat plus proche de la cible |
| Arrêter efface les premiers résultats | Même scénario et `RouteProgressUiTest` |
| Relancer utilise d’autres paramètres | `retryUsesTheExactOriginalRequestAfterANetworkError` |
| Une réponse annulée écrase un parcours enregistré | `aLateCancelledResponseCannotReplaceASavedRoute` |
| Une surcharge détruit les résultats déjà calculés | `temporaryServiceRefusalKeepsTheFirstMeasuredLoop` |
| Confusion point introuvable / service occupé | `MapHttpTest` sur les corps de réponse et le cache |
| Faux tracé après expiration du délai | `timeoutHasAnActionableMessageAndNeverInventsARoute` |
| Une permission générale masque une interdiction vélo | `explicitCyclePermissionDoesNotHideAnExplicitCycleProhibition` |
| Limites et GPX d’une réponse réelle longue | `liveLongBicycleResponsePassesTheAppParserAndGpxRoundTrip` |

Les corps de réponse réels viennent de cinq orientations demandées au départ d’un lieu public. Aucun domicile n’est utilisé. Une orientation a été interrompue par le service. Parmi les autres réponses, le lecteur accepte celle de 210 354 m ; les candidats incompatibles sont conservés comme preuves de refus. La matrice est dans `REPRISE-0.4.2.md`. Les tests de comportement du contrôleur utilisent des réponses enregistrées et des attentes simulées, sans appel Internet.

## À recetter sur le téléphone

- Installer « essai 2 » à côté de l’ancienne application ; transférer le journal par le JSON et contrôler quelques séances et préférences.
- Pendant une recherche de parcours, sélectionner une première boucle ; vérifier qu’elle reste affichée à l’arrivée d’autres propositions.
- Arrêter une recherche, consulter le résultat conservé, puis relancer avec les mêmes paramètres.
- Vérifier la carte en situation réelle, les accès et l’écart à la distance cible.
- Poursuivre la recette matérielle déjà listée dans les versions précédentes : gestes tactiles, grands caractères, reprise réelle après fermeture, minuteurs et journal.

La V1 complète et la distribution de production ne sont pas déclarées validées.
