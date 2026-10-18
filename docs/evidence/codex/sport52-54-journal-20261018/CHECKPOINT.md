# Codex — port fonctionnel Sport 52–54 vers le journal Android

18 octobre 2026. **Code publié pour qualification croisée ; non compilé et non exécuté en Kotlin dans cet environnement. Pas une intégration Android totale.** Le SHA exact du commit contenant ce checkpoint est indiqué dans la PR de livraison ; ne pas lui attribuer les résultats de sa base.

## Mandat et références vérifiées

Préparation fonctionnelle indépendante autorisée pendant la qualification Outdoor #102 : domaine, moteurs, stockage, tests et contrats seulement. Branche `codex/sport52-54-journal-20261018`, base qualifiée #101 `ec3874e8ca1f0604510d9bf2ae1d41c6ee25a203`, descendant du socle #99 `22b3f3ab9fe45b0ef941572e1017f4748850c5ef`. Le correctif de sélection graphique `53a675ec` est donc déjà présent et n'est pas redéveloppé.

Laboratoire #22 revérifié : `4244cb15b109b0a95ba6b8c057306daa0bf1ed32`. Il prolonge le code moteur `9e6cd3e251eca0aef041715dbb5a6edd2c38390e` et apporte les dix `SportReceptionLoopTest`. Outdoor #102 revérifiée : `9c257de3c5c9e68f71e3d447136d4cda9cbcb761`, encore en brouillon, reçu publié avec une étape service/guidage restant ouverte dans le checkpoint. Aucun de ses fichiers modifiés n'est touché ici ; la liste exacte de protection est dans `frontiere-grok.json`.

## Produit développé

- Sport 52 : formule de contribution active et repli prudent portés dans le moteur produit, filtres de provenance et de validation conservés. Corrections et suppressions restent celles du journal existant.
- Sport 53 : modèles, moteur du laboratoire, engagements récurrents/ponctuels et exceptions persistés dans le journal existant ; fuseau facultatif des préférences compatible avec les anciens JSON ; édition périmée refusée. Aucun engagement transformé en activité.
- Sport 54 : définition et état de batterie persistés, associations vers les `TestResult` canoniques, transaction atomique d'association, idempotence, interruption/reprise, correction lue sans seconde mesure, suppression explicitement manquante, restauration validée avant écriture. Les tentatives guidées réutilisent le mécanisme Benchmark existant.
- Lecture : `Repository.sportSnapshot` construit un instantané cohérent sous transaction Room ; `SportJournalSnapshot.overview` délègue à `SportDirector`, au Coach unique et aux moteurs existants.
- Inventaire : nouveaux types annoncés et effaçables sélectivement. Aucun changement de schéma, version, permission, clé, signature, CI ou dépendance externe. Seule dépendance de projet ajoutée : `:content` aux tests instrumentés de `data-local`.

## Fichiers et contrats

`domain-model/Model.kt` reçoit uniquement le fuseau optionnel ; `SportPlanningModel.kt` et `BatteryResultLink.kt` portent modèles et association. `engine-core` reçoit `SportDirector`, `SportPlanner`, `AssessmentBatteryEngine`, leur fermeture de dépendances `BikeReferences`, `BrickPrograms`, `LongDistanceCalibration`, l'adaptateur `SportJournalSnapshot` et `SportJournalValidation`. Raccords limités dans `Coach.kt`, `Engine.kt`, `Journal.kt`, `DataInventory.kt`. `data-local/LocalStore.kt` expose les opérations transactionnelles et protège corrections/restaurations ; son build ne change que la dépendance interne de test.

Contrat détaillé : `docs/evidence/codex/sport52-54-journal-20261018/CONTRAT-STOCKAGE.md`.

Tests portés, écrits mais **non exécutés** : ContributionCoherenceTest (11), SportPlannerTest (13), AssessmentBatteryTest (12), SportIntegrationReadinessTest (8), SportReceptionLoopTest (10). Tests de raccord ajoutés : SportJournalSnapshotTest (6), NativeSportJournalTest (5 instrumentés). DataInventoryTest est complété, sans retrait de ses assertions.

## Contrôles réellement exécutés

| Commande | Résultat local |
|---|---|
| `git diff --cached --check` | réussi après correction d'une ligne vide finale ; nouveau contrôle dans `controles-statiques.txt` |
| `python3 tools/check_journal_kinds.py` | réussi, 23 types déclarés |
| `python3 -m unittest discover -s tools -p test_check_journal_kinds.py` | 6 tests Python exécutés et réussis |
| `python3 docs/evidence/codex/sport52-54-journal-20261018/verifier_frontiere.py` | périmètre, absence de chevauchement Outdoor, 11 déclarations principales uniques et verrous Gradle inchangés vérifiés |
| essai ciblé Gradle hors ligne strict ci-dessous | échec environnement avant compilation Kotlin ; zéro test Kotlin exécuté |

