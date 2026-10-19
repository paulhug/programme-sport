# Préparation de qualification native — lot L-CL-29

Périmètre : même arbre que la qualification JVM/Robolectric, SHA à figer dans le reçu final 33. Aucune exécution native revendiquée ici.

## Moyens réellement vérifiés

Sonde locale du 19 octobre 2026 : adb absent du PATH et du SDK déclaré ; aucun AAR Samsung ni keystore Preview fourni. Aucun appareil sélectionné. Pas de tentative d'installation répétée, aucun SDK privé remplacé par un stub. Les 41 tests Python du banc natif sont des tests de son orchestration, pas 41 cas Android.

La CI publique compile `:app-ui:compileDebugAndroidTestKotlin :data-local:compileDebugAndroidTestKotlin --continue --dependency-verification=strict --no-daemon --console=plain`. Résultat à relever dans le run du SHA exact ; elle n'assemble ni ne signe d'APK.

## Canal officiel Samsung, sans APK

Dans un environnement disposant déjà de l'AAR officiel 1.1.0, fournir son chemin privé via `SAMSUNG_SDK_AAR` et exécuter :

```sh
./gradlew :app-ui:compileDebugKotlin :app-ui:compileDebugUnitTestKotlin :app-ui:compileDebugAndroidTestKotlin --dependency-verification=strict --no-daemon --console=plain
```

Le build existant contrôle taille et SHA-256 de l'AAR. Ne modifier ni ces contrôles ni les dépendances, permissions, versions ou signatures. Cette configuration sélectionne les vrais fichiers `src/samsung` et `src/samsungTest`, contrairement au build public. Leur compilation ne prouve pas le consentement ou la lecture sur un téléphone Samsung.

## Exécution native ultérieure

Réutiliser `tools/native-durability/run.py` et `ui_platform.py`, avec cible adb choisie explicitement et installation de fixture dédiée. Les scripts refusent une installation utilisateur non marquée. Préparer les APK internes et toute signature seulement dans le cadre autorisé ; aucune génération effectuée pour ce checkpoint.

Sélections existantes à reprendre, sans nouveau banc parallèle :

- `NativeSportJournalTest` : journal canonique et restauration chiffrée sans doublon, PBKDF2 inchangé.
- `NativeDatabaseDurabilityTest`, `NativeMigrationDurabilityTest`, `NativeHealthDurabilityTest` : transactions, migrations et archive Santé natives.
- `NativeFunctionalConvergenceTest` : navigation réelle, notification, recréation d'Activity et fin de séance canonique ; `ActivityScenario.recreate()` n'est pas une mort de processus.
- `OutdoorLocationServiceDeviceTest`, `OutdoorGuidanceServiceDeviceTest`, `OutdoorJournalDeviceTest` et `OutdoorProcessDeathDeviceTest` : reprendre leurs préconditions et le banc instrumenté existant, sans second GPS.

Consigner SHA source, empreintes des APK internes réellement installés, API/ABI, classes demandées, résultats terminaux, erreurs et limites. Ne pas attribuer à un nouveau SHA les résultats d'une ancienne fixture. Ne publier aucune valeur Santé, coordonnée, donnée utilisateur ou secret.

## Recette Galaxy encore requise

Le décalage GPS observé et la lenteur des tuiles restent ouverts. Les positions injectées d'un émulateur, le calcul JVM ou un rendu MapLibre simulé ne les valident pas. Vérifier sur le Galaxy choisi la précision, les ruptures et la reprise volontaire, les permissions, le service écran éteint, les notifications sans lieu/coordonnées et l'ouverture de la même sortie. Aucun candidat bêta déclaré prêt avant qualification de l'assemblage et autorisation du jalon.
