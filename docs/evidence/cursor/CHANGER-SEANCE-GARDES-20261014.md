# Changer ma séance — aperçu, consultations et départ protégé

14 octobre 2026. Dépôt `paulhug/programme-sport`.
Branche : `cursor/session-change-guards-bf5f`.
Commit : `35f1b0631d8ebaf241fae46583ecd0dd29a7258c`.
Base : `origin/chatgpt/samsung-health-android-043` à `2aab24c8d97e6ef6d046e3bfff6079130a221dd9`.
Le raccord déjà admis est la PR #80 (`db13d62107f7b9136bd5cd28163b70fe57d5f5cf`), noté par `2aab24c8`. Ce lot ne le remplace pas : il ajoute les trois garanties qui manquaient.

Le moteur Sport Lab 44 et `PlateauResponse.kt` ne sont pas modifiés. Les écrans Santé ne sont pas touchés. `main` n'est pas touché. Pas d'APK, pas de Release, pas de fusion de branche.

## A — Aperçu avant « Commencer »

`SessionChange.preview` lit uniquement `SessionOnDemandPlan.plan`. La feuille montre, dans l'ordre des étapes :

- le titre du plan et le type (« Séance proposée par le moteur » plus le libellé du `SessionKind`) ;
- la durée estimée, et le budget demandé quand ils diffèrent ;
- les blocs consécutifs, avec les libellés déjà utilisés (Échauffement, Principal, Gainage, Mobilité, Retour au calme) ;
- le nom français du catalogue, ou l'identifiant marqué « nom absent du catalogue » ;
- l'objectif, ou « Objectif non indiqué » ;
- séries, répétitions, durée, distance, repos, tempo et RIR seulement lorsqu'ils sont dans l'étape ; sinon « répétitions, durée et distance non indiquées » ;
- la charge par `Load.label()`, donc « poids du corps » ou la convention réelle (machine, barre, paire, élastique) ;
- l'allure en min/km et en km/h quand `paceLow` existe, sinon « Allure : non indiquée » pour une portion `run` ;
- la consigne, ou « Consigne non indiquée » ;
- le matériel du catalogue porté par les exercices, les ajustements et les notices du moteur.

La feuille défile. Une séance longue reste dans le même scroll. Rien n'est inventé pour combler un champ vide.

Le squat du catalogue s'appelle « Squat au poids du corps ». Quand le moteur prescrit 80 kg sur la presse, la ligne de charge dit « 80 kg affichés sur la machine » et le nom du catalogue n'est pas réécrit.

## B — Consultations

`SessionChangeController` numérote chaque demande. Une réponse n'est affichée que si son jeton est encore celui de la demande courante et que la vue correspond à cette demande. Changer le sport, le type, la durée ou un raccourci annule le calcul et invalide tout de suite l'ancienne proposition. Une réponse plus ancienne, même arrivée après, ne la remplace pas. Fermer la feuille annule le travail et invalide le jeton. Une erreur affiche le message et rend « Voir la séance » à nouveau. « Commencer » n'existe que si `canStart` est vrai pour la demande affichée.

L'empreinte de contexte (sans matériel, repos du jour, repère ouvert, séance ouverte, douleur active, matériel confirmé et ses valeurs) efface la proposition dès qu'elle change.

## C — Démarrage

`OnDemandStartGate` ne laisse qu'une réclamation par identifiant de séance. Un succès ne la libère pas : la même proposition ne redémarre pas. Un refus ou une exception d'écriture la libère, pour qu'un échec ne bloque pas une nouvelle consultation.

Avant l'écriture, `startRefusal` relit les faits. Une séance ouverte, un repère, un réglage « sans matériel » différent, un bloqueur, ou une prescription dont les doses ne sont plus celles acceptées (douleur, matériel) refusent le départ. Le message est montré dans la feuille. `guardedWrite` n'appelle l'écriture qu'après cette vérification.

`AppModel.startOnDemand` refuse tout de suite si une opération est déjà en cours, puis relit le journal et passe par `guardedWrite`. La décision ajoutée dit seulement « Séance à la demande commencée par une action explicite. » Les objectifs et le programme ne sont pas réécrits. Consulter, revenir ou fermer n'appelle pas cette écriture.

