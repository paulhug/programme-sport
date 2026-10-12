# Registre global des livraisons

Photographie du 12 octobre 2026, après fetch des trois dépôts. Les SHA sont ceux des branches distantes ce jour-là. Un SHA non audité n'hérite pas du verdict d'un ancêtre.

Aucun lot n'est **Validé Android** ni **Validé Galaxy**. Le cycle 5 (`58418e3` dans `mistral-audit/registre-2027`, pointeur de branche `846c556`) qualifie trois SHA sous conditions. Le cycle 6, publié par la PR #22, en ajoute deux : L-GK-10 `5720ba9` et L-CL-07 `2dbbe2a0`. Les horodatages sont du 12 octobre 2026 (`handoff/audit/validations/NOTE-DATES.md`). Cinq lots portent PRÊT À INTÉGRER. Leurs écrans Android ne sont pas Validé Android par ces phrases.

Légende des dépôts : `app` = `paulhug/programme-sport`, `lab` = `paulhug/programme-sport-lab`, `ed` = `paulhug/programme-sport-editorial-collecte`.

## Trois versions

Lecture du 12 octobre 2026, après les fiches des propriétaires (PR #12 à #17). La colonne Verdict reprend la décision déjà écrite sur le SHA audité. Elle n'est pas un nouveau contrôle. Le mot PRÊT À INTÉGRER n'est posé que là où l'audit a dit le lot intégrable. Une correction annoncée par l'auteur ne lève pas un BLOQUÉ.

| ID | Dernière livrée | Dernière auditée | Verdict sur le SHA audité | Intégrée |
| --- | --- | --- | --- | --- |
| L-WK-01 | `66f0d047` | `66f0d047` | passation, aucune action (cycle 2) | oui, base de la branche Cursor |
| L-CU-01 | `58b196c5` | aucune | non audité | oui |
| L-CU-02 | `1fe7fde2` | `395d849`, `5f205d2`, et catalogue `5df238e3` | catalogue PRÊT À INTÉGRER (cycle 5, MA-09-4 ouvert) ; moteur conforme (cycle 2) | règles d'admission à `42c58c61`. Corpus non recopié. `DailySelector` inchangé |
| L-CU-03 | `cd806d6f` | `c4415e1` | EN ATTENTE DE PREUVES (lu, non exécuté) | oui, depuis `c469764d` |
| L-CU-04 | `b51a5998` | `c25aff04` | PRÊT À INTÉGRER (cycle 4), puis assemblé | oui. Pas Validé Android. Revue esthétique : corrections demandées (L-CL-08) |
| L-ML-01 | `881530f` | `881530f` | BLOQUÉ (SPORT-S-01, SPORT-S-02) | aucune |
| L-ML-02 | `ee64333` | `ee64333` | BLOQUÉ | aucune |
| L-ML-03 | `91d7f06` | `325a322` | BLOQUÉ | aucune |
| L-ML-04 | `de188529` | `2e6cba8a` | PRÊT À INTÉGRER, sous conditions (cycle 5), sur `2e6cba8` seulement. SPORT-S-01 et SPORT-S-02 clôturés sur ce SHA. Écrans Compose non vérifiés. `de188529` n'hérite pas | empreinte `SportInputDigest` à `86ca4400`. Pas `of`, pas les écrans, pas `de188529` |
| L-GK-01 | `0a588e9` | `0a588e9` | BLOQUÉ (GEO-S-01, localisation rouge) | aucune |
| L-GK-02 | `bb26a071` | `50c70cfc` | PRÊT À INTÉGRER, sous conditions (cycle 5). MA4-01, MA4-03 et GEO-S-01 clôturés. Localisation instrumentée encore ouverte | aucune dans l'application. Le tip lab `19558d5` est postérieur et n'hérite pas |
| L-GK-03 | `c25aff04` | `c25aff04` | PRÊT À INTÉGRER | oui, via L-CU-04 |
| L-GK-04 | `49b50bb` | `49b50bb` | BLOQUÉ, remplacé | aucune |
| L-GK-05 | `5df238e3` | `5df238e3` | PRÊT À INTÉGRER (cycle 5). MA-09 points 1 à 3 clôturés. MA-09-4 ouvert, P3 | règles d'admission à `42c58c61`. Corpus non recopié |
| L-GK-06 | `5f205d2` | `5f205d2` | PRÊT À INTÉGRER (moteur intégrable, cycle 2) | port à côté de l'écran seulement |
| L-GK-07 | `198a8e72` | aucune | non audité | aucune |
| L-GK-08 | `50c70cfc` | `50c70cfc` | couvert par le verdict L-GK-02. GEO-S-01 clôturé sur ce SHA | aucune dans l'application. `StoreLock` n'est pas une classe du produit |
| L-GK-09 | fiche sans code nouveau | aucune | non audité. Ne ferme aucune demande | aucune |
| L-CL-01 | `023b590` | aucune sur ce protocole | déjà dans la base Work | oui |
| L-CL-02 | `c469764d` | `c4415e1` | EN ATTENTE DE PREUVES | oui, via L-CU-03 |
| L-CL-03 | `637c6d55` | `637c6d55` | conforme (cycle 3) | oui, comme kit. Passage esthétique 1 : pas Validé Galaxy |
| L-CL-04 | `d254d001` | `d254d001` | EN ATTENTE DE PREUVES (cycle 5, avec L-CL-05 à L-CL-08) | aucune |
| L-CL-05 | `f7f97200` | `f7f97200` | EN ATTENTE DE PREUVES. Compilation Android demandée à Cursor, hors produit | aucune |
| L-CL-06 | `1118c20d` | `1118c20d` | EN ATTENTE DE PREUVES | aucune |
| L-CL-07 | `2dbbe2a0` | `2dbbe2a0` | PRÊT À INTÉGRER, autonome (cycle 6). L-CL-04, L-CL-05, L-CL-06 et L-CL-08 restent EN ATTENTE DE PREUVES | `49fba882` : `ListRow` et `DesignSystemJourneyTest.kt` seulement |
| L-CL-08 | `cf031a07` | `cf031a07` | EN ATTENTE DE PREUVES pour ce SHA. Le passage 3 est ensuite validé esthétiquement par L-CL-10, pas par celui-ci | aucune |
| L-GK-10 | `5720ba9b` | `5720ba9b` | PRÊT À INTÉGRER (cycle 6). JVM et Robolectric. Pas Validé Android | `49fba882` : cinq fichiers |
| L-GK-11 | `715d2cc` | `715d2cc`, code `e13251b` | PRÊT À INTÉGRER, sous conditions. JVM 5/5. Instrumentation compilée, non lancée. Pas de position réelle | aucune. Le contrôleur GPS du produit couvre déjà session, révocation, absence, péremption, approximation et 50 m. Sonde hors produit |
| L-GK-12 | `05a4076`, code `070a9a0` | `05a4076` | PRÊT À INTÉGRER (cycle 8) | géométrie sur l'assemblage. Manifeste inchangé. Pas Galaxy |
| L-ML-05 | `de188529` | `de188529` | PRÊT À INTÉGRER. MA-08 clos. Aucun `.kt` de plus que `2e6cba8` | aucune copie. La référence lab est ce SHA. `3d87993` n'est pas ce verdict |
| L-ML-06 | `1a3c230` | `1a3c230` | PRÊT À INTÉGRER comme banc (cycle 8). Usage production interdit | aucune. `SportLoop` n'est pas appelé |
| L-ML-07 | `f6b78da` | `f6b78daf0f7cb355d9cfb83495ef60e00afbcd03` | PRÊT À INTÉGRER (cycle 9). JVM. Plafond 150 min et grip sans attempt | couvert par `7568295a` via `525746d`. Le commit `f6b78da` n'est pas recopié seul |
| L-ML-08 | `68316e9` | `68316e9f1c147e9d95aaaf0fdf4f8a72c1b7f216` | PRÊT À INTÉGRER (cycle 10), couvert par `525746d` | `7568295a` : frontière 21 km, plus longue sortie démontrée |
| L-ML-09 | `321195f` | `321195fcea3d24340c053bd007963ee7bc28f8b9` | PRÊT À INTÉGRER (cycle 10), couvert par `525746d` | `7568295a` : sept états, `PARTIAL`, `ABANDONED`, `corrected` |
| L-ML-10 | `525746d`, tip `cc71eb7` | `525746d286df6ce9e21462ed87dfc2e57f9972c1` | PRÊT À INTÉGRER (cycle 10). SHA sportif unique. 78 tests JVM du lab, pas une validation Android | `7568295a`. JVM produit 7/7. Robolectric 6/6, SQLite de framework |
| L-CL-09 | `102f8289`, code `9ac41cd5` | `102f8289` | PRÊT À INTÉGRER pour l'Experience de cette branche (cycle 8). Le `MainActivity` du produit n'est pas celui-là | aucune. Report fichier par fichier non fait |
| L-CL-10 | `9bcd1c7e`, code CL-13 `89524b4d` | `89524b4de2f4e0e11f4c477661a76807c9239ea7` pour CL-13 | CL-13 PRÊT À INTÉGRER (cycle 9). Revue passage 3 vérifiée, pas Validé Android ni Validé Galaxy | `31d98f68` : `ListRow` et `DesignSystemJourneyTest` seulement |
| L-GK-13 | `2e4f60e`, code `e1ab2ac` | `2e4f60edff0f950d26ded804cb05a2b41eb4dd26` | PRÊT À INTÉGRER (cycle 9). JVM 82/82. Lac = étendue non confirmable | `31d98f68`, toujours dans `7568295a` : chaîne sur l'écran de parcours du produit. Géocodeur IGN existant. Pas le lab entier |
| L-CL-11 | `ae7b4e7` | `ae7b4e7ed2cb10b345c3c5121e45428dabf2bad7` | PRÊT À INTÉGRER sous conditions (cycle 11). La mémoire réelle est à Cursor | `466d4844` : Aujourd'hui, préférences privées `first-use-2027`, hors journal. Visible seulement si la proposition est une prise de repères |
| L-CL-12 | fiche `d13e573`, code `6284765` | code `6284765bf6384c76d0d0189c83305c305daa930e`, fiche `d13e5734323cbbaebb5e1b1244d38e46e531f0ca` | réserve de raccord levée (cycle 15). Le Host de `7568295a` distinguait déjà `TooDense` et `Refused` | `48ceaa3c` : `HealthHistory` et `HealthHistory2027`. `Health2027.kt` et l'agrégation 717 requêtes ne sont pas repris |
| L-CL-13 | `b688db1` | `b688db1502e2d6af5def7ebe5c1f6b3510b8a7b2` | conforme pour l'UX (cycle 15). L'écran R23 reste au laboratoire | `48ceaa3c` : `ActivityOutcome` sur l'accueil Entraînement, le bilan, Aujourd'hui, Progrès et l'historique. Pas `ActivityJournal2027` |
| L-ML-11 | `8701049` | — | PRÊT À INTÉGRER (cycle 16, PR #45). JVM. Non importé : les écrans n'appellent pas `SportHistory`, `JournalScenes` ni `AssistantSportBridges`. Le cycle 15 reste. R23 non raccordé | aucune adoption. Verdict : `handoff/audit/validations/L-ML-11.md` |
| L-GK-14 | `5bafb27` | `15d8b15ecab08b74e5a512d438eb3be7996a05d4` | PRÊT À INTÉGRER (cycle 12), consolidé dans L-GK-17 | `466d4844` : classement des natures. La route empierrée n'est pas un sentier. `1adc3c2` n'est pas recopié seul |
| L-GK-15 | `5510c2d` | `15d8b15ecab08b74e5a512d438eb3be7996a05d4` | PRÊT À INTÉGRER (cycle 12) | pas de second moteur. Le diagnostic du produit dit déjà que le rayon n'est pas le terrain. Précision absente ≠ écart nul |
| L-GK-16 | `1adc3c2`, tip `6c0b0a2` | `15d8b15ecab08b74e5a512d438eb3be7996a05d4` | PRÊT À INTÉGRER (cycle 12) | `TrackAlignment` non recopié. `OutdoorProgress` refuse déjà une boucle ambiguë. Pas de rattachement au 3e tour par trace horodatée |
| L-GK-17 | `73820a5`, code `15d8b15` | `15d8b15ecab08b74e5a512d438eb3be7996a05d4` | PRÊT À INTÉGRER (cycle 13). Référence géospatiale consolidée. JVM audit 18/18 | `466d4844`. `prefer importance=6` pour marche et trail. Route et vélo distincts. Pas une garantie de sécurité |
| L-AU-01 | `846c556` | — | documents. Cycle 5 publié (`58418e3`). Cycle 7 lu à `2b5051f`, dépôt éditorial | — |

Les fiches des propriétaires sont dans `handoff/mistral-lab/livrables/`, `handoff/grok/livrables/` et `handoff/claude/livrables/`. Celles de Cursor sont dans `handoff/cursor/livrables/`. Aucune nouvelle phrase PRÊT À INTÉGRER n'est arrivée avec ces fiches.

## Cycle 9

PR #36, fast-forward de `handoff/experience-2027` vers `fbe9f8e3`. Quatre fichiers dans `handoff/audit/` seulement. SHA vérifiés : L-ML-07 `f6b78daf0f7cb355d9cfb83495ef60e00afbcd03`, L-GK-13 `2e4f60edff0f950d26ded804cb05a2b41eb4dd26` (code `e1ab2accc566605290271c686446b7a14a5996b5`), CL-13 `89524b4de2f4e0e11f4c477661a76807c9239ea7`. L'audit écrit aussi 21/21 sur les tests journal/sécurité à `63759c0`, assertions de purge conservées.

Assemblage `31d98f6886052ec1f36163bc7c0012e7e8d8c670` : CL-13 reporté (deux fichiers). L-GK-13 raccordé à l'écran de parcours et au géocodeur IGN, pas au module lab. L-ML-07 n'est pas copié. L-GK-11 n'ajoute pas de code. `SportLoop` n'est pas appelé. `SessionReducer` n'est pas modifié. Aucune APK.

## Cycles 10 à 12

PR #37, #38 et #39, fusions documentaires dans cet ordre. Chaque fusion n'ajoute que des fichiers dans `handoff/audit/validations/`. Aucun code produit. PR #40 (L-GK-17) n'est pas fusionnée.

| Cycle | Fusion | Fichiers |
| --- | --- | --- |
| 10 | `00ddb21d8a18473e44e483f8312aff263a2534f0` | `L-ML-08.md`, `L-ML-09.md`, `L-ML-10.md` |
| 11 | `6bf90f404e50954f4c8d700d8e361ecb91019dbf` | `L-CL-11.md`, `L-CL-12.md` |
| 12 | `835b7118ecdfb8c35558c26a3c51d1f33088f6d9` | `L-GK-14-15-16.md` |

SHA vérifiés présents : sport `525746d286df6ce9e21462ed87dfc2e57f9972c1`, ancêtres `68316e9f1c147e9d95aaaf0fdf4f8a72c1b7f216` et `321195fcea3d24340c053bd007963ee7bc28f8b9` ; L-CL-11 `ae7b4e7ed2cb10b345c3c5121e45428dabf2bad7` ; L-CL-12 code `6284765bf6384c76d0d0189c83305c305daa930e`, fiche `d13e5734323cbbaebb5e1b1244d38e46e531f0ca` ; Outdoor `1adc3c2aa96b3f04214f045880395d229e101b98`. Le tip `6c0b0a227ca40b06f7fcc95a29dbe7c665142ffc` ajoute deux documents, pas de Kotlin. L-GK-17 `73820a5cdb052669fedb4fa4831c632126c580b1` existe et n'a pas de verdict.

Assemblage `7568295a8b657197f9234216c693b1120e20bc6f` : le journal de `525746d` passe par `Training2027`, `SessionReducer` et `LocalStore`. `SportLoop` n'est pas appelé. JVM `SportConsolidationTest` 7/7. Robolectric `SportJournalJourneyTest` 6/6, SQLite de framework, fichier fermé puis rouvert. SQLCipher, tests instrumentés et Galaxy ne sont pas exécutés. `easyPlan` ignore l'état si une course abandonnée lui est passée directement : anomalie pour Mistral Sport, pas un second moteur. Le Host envoie `limited` vers `TooDense` et un reçu changé vers `Refused`. L'écran L-CL-12 n'est pas importé. Aucune APK. Preuve : `docs/cursor/PREUVE-SPORT-CONSOLIDE-20261012.md` sur la branche d'assemblage.

L-CL-13 (`b688db1`, PR #42) signale un défaut confirmé de `SportHistory.volume()`, `weeklyVolumes()` et `JournalScenes.journal()` : une `PARTIAL` peut compter comme une séance terminée. Ces classes ne sont pas dans l'assemblage. Aucun correctif parallèle. L-ML-11 est le lot dédié. Les compteurs ne sont pas validés pour la bêta. La fiche n'est pas fusionnée ici : elle attend sa qualification.

## Cycle 13

PR #41, fusion `e6bd992e062cd7fa6121b4152493ab7918790281`. Un fichier : `handoff/audit/validations/L-GK-17.md`. Aucun code produit dans cette fusion.

SHA vérifié : `15d8b15ecab08b74e5a512d438eb3be7996a05d4`. Tip documentaire `73820a5cdb052669fedb4fa4831c632126c580b1`, même Kotlin. Il remplace `1adc3c2` comme référence géospatiale. Audit : 18/18 JVM.

Assemblage `466d4844d8f00e5d2d73351a096dcc96aedc2798` : `RouteMath.routeUrl` envoie `prefer importance=6` pour la marche et le trail. La course sur route garde les interdictions de sentier, chemin et escalier. Le vélo reste sur BRouter. Les notes du tracé sont sur l'écran de parcours. Fixtures Guillestre → Ceillac, Ceillac, et boucle Guillestre → Mont-Dauphin : URL identiques aux fichiers archivés, aucun appel réseau. `IgnFootPreferenceTest` 4/4. `OutdoorProgressTest` 22/22. `FirstUseTest` 7/7. `FirstUse2027JourneyTest` 5/5, Robolectric, police 200 %. `:connectors:testDebugUnitTest` non exécuté : artefacts Android absents du cache hors ligne. Compilation `:connectors:compileDebugKotlin` et `:app-ui:compileDebugKotlin` réussies. Pas d'instrumenté, pas de GPS, pas de Galaxy. L'émulateur n'est pas relancé. Aucune APK. Preuve : `docs/cursor/PREUVE-OUTDOOR-PREMIERE-FOIS-20261012.md` sur la branche d'assemblage.

## Cycle 15

PR #44, fast-forward vers `54769444ab8f4257a878b820b173b96a5ff19f32`. Un fichier : `handoff/audit/validations/ASSEMBLAGE-SPORT-7568295.md`. Aucun code produit dans cette fusion.

L'audit a rejoué 24 tests sur l'assemblage `7568295` : les compteurs du produit sont fidèles. Le défaut M1 (`SportHistory` / `JournalScenes` à `525746d`) reste dans le laboratoire et n'est pas exposé par ces compteurs. La réserve du cycle 11 sur L-CL-12 est levée. L-CL-13 est conforme pour l'UX. L'écran R23 n'est pas raccordé.

Assemblage `48ceaa3ca40ea2f8374b6507a3b9039ecc5fbfe4` : `HealthHistory` et `HealthHistory2027` viennent de `6284765`. Le Host et `Health2027.kt` ne sont pas remplacés. L'agrégation de `c987cbbc` n'est pas retouchée. `ActivityOutcome` de `b688db1` est la présentation des sept états. Une partielle n'est pas comptée comme terminée. `JournalScreenLocalStoreTest` écrit dans Room, rouvre le fichier, puis compose `HistoryScreen`. JVM : `HealthHistoryTest` 9/9, `ActivityOutcomesTest` 5/5, `TrainingEngineTest` 10/10, `ProgressUniverseTest` 4/4, `ProgressRhythmTest` 2/2, `TodayComposerTest` 12/12. Robolectric : `HealthHistory2027JourneyTest` 4/4, `HealthHistoryPlatform2027Test` 8/8, `JournalScreenLocalStoreTest` 1/1, `SportJournalJourneyTest` 6/6. SQLite de framework. `:app-ui:compileDebugKotlin` réussit. Pas d'APK, pas de Galaxy. L-ML-11 `870104923ea0dd592419d0613a537cbcd957c19a` n'est pas appliqué. Preuve : `docs/cursor/PREUVE-EXPERIENCE-RACCORD-20261012.md` sur la branche d'assemblage. Recette privée : `docs/cursor/RECETTE-GALAXY-PRIVEE-20261012.md`.

## Cycle 16

PR #45 reste ouverte. Elle n'est pas fusionnée : son diff contre `d45df4b7` supprime `handoff/audit/validations/ASSEMBLAGE-SPORT-7568295.md` et réécrit douze lignes de ce registre. Seul `handoff/audit/validations/L-ML-11.md` est repris, depuis `0774103c2e9c4e08519e791a717e952bed048172`. La fiche du cycle 15 reste.

Verdict : L-ML-11 `870104923ea0dd592419d0613a537cbcd957c19a` est PRÊT À INTÉGRER. Contre-épreuve indépendante rouge sur `525746d` (`expected 1 but was 2`), puis verte sur `8701049` (3/3). `JournalFidelityPartialSessionsTest` 7/7. Non-régressions 38/38. `partialSessions` a la valeur par défaut 0. `ActivityFacts`, `SessionReducer` et `domain-model` sont inchangés. R23 `ActivityJournal2027` est un candidat d'interface. Le verdict ne révoque pas le cycle 15 et n'est pas un blocage produit. Preuve JVM seulement.

L'assemblage ne copie pas `SportHistory`, `JournalScenes`, `AssistantSportBridges` ni `ActivityJournal2027`. Les écrans ne les appellent pas. La candidate Preview est `d4be4f49e12926363e2c786162368e52b6d2c1f2` sur `cursor/android-convergence-2027`, note `docs/cursor/CANDIDATE-PREVIEW-GALAXY-20261012.md`. Aucune APK. Le workflow n'est pas lancé.

## Relecture des PR #12 à #17

12 octobre 2026, seconde lecture, après fetch. Les six PR étaient déjà fusionnées dans cette branche le 12 octobre 2026 à 14:39 UTC. Chacune ne modifie que le dossier de son auteur. Aucune ne dépose de code produit, de secret, ni de ligne dans `REGISTRE-GLOBAL.md`. Les SHA cités existent sur les branches sources (`git cat-file`). Aucune fiche n'écrit le mot PRÊT À INTÉGRER à la place de Mistral Audit. Le registre d'audit reste `409077c7910f905223c0c64a58d31d1742af07ff`, cycle 4, sans cycle suivant.

| PR | Commit de fusion | Dossier | Recevable |
| --- | --- | --- | --- |
| [#12](https://github.com/paulhug/programme-sport/pull/12) | `15a147ab` | `handoff/grok/` L-GK-01 à L-GK-07 | oui |
| [#13](https://github.com/paulhug/programme-sport/pull/13) | `858921a8` | `handoff/grok/livrables/L-GK-08.md` | oui |
| [#14](https://github.com/paulhug/programme-sport/pull/14) | `514a74d4` | `handoff/grok/livrables/L-GK-09.md` | oui |
| [#15](https://github.com/paulhug/programme-sport/pull/15) | `8664656d` | `handoff/mistral-lab/livrables/` L-ML-01 à L-ML-04 | oui |
| [#16](https://github.com/paulhug/programme-sport/pull/16) | `8307c5d4` | `handoff/claude/` L-CL-01 à L-CL-06 | oui |
| [#17](https://github.com/paulhug/programme-sport/pull/17) | `4045b30f` | `handoff/claude/livrables/` L-CL-07 et L-CL-08 | oui |

Écart de forme, conservé : plusieurs fiches partagent un commit, et le message dit `livraison(<agent>): reprendre <plage>` là où le protocole demande un commit par fiche avec le SHA court. Le contenu reste lisible et cantonné. Les six PR restent dans cette branche. Aucune n'est défaite.

La file **Prêt à intégrer** sur un SHA encore absent de `cursor/android-convergence-2027` est vide.

## Pointeur Claude hors fiche

`claude/youthful-faraday-jfif52` est à `9d3c8940d9aa53042019775b7a774b061539c5a9`. Parent : `cf031a070d5d091da49ee58b0f315f51781f2ea2` (L-CL-08). Le commit ajoute seize lignes à `HANDOFF.md` et renvoie vers cette branche. Aucun identifiant nouveau. L-CL-08 reste livré à `cf031a07`. Rien de ce pointeur n'entre dans l'application.

Tips de la lecture du 12 octobre au soir, dépassés par le cycle 5 pour les SHA nommés ci-dessous. L-ML-03 reste livré à `91d7f064c9f80378f4b948da772625ddb4a13ceb`.

## Cycle 5 — PR #18 et #19

12 octobre 2026, après fetch. Les deux PR partent de `e89d1999` et ne se chevauchent pas.

| PR | Fusion | Dossier | Recevable |
| --- | --- | --- | --- |
| [#19](https://github.com/paulhug/programme-sport/pull/19) | `27a82c77` | `handoff/audit/validations/` L-ML-04, L-GK-02, L-GK-05, L-CL-04-08 | oui. Quatre mots d'audit, SHA complets, aucun code |
| [#18](https://github.com/paulhug/programme-sport/pull/18) | `879d48f1` | `handoff/grok/livrables/L-GK-10.md` | oui. Un fichier, SHA `5720ba9bb1d18e797b0c277a9ee7f1fec4cc4244` présent sur `grok/ui-2027-outdoor-cursor`. La fiche dit elle-même non audité |

Écart de forme de la PR #19 : le premier commit regroupe trois verdicts. Le contenu reste dans `handoff/audit/`.

Limites recopiées des verdicts, pour l'assemblage :

- L-ML-04 `2e6cba8acc3e7fcf65b050bd691ec587835d32d7` : PRÊT À INTÉGRER. SPORT-S-01 et SPORT-S-02 clôturés (DigestCollisionsTest 4/4 par l'audit). Banc d'audit 1 566/0. Condition MA-08 : la fixture `run52-public-trek` avant toute fusion du laboratoire. Les écrans Compose de ce SHA ne sont pas vérifiés. Le tip `c7371bf079572bc7f142c78d94f2ba317d0f1cd7` est documentaire et n'hérite pas. Le tip suivant `de18852964b4a91d584811d20f1db32f64c089b1` non plus.
- L-GK-02 jusqu'à `50c70cfc9356d6cb0dbfdbf63db278a602cf1721` : PRÊT À INTÉGRER. MA4-01, MA4-03, GEO-S-01 clôturés. La localisation instrumentée (0 position) reste ouverte. Le tip `19558d5659f9dc6b6f4de66e760749836d8b7b10` n'hérite pas.
- L-GK-05 `5df238e3dae1212c1a82f6513faa7bad6c990864` : PRÊT À INTÉGRER. MA-09-4 reste ouvert. Le corpus n'est pas recopié dans l'application.
- Lecture du cycle 5, conservée : L-CL-04 à L-CL-08 étaient EN ATTENTE DE PREUVES. Le cycle 6 a nommé L-CL-07 seul, `2dbbe2a0`, PRÊT À INTÉGRER autonome. Les quatre autres restent EN ATTENTE DE PREUVES.
- Lecture du cycle 5, conservée : L-GK-10 était alors non audité. Le cycle 6 a nommé `5720ba9`.
- Raccord du 12 octobre au soir, assemblage `86ca44006d19924878d814db6b180fc6931abf1d` : seule `inputsDigest` est dans l'application. Preuve : `handoff/cursor/preuves/RACCORD-DIGEST-20261012.md`.

## Cycle 6 — PR #20, #21, #22 et #23

12 octobre 2026, après fetch. Chaque PR ne dépose qu'un dossier d'auteur ou `handoff/audit/`. Aucun code produit.

| PR | Fusion | Dossier | Recevable |
| --- | --- | --- | --- |
| [#22](https://github.com/paulhug/programme-sport/pull/22) | `762b5a21` | `handoff/audit/validations/` L-GK-10, L-CL-07, NOTE-DATES | oui. PRÊT À INTÉGRER nommé sur `5720ba9` et `2dbbe2a0`. Cinq lots, contrôles du 12 octobre |
| [#20](https://github.com/paulhug/programme-sport/pull/20) | `815ec1c8` | `handoff/mistral-lab/livrables/L-ML-05.md` | oui. Demande un audit de `de188529`. Ne se qualifie pas |
| [#21](https://github.com/paulhug/programme-sport/pull/21) | `ac56d925` | `handoff/grok/livrables/L-GK-11.md` | oui. Dit non audité. Ne transporte pas le verdict de `50c70cfc` |
| [#23](https://github.com/paulhug/programme-sport/pull/23) | `7e98c2ec` | `handoff/mistral-lab/livrables/L-ML-06.md` | oui. Demande un audit de `3d87993`. Ne se qualifie pas |

Le second commit de la PR #22, `174b6d29`, fusionné à `8a94822e`, nomme deux verdicts de plus :

- L-ML-05 `de18852964b4a91d584811d20f1db32f64c089b1` : PRÊT À INTÉGRER. MA-08 clos. map-v2 15/15, route-export 12/12, route-safety 8/8, rejoués par l'audit sans copie manuelle. Le moteur Kotlin est inchangé depuis `2e6cba8`. Rien à recopier dans l'application. `3d87993` (L-ML-06) reste hors de cette phrase.
- L-GK-11 `715d2cc1edf459b238c733d576a7c454c16447c6`, code `e13251bece83f581194561bd9e08662f4961be92` : PRÊT À INTÉGRER sous conditions. `LocationIntakeTest` 5/5. La sonde de premier plan est hors produit. L'application n'a pas de consommateur de ces types. La campagne instrumentée n'est pas lancée : l'émulateur de cet hôte ne démarre pas.

PR #24, fiche `handoff/grok/livrables/L-GK-12.md`, SHA `05a4076878de90fd593db8544e9dbc719cba5302` : recevable, non auditée. L'antiméridien n'entre pas dans l'application.

Report dans l'application, commit `49fba88238bc07b25a084788bc42124a36737a1c` :

- L-GK-10 : cinq fichiers. `ActionPair`, espaces insécables, `SportIcons.Routes`.
- L-CL-07 : `ListRow` et son test. Chemin fichier par fichier. Branche Claude non rebasée.
- JVM : `OutdoorPlanningTest` 12/12, `OutdoorPlanningBindingTest` 5/5.
- Robolectric : `OutdoorPlanning2027JourneyTest` 12/12, `DesignSystemJourneyTest` 1/1.
- `:app-ui:compileDebugKotlin` : BUILD SUCCESSFUL. Ce n'est pas une exécution instrumentée.
- Émulateur : KVM utilisable (`KVM_CREATE_VM` et `emulator -accel-check`). Dernière tentative, image `android-34/google_apis/x86_64`, AVD `outdoor34-gapis`, GPU logiciel, sans instantané, arrêt à 240 s. ADB sans appareil. Les 10 instrumentés ne sont pas lancés. Plus de redémarrage sur cet hôte.
- Captures passage 3 : `docs/cursor/revue-outdoor-r10-r12/passage3/` sur la branche Cursor. Revue : `docs/cursor/REVUE-PASSAGE3-R10-R12.md`.
- `SportLoop`, `LocationIntake` et la fixture `de188529` ne sont pas copiés.

Preuve : `handoff/cursor/preuves/R10-R12-20261012.md`.

## Raccord empreinte — 12 octobre 2026, soir

`git diff --stat 2e6cba8 de188529 -- '*.kt'` est vide. `de188529` dépose la fixture et des documents. L'auteur annonce 1 549 tests. Cursor ne les a pas exécutés et ne pose pas le verdict.

L'empreinte qualifiée est raccordée à `86ca4400`. Aujourd'hui, l'accueil Entraînement et le Coach retiennent l'empreinte en mémoire. L'aperçu affiche la phrase déjà écrite par `DecisionExplainer` si le journal, relu au même instant, a changé. Le journal, les sauvegardes et les décisions stockées ne gagnent pas de champ. `SportDecisions.of` et les écrans du laboratoire restent dehors.

JVM sur la branche d'assemblage : `DigestCollisionsTest` 4/4, `ProposalFreshnessTest` 2/2, `DecisionExplainerTest` 3/3, `TrainingEngineTest` 10/10. `:app-ui:compileDebugKotlin` : BUILD SUCCESSFUL. Pas d'instrumenté lancé. Pas de Galaxy. Pas d'APK.

## Fiches #25 à #29 — 12 octobre 2026, soir

Chaque PR ne dépose qu'un fichier dans le dossier de son auteur. Aucune ne se qualifie. Aucun code produit n'est recopié. Le cycle 7 du dépôt éditorial, `2b5051f`, republie L-ML-05 et L-GK-11. Il ne nomme pas les SHA de ce tableau.

| PR | Fusion | Fiche | SHA vérifié | Intégré |
| --- | --- | --- | --- | --- |
| [#25](https://github.com/paulhug/programme-sport/pull/25) | `8b176925` | L-ML-06-rev1 | lab `1a3c230`, ancêtre du tip `f6b78da` | aucune. `SportLoop` n'est pas appelé. La séance utilisateur reste `Training2027` et `SessionReducer` |
| [#26](https://github.com/paulhug/programme-sport/pull/26) | `c7b2aa30` | L-CL-09 | app `102f8289`, ancêtre du tip Claude `9bcd1c7e` | aucune. Les deux correctifs de compilation sont ceux de la branche Claude. La base Cursor les a déjà |
| [#27](https://github.com/paulhug/programme-sport/pull/27) | `e2982e98` | L-CL-10 | app `9bcd1c7e`, code `89524b4d` | aucune pour CL-13. Claude valide esthétiquement R10–R12 sur `49fba882` (banc desktop, 40 captures). Ce n'est ni Validé Android ni Validé Galaxy |
| [#28](https://github.com/paulhug/programme-sport/pull/28) | `40ff794c` | L-GK-13 | lab `2e4f60e` | aucune. Le mot du cycle 5 reste sur `50c70cfc` |
| [#29](https://github.com/paulhug/programme-sport/pull/29) | `8828fe6b` | L-ML-07 | lab `f6b78da` | aucune. Les moteurs de course et de grip ne sont pas remplacés |

Les 59 échecs cités par L-CL-09 sont ceux de la branche Claude. Sur `cursor/android-convergence-2027` à `da882e27`, le même soir : JDK 21, 147 tests Robolectric terminés, 13 échecs, 6 méthodes. `SecurityIntegrationTest` 5/5 et `EncryptedBackupIntegrationTest` 6/6 passent. Leurs assertions ne sont pas modifiées. Le détail est `docs/cursor/PREUVE-PARCOURS-SPORT-20261012.md` sur la branche d'assemblage.

## Cycle 8 — 12 octobre 2026, soir

Audit canonique : dépôt éditorial `mistral-audit/registre-2027` à `9e59a79`. PR #30 fusionnée ici. Trois fichiers dans `handoff/audit/validations/`. Aucune phrase PRÊT À INTÉGRER n'est ajoutée au-delà de ces SHA.

L-ML-06 `1a3c230` : banc. Non appelé dans l'application. L-GK-12 `070a9a0` : géométrie portée sur `cursor/android-convergence-2027`. Le téléchargement reste une emprise. L-CL-09 `102f8289` : non reporté. Les quatre tests journal nommés par l'audit passent sur l'assemblage sans filtre. `DiagnosticsJourneyTest` échoue avant la comparaison de journal. Aucune assertion de sécurité n'est retirée. Ce constat attend la relecture de l'audit.

L-ML-08 `68316e9` et le tip Claude `ae7b4e7e` ne sont pas dans ce verdict. L-ML-09 `321195f` et L-ML-10 (`525746d`, tip documentaire `cc71eb7`) non plus : à la date de cette section, ils ne sont pas copiés. Leur adoption est dans la section Cycles 10 à 12.

## Archives Santé — 12 octobre 2026

Sur `cursor/android-convergence-2027`. Les vues famille restent semaine, mois et 3 mois. Quand le tableau de bord refuse la fenêtre, les séries trouvées par le résumé existant ouvrent l'historique déjà monté. Aucune puce année. Aucune synthèse partielle. Contrat et temps : `docs/cursor/CONTRAT-SANTE-LONGUE-20261012.md` sur l'assemblage. Preuve locale : [cursor/preuves/SANTE-LONGUE-20261012.md](cursor/preuves/SANTE-LONGUE-20261012.md).

`HealthLongArchive2027Test` : 2/2, rejoué à `c987cbbc`. JDK 17, Robolectric SDK 34, SQLite du framework. Même corpus de cinq ans. Navigation annuelle de la fréquence cardiaque : 33 264 requêtes et 2 863 ms, puis 717 requêtes et 542 ms. Ouverture froide inchangée : 1 784 requêtes. Retour : 99 requêtes, 0 lecture de bloc brut. Pas SQLCipher. Pas Galaxy. `HealthSyncTest` 4/4 au commit précédent, phrases du moteur seulement.

Le candidat 0.46.0 `eaa99df1` a la rangée « Test brut du modèle · diagnostic isolé ». Il n'a pas le bouton de copie sans les textes, ajouté à `63759c0`. Aucune APK. L'émulateur n'est pas relancé.

## Gemma — 12 octobre 2026, soir

G46-AI-01 reste ouvert. Aucune génération n'a été exécutée sur cette branche documentaire ni sur l'hôte d'assemblage. Le protocole physique est `docs/cursor/RECETTE-GEMMA-GALAXY-20261012.md` sur `cursor/android-convergence-2027`. Le modèle déjà installé ne se retélécharge pas. Aucune APK n'est produite. Les six méthodes Robolectric du parcours sportif restent en échec et ne sont pas supprimées.

## Tableau

La colonne SHA de ce tableau est celle de la photographie du matin. Si elle diffère de « Dernière livrée » ci-dessus, la table des trois versions gagne. Les statuts techniques du matin ne sont pas relevés par les fiches de l'après-midi.

| ID | Famille | Sujet | Agent | Source | SHA | PR | Statut | Prochaine action |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| L-WK-01 | produit | Passation Work, base Android | Work, repris par Cursor | app `chatgpt/samsung-health-android-043` | `66f0d047` | — | Intégré, tests Android en attente | Cursor conserve la base. Pas de rejeu complet dans cette mission |
| L-CU-01 | 16 | Cinq correctifs Cursor déjà sur la branche d'assemblage | Cursor | app `cursor/android-convergence-2027` | `58b196c5` et parents | [#6](https://github.com/paulhug/programme-sport/pull/6) | Intégré, tests Android en attente | Ne pas les réécrire |
| L-CU-02 | 14 | Admission du catalogue à côté de l'écran | Cursor, source Grok | app, même branche | `1fe7fde2` | #6 | Intégré, tests Android en attente | L'écran Aujourd'hui reste `DailySelector` |
| L-CU-03 | 12 | Raccord famille 12 | Cursor, source Claude | app, même branche | `cd806d6f` | #6 | Intégré, tests Android en attente | Robolectric famille 12 non exécuté par Cursor |
| L-CU-04 | 06 | Assemblage R10–R12 | Cursor, source Grok | app, même branche | `b51a5998` | #6, lot #10 | Intégré, tests Android en attente | Claude : revue des rendus. Cursor : 10 instrumentés quand un émulateur démarre |
| L-ML-01 | 01–05 | Moteurs familles 1 à 5 | Mistral Lab | lab `mistral/sport-2027` | `881530f1` | [lab #4](https://github.com/paulhug/programme-sport-lab/pull/4) | Bloqué | Mistral Lab retire SPORT-S-01 et SPORT-S-02 du digest. Puis Mistral Audit |
| L-ML-02 | 07, 09, 10, 13 | Extension moteurs | Mistral Lab | lab `mistral/sport-extended-2027` | `ee643336` | [lab #5](https://github.com/paulhug/programme-sport-lab/pull/5) | Bloqué | Le durcissement L-ML-03 a pris la suite. Ne pas intégrer cet SHA seul |
| L-ML-03 | 01–13, UI | Durcissement et écrans UI | Mistral Lab | lab `mistral/sport-hardening-2027` | `1dcf7cdc` | [lab #6](https://github.com/paulhug/programme-sport-lab/pull/6) | Livré, non audité | Mistral Audit reprend après `325a322` (bloqué au cycle 3). Le HEAD a bougé |
| L-GK-01 | 06 | Moteur Outdoor jalons 1–4 | Grok | lab `grok/outdoor-2027` | `0a588e9d` | [lab #3](https://github.com/paulhug/programme-sport-lab/pull/3) | Bloqué | GEO-S-01 et localisation instrumentée rouge restent ouverts |
| L-GK-02 | 06 | Sorties, GPS volontaire, SEC-01 | Grok | lab `grok/outdoor-finalisation-2027` | `bb26a071` | [lab #7](https://github.com/paulhug/programme-sport-lab/pull/7) | Livré, non audité | L'audit a vu `31be421`, pas ce HEAD. Mistral Audit réaudit |
| L-GK-03 | 06 | Écrans R10, R11, R12 | Grok | app `grok/ui-2027-outdoor-cursor` | `c25aff04` | [#10](https://github.com/paulhug/programme-sport/pull/10) | Intégré, tests Android en attente | Voir L-CU-04. PR #10 fusionnée dans la branche Cursor, pas dans `main` |
| L-GK-04 | 06 | Premier lot d'écrans, mauvaise base | Grok | app `grok/ui-2027-outdoor` | `49b50bb7` | [#9](https://github.com/paulhug/programme-sport/pull/9) fermée | Bloqué | Aucune. Remplacé par L-GK-03. Ne pas rouvrir |
| L-GK-05 | 14 | Catalogue éditorial | Grok | ed `grok/consolidation-editoriale-2027` | `5df238e3` | — | Livré, non audité | L'audit porte sur `395d849`. Ce HEAD est un delta MA-09 non réaudité |
| L-GK-06 | 14 | Moteur de citations | Grok | ed `grok/citation-engine-2027` | `5f205d24` | [ed #3](https://github.com/paulhug/programme-sport-editorial-collecte/pull/3) | Intégré, tests Android en attente | Porté à côté de l'écran au lot L-CU-02. L'écran ne tire pas encore ce moteur |
| L-GK-07 | — | Proposition de rôles Grok Bot | Grok Bot | app `grokbot/android-integration-pilot-2027` | `198a8e72` | — | Livré, non audité | Document de rôles. Pas un lot à intégrer |
| L-CL-01 | 11 | Experience, base sélective | Claude | app `claude/v2-specialized-systems` | `023b5908` | — | Intégré, tests Android en attente | Déjà dans la base Work reprise par Cursor. Pas de Galaxy |
| L-CL-02 | 12 | Famille 12, fiche, lexique, séance, parcours | Claude | app `claude/youthful-faraday-jfif52` | `c469764d` | [#8](https://github.com/paulhug/programme-sport/pull/8) | Intégré, tests Android en attente | Assemblé en L-CU-03. L'audit cycle 2 a lu `c4415e1` sans l'exécuter |
| L-CL-03 | design | Kit v1.1 | Claude | même branche | `637c6d55` | #8 | Intégré, tests Android en attente | Cycle 3 : conforme. Présent dans L-CU-04 via le lot Grok. Ce n'est pas une validation Galaxy |
| L-CL-04 | design, 02, 09, 06 | Kit v1.2, v1.3, R17, séances enchaînées, D1–D7 | Claude | même branche, HEAD | `d254d001` | #8, brouillon | Livré, non audité | Mistral Audit. Cursor n'assemble pas ce HEAD dans cette mission |
| L-AU-01 | audit | Registre et cycles 1 à 4 | Mistral Audit | ed `mistral-audit/registre-2027` | `409077c7` | — | — | Les verdicts sont des documents, pas du code. Détail : [audit/validations](audit/validations/VALIDATIONS-2026-10-12.md) |

## Fiches

### L-WK-01 — Passation Work

- Famille : produit entier déjà dans l'application.
- Agent : Work, mandat clos. Propriétaire de la suite : Cursor.
- Dépôt, branche, SHA : app, `chatgpt/samsung-health-android-043`, `66f0d0470b212795522112c041a5aea145eff28d` (12 octobre 2026, 03:25 +0200).
- PR : aucune nouvelle. La branche est la base de la PR #6.
- Date de constat : 12 octobre 2026.
- Statut technique : présent dans `cursor/android-convergence-2027`.
- Statut d'audit : passation vérifiée au cycle 2, aucune action demandée sur cet SHA.
- Statut d'intégration : Intégré, tests Android en attente. Cursor n'a pas rejoué la campagne Work.
- Dépendances : aucune pour conserver la base.
- Preuve : `docs/WORK-FINAL-HANDOFF-CURSOR-20261012.md` sur la branche Cursor.
- Prochaine action : ne pas remplacer cette base. Responsable : Cursor.

### L-CU-01 — Cinq correctifs déjà assemblés

Commits sur `cursor/android-convergence-2027`, avant la passation documentaire : retour de l'onglet Carte (`37a4adbb`), voisins du cache carte (`e44c3048`), durée de course sans unité refusée (`97a1c45f`), temporaire de cache abandonné ignoré (`f12f0880`), raccourci programme de course si le premier clic est perdu (`58b196c5`).

- Statut d'intégration : Intégré, tests Android en attente.
- Dépendances : base Work.
- Prochaine action : les conserver tels quels. Responsable : Cursor.
- Fiches locales : `docs/cursor/LOT-1-RETOUR-CARTE.md` à `LOT-5-PROGRAMME-COURSE.md` sur la branche Cursor.

### L-CU-02 — Admission éditoriale

- SHA d'assemblage : `1fe7fde2`. Source auditée : L-GK-05 au SHA `395d8499`, et moteur L-GK-06.
- L'écran Aujourd'hui n'a pas été changé. `DailySelector` reste en place.
- Tests du lot précédent, cités par le registre UI : 14 tests Python du catalogue, port Kotlin, admission exécutée. Ce n'est pas une exécution Galaxy.
- Statut : Intégré, tests Android en attente.
- Le HEAD éditorial actuel `5df238e3` n'est pas ce qui a été admis.

### L-CU-03 — Famille 12

- Source : `c469764d`. Assemblage : `cd806d6f`. HANDOFF : `docs/cursor/HANDOFF-CLAUDE-FAMILLE-12.md`.
- Le produit passe `liveOpen`. La `MainActivity` de la branche Claude n'a pas été reprise.
- Tests Cursor : `Family12Test` 10/10, `PedagogyTest` 5/5, `content` 3/3, JVM, Gradle 9.6.0, vérification stricte. Robolectric non exécuté par Cursor.
- Le kit v1.1 (`637c6d55`) marque la famille 12 validée esthétiquement au passage 1. Ce n'est pas Validé Galaxy.
- L'audit cycle 2 a lu `c4415e1` en statique, sans exécution.
- Statut : Intégré, tests Android en attente.

### L-CU-04 — R10, R11, R12

- Source : L-GK-03 `c25aff043400d45114fa038cbccb8932fb9f67bb`. Assemblage : `b51a5998db864155b4aab536bdaf74df1363c4d8`.
- Raccord : `RoutePlanner.kt`, `OutdoorPlanningBinding.kt`. Les écrans ne géocodent pas, ne tracent pas et ne téléchargent pas.
- JVM : `OutdoorPlanningTest` 12/12, `OutdoorPlanningBindingTest` 5/5. Distance déjà comptée, non multipliée.
- Instrumentation : `compileDebugAndroidTestKotlin` réussi. `OutdoorPlanning2027InstrumentedTest` (9) et `OutdoorPositionDiagnosticInstrumentedTest` (1) compilés, non lancés. Émulateur `emulator-5554` hors ligne.
- Rendus : `docs/cursor/revue-outdoor-r10-r12/` sur la branche Cursor. Revue : `docs/cursor/REVUE-POUR-CLAUDE-OUTDOOR.md`.
- Écarts signalés à Claude, non corrigés : bouton « Descendre » coupé ; sous-titres de lieux ellipsés.
- Statut : Intégré, tests Android en attente.
- Prochaine action : revue esthétique Claude, puis exécution des 10 instrumentés. Responsables : Claude, puis Cursor.

### L-ML-01 — Familles 1 à 5

- SHA : `881530f13a49f7563c0cc949b82688b51b01a980`. PR lab #4, brouillon, non fusionnée.
- Cycle 2 : acceptables, avec SPORT-S-01 et SPORT-S-02 encore dans `inputsDigest`.
- Cursor ne les a pas adoptés. Le séparateur `§` collisionne id et nom. La charge d'un `ExerciseGoalSpec` n'entre pas dans la ligne canonique.
- Statut : Bloqué.
- Prochaine action : correction du digest. Responsable : Mistral Lab, puis Mistral Audit.

### L-ML-02 — Extension

- SHA : `ee64333617a3a7906de90ecb462cbb717a8fb1b1`. PR lab #5, brouillon.
- Cycle 2 : incompilable, échecs réels, avec le durcissement d'alors.
- Le HEAD n'a pas bougé depuis. La suite des corrections est L-ML-03.
- Statut : Bloqué. Ne pas intégrer seul.

### L-ML-03 — Durcissement et UI

- SHA audité au cycle 3 : `325a322` (12 octobre 2026, 08:41 UTC). Verdict : **bloqué**. 18 erreurs de compilation annoncées, puis 30 échecs après correctifs locaux de l'audit. Couverture de fichiers 11/11. Kit v1.1 jugé suivi.
- HEAD actuel : `1dcf7cdc697fcf9cac2d6cd8402e1fa5049a5ffe` (12 octobre 2026, 10:53 UTC). Commits après l'audit : correctifs de compilation annoncés par l'auteur, renommages du registre, D1/D2/D5, compte rendu qui dit l'exécution non possible dans son environnement.
- Ces commits ne sont pas dans le cycle 3 ni le cycle 4. Ils ne sont pas prêts à intégrer.
- Statut du HEAD : Livré, non audité.
- Prochaine action : réaudit. Responsable : Mistral Audit. Les écrans sont dans le laboratoire, pas dans l'application.

### L-GK-01 — Moteur Outdoor

- SHA : `0a588e9df14ab3cabaedb0c4d843ce137796f4f9`. PR lab #3, brouillon.
- Cycle 2 : conforme sous réserve. GEO-S-01 ouvert. Campagne de localisation instrumentée rouge (0 position reçue). Cursor ne l'a pas rejouée et ne l'a pas adoptée.
- Statut : Bloqué.
- Texte de GEO-S-01, retrouvé sur la branche Cursor, pas sur `main` : `docs/evidence/resume-2027-20261011/S-CI-RESULTS.md`. Il n'est pas retiré.

### L-GK-02 — Finalisation Outdoor

- SHA audité au cycle 4 : `31be421`. Verdict : conforme avec réserves. `OutingTest` 15/15, banc `osm-topology-lab` 263/1 (`MapStyleTest`), engine-core 1 067/0, sonde Robolectric 24/24. SEC-01 vérifié dans le code. Intégrable seulement après verrouillage de MA4-01.
- HEAD actuel : `bb26a0716a1f987a8c41f5cfddb6d3a90fb73c04`. Un commit au-dessus : « MA4-01 et MA4-03 : test de style déterministe, note de kit à jour ». Non réaudité.
- Statut du HEAD : Livré, non audité.
- Prochaine action : Mistral Audit confirme ou non MA4-01 sur `bb26a071`. Responsable : Mistral Audit.

### L-GK-03 — Écrans R10–R12

- SHA : `c25aff043400d45114fa038cbccb8932fb9f67bb`. PR #10. GitHub la marque fusionnée le 12 octobre 2026 à 12:21 UTC **dans** `cursor/android-convergence-2027`, parce que cette branche contient déjà le commit. Elle n'est pas fusionnée dans `main`.
- Cycle 4 : conforme, intégrable. 37/37 scènes, 110/110 Robolectric, compilation des tests Android, rejoués par l'audit.
- Réserves d'alors : 10 instrumentés non lancés (MA4-04), rendus absents (MA4-05). Les rendus ont été produits ensuite par Cursor (L-CU-04). Les instrumentés restent non lancés.
- Statut : Intégré, tests Android en attente. Voir L-CU-04.

### L-GK-04 — PR #9

- SHA : `49b50bb7a7258ff9f72186c6b06199694d116bf3`. PR #9 fermée, `mergedAt` vide.
- Mauvaise base (kit, pas le produit). Remplacée par L-GK-03.
- Statut : Bloqué, au sens « ne pas prendre ». Prochaine action : aucune.

### L-GK-05 — Catalogue

- SHA audité : `395d849958ed8fce0f00975088afda19a9215563`. Conforme avec réserves (cycle 1). Anomalies MA-09 ouvertes à cette date.
- Admission partielle : L-CU-02, écran inchangé.
- HEAD actuel : `5df238e3dae1212c1a82f6513faa7bad6c990864`, message « Delta MA-09 : Hooper, le personnage de The Wire, sources locales ». Non réaudité.
- Statut du HEAD : Livré, non audité.
- Prochaine action : Mistral Audit sur `5df238e3`. Responsable : Mistral Audit.

### L-GK-06 — Citations

- SHA : `5f205d2408a639fa964b34a66aa8badb21af0daf`. PR éditoriale #3, brouillon.
- Cycle 2 : conforme, 14/14 et intégration réelle côté audit.
- Porté à côté de l'écran (L-CU-02). L'écran ne l'appelle pas.
- Statut : Intégré, tests Android en attente, pour le port seulement.

### L-GK-07 — Grok Bot

- SHA : `198a8e72c04aa8435fb106e0d55f45552ca96356`. Proposition de répartition. Cycle 4 : inchangé, pas un lot d'intégration.
- Statut : Livré, non audité.

### L-CL-01 — Experience

- SHA : `023b59080614570f4e13e55ec57191ec62b5cd80`.
- Raccord sélectif déjà fait par Work, donc présent dans L-WK-01 et dans la branche Cursor.
- Statut : Intégré, tests Android en attente. Pas de réaudit Experience dans les cycles 2 à 4.

### L-CL-02 — Famille 12

Voir L-CU-03. Le fichier source reste sur la branche Claude. La PR #8 est toujours ouverte en brouillon et son HEAD a avancé jusqu'à L-CL-04. Ne pas prendre la PR #8 entière.

### L-CL-03 — Kit v1.1

- SHA : `637c6d5525b2cc230eaf034fb9dd51d9bc5309f0`. Chemin : `docs/design/`. `docs/design-system/README.md` est absent de ce HEAD (vérifié le 12 octobre 2026).
- Cycle 3 : conforme.
- Présent dans la branche Cursor parce que le lot Grok l'a recopié, puis L-CU-04.
- Statut : Intégré, tests Android en attente. Un kit n'est pas une preuve Galaxy.

### L-CL-04 — Suite Claude non auditée

HEAD `d254d00158521675c182d8ea2705a6f0b398d608` (12 octobre 2026, 11:57 UTC). Au-dessus du kit v1.1 :

| Commit | Sujet |
| --- | --- |
| `936ed4d3` | Kit v1.2, arbitrages D1, D2, D4, D5 |
| `fb9efaa8` | Note de révision d'audit sur `936ed4d` |
| `65e3489e` | R17, séance à une main (D4) |
| `eeac62d8` | D1, séances enchaînées |
| `d254d001` | Kit v1.3, D3, D6, D7, grille de revue |

Le registre d'audit `409077c7` ne qualifie pas ces SHA. Le commit v1.2 parle d'une révision d'audit ; elle n'est pas une entrée du registre d'audit lu ici. Statut : Livré, non audité.

Prochaine action : Mistral Audit. Cursor n'assemble pas R17, D1, D3, D6 ni D7 dans la mission d'organisation.

### L-AU-01 — Audits

Documenté dans [audit/validations/VALIDATIONS-2026-10-12.md](audit/validations/VALIDATIONS-2026-10-12.md). Ce ne sont pas des lots de code.
