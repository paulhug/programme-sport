# Checkpoint63 — restauration de trace et inventaire étendu

Mandat : poursuivre après PHANTOM-01 sur la seule branche `codex/beta-convergence-20261019`, PR112. Base distante revérifiée : `dd72176364d17ecb5ac2438422274d48cdbc50b7`. Code publié : `e57a2c3f25854bf7b439033d08099f6bce40200e`. Le reçu ci-dessous est documentaire ; il ne change pas ce code. Claude reste à `dabe4ec655cea975d9e5e496c67b638244375ab7`.

## Code effectivement développé

Décisions approuvées **CV-JOURNAL-10/11**, sans nouveau moteur :

- Profil › Sauvegardes ouvre le panneau Outdoor existant. Le bouton de restauration est dans l'encart Sauvegardes ; ouvrir ce panneau ne lance ni sélecteur, ni GPS, ni import.
- Résultat transitoire typé : trace nouvelle ou déjà présente ; association absente, activité canonique présente ou retirée. L'installation reste sous la même frontière Repository/transaction et la même publication atomique du fichier privé. Aucun ajout d'activité, aucune résurrection de tombstone.
- Une restauration sélectionne la trace terminée et rejoint « Après la sortie ». Si une sortie est déjà ouverte, sa phase, son identité et ses échantillons sont préservés. L'UI refuse d'initier une restauration pendant cette sortie.
- « Voir l'activité » utilise la projection canonique observée ; une suppression ultérieure retire le lien et actualise le texte. Pas de copie d'activité dans le reçu.
- Erreurs de format, authentification/intégrité, identité, association invérifiable et taille distinguées par codes. Aucun texte d'exception interne ni coordonnée affiché. Le message de conflit mentionne aussi le fichier local : un conflit peut exister sans association centrale.
- Une empreinte changée avant confirmation donne l'action de rouvrir l'aperçu. Le refus reste bloquant ; la comparaison sous transaction est conservée. Les autres `require` métier de LocalStore restent présents.

Fichiers produit exacts : `MainActivity.kt`, `Screens.kt`, `OutdoorRecordingPanel.kt`, `OutdoorRecordingRuntime.kt` dans app-ui ; `LocalStore.kt`, `EncryptedOutingPersistence.kt` dans data-local ; `outing/OutdoorTraceBackup.kt`, `outing/OutingStore.kt`, **nouveau** `outing/OutdoorTraceResult.kt` dans engine-core ; **nouveau** `experience/outdoor/TraceBackupWords.kt` dans experience-2027. Chemins complets et blobs dans `provenance.json`.

Contrat transitoire créé : `OutdoorTraceRestoreResult` + causes `OutdoorTraceProblem`. Les anciens appels booléens délèguent au résultat pour compatibilité. Aucun schéma, sérialiseur persistant, permission, dépendance, clé, itération PBKDF2 ou algorithme changé. `EncryptedBackup.kt` reste identique.

## Tests écrits et contrôles exécutés

**Six nouveaux cas écrits, non exécutés par Gradle** : trois `TraceBackupWordsTest`, deux `OutdoorTraceRestoreJourneyTest` (vrai chemin Profil et fiche canonique), un `OutdoorJournalJourneyTest` (restauration pendant sortie ouverte). Assertions renforcées dans `OutdoorJournalJourneyTest` et `OutdoorTraceBackupTest` : mêmes entrées complètes avant/après, même activité, tombstone, doublon, conflit et codes de refus. Les comparaisons portent sur les entrées, pas sur l'horodatage variable de `Backup.at`.

Réellement exécuté :

```sh
java -cp '/workspace/sport-toolchain/gradle-9.6.0/lib/*' org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect \
  -classpath /workspace/sport-toolchain/gradle-9.6.0/lib/kotlin-stdlib-2.3.21.jar \
  -d /workspace/work/phantom01-continuation/probe.jar \
  engine-core/src/main/kotlin/com/programmesport/outing/OutdoorTraceResult.kt \
  experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/TraceBackupWords.kt \
  docs/evidence/codex/beta-convergence-20261019/63-TraceReceiptProbe.kt
java -cp '/workspace/work/phantom01-continuation/probe.jar:/workspace/sport-toolchain/gradle-9.6.0/lib/kotlin-stdlib-2.3.21.jar' TraceReceiptProbeKt
python -m unittest discover -s tools -p test_check_workflow_self_trigger.py
python -m unittest discover -s tools -p test_check_workflow_refs.py
python tools/check_workflow_refs.py
python tools/check_workflow_self_trigger.py
python tools/beta-convergence/verify-assembly.py
```

