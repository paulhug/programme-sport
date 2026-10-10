# Preuves — reprise Galaxy 0.46.0

10 octobre 2026. Code de base Work distant `20aef866`, produit Run65 `eaa99df`. Aucune nouvelle APK.

## Résultats ciblés

**149 cas hôte distincts verts, zéro échec final, zéro cas sauté dans ce compte.**
Les répétitions ne sont pas additionnées. Robolectric est limité à **API34** ici ; les variantes
35/36 des annotations ne sont pas revendiquées. Compilation Android avec SDK37/AGP9.4.0,
Gradle9.6.0, Java21 pour build/Java17 pour tests, SDK Samsung officiel 1.1.0 à empreinte vérifiée.
Vérification stricte des dépendances conservée, aucune empreinte autorisée ajoutée.

| Module | Cas distincts | Portée |
| --- | ---: | --- |
| engine-core | 42 | routes/géométrie/discipline/durée, terrain, recherche tolérante |
| connectors | 23 | controller, étapes/réutilisation, réponses publiques Queyras, enrichissement relief/durée |
| experience-2027 | 10 | scènes Outdoor/sortie, relief avec lacunes, durée ancienne sans méthode inventée |
| app-ui | 74 | attente/cancellation, reçu et preuves runtime, intégrité fichier, Santé longue/source/exclusions, auto/consentement, archives/dates, MapLibre style/transport, GPS, Today/responsive, recherche vers guide, reprise/navigation/contexte volontaire |

[Résultats par suite et cas](targeted-final.json), avec durées, timestamps et empreinte du XML brut.
[Empreintes des sources modifiées](source-manifest.json).
[Contre-test Assistant avant correction](inference-preparation-before.xml) : 1 cas rouge sur le refus
immédiat lorsque la préparation possède le verrou. Échec attendu conservé, puis les deux cas
d’attente/cancellation passent après correction. Cette preuve ne charge pas Gemma.

Tests Santé nouveaux : 20 160 observations/90 jours via archive et SQLite réels (fixtures synthétiques),
12 années clairsemées, correction entre lots invalidant tout le résultat. Original consultable et
exclusions/révisions préservées. Le test 320 dp/police 200 % utilise le geste vertical réel de la page
et vérifie visibilité/largeur des actions et ouverture/masquage du raisonnement.

## Commandes du contrôle ciblé

Le transport local de ce banc sert seulement les artefacts officiels ; les commandes Gradle sous
jacentes, avec `--dependency-verification=strict`, sont :

```sh
gradle :engine-core:test --tests '*Route*Test' --tests '*ContentSearchTest' --tests '*TravelModeTest' \
  :connectors:testDebugUnitTest --tests '*Route*Test' \
  :experience-2027:test --tests '*Outdoor*Test' \
  :app-ui:testDebugUnitTest --tests '*InferencePreparationRaceTest' \
  --tests '*AssistantRuntimeEvidenceTest' --tests '*ModelFileIntegrityTest' \
  --tests '*HealthLongHistoryRecipeTest' --tests '*HealthMetricAggregationJourneyTest' \
  --tests '*MapLibre*Test' --tests '*OutdoorLocation*Test' --tests '*HealthAuto*Test' \
  --tests '*TodayResponsiveRecipeTest' --tests '*ExerciseSearchRecipeTest' \
  --tests '*ExperienceConvergenceJourneyTest' --tests '*AssistantLifecyclePlatformTest' \
  --tests '*HealthArchiveBrowseRegressionTest' --tests '*AssistantHealthMetricArchiveTest'
```

Puis reprise ciblée de `:experience-2027:test --tests '*Outdoor*Test'` et
`:app-ui:testDebugUnitTest --tests '*TodayResponsiveRecipeTest' --tests '*ExperienceConvergenceJourneyTest'`
après correction de la méthode de défilement du test et ajout du cas d’estimation enregistrée ancienne.
La première assertion `performScrollTo()` visait le pager horizontal, pas le scroller vertical :
le test corrigé garde ses assertions et manipule maintenant le geste de l’utilisateur.

Contrôles statiques : `check_compose_imports.py`, `check_field_keyboards.py`, `git diff --check` et
scan de l’index par `check_repository.py`. Le scan de ce snapshot **n’est pas** un audit de
tout l’historique distant absent localement. Les résultats du scan sont conservés dans ce dossier.

Au premier démarrage du banc, le cache historique du compilateur Kotlin contenait un fichier ne
correspondant pas à l’empreinte épinglée. Nouveau téléchargement officiel conforme à l’empreinte
existante, artefact invalide isolé ; aucune désactivation du contrôle strict ni modification du lockfile.
Les premiers échecs de démarrage du plugin et de checksum ne comptent pas comme tests fonctionnels.

## Ce que ces preuves ne montrent pas

- Pas de nouvelle validation sur téléphone Galaxy, GPU/MapLibre natif, position réelle ni terrain.
- Pas de modèle Gemma réel : les tests utilisent le chemin de refus/attente et des reçus synthétiques.
- Pas d’archive Santé privée ni IPC Samsung/Health Connect réel, ni preuve de coût sur des années
  de mesures fines maximalement denses. Les budgets restent explicites.
- Pas de comparaison en pixels avec une maquette Claude ni fermeture générale de fidélité.
- Pas de CI complète, de signature, d’assemblage candidat ou de livraison dans ce lot.

Le propriétaire a validé **physiquement** le pinch et apprécié le haut Today dans sa recette.
Ce sont ses observations, distinctes des tests hôte ci-dessus.
