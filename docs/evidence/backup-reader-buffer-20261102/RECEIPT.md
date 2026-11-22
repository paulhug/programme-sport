# PR301 — lecteur UTF-8 tamponné, preuves et réserve native

Production figée : `d05a957e1aabf6fb5a7f5962a992dc299e2f3a4c`, parent `c60ea135ca76db6c484c58eae8233bec653fcd2d`. Ce reçu est un commit de documentation seulement ; il ne modifie pas le lecteur ni le scénario. PR : https://github.com/paulhug/programme-sport/pull/301.

Le changement ajoute uniquement `.buffered(8192)` devant JsonValues : 8 192 caractères, environ16Kio. UTF-8 REPORT, limitesJSON/parévénement, contrôle d’annulation tous4096caractères, authentification, format, transactions, politiques et délai sont inchangés. Le read-ahead peut détecter un UTF8 invalide plus tôt ; aucune sauvegarde n’est publiée avant fin du JSON, validation et nettoyage sur erreur.

## Provenance figée

| Élément | SHA256 |
| --- | --- |
| StagedBackup.kt corrigé | 7502232acadc86363c7cef0b4b88ee74be29ec4fe9483c2cfb0caac7148de461 |
| StreamingBackupTest.kt inchangé | 658f552d23fc83e6e9938464cd1c12cbe66b1379129cc63d21a5b45e1b6c2180 |
| Scénario natif08128e710 inchangé | f191ea96f62e5946fc35718bb81bed6f119c382ad1f40c4adf8d346549cbe1d8 |
| APK corrigée du banc | 684c8ca0248ceb3fe39a294b3f0a1aec6847bf3b0e8b6b4d2388572d1287e6ed |
| APK de test corrigée | 3655a563e772f1ec3c5e16a6a1b964ea608d0f074ab090dd229257f391bd2ebf |

Le banc assemble c60+correctif, le même nouveau scénario et la garde backend headless autorisée séparément. Ce profil ne qualifie aucune UI et ne ferme pas les ANR SystemUI/Keyguard observés avant instrumentation.

## Trois tests JVM ciblés : verts

Commande réelle :

```sh
flock /tmp/experience2027-gradle.lock bash /tmp/native-backup-reader-fix-gradle.sh \
  :engine-core:test --tests 'com.programmesport.StreamingBackupTest'
```

Le wrapper se place dans `/workspace/native-backup-reader-fix`, utilise Gradle9.6.0, Java17 et test21, SDK37 et caches existants, puis :

```sh
/workspace/sport-toolchain/gradle-9.6.0/bin/gradle "$@" \
  --init-script /tmp/candidate-beta1-test-home.init.gradle \
  --dependency-verification=strict --no-daemon --console=plain --max-workers=1 \
  -Dorg.gradle.java.installations.paths=/workspace/sport-toolchain/java17,/workspace/sport-toolchain/java21
```

**3/3tests verts**, zéro erreur/ignoré, BUILD SUCCESSFUL1m12s ; exécution effective des tests4.242s. Le XML est livré ici. Il couvre la sauvegarde >50Mio, compatibilitév1/authentification, doublons/révisions/JSON/UTF8invalides, annulation et suppression du staging. Aucun test général relancé. Log de travail `/tmp/native-backup-reader-fix-tests.log`.

## Cause observée et résultat Android

Avant correction, l’archive synthétique est réellement générée : 54 111 809 octets JSON, 54 111 870 chiffrés, 416 événements/4têtes attendues. Troncature et tag corrompu sont refusés sans modifier les cinq événements initiaux. La trace courante du runner pointe `NativeConverter_decode → CharsetDecoderICU.decodeLoop → StreamDecoder.read0/read → StreamingBackup.JsonValues.advance/value`, avec259ticks sur2.615s (~99%CPU). Le CPU0 initialement observé ne concernait que le Main, pas le runner. La phase `canonical-insert-rollback` précédait encore l’inspection ; aucune insertion n’était alors démontrée. Le run diagnostique a été arrêté : `ABORTED_INCOMPLETE_NOT_GREEN`.

Après correction, la trace observée passe à `Entry.serializer.deserialize → StagedEntries.get` sur DefaultDispatcher pendant que le runner rejoint la coroutine : le premier décodage est franchi, les relectures/validations sont encore actives. Puis les assertions de rollback et le retour de la première restauration complète ont effectivement passé.

**Le résultat terminal corrigé est néanmoins incomplet : timeout3600s inchangé, exit1, processus de fixture absent. Le round-trip natif n’est pas qualifié.** Les champs `exactEventsAndReferences`, `reopenAndRetryExact` et `stagingClean` n’ont pas été atteints. Il n’y a ni troisième run, ni augmentation de délai, ni réduction du scénario. Une contrainte d’environnement/émulation est mesurée, mais **la cause exclusiveTCG n’est pas prouvée** ; ce constat n’exonère pas le produit et la réserve de performance/fonctionnement final demeure ouverte.

Métadonnées originales livrées : `before-diagnostic-stop.json`, `before-metrics.json`, `after-metrics.json`, `after-timeout.json`, `after-termination.json`, `after-environment.json`. Aucun journal, sauvegarde, secret ou trace brute de mémoire n’est publié. Les traces techniques brutes restent dans le banc propriétaire de la fixture : `/workspace/sport-native-consolidated/backup-final-native-backtrace.txt` et `run2-buffered/current-backtrace.txt`.

## Lecture précise des phases

| Marqueur | Garantie acquise | Encore non acquis |
| --- | --- | --- |
| canonical-insert-rollback | Drapeaux tronqué/tag si présents | Capture/auth/parser puis trigger/restore sont dans cette phase ; le nom seul ne prouve pas une insertion |
| authenticated-large-restore | Trigger205 réellement déclenché avec sentinelle causale, journal initial intégralement égal après rollback, trigger supprimé | Première restauration valide en cours |
| encrypted-database-reopen-and-idempotence | Première restauration complète revenue | Fermeture/réouverture, deuxième restauration, comparaisons détaillées restent dans cette phase |
| passed+complete | Toutes comparaisons projet/avant/Goal/history, ancienGoal/activité,416événements/4heads, intégritéSQLCipher et absence de staging sont passées | Le résultat JUnit terminal reste nécessaire : le finally de nettoyage suit ce JSON |

`historyEvents` et `expectedHeads` sont des valeurs de fixture calculées ; elles ne constituent pas des compteurs restaurés avant les assertions finales. L’idempotence attendue est celle des IDs/révisions/payloads/heads, pas l’absence d’écrituresSQL : restore reconstruit les tables. Le contrôle de rollback compare les cinq événements initiaux via backup ; la vérification explicite des heads est finale. Le staging visé est le seul répertoire de fixture. Aucune garantie de purge, reset ou SEC-O2 nouvelle n’est introduite.
