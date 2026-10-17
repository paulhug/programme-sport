# Preview 0.48 — Run91, attente réelle de fin du propriétaire natif

Source refusée : `a4040310377873916daa0ef58e6f7afc9ba2d642`, version 0.48.0/58. Run `39052156794`, job `117453179387`. Précontrôle et lint verts (0 erreur / 49 avertissements / 3 hints). Aucun assemblage ni signature.

## Cause démontrée

`NativeTaskWorkerTest.cancellationAndLifecycleReleaseDoNotCloseWhileNativeCallStillRuns`, ligne 43 : nouvelle demande refusée par `LocalInferenceUnavailable` car le propriétaire est encore en quarantaine. Le latch `closed` est déclenché **dans** le callback de nettoyage ; il prouve l'entrée dans ce callback, pas son retour ni la remise à zéro d'`active`. L'ancien test demandait une récupération immédiatement après ce signal et créait une course avec la fin du propriétaire. Le garde du produit refuse correctement cette concurrence.

Le même motif d'attente existait dans le test de timeout. La correction attend un marqueur FIFO sur l'exécuteur mono-thread injecté, après libération du nettoyage : le Runnable natif précédent doit avoir entièrement terminé, dont sa publication de fin. Les assertions de non-chevauchement, d'unicité du chargement, de fermeture sur le propriétaire et de récupération restent présentes. Le test de cancellation est renforcé : un latch maintient le nettoyage ouvert et une demande doit encore être refusée à cet instant. Ensuite seulement il laisse finir le nettoyage, attend la barrière du propriétaire et exige la récupération. Pas de sleep, boucle de retry, exception avalée comme succès, délai élargi ou test exclu.

`NativeTaskWorker.kt` reste identique au produit figé, blob `fe2d49dab3181923a9875e174152c58223b2f193`. Aucun changement de moteur, prescription, données graphiques, workflow, receipt, clé, consentement ou version. La correction Compose #93 reste conservée : ses huit cas sont également verts dans l'artefact du Run91.

## Preuves et reprise

Artefact tests `12108322805`, 1499668 octets, SHA256 `9d68ab70423e661972ac95e9c3333354f86411fdfa1f28b80b958c2b8cb8372c`, ZIP et XML vérifiés. Suite Android distante arrêtée par le fail-fast après 785 tests, un échec et un ignoré suivant ; ce n'est pas une suite complète verte. Cause CI `test-failure`, aucune interruption, aucun test inachevé.

Reprise locale avec AAR officiel et observateur CI réel : **14 tests, zéro échec/erreur/ignoré**, les 4 cas NativeTaskWorker, 8 cas Movement3D et 2 cas MovementPreparationPlatform. Gradle réussi en 1 min 27 s. [Reçu](RUN91-NATIVE-OWNER-LOCAL.json). La suite Android complète à 1359 cas avait passé avec la correction #93 ; la nouvelle modification touche uniquement le banc de propriétaire natif et ses assertions renforcées. Un nouveau gate complet distant sur le SHA Samsung après intégration reste requis avant signature.

Branche indépendante : `work/preview048-native-owner-barrier-20261017`, depuis `a4040310`. Aucun ajout des lots supplémentaires Sport48, Santé #91, Outdoor G47/G48 ou L-CL-23 ; périmètre produit figé et version 0.48.0/58 conservés.
