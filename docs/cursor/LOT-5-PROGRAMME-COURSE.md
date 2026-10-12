# Lot 5 — ouverture du programme de course

Branche : `cursor/android-convergence-2027`.
Parent : `f12f08802768271fd95c5f6825073cdc4d5bc1e0` (lot 4).
Aucune APK n’est produite, signée ou publiée. Aucune fusion.

## Défaut

`RunningProgramsJourneyTest` a échoué dans `:app-ui:testDebugUnitTest` (362 tests, 1 échec), puis encore seul, sur l’API 34 ou l’API 36 selon la passe. Robolectric n’ajoute pas le suffixe au dernier SDK de `@Config(sdk = [34, 36])`.

Le délai s’arrêtait sur « Le travail spécifique attend un résultat standardisé de cette épreuve. » Au même instant, `RunningPrograms.build` sur l’état du modèle contenait déjà cette phrase, avec l’objectif `goal-5k` et l’allure 390. L’arbre sémantique ne contenait ni cette phrase, ni « Aucun objectif », ni « Voir et adapter ».

Le titre « Programme de course adaptatif » est aussi celui de la tuile d’accès. Il ne prouve pas que l’écran est ouvert. Le premier clic peut être perdu lors d’une recomposition. L’écran ne s’ouvre pas, et l’ancienne attente de 10 s peut croire le contraire à cause du titre de la tuile.

## Correction

Le test attend le sous-titre propre à l’écran, « Des prochaines séances optionnelles, recalculées depuis vos faits », et la phrase sur le travail spécifique. Tant que ce sous-titre est absent, il reclique la tuile `shortcut-programs`. L’allure 390 est exigée avant le premier clic. Aucun écran de production n’est modifié.

Work a déjà remplacé cette tuile par une autre navigation et cet essai sur sa branche. Ne pas rejouer ce reclic par-dessus sa réécriture.

## Vérification exécutée

Robolectric, pas un test instrumenté :

```sh
/opt/sport-banc/gradle-9.6.0/bin/gradle :app-ui:testDebugUnitTest \
  --tests 'com.programmesport.adaptive.RunningProgramsJourneyTest' \
  --dependency-verification=strict --max-workers=1 --console=plain
```

Classe seule : 2 tests, 0 échec. API 34 en 5,109 s, API 36 en 4,443 s.

```sh
/opt/sport-banc/gradle-9.6.0/bin/gradle :app-ui:testDebugUnitTest \
  --dependency-verification=strict --max-workers=1 --console=plain
```

Suite : **BUILD SUCCESSFUL** en 3 min 13 s. 61 classes, 362 tests, 0 échec, 0 erreur, 0 ignoré.

Les suites JVM déjà vertes de ce chantier restent : `content` 3, `engine-core` 373, `connectors` 75. Aucun émulateur.