Commande Gradle réellement tentée avec le Gradle 9.6.0 installé :

```sh
env JAVA_HOME=/workspace/work/integration-20261018/java17 \
  GRADLE_USER_HOME=/workspace/sport-build/gradle-home \
  ANDROID_USER_HOME=/workspace/sport-android-user ANDROID_HOME=/workspace/sport-sdk \
  /workspace/sport-toolchain/gradle-9.6.0/bin/gradle :engine-core:test \
  --tests com.programmesport.SportReceptionLoopTest \
  --offline --dependency-verification=strict --no-daemon
```

Les premières tentatives ont rencontré les répertoires personnels en lecture seule et les sockets isolées. Avec les emplacements inscriptibles et l'accès socket du processus, la configuration aboutit puis `:domain-model:compileKotlin` échoue : Kotlin 2.4.20 et kotlinx-serialization 1.9.0 absents du cache hors ligne. Journal exact : `qualification-offline.log`. Réseau géré revérifié : seuls `corretto.aws` et `www.corretto.aws` autorisés. Aucun nouvel essai Maven, aucune installation recommencée, aucun verrou ni empreinte changé.

## Scénarios préparés, pas encore prouvés par exécution

Les tests instrumentés emploient le vrai `NativeDurabilityHarness`, la base SQLCipher et les fabriques de production, avec réouverture et `Repository.restore`, pas un dépôt simulé : engagements déplacés + fuseau + sauvegarde portable chiffrée ; batterie partielle puis reprise + correction canonique ; référence corrompue et écriture échouée sans perte ; réimport TCX idempotent + correction + suppression ; inventaire et effacement sélectif. Ils utilisent des délais bornés et aucune attente `sleep`.

Les six nouveaux tests purs vérifient : remplacement d'une mesure, suppression explicite/manquant, référence orpheline refusée, anciennes préférences et cours sans activité, contribution unique après correction, calibrage par durée active et archive ancienne sans crash.

## Qualification demandée sur le SHA publié exact

Dans l'environnement fonctionnel, sans changer dépendances, versions ou empreintes :

```sh
./gradlew :engine-core:test --dependency-verification=strict --no-daemon \
  --tests com.programmesport.ContributionCoherenceTest \
  --tests com.programmesport.SportPlannerTest \
  --tests com.programmesport.AssessmentBatteryTest \
  --tests com.programmesport.SportIntegrationReadinessTest \
  --tests com.programmesport.SportReceptionLoopTest \
  --tests com.programmesport.SportJournalSnapshotTest \
  --tests com.programmesport.DataInventoryTest \
  --tests com.programmesport.ActiveDurationTest \
  --tests com.programmesport.ActiveDurationIntegrationTest \
  --tests com.programmesport.SportLab46IntegrationTest
./gradlew :data-local:compileDebugAndroidTestKotlin --dependency-verification=strict --no-daemon
```

Puis, sur le banc jetable de bibliothèque, exécuter les cinq `com.programmesport.NativeSportJournalTest` avec la chaîne instrumentée existante et vérification stricte. Ce sont des tests ART/SQLCipher demandés, pas des tests Robolectric. Ne produire aucune APK utilisateur, signature Preview ou Release. Publier commandes, XML/résultats et SHA complet réellement testé. En cas d'échec, reproduire le même scénario sur la base avant attribution.

## Prêt, ouvert, dépendances

Le code et les scénarios sont prêts à être examinés et qualifiés, **pas à être déclarés compilés ni intégrables sans réserve**. Compilation, 60 tests de réception/raccord purs nouveaux ou portés, inventaire et non-régression ciblée, cinq tests natifs, puis compatibilité app-ui restent à vérifier. Aucun résultat Robolectric, CI, ART ou Galaxy propre à ce lot n'est revendiqué.

Les deux incohérences héritées `EnduranceProgressTest` et `EngineTest` restent inchangées : le reçu #102 confirme leur reproduction sur la base ; aucune correction publiée dans les fichiers comparés. Ne pas les masquer ni lancer ici une correction concurrente. Le port du Coach complète les familles laboratoire ; il demande une non-régression ciblée avant utilisation produit.

Grok Bot qualifie le SHA exact sur sa propre branche, sans modifier celle-ci. Après réception qualifiée de #102, créer la convergence depuis son HEAD livré, transférer ce lot sans le réécrire, puis raccorder AppModel/planning/batteries. L-CL-25 et la revue Experience Claude restent l'étape suivante ; aucun registre graphique, admission historique L-CL-24, garde de rendu ou fichier Experience n'a été modifié. #23 Outdoor préparation reste séparée. Aucune fusion automatique.
