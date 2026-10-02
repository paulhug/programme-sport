# Harness santé isolé

Exécuter depuis la racine :

```sh
tools/health-archive-harness/fetch.sh
tools/health-archive-harness/run.sh
python3 tools/health-archive-harness/check_scope.py
```

Le téléchargement est explicite ; `run.sh` fonctionne ensuite hors ligne. L'AAR Health Connect
**1.1.0 officiel** est vérifié contre le SHA-256 déjà présent dans le dépôt. Kotlin et JUnit
viennent du harness existant. Les stubs Android `com.google.android:android:4.1.1.4` servent
uniquement à charger les objets SDK sur JVM (branche de validation pré-Android 14).
Ce n'est ni un Android 14 émulé, ni une validation de l'IPC, ni une recette Galaxy.

Les quatre suites utilisent exclusivement des fixtures **SYNTHETIC/TEST**. La construction des
métadonnées attribuées par le fournisseur utilise la réflexion uniquement dans le test, puisque
le constructeur du SDK est interne. Aucun contournement de permission en production.
Les modules domain-model, connectors et data-local sont compilés séparément : pas de visibilité
`internal` accidentellement accordée. Aucune dépendance de production/Gradle n'est modifiée.

## SDK Samsung fourni — compilation facultative

Le source kit `connectors/src/samsungHealth` n'est pas activé par Gradle. Fournir le ZIP privé
1.1.0 hors dépôt, puis :

```sh
export SAMSUNG_SDK_ZIP=/chemin/prive/samsung-health-data-sdk-1.1.0.zip
python3 tools/health-archive-harness/prepare_samsung.py --fetch-deps
tools/health-archive-harness/run-samsung.sh
```

Le script de préparation vérifie le ZIP/AAR exact, extrait uniquement les entrées autorisées
hors dépôt, épingle Gson 2.13.2 et Kotlin Parcelize runtime 2.4.20. Aucun APK exécuté, aucun contrat
accepté, aucun SDK téléchargé par ce script. Dépendances Maven téléchargées seulement avec
`--fetch-deps`. `run-samsung.sh` relance le socle santé puis compile et teste séparément le kit
contre les classes réelles Samsung. Les réponses du transport sont SYNTHETIC.
Les classes du service Android ne sont jamais instanciées dans les tests ; rien ne prouve l'IPC.
Voir `docs/samsung-health/SDK-ADAPTER.md` pour hashes, couverture, limites et raccordement différé.

Variables optionnelles : `HEALTH_CONNECT_AAR`, `ANDROID_TEST_STUBS`, `HEALTH_HARNESS_OUT`.
Les sorties restent dans `/tmp`, les jars du harness existant sont ignorés par Git.
Ne jamais interpréter ce harness comme un gate Android complet : Room, SQLCipher natif,
Keystore et écrans restent à valider après intégration.
