# Preview 0.48 — défaut démontré du banc Compose, Run90

Source Samsung refusée par le gate : `67eccc05e3059a61a009c160cc46cee3b686abc9`, version 0.48.0/58. Run `39048675613`, job `117442938209`. Aucune APK assemblée ou signée ; branche Samsung inchangée.

## Preuve distante

Précontrôle et lint verts (lint : zéro erreur, 49 avertissements, 3 hints). Huit modules terminent avec zéro échec/erreur/ignoré : domaine 96, moteur 1168, contenu 3, Experience 232, illustrations 63, éditorial 40, connecteurs 148, données locales 35. Suite Android interrompue par le fail-fast historique après 770 cas : un échec et un cas suivant ignoré. Ce ne sont pas les 1359 tests Android complets.

Échec exact : `Movement3D2027JourneyTest.reducedMotionOffersNoPlaybackButEveryPhase`. `CalledFromWrongThreadException`, propriétaire `SDK 34 Main Thread`, appelant `DefaultDispatcher-worker-1`. La pile traverse `ApplyingContinuationInterceptor`, `TestMonotonicFrameClock` et `Recomposer` après une reprise de coroutine. Aucun timeout ou manque de stockage. Cause de l'observateur : `test-failure`, interruption null, zéro test inachevé.

Artefact tests `12107338067`, 1482499 octets, SHA256 `bf63b45fbe794c4aedec037ea234e91704963ce0f4ea70144afac5314a571c8c`, ZIP et rapport XML vérifiés. La classe comporte huit cas : un échec et un ignoré lié au fail-fast. Le test ignoré doit aussi s'exécuter dans la reprise.

## Correction limitée au banc

Branche indépendante : `work/preview048-compose-owner-thread-20261017`, créée depuis le SHA Samsung exact. La seule modification exécutable est l'import de `androidx.compose.ui.test.junit4.v2.createComposeRule` à la place de v1 dans la classe fautive. La règle v2 est déjà utilisée par `MovementPreparationPlatformTest` et `NavigationRoutesTest` pour les retours asynchrones.

Vérification sur les AAR officiels Compose 1.12.1 du cache contrôlé par Gradle strict : v2 passe `useStandardTestDispatcherForComposition=true` ; `createDefaultTestDispatcher` choisit `StandardTestDispatcher`, au lieu de `UnconfinedTestDispatcher` pour v1. La préparation du produit reste dans `withContext(Dispatchers.Default)` et la publication retrouve son contexte Compose. Aucun code produit, posture, assertion, interaction, test, timeout, fail-fast, ignoreFailures, receipt, version, signature ou workflow modifié.

Contre-vérification : en retirant le commentaire de diagnostic et en rétablissant le seul import v1, le fichier retrouve exactement le blob du socle #88 `d140cfd769bfba13bb6792ed9ee29964323f5cb3`. Les corps des huit tests sont donc conservés intégralement.

## Qualification locale terminée

Suite Android complète locale, avec AAR Samsung officiel et l'observateur CI réel : `SPORT_CI_TEST_MODE=full`, `:app-ui:testDebugUnitTest -I tools/ci-test-observer.gradle`, fail-fast vrai et ignoreFailures faux. Résultat : **1359 tests, zéro échec/erreur/ignoré**, 271 classes, Gradle réussi en 15 min 44 s. Les huit cas Movement3D sont exécutés et verts, y compris le cas fautif et celui ignoré par le fail-fast distant. Contrôle imports Compose : OK, 483 fichiers. Reçu : [RUN90-OWNER-THREAD-LOCAL.json](RUN90-OWNER-THREAD-LOCAL.json). Aucune nouvelle qualification CI ou signature revendiquée à ce checkpoint. Aucun ajout des lots supplémentaires Sport48, Santé #91, Outdoor G47/G48 et L-CL-23 ; le portage produit figé est conservé. Après succès local : intégration normale sur Samsung et nouveau gate complet de la chaîne historique sur le SHA exact.
