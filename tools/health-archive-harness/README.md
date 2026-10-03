# Harness santé isolé

> Historique pré-raccordement Android : le magasin santé contient désormais des classes
> Android/SQLCipher que ce classpath JVM autonome ne couvre pas. Pour le code courant,
> utiliser le gate Gradle réel décrit dans `docs/samsung-health/MEGA-CYCLE-MULTI-SOURCES.md`
> et `.github/workflows/build-preview.yml`, avec l’AAR officiel. Les scripts ci-dessous
> restent une référence du WIP ; ils ne constituent pas la preuve de compilation actuelle.

Exécuter depuis la racine :

```sh
tools/health-archive-harness/fetch.sh
tools/health-archive-harness/run.sh
python3 tools/health-archive-harness/check_scope.py --integration
```

Le téléchargement est explicite ; `run.sh` fonctionne ensuite hors ligne. L'AAR Health Connect
**1.1.0 officiel** est vérifié contre le SHA-256 déjà présent dans le dépôt. Kotlin et JUnit
viennent du harness existant. Les stubs Android `com.google.android:android:4.1.1.4` servent
uniquement à charger les objets SDK sur JVM (branche de validation pré-Android 14).
Ce n'est ni un Android 14 émulé, ni une validation de l'IPC, ni une recette Galaxy.

Les cinq suites utilisent exclusivement des fixtures **SYNTHETIC/TEST**. La construction des
métadonnées attribuées par le fournisseur utilise la réflexion uniquement dans le test, puisque
le constructeur du SDK est interne. Aucun contournement de permission en production.
Les modules domain-model, connectors et data-local sont compilés séparément : pas de visibilité
`internal` accidentellement accordée. Le harness reste indépendant du build Android.

## SDK Samsung fourni — compilation facultative

Le source kit `connectors/src/samsungHealth` peut aussi être compilé sur JVM. Fournir le ZIP privé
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
Voir `docs/samsung-health/SDK-ADAPTER.md` pour hashes/couverture et
`docs/samsung-health/INTEGRATION-043.md` pour le raccordement Android réalisé.
Gradle active les sources Samsung si `SAMSUNG_SDK_AAR` désigne l’AAR exact hors Git ; sinon il
compile un écran d’indisponibilité explicite. `--integration` compare le périmètre au HEAD final
de Claude ; sans ce flag, le gate conserve la règle historique du chantier avant 0.43.

Variables optionnelles : `HEALTH_CONNECT_AAR`, `ANDROID_TEST_STUBS`, `HEALTH_HARNESS_OUT`.
Les sorties restent dans `/tmp`, les jars du harness existant sont ignorés par Git.
Ne jamais interpréter ce harness comme un gate Android complet. Les tests Android ciblés et
l’assemblage sont consignés séparément ; Keystore, service Samsung et stockage restent à
recetter sur Galaxy. `unsigned-preview.init.gradle` permet l’assemblage non signé explicite sans
créer de clé de remplacement ; la signature historique demeure indispensable à l’installation.
