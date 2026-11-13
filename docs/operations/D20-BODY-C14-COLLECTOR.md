# C-14 — collecte Android du Corps numérique

Collecteur candidat, non compilé ni exécuté ici. Aucun visa de performance.
Relais CW-UX27-007 : scène <150 ms, couche <250 ms, région <100 ms sur S21+.
Aucun collecteur Android de ces trois interactions n'a été trouvé ; les parcours Corps existants sont Robolectric.

`NativeDigitalBodyC14DeviceTest#syntheticBodySceneLayerAndRegionMonotonicReceipt` utilise le vrai composable `DigitalBody2027`, 74 activités et 74 séances synthétiques sur deux ans, en mémoire. Aucun Repository n'est construit, aucun journal n'est écrit. L'Activity est `androidx.activity.ComponentActivity` fournie par la dépendance existante ui-test-manifest, dont D20 hérite via debugImplementation ; MainActivity/AppModel ne sont jamais lancés. La signature/admission D20 existante reste obligatoire avant Activity ou préparation des données ; aucun fallback Debug.

Arguments additionnels pour le lanceur D20 déjà validé par Test Local :

```
-e class com.programmesport.adaptive.NativeDigitalBodyC14DeviceTest#syntheticBodySceneLayerAndRegionMonotonicReceipt
-e nativeD20BodyC14Fixture synthetic-memory-body-c14-v1
-e nativeBodyC14RunId S21P_C14_20261104_RUN01
-e nativePlatformFixture true
-e nativeD20IsolatedFixture true
-e nativeSourceSha SOURCE_SHA_EXACT_DES_DEUX_APK
```

Instrumentation existante : `com.programmesport.adaptive.d20.test/androidx.test.runner.AndroidJUnitRunner`. SOURCE_SHA doit correspondre aux APK app/test et au marqueur selon `requireNativeD20Fixture`; ce document ne crée ni marqueur ni admission. Ne pas installer ni lancer sur le package utilisateur.

Le runId est obligatoire (1–64 caractères ASCII alphanumériques, tiret ou soulignement, premier caractère alphanumérique). Aucun identifiant matériel : contexte limité à modèle, SDK, dimensions écran, densité et échelle de texte. Le reçu inclut source validée par admission, runId, début/fin UTC, `cleanupComplete` et `completed` vrai seulement après mesures et fermeture de l’Activity réussies. En cas de double échec, la fermeture est attachée comme exception supprimée à l’erreur initiale du test.

Le résultat `nativeBodyC14Receipt` est envoyé par `Instrumentation.sendStatus` : temps monotoniques `SystemClock.elapsedRealtimeNanos`, seuils demandés et comparaison brute. Les trois métriques sont **appel d'action → sémantique Compose prête**, incluant surcoût du harnais et attente d'idleness. La scène est une ouverture chaude : catalogue/anatomie, données et Activity ont été préparés avant le départ du chronomètre. La région est sélectionnée parmi les tags exacts des régions larges de la taxonomie canonique, avec rôle Button et action de clic ; les tags annexes de comparaison ne sont pas admis. Toutes les activités portent une Source MANUAL/SYNTHETIC. Couche/région utilisent des gestes tactiles réels, défilement préalable hors mesure. Aucun avancement manuel d'une horloge Compose.

Une sémantique prête ne prouve ni une frame dessinée ni l'affichage visible. Ces mesures ne sont donc **pas équivalentes aux trois seuils C-14 complets** ; `devicePerformanceVisa=false` reste toujours présent, même si les comparaisons sont favorables. Aucun faux PASS de performance, aucune mesure GPU/photon. Le collecteur échoue si la scène/région n'atteint pas l'état attendu sous 30 s, et ferme l'Activity dans finally. Le résultat partiel conserve l'étape et les mesures déjà terminées ; pas de message d'exception ni de données utilisateur dans le reçu.

À qualifier avant toute utilisation physique : compilation instrumentation D20, disponibilité de ComponentActivity dans le manifeste fusionné D20, lancement exact isolé et lecture du reçu sur S21+. L'application cible est nécessairement démarrée par Android Instrumentation ; le collecteur ne remplace pas son Application mais n'ouvre aucun AppModel/Repository/écran principal. Aucun Gradle, ADB, APK ou changement de production effectué pour cette préparation.

Réception de compilation Debug officielle et Lint : source `8fc99ce0`, [preuves](../evidence/native-c14-c18-20261104). Aucun JUnit/appareil exécuté ; la variante D20, son admission et ses mesures restent à recevoir.
