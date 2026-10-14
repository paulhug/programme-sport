# Accueil Santé — restauration de navigation

14 octobre 2026. Dépôt `paulhug/programme-sport`.
Branche : `cursor/health-home-restore-bf5f`.
Tests : `fa953f1387e67b482ad40ec2a883266998c09b95`.
HEAD Samsung, local et `origin/chatgpt/samsung-health-android-043` au départ : `73007779a08bd36fc58f6dc3dc600aba6ace5150`.
Code de l'APK 0.46.0 : `2999ef7bcb55cc2cf87c6e1de9aa64d24e2c9f09`, ancêtre de ce HEAD.
`MainActivity.kt` et `Health2027.kt` sont identiques entre ces deux commits pour la navigation. La branche Claude n'est pas modifiée. Samsung n'est pas avancé.

## Mission

L'accueil Santé de l'APK officielle 0.46.0 ne réapparaissait, pour le propriétaire, qu'après vidage du cache et arrêt forcé. Piste initiale : `SaveableStateProvider("tab-$tab")` et `navText` / `rememberSaveable`. Cause à démontrer avant toute correction. Pas d'APK, pas de fusion d'un correctif spéculatif.

## Cause

Non démontrée.

Le retour système, le bouton « ‹ … », le changement d'onglet et la restauration d'état ramènent l'accueil. Aucun état reproduit n'exige de vider le cache, ni un arrêt forcé, pour retrouver l'accueil.

## Ce qui est distingué

| Mécanisme | Où il vit | Effet d'un vidage du cache | Effet d'un arrêt forcé |
| --- | --- | --- | --- |
| Pile Santé (`navText`), couverture, historique long, requête de métrique, défilement `rememberScrollState` | état d'instance de l'activité (`rememberSaveable`) | aucun | la tâche est détruite, cet état disparaît, la pile repart de l'accueil |
| Lectures de la visite (`SanteReads`) | mémoire du processus | aucun | processus neuf, lectures refaites |
| Archive santé | `noBackupFilesDir/health-data-v1.db`, pas le cache | aucun | le fichier reste ; seule la connexion mémoire est relâchée |
| Tuiles, audio temporaire | `cacheDir` | fichiers retirés | aucun lien avec la pile Santé |

L'arrêt forcé suffit, à lui seul, à oublier une pile restaurée. Le vidage du cache ne touche ni cette pile ni l'archive. Le symptôme observé sur l'appareil n'a pas été séparé en essai réel : cette table vient du code, pas d'un Galaxy.

## Chemin contrôlé

L'hôte de test reprend le fournisseur `SaveableStateProvider("tab-$tab")` et appelle `Health2027` comme l'onglet 6. Données synthétiques, une fréquence cardiaque fine.

Démontré, sous Robolectric :

- ouvrir la métrique, retour système : l'accueil revient, le bouton retour est affiché ;
- quitter l'onglet puis y revenir : la métrique est encore là, le retour système rend l'accueil ;
- restaurer l'état pendant la métrique : la métrique revient, le retour système rend l'accueil ;
- restaurer l'état pendant l'autre onglet, rouvrir Santé : la métrique revient, le retour rend l'accueil ;
- une métrique ouverte par une demande déjà consommée ne remplace pas l'accueil après restauration, même si la clé de la demande est encore là.

La pile n'est pas effacée par le changement d'onglet. Les confirmations d'import et l'archive ne sont pas écrites par ce parcours. Aucun fichier de production n'est modifié.

## Tests exécutés

Java Gradle 21, toolchain Java 17, `ANDROID_HOME=/home/ubuntu/android-sdk`, `--no-daemon`, `-PsamsungSdkAar` vers l'AAR Samsung 1.1.0 déjà présente (les sources `samsungTest` ne sont pas compilées sans elle).

Une commande sans cette propriété a répondu « No tests found » en 1 min 17 s. Aucun test n'a tourné.

```sh
./gradlew --no-daemon --console=plain \
  -Dorg.gradle.java.installations.paths=/home/ubuntu/jdk-17 \
  -PsamsungSdkAar=/tmp/samsung-sdk/samsung-health-data-api-1.1.0.aar \
  :app-ui:testDebugUnitTest \
  --tests com.programmesport.adaptive.HealthHomeRestorationTest
```

BUILD SUCCESSFUL en 48 s. `HealthHomeRestorationTest` 2 tests, 0 échec, 0 erreur, 0 ignoré (5,8 s).

## Tests non exécutés

Le reste de `Health2027JourneyTest`, instrumentation, émulateur, Galaxy. Pas d'APK. Le chemin MapLibre et les neuf modules ne sont pas concernés.

## Limites

Robolectric termine les transitions. Un écran qui resterait visuellement sur l'ancienne page pendant une animation réelle n'est pas observable ici. Le bouton retour est dans la page défilante : ce parcours le voit en haut d'une métrique fraîchement ouverte, pas après un long défilement restauré. L'activité complète, avec ses feuilles (synchronisation, réglages, séance), n'est pas l'hôte de ce test. Aucune de ces limites n'a produit un échec.

## État

Pas de correction de navigation : la cause n'est pas démontrée, et un changement spéculatif n'est pas fusionné. La refonte visuelle de l'accueil reste chez Claude. Samsung reste `73007779`.

## Prochaine action

Si le blocage se reproduit sur l'appareil, noter l'écran exact (sous-page, couverture, historique, synchronisation), si le retour système change quelque chose, et si l'arrêt forcé seul suffit sans vidage du cache.
