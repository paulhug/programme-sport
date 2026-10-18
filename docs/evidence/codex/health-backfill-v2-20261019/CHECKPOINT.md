# CV-SANTE-1/2/3 — registre v2 et raccords de rattrapage

## Mission et références

Corriger le rattrapage Santé et ses confirmations, sans changer les branches qualifiées par Oki. Branche propre `codex/health-backfill-v2-20261019`, parent Android vérifié `82461af4a587ba1b3bebe72b944c81dd36d7b124` (#106). Claude revérifié à `06429c102fd6bdb6b5a6006a5b8e03494275b7ee`, sans changement concurrent de son contrat. #106 n'a pas été modifiée. Base connue : D-824-01/02 de planning, hors de ce lot Santé.

Exception prioritaire mandatée : Oki a signalé GK-107-01 bloquant ; le catalogue modifié dans #107 n'avait pas son empreinte actualisée. Correction publiée séparément sur #107 : **8eab4968ee14b1dfc4b4ce64618a8166c06fe003**, preuve `docs/evidence/codex/reception-p0-20261018/07-PACK-GK10701.md`. Contrôle ContentPack conservé, aucun JSON ou dépendance changé. Puis reprise du chantier Santé.

## Réellement développé

- `BackfillLedger.kt`, `HealthSync.kt` : format v2 rétrocompatible, plusieurs plages exactes, récent borné à l'instant de lecture, attente et échecs par période, trous calculés sans enveloppe, phases RECENT puis HISTORY et arrêt historique après deux essais. Ancien test de longue absence corrigé : la plage ancienne est conservée et le trou exact subsiste.
- `HealthBackfillHost.kt` : partition durable canal/sélection, migration v1 même lors d'un premier changement de sélection, confirmation prouvée par le run conservé et les tâches de chaque famille ; chemin manuel long distinct ; tranquillité persistée, tentative ≠ couverture ; mise à jour atomique des réglages.
- `HealthDataStore.kt`, `HealthRecentRead.kt` : même archive/source/staging, exception contrôlée pour lecture récente à côté d'une attente automatique ancienne disjointe de même sélection ; aucune annulation de pages, aucun consentement implicite ; unicité des attentes récentes préservée, protection des jetons HC réservés.
- `HealthConnectDataImport.kt`, `HealthConnectDataEntry.kt`, `SamsungDataImport.kt`, `SamsungHealthDataEntry.kt` : branchement des deux phases réelles, confirmation manuelle complète même sur plusieurs années, refus de couverture partielle, consentement relu, choix historique non écrasé par une tranche automatique, actions explicites de reprise/arrêt. Les lectures de changements normales restent présentes ; aucune avancée de jeton réservé par un ancien import.
- Tests existants adaptés aux garanties v2 exactes (26 cas HealthSync conservés, dont deux noms de tests devenus inexacts mis à jour) ; 8 contre-épreuves du registre ; 17 cas SQLite/Robolectric répartis dans trois suites (dont les 3 hôtes existants) pour confirmations, sélection, canaux, réouverture, restauration et isolement des attentes.
- Contrat destiné à Claude : `docs/contracts/HEALTH-BACKFILL-V2-CODEX-20261019.md` ; outillage de vérification autonome dans `tools/health-backfill-v2/`.

Aucun modèle de données brutes remplacé, aucune base/table ou archive créée, aucun identifiant/provenance/algorithme de correction changé. Aucun manifeste, permission, chiffrement, clé, secret, dépendance Gradle, illustration, moteur Sport ou CI modifié.

## Preuves AVANT / APRÈS réellement exécutées

Le cache Gradle produit connu est incomplet (Kotlin 2.4.20 / serialization 1.9.0). Aucun téléchargement, nouvelle installation ou répétition Maven lancé. Un compilateur **autonome Kotlin 2.3.21 déjà livré avec Gradle 9.6** et le JDK 17 présents ont servi à des expériences ciblées ; aucune version du projet changée.

```sh
python3 tools/health-backfill-v2/verify-core.py \
 --gradle-home /workspace/sport-toolchain/gradle-9.6.0 \
 --java /workspace/work/integration-20261018/java17/bin/java \
 --out /workspace/work/health-backfill-20261019/proof
```

- **AVANT : quatre défauts reproduits** en compilant une extraction textuelle des méthodes backfill réelles au SHA parent (pas une réimplémentation) : récent non proposé après confirmation, historique disjoint perdu, ancienne attente prioritaire, absence de voie longue. [AVANT.txt](AVANT.txt).
- **APRÈS : 34 contre-épreuves Kotlin autonomes réussies** : 26 méthodes de HealthSyncTest avec un petit adaptateur d'assertions portable, puis les 8 vérifications de BackfillLedgerChecks. Le vrai HealthSync et le vrai registre sont compilés. Deux types dépendants sont extraits textuellement de leurs sources ; le rôle de ce runner est explicite. [APRES.txt](APRES.txt), journaux de compilation joints.
- **Ce ne sont pas des exécutions JUnit/Gradle ni des tests Android.** L'adaptateur d'assertions du runner n'est pas présenté comme une qualification du banc JUnit. Les 8 wrappers JUnit ont les mêmes contre-épreuves ; ils n'ont pas été exécutés sous JUnit ici.
- Analyse syntaxique PSI des fichiers Kotlin modifiés via `ParseKotlin.java` : aucune erreur (voir SYNTAXE.txt). Cela ne résout pas les types Android et ne remplace pas une compilation.
- `git diff --check`, contrôle des chemins exclus et des noms de réglages (77/80 caractères, regex existante respectée), conservation du nombre de tests HealthSync : OK.

Les essais de construction du runner ont nécessité de corriger l'extraction de constantes et d'ajouter les surcharges d'assertion/types manquants ; aucune qualification du produit n'a été déduite de ces essais. Une première passe des tests adaptés a trouvé un mauvais choix de phase dans le helper de longue absence : corrigé en phase HISTORY explicite, sans assouplir l'assertion de trou ou de plage.

## Réception demandée et niveau de preuve

| Scénario | Vérification disponible |
| --- | --- |
| 9 h → 16 h, pas de journée future lue | Registre exécuté ; hôte SQLite écrit non exécuté |
| Moins de 15 minutes | Tentative persistée et hôte à horloge fixe écrit, non exécuté |
| Ancien échec sans bloquer le récent | Registre exécuté ; coexistence contrôlée SQLite écrite, non exécutée |
| Import complet de plusieurs années | Voie registre exécutée ; preuve de run/tâches et réouverture écrites, non exécutées |
| Partiel / non confirmé | Tests distincts de run en pause, aperçu complet non confirmé et import partiel confirmé écrits, non exécutés |
| Longue absence, trou conservé | Registre et HealthSyncTest exécutés via runner autonome |
| Migration v1 → v2 | Codec exécuté ; migration hôte au premier changement de sélection écrite, non exécutée |
| Deux canaux / sélection différente | Tests hôte et staging écrits, non exécutés ; partition et contrôles statiques |
| Correction tardive / import répété | Registre idempotent exécuté ; réutiliser HealthPlatformStoreTest sur les vraies révisions, sans le revendiquer exécuté |
| Réouverture / restauration | Tests hôte écrits, non exécutés ; restauration conserve le curseur local, sans inventer un curseur depuis les seules mesures restaurées |

**Non compilé ici : application Android, variantes Samsung et raccords SQLite. Aucun Robolectric, ART, SDK fournisseur ou Galaxy exécuté.** Aucune campagne concurrente demandée à Oki. Reprendre, **après sa campagne actuelle**, une qualification croisée ciblée du SHA exact publié :

```sh
./gradlew :experience-2027:test --tests '*HealthSyncTest' --tests '*BackfillLedgerTest' \
 --dependency-verification=strict --no-daemon
SPORT_TEST_JAVA_HOME=<jdk21> ./gradlew :app-ui:compileDebugKotlin :app-ui:compileDebugUnitTestKotlin \
 :app-ui:testDebugUnitTest --tests '*HealthBackfillHostTest' --tests '*HealthBackfillV2PersistenceTest' \
 --tests '*HealthRecentReadStoreTest' --tests '*HealthPlatformStoreTest' \
 --dependency-verification=strict --no-daemon
```

Puis compilation de la variante Samsung avec l'AAR officiel **déjà disponible**, propriété existante `-PsamsungSdkAar=<chemin local>` (aucun SDK joint à cette livraison), et contre-tests existants `HealthConnectDataImportTest`, `SamsungPendingImportTest`, `HealthSync2027JourneyTest`. Ne pas lancer une campagne générale. Publier XML, SHA exact et variante réellement compilée. Corriger les défauts démontrés avant toute réception.

## Limites, dépendances et suite

Livraison à relire et qualifiable, **pas annoncée prête à fusionner**. Les scénarios d'hôte/fournisseur n'ont pas été exercés ici ; risques concentrés sur lifecycle/consentement, staging et réouverture réelle. Un import manuel incomplet, une autre sélection, une attente illisible ou manuelle gardent une intervention explicite. Pour un ancien run HC qui possède déjà des jetons, le récent fonctionne en snapshots ; les changements plus anciens peuvent être différés jusqu'à résolution explicite de ce run, sans avancer ses jetons en silence. Les nouveaux rattrapages HC n'en réservent plus.

Le format de sauvegarde portable existant exclut volontairement réglages/jetons/consentements : il n'a pas été modifié. Une restauration dans une installation neuve ne transporte donc pas ce registre ; les mesures seules ne prouvent pas les périodes vides. La conservation sur mise à jour/réouverture et la conservation du registre local pendant restauration sont traitées ici. Les textes techniques sont provisoires, leur présentation finale relève de Claude selon le contrat de raccord.

Prochaine action : Oki, après sa file actuelle, qualification ciblée du SHA livré ; Claude, revue du raccord typé sans redessiner les lecteurs. Aucun lancement d'APK, Release, signature ni fusion automatique. SHA exact, PR et ce chemin sont indiqués dans la description GitHub.