Résultats : **12 contrôles Kotlin autonomes**, **24 tests Python** des garde-fous workflow ; vérifications de références et de bornage vertes. La commande Kotlin a d'abord utilisé le même fichier sonde dans `work/` ; sa copie publiée est identique. Ce n'est ni une compilation Android ni une exécution JUnit. `check_compose_imports.py` a été interrompu après plus de deux minutes sans résultat ; aucun succès revendiqué. `git diff --check` ciblé est vert. Le contrôle d'assemblage vérifie blobs, gel graphique, catalogue et 72 références ; il ne teste pas les parcours.

Tentative unique Gradle locale :

```sh
GRADLE_USER_HOME=/workspace/sport-build/gradle-home /workspace/sport-toolchain/gradle-9.6.0/bin/gradle \
  --offline --dependency-verification=strict --no-daemon :app-ui:compileDebugKotlin
```

Échec **avant configuration/compilation** : `FileLockContentionHandler` → `Could not determine a usable wildcard IP for this machine`. Pas de téléchargement, d'installation ou d'assouplissement. Le SDK/AVD fonctionnel reste absent. Aucun Room, Robolectric, ART, Samsung ou Galaxy exécuté pour ce lot.

## PHANTOM-01 : état exact

Code `1fbee60b19cf2ddea897a5eec235c9978361ac27`, run `39392907395`, check/job `118528493424` : zéro étape, runner_id0, échec. **PHANTOM-01 reste non qualifiée.** Les endpoints API `/check-runs/118528493424/annotations` et page du job ont chacun été refusés par le connecteur (`400 INVALID_ARGUMENT`, endpoint non autorisé). Le texte exact de l'annotation n'a pas été obtenu ; demandé au propriétaire via l'interface. Aucune conclusion de quota, facturation, panne ou défaut produit. Aucune relance identique.

Le workflow ciblé conserve les neuf classes PHANTOM-01 et ajoute `TraceBackupWordsTest` et six classes Outdoor : `OutdoorTraceRestoreJourneyTest`, `OutdoorJournalJourneyTest`, `OutdoorJournalUiTest`, `OutdoorTraceBackupTest`, `OutdoorRestorePublicationTest`, `OutdoorRecordingOpenJourneyTest`. Compilation stricte inchangée ; mode complet conservé. Le push de ce nouveau code peut déclencher une réception différente ; son verdict devra être lu, pas présumé.

## Inventaire et limites

`docs/phantom/INVENTAIRE-ETENDU-20261020.md` croise les 16 familles historiques, code appelé et classes de tests. Relevé vérifiable de 186 branches et 58 PR fermées dans `INVENTAIRE-SOURCES-20261020.json`. Il distingue acquis/partiels/laboratoire/approuvé non développé/idées non adoptées/propositions/prérequis. Cela ne prétend pas avoir lu tous les fichiers de toutes les anciennes branches. F1/F2/F3 sont approfondies ; F4 pédagogie, F5 course et F6 Santé sont proposées **sans adoption ni code produit**.

Prêt à examiner : le delta fonctionnel et ses contre-épreuves. Non prêt à intégrer comme qualifié : tout le nouveau Kotlin Android. Risques encore à recevoir : ouverture SAF et annulation, bascule vers Après la sortie, collecte des reçus lors d'une suppression, recréation et coexistence avec le service réel. Le message générique de restauration reste prudent si l'installation a réussi mais qu'une lecture ultérieure échoue : il ne prétend pas que rien n'a été restauré.

Relais Oki1 : figer le SHA de code publié, compiler strictement, exécuter les 16 classes ciblées du workflow (4 Experience + 12 app-ui). Puis sur ART recevoir restauration/annulation/identité et les deux scénarios Activity de PHANTOM-01 ; enfin seulement consolider le gate complet. Aucun résultat du SHA57316d62 (reçu Oki144) n'est transféré à celui-ci. Si le runner reste inaccessible, fournir l'annotation exacte et un environnement de qualification autorisé ; ne pas refaire les anciens contrôles à l'aveugle.

Suite : lecture des écarts hors ligne/guides et arbitrages candidats pendant l'attente ; **pas de troisième lot produit non compilé empilé**. Samsung officiel, poids IA et matériel Galaxy restent des dépendances séparées. Aucun APK utilisateur, signature, Release ou fusion.

## Réception après publication

Run39399511354 sur `e57a2c3f25854bf7b439033d08099f6bce40200e`, job118550414871 : échec entre09:16:47 et09:16:49UTC, runner_id0, steps[]. **Zéro compilation et zéro test exécuté.** Reçu `63-RESULTAT-CI.json`. Assemblage statique revérifié après publication ; aucun résultat Android nouveau. Aucune relance. Cause administrative ou technique non établie. PR112 conservée en brouillon, passation de qualification sur le SHA de code ci-dessus.