Le dépôt n'est pas assoupli. `Repository.start` exige toujours l'absence de séance ouverte et l'absence de benchmark ouvert, avant d'ajouter la décision. Le test Room voit l'exception « Une séance est déjà en cours » et un journal inchangé : une séance, une décision, le même objectif.

## Tests exécutés

Java Gradle 21, toolchain Java 17, `--offline --no-daemon`. Aucun appareil : `adb` est absent. Robolectric n'est pas une instrumentation.

JVM, `:app-ui:testDebugUnitTest --tests com.programmesport.adaptive.SessionChangeGuardTest`.
12 tests, 0 échec, 0 erreur, 0,533 s, horodatage XML `2026-10-14T17:31:10.784Z`.
Poids du corps, charge machine 80 kg, allures min/km et km/h, budget 45 supérieur à l'estimé, réponse périmée, fermeture logique et erreur puis reprise, double départ, proposition déjà consommée, douleur, matériel retiré, repère, séance ouverte, réglage sans matériel, aucune écriture avant le départ.

Robolectric, même tâche, classes `SessionChangeGuardSheetTest`, `SessionChangeSheetTest`, `SessionChangeTest`, `OnDemandJournalStartTest`.
BUILD SUCCESSFUL. 15 tests, 0 échec au passage retenu (XML `2026-10-14T17:29:24Z` à `17:29:33Z`) :
`SessionChangeGuardSheetTest` 7 (6,458 s), `SessionChangeSheetTest` 2 (0,298 s), `SessionChangeTest` 5 (0,119 s), `OnDemandJournalStartTest` 1 (2,503 s).
La feuille montre l'échauffement, le retour au calme et « poids du corps », une course avec « km/h », un changement de durée pendant le calcul, une réponse tardive de 45 minutes qui ne remplace pas la séance de 20, la fermeture qui annule, l'erreur « calcul interrompu » puis une reprise, un second appui sans second départ, et l'effacement si un repère apparaît. Le test Room utilise SQLite mémoire de Robolectric, pas SQLCipher, pas un Galaxy.

Moteur, rejoué après `cleanTest` :

```sh
./gradlew :engine-core:cleanTest :engine-core:test --offline --no-daemon --console=plain \
  -Dorg.gradle.java.installations.paths=/home/ubuntu/jdk-17 \
  --tests com.programmesport.SessionOnDemandTest \
  --tests com.programmesport.SessionOnDemandQualificationTest \
  --tests com.programmesport.SessionOnDemandVolumeTest \
  --tests com.programmesport.SessionOnDemandBridgeTest
```

49 tests, 0 échec, horodatage `2026-10-14T17:30:39Z` : SessionOnDemandTest 39, Qualification 3, Volume 4, Bridge 3.

`:experience-2027:cleanTest :experience-2027:test --tests com.programmesport.experience.today.TodayInteractionTest` : 7 tests, 0 échec, 0,227 s, `2026-10-14T17:30:38.382Z`. Le réducteur d'Aujourd'hui n'a pas changé de comportement.

`:app-ui:compileDebugAndroidTestKotlin` : BUILD SUCCESSFUL en 21 s. Compilation seule. Aucune instrumentation exécutée.

## Limites

Pas de Galaxy. Pas d'APK. Pas de Release. La persistance chiffrée du téléphone n'est pas rejouée : le refus de seconde séance est démontré sur Room mémoire, avec la même fonction `Repository.start`.

Pour une force sans historique, 10 à 15 minutes restent refusées en annonçant au moins 20 minutes, alors que 16 minutes se compose. Le moteur n'a pas été modifié. C'est toujours une observation pour Mistral.

## Admission

Les trois garanties sont codées et couvertes par les tests ci-dessus. Je recommande l'admission sur `chatgpt/samsung-health-android-043` après revue de cette branche. Elle n'est pas faite : Samsung reste à `2aab24c8d97e6ef6d046e3bfff6079130a221dd9`.
