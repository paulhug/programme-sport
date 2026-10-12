# État d'assemblage — branche Cursor

Branche personnelle : `cursor/android-convergence-2027`.
Code du report R10–R12 : `49fba88238bc07b25a084788bc42124a36737a1c`. L'empreinte est `86ca4400`. Le premier assemblage des écrans est `b51a5998`. Le HEAD qui contient ce fichier se lit avec `git rev-parse HEAD`.
PR : https://github.com/paulhug/programme-sport/pull/6 , base `chatgpt/samsung-health-android-043`.
Point de livraison des agents : `handoff/experience-2027`, créé à `70eb1c902e159904cadb452edeb364560d7a280b` depuis `main`. Le tip se lit avec `git rev-parse origin/handoff/experience-2027`. Registre : `handoff/REGISTRE-GLOBAL.md`.

Cette branche est la source de l'application en cours d'assemblage. La branche `handoff` ne l'est pas. `main` n'a pas reçu ces commits. Aucune APK et aucune Release ne sortent de ce fichier.

## Checkpoint — 12 octobre 2026, santé longitudinale et journal fidèle

HEAD de départ vérifié : `466d4844d8f00e5d2d73351a096dcc96aedc2798`, égal au distant, arbre propre. L-GK-17 et L-CL-11 restent en place. Le cycle 15 (PR #44, `54769444`) autorise le raccord de L-CL-12 et juge L-CL-13 conforme. Le défaut statistique M1 du laboratoire n'est pas celui des compteurs du produit à `7568295`. L-ML-11 `8701049` n'est pas appliqué.

Santé : `HealthHistory` et `HealthHistory2027` viennent de `6284765bf6384c76d0d0189c83305c305daa930e`. Année, mois et jour ; périodes incomplètes ; trop dense, archive modifiée, annulation déjà portée par le Host. `Health2027.kt` et l'agrégation 717 requêtes ne sont pas repris. Journal : `ActivityOutcome` de `b688db1502e2d6af5def7ebe5c1f6b3510b8a7b2` sur l'accueil Entraînement, le bilan, Aujourd'hui, Progrès et l'historique. Une partielle n'est pas présentée comme terminée. Le parcours Robolectric relit Room puis compose `HistoryScreen`.

Preuve : `docs/cursor/PREUVE-EXPERIENCE-RACCORD-20261012.md`. Comparaison L-ML-11 : `docs/cursor/COMPARAISON-L-ML-11-8701049.md`. Recette privée : `docs/cursor/RECETTE-GALAXY-PRIVEE-20261012.md`. G46-AI-01 reste ouvert. Aucune APK.

## Checkpoint — 12 octobre 2026, routage montagne et première utilisation

HEAD de départ vérifié : `7568295a8b657197f9234216c693b1120e20bc6f`, égal au distant, arbre propre. Le journal de `525746d` reste en place. `SportHistory` et `JournalScenes` ne sont pas dans le produit et ne sont pas corrigés ici. L-ML-11 est le correctif dédié. Les compteurs ne sont pas présentés comme validés pour la bêta.

Référence géospatiale unique : `15d8b15ecab08b74e5a512d438eb3be7996a05d4` (cycle 13, PR #41). `1adc3c2` n'est pas réintégré à part. Marche et trail demandent `prefer importance=6`. La course sur route continue d'exclure sentier, chemin et escalier. Le vélo reste sur BRouter. La route empierrée n'est plus comptée comme un sentier. L'écran de parcours appelle déjà `RouteService`, qui appelle `RouteMath.routeUrl`. Les notes du tracé sont affichées sur cet écran. Ce n'est pas une garantie de sentier ni de sécurité.

Fidélité de position : le diagnostic Outdoor dit déjà que le rayon Android n'est pas une position réelle. Il dit maintenant aussi qu'une précision absente n'est pas un écart nul, et si l'écart du marqueur dépasse le rayon annoncé. `TrackAlignment` n'est pas recopié. `OutdoorProgress`, déjà appelé pendant le suivi, refuse un passage ambigu sur une boucle et ne compte pas une jonction inventée. JVM `OutdoorProgressTest` 22/22.

Première utilisation : `ae7b4e7ed2cb10b345c3c5121e45428dabf2bad7`. La règle et le bloc en ligne sont sur Aujourd'hui. Les identifiants fermés restent dans les préférences privées `first-use-2027`, hors journal et hors sauvegarde. L'indication disparaît en séance, après une activité terminée, ou si la proposition n'est pas une prise de repères. Pas de données de démonstration.

L-CL-12 et L-CL-13 ne sont pas intégrés. G46-AI-01 reste ouvert. L'émulateur n'est pas relancé. Aucune APK. Preuve : `docs/cursor/PREUVE-OUTDOOR-PREMIERE-FOIS-20261012.md`.

## Checkpoint — 12 octobre 2026, moteur sportif consolidé

HEAD de départ vérifié : `31d98f6886052ec1f36163bc7c0012e7e8d8c670`, égal au distant, arbre propre. CL-13 et la chaîne de lieu L-GK-13 restent en place. Le SHA sportif adopté est `525746d286df6ce9e21462ed87dfc2e57f9972c1` (cycle 10, PR #37). Il couvre L-ML-08 `68316e9`, L-ML-09 `321195f` et L-ML-10. `f6b78da` n'est pas recopié seul. La branche laboratoire n'est pas importée. `SportLoop` reste absent du produit.

Le flux réel est `Training2027`, `SessionReducer.activity` et `LocalStore`. Une séance `ABORTED` avec des séries devient `PARTIAL` ; sans série, `ABANDONED`. `COMPLETED`, `PARTIAL`, `ABANDONED` et `CANCELLED` restent quatre états. Une correction après enregistrement garde l'identifiant, pose `corrected` et ne reclasse pas l'état. `Snapshot.input` ne transmet au coach que les activités observées (`COMPLETED` et `PARTIAL`). Une sortie de 21 km ou plus prend pour base la plus longue durée facile démontrée sur 28 jours, plafond 150 min. Le grip `dead_hang` entre dans `Coach.build` à partir d'un test valide. Les JSON anciens sans `corrected` se relisent. Preuve : `docs/cursor/PREUVE-SPORT-CONSOLIDE-20261012.md`.

Anomalie laissée à Mistral Sport : `RunningPrograms.easyPlan` ne lit pas l'état. Une course continue `ABANDONED` qui a encore durée, RPE facile, séries vides et cibles vides compte si on la lui passe directement. L'application l'écarte avant l'appel. Le moteur n'est pas forké.

Après ce raccord, `HealthHistoryHost2027` envoie `summary.limited` et `read.limited` vers `HistoryRead.TooDense`, et garde `Refused` pour un reçu absent ou changé. L'agrégation de `c987cbbc` n'est pas retouchée. L'écran L-CL-12 n'est pas importé : le diff du Host attend une relecture d'audit. L-CL-11 (`ae7b4e7`) est qualifié sous conditions et n'est pas branché. L-GK-14/15/16 (`1adc3c2`) sont qualifiés et non repris : L-GK-17 (PR #40, `73820a5`, non audité) changerait encore le routage. Aucune APK.

## Checkpoint — 12 octobre 2026, lots qualifiés du cycle 9

HEAD de départ vérifié : `c987cbbcab430ac501ebab7d93d8c067bf797948`, égal au distant, arbre propre. Les fiches de la PR #36 sont sur `handoff/experience-2027` à `fbe9f8e3`. Quatre fichiers, uniquement `handoff/audit/`. Les SHA cités existent.

CL-13 `89524b4de2f4e0e11f4c477661a76807c9239ea7` : `ListRow` et `DesignSystemJourneyTest` seulement. La branche Claude n'est pas importée. L-GK-13 `2e4f60edff0f950d26ded804cb05a2b41eb4dd26` (code `e1ab2ac`) : la chaîne recherche → choix → confirmation → étape est sur l'écran de parcours déjà en place, avec le géocodeur IGN du produit. Pas de second moteur. Un lac ou un cours d'eau classé par la catégorie reçue ne devient pas une position exacte. L'annulation ne crée pas d'étape. L-GK-11 n'ajoute rien : le contrôleur GPS du produit couvre déjà session, révocation, absence, péremption, approximation et précision. La sonde reste hors produit. L'émulateur n'est pas relancé.

L-ML-07 `f6b78da` est PRÊT À INTÉGRER et n'est pas copié. L-ML-08 `68316e9`, L-ML-09 `321195f` et L-ML-10 `525746d` n'ont pas de verdict. Les adopter ensemble plus tard évite deux versions du plafond de sortie longue et un journal d'abandon écrit deux fois. `SessionReducer` n'est pas modifié. `SportLoop` n'est pas appelé. Comparaison : `docs/cursor/COMPARAISON-MOTEUR-SPORT-20261012.md`. Recette physique, sans APK : `docs/cursor/RECETTE-PHYSIQUE-CONSOLIDEE-20261012.md`.

Le coût Santé du cycle précédent n'est pas repris. Aucune APK, aucune Release, aucune clé nouvelle.

## Checkpoint — 12 octobre 2026, coût des archives Santé

Audit canonique toujours `9e59a79`. Tip lab `mistral/sport-hardening-2027` : `cc71eb7` (note documentaire au-dessus du code L-ML-10 `525746d`). Les deux disent « qualification indépendante en attente ». Ni l'un ni l'autre n'est copié. Les contre-tests Android que L-ML-10 laisse à Cursor ne sont pas commencés. `SessionReducer` du produit n'est pas modifié.

Cause des 33 264 requêtes : une fenêtre fine par jour occupé et par source cardiaque, pas une explosion des blocs (376 lectures de blocs seulement). L'agrégation lit maintenant des plages avec le `current()` existant, coupe la plage si la vue de 2 Mio ou de 2 000 enregistrements est dépassée, et range les points dans les mêmes jours. La fenêtre de 25 h de l'écran ne change pas. L'index du résumé, une page par commit, n'est pas fusionné.

Même corpus, `HealthLongArchive2027Test` 2/2, JDK 17, vérification stricte, Robolectric SDK 34, SQLite du framework. Navigation FC cinq ans : 2 863 ms et 33 264 requêtes → 542 ms et 717 requêtes (338 blocs encore lus). Mois 2024 : 6 709 → 123 requêtes. Janvier 2024 : 591 → 35. Ouverture froide inchangée : 1 784 requêtes, 337 blocs. Retour et filtre inchangés : 99 requêtes, 0 bloc. Détail : `docs/cursor/CONTRAT-SANTE-LONGUE-20261012.md`.

Aussi exécutés, 0 échec : `HealthHistoryPlatform2027Test` 7/7 (sources, jour absent, correction pendant l'agrégation, annulation), `HealthPlatformPerformanceTest` 5/5, `HealthFineSessionPerformanceTest` 3/3, `HealthDenseHistory2027Test` 3/3. SQLCipher Android 4.19.0 n'est pas chargé ici : l'AAR ne fournit que des `.so` Android (`liblog.so`). Aucun temps SQLCipher. L'émulateur n'est pas relancé.

Inventaire de ce qui est déjà admissible pour une bêta, sans nouvelle campagne : `docs/cursor/INVENTAIRE-BETA-20261012.md`. G46-AI-01 reste ouvert. Le protocole Galaxy n'est pas recommencé. Aucune APK.

## Checkpoint — 12 octobre 2026, archives Santé longues

HEAD de départ vérifié : `6c8f2c0be213986ae7874e54a2fa078c9313a680`, égal au distant. Audit canonique toujours `9e59a79`. Tip lab `mistral/sport-hardening-2027` : `321195f` (L-ML-09). Non copié. La qualification indépendante est en attente. `SessionReducer` du produit n'est pas modifié.

Les vues famille restent à la semaine, au mois et à trois mois parce que leur compositeur lit les mesures brutes. Quand `readDashboard` refuse la fenêtre, les séries trouvées par `readHealthSummary` ouvrent l'historique déjà monté. Aucune puce année, aucune scène de famille composée depuis des seaux, aucune somme présentée comme un total.

Mesure exécutée : `HealthLongArchive2027Test`, 2 méthodes, 0 échec. JDK 17, vérification stricte, Robolectric SDK 34, SQLite du framework. Cinq ans, 1 826 jours, sept séries. Ouverture froide du résumé année : 1 852 ms, 1 784 requêtes, 337 lectures de blocs. Navigation FC en années : 2 863 ms. Mois de 2024 : 525 ms. Jours de janvier 2024 : 51 ms. Retour au résumé : 712 ms, 99 requêtes, 0 bloc brut. Filtre « poids » : 982 ms, seulement le poids. Le détail, les limites et les états pour Claude sont `docs/cursor/CONTRAT-SANTE-LONGUE-20261012.md`. Pas SQLCipher. Pas Galaxy.

La synchronisation Health Connect n'est pas reconstruite. Les phrases ON/OFF, dernière lecture, reprise, erreur et relance volontaire sont déjà dans `HealthAutoStatus`, `SyncHubScreen` et l'import par fenêtres de 28 jours. Rien n'entre au journal avant relecture. `HealthSyncTest` : 4/4 sur des faits synthétiques. Pas de téléphone.

G46-AI-01 reste ouvert. Aucune génération. La rangée « Test brut du modèle · diagnostic isolé » est dans `SettingsScreen` au candidat 0.46.0 `eaa99df1` (versionCode 56), hors mode développeur. Le bouton « Copier le diagnostic sans les textes » n'y est pas : il commence à `63759c0`. Si le téléphone installé n'a pas la rangée, s'arrêter. Le plan d'APK privée, non exécuté : cette branche, signature Preview historique, aucune clé nouvelle, aucune Release, modèle déjà installé conservé. L'autorisation du propriétaire est requise avant toute construction.

L-ML-09 n'est pas intégré. L'émulateur n'est pas relancé. Aucune APK.

## Checkpoint — 12 octobre 2026, cycle 8

Matrice : `docs/cursor/MATRICE-CONVERGENCE-20261012.md`. Audit canonique : dépôt éditorial `mistral-audit/registre-2027` à `9e59a79`, cycle 8. PR documentaire #30 lue, pas encore dans le registre au moment de cette note.

L-GK-12, code `070a9a0`, verdict `05a4076` : géométrie portée. `OfflineAntimeridianTest` 10/10. `OfflineMapStoreTest` 11/11. Le manifeste et le téléchargement restent une seule emprise. Un parcours à cheval sur ±180° est refusé, il n'est pas téléchargé en boîte mondiale.

L-ML-06 `1a3c230` : PRÊT À INTÉGRER comme banc. `SportLoop.run` n'est pas appelé. Le flux utilisateur reste `Training2027` et `SessionReducer`.

L-CL-09 `102f8289` : compilation prouvée sur la branche Claude. Les fichiers ne sont pas reportés. Les quatre comparaisons de journal nommées par l'audit passent ici sans filtre et sans retrait d'assertion. `DiagnosticsJourneyTest` échoue avant la comparaison, sur le libellé « Informations de diagnostic ». Aucun de ces tests n'est modifié. La relecture demandée porte sur cette absence de diff.

`:app-ui:compileDebugAndroidTestKotlin` : BUILD SUCCESSFUL. Dix instrumentés compilés, non lancés. L'émulateur n'est pas relancé. Aucune validation Galaxy.

## Inférence Gemma — 12 octobre 2026

G46-AI-01 reste ouvert. Aucune génération Gemma n'a été exécutée ici : pas de fichier modèle sur l'hôte, émulateur non relancé. Le bandeau « prêt à essayer » reste un fichier de la taille attendue, pas une réponse.

La taille « environ 2,41 Go » coïncide avec la fiche Gemma 4 E2B (2 588 147 712 octets). Ce n'est pas une vérification du fichier du téléphone. Cinq hypothèses restent ouvertes, dans l'ordre du rapport brut : fichier ou format, mort du processus, délai de production partagé avec le chargement, orchestration de l'Assistant, fil natif qui ne revient pas. Aucune n'est corrigée sans un rapport Galaxy.

Correction de ce cycle : le test brut peut copier un diagnostic sans l'invite ni la réponse. Le comparatif, qui contient des extraits, est marqué à ne pas transmettre. Protocole : `docs/cursor/RECETTE-GEMMA-GALAXY-20261012.md`. Aucune APK. Si la rangée « Test brut du modèle » manque sur le Galaxy déjà installé, l'autorisation du propriétaire est requise avant une APK Preview.

JVM, JDK 17, vérification stricte : 70 tests, 0 échec. `RawInferenceMetricsTest` 5, `InferenceDiagnosisTest` 19, `AssistantPromptBudgetTest` 6, `LocalModelsTest` 19, `AssistantTurnRunnerTest` 10, `LocalModelBenchmarkTest` 8, `AssistantReadinessTest` 3. Les six méthodes Robolectric du parcours sportif ne sont pas rejouées et ne sont pas supprimées.

Prochaine bêta, inchangée : Santé et Samsung Health ; persistance, sécurité et sauvegardes ; Outdoor et géolocalisation réelle ; instrumentés et recette Galaxy, sessions A à J. Prochaine action pour Gemma : le propriétaire lance le test brut sur le modèle déjà installé et renvoie le diagnostic sans textes personnels.

## Parcours utilisable — 12 octobre 2026, soir

HEAD de cette note : `da882e27`. Aucune fonction nouvelle. Le parcours objectifs → séance justifiée → prescription → séance corrigée → activité → progression → suite est déjà dans l'application. Preuve : `docs/cursor/PREUVE-PARCOURS-SPORT-20261012.md`.

JDK 17 : 17 méthodes Robolectric épinglées SDK 34, 0 échec. JDK 21 : 147 terminés, 13 échecs, 6 méthodes. `SecurityIntegrationTest` 5/5 et `EncryptedBackupIntegrationTest` 6/6. Leurs assertions ne sont pas changées. Aucun test supprimé.

Claude, fiche L-CL-10, valide esthétiquement R10–R12 sur `49fba882` (banc desktop). Ce n'est ni Validé Android ni Validé Galaxy. CL-13 (`89524b4d`) n'est pas copié. `SportLoop`, L-ML-07 et L-GK-13 ne sont pas copiés. Le cycle 7 éditorial `2b5051f` ne qualifie aucun SHA de plus que L-ML-05 et L-GK-11, déjà enregistrés et non copiés.

L'émulateur de cet hôte ne redémarre pas. Les 10 instrumentés attendent un hôte où `adb` est `device` et `sys.boot_completed` vaut 1, ou les sessions A à J sur Galaxy. Une grosse bêta Galaxy n'est pas prête.

Les paragraphes de `docs/cursor/ASSEMBLAGE-2027.md` antérieurs au 12 octobre 2026 12:40 UTC décrivent des HEAD déjà dépassés (`c3a1217`, `31be421`). L'état courant est ici et dans le registre commun.

## Déjà assemblé

| ID | Quoi | SHA source | SHA sur cette branche | Tests exécutés ici | Limite |
| --- | --- | --- | --- | --- | --- |
| L-WK-01 | Base Work | `66f0d047` | contenue | non rejouée dans cette session | pas de Galaxy, pas de Gemma réel |
| L-CU-01 | Carte, cache, brouillon de course, temporaire, raccourci programme | `37a4adbb` … `58b196c5` | oui | tests des lots `docs/cursor/LOT-*.md` | ne pas les réécrire |
| L-CU-02 | Admission catalogue et port du tirage, écran inchangé | ed `5df238e3` pour le catalogue, `5f205d2` pour le moteur | règles d'admission | `ConsolidationAdmissionTest` 12/12 | corpus non recopié. `DailySelector` inchangé |
| L-CU-03 | Famille 12 | Claude `c469764d` | `cd806d6f` | JVM 10+5+3 | Robolectric non exécuté. Passage esthétique 1 écrit par Claude dans le kit v1.1. Pas Galaxy |
| L-CU-04 | R10, R11, R12 | Grok `c25aff04`, PR #10 | `b51a5998` | JVM 12+5. Compilation des 10 instrumentés. Rendus 360×200 et sombre | instrumentés non lancés. Passage 1 transmis |
| L-CU-05 | RV-13, RV-15, RV-16, RV-14 | L-GK-10 `5720ba9`, L-CL-07 `2dbbe2a0` | `49fba882` | JVM 12+5. Robolectric 12+1. `compileDebugKotlin` | passage 3 transmis. Pas validé esthétiquement. Instrumentés non lancés |

Diagnostic de position : visible seulement si la position et le mode développeur sont actifs. Cible 48 dp. Conservé depuis `c25aff04`.

## En cours d'assemblage

Le report R10–R12 est le commit `49fba88238bc07b25a084788bc42124a36737a1c`. Preuve : `docs/cursor/PREUVE-R10-R12-20261012.md`. Passage 3 : `docs/cursor/REVUE-PASSAGE3-R10-R12.md`.

L'empreinte `SportInputDigest` reste le commit `86ca44006d19924878d814db6b180fc6931abf1d`. `DailySelector`, le journal, les sauvegardes, Samsung Health et Health Connect ne sont pas réécrits par ce report.

Référence lab, sans copie nouvelle : `de188529` (L-ML-05, MA-08 clos). Aucun fichier Kotlin de plus que `2e6cba8`. `1a3c230` (L-ML-06) est admis comme banc et n'est pas appelé. `f6b78da` (L-ML-07) et `68316e9` (L-ML-08) restent hors verdict. `SportLoop` n'est pas appelé.

`715d2cc` (L-GK-11) est PRÊT À INTÉGRER sous conditions. `LocationIntake` n'a pas de consommateur dans l'application. La sonde de premier plan reste hors produit. La campagne instrumentée n'est pas lancée. `StoreLock` reste hors application.

## En attente d'intégration

| ID | SHA | Statut |
| --- | --- | --- |
| L-ML-04 | `2e6cba8a` qualifié ; tip `de188529` non audité | empreinte `SportInputDigest` raccordée. `of` et les écrans non copiés. `de188529` n'hérite pas |
| L-GK-02 / L-GK-08 | `50c70cfc` | PRÊT À INTÉGRER sous conditions. Non copié. Localisation instrumentée ouverte. Tip `19558d5` hors verdict |
| L-GK-05 | `5df238e3` | PRÊT À INTÉGRER. Règles d'admission à jour. Corpus non recopié. MA-09-4 ouvert |
| L-GK-10 | `5720ba9b` | PRÊT À INTÉGRER (cycle 6). Cinq fichiers à `49fba882`. Pas Validé Android |
| L-CL-07 | `2dbbe2a0` | PRÊT À INTÉGRER autonome. `ListRow` et son test à `49fba882`. Les lots frères restent en attente |
| L-CL-04, L-CL-05, L-CL-06, L-CL-08 | `d254d001` … `cf031a07` | EN ATTENTE DE PREUVES. Le passage 3 est ensuite jugé par L-CL-10, pas par L-CL-08 |
| L-CL-05 | `f7f97200` | EN ATTENTE DE PREUVES. L'échec `MainActivity.kt:532` est sur la branche Claude d'alors. L-CL-09 dit l'avoir corrigé chez Claude. Ce correctif n'est pas reporté. La base Cursor n'a pas cette signature |
| L-ML-05 | `de188529` | PRÊT À INTÉGRER. MA-08 clos. Aucun `.kt` à recopier |
| L-ML-06 | `1a3c230` | PRÊT À INTÉGRER comme banc. Usage production interdit. Non appelé |
| L-ML-07 | `f6b78da` | livré, non audité. Moteurs de course et de grip non copiés |
| L-CL-09 | `102f8289` | PRÊT À INTÉGRER pour l'Experience de la branche Claude. Non reporté : `MainActivity` différent. Les quatre tests journal ne sont pas filtrés ici |
| L-CL-10 | `9bcd1c7e` | revue esthétique de Claude sur `49fba882`. CL-13 non copié |
| L-GK-11 | `715d2cc` | PRÊT À INTÉGRER sous conditions. Non copié : pas de consommateur produit. Sonde hors produit. Campagne non lancée |
| L-GK-12 | `05a4076`, code `070a9a0` | PRÊT À INTÉGRER. Géométrie portée. Manifeste inchangé |
| L-GK-13 | `2e4f60e` | livré, non audité. N'hérite pas de `50c70cfc` |

## Bloqué

| ID | Sujet | Responsable |
| --- | --- | --- |
| L-ML-01 | digest SPORT-S-01/02 clôturé sur `2e6cba8a` | l'empreinte est dans l'application. Le reste du moteur de `881530f` n'est pas adopté |
| L-ML-02 | extension `ee643336`, suite prise par le durcissement | Mistral Lab |
| L-GK-01 | localisation instrumentée rouge, `0a588e9`. GEO-S-01 clôturé sur `50c70cfc` | Grok pour le rejeu avec service de premier plan |
| L-GK-04 | PR #9 fermée, mauvaise base | personne. Ne pas rouvrir |
| SEC-O2 | purge contre résurrection par export | propriétaire |
| G46-MAP-01, 02, 05 | carte et position, non clos sur Galaxy | Grok / recette |
| AI-01 | inférence Gemma réelle non prouvée | propriétaire, puis Cursor |
| P46-02 à P46-10 | retours bêta dans `KNOWN_ISSUES.md` | selon la ligne |
| MA4-04 | 10 instrumentés Outdoor non lancés. Dernière tentative : image `google_apis` x86_64, 240 s, ADB sans appareil | un hôte où `adb` est `device` et `sys.boot_completed` vaut 1 |

Le texte de GEO-S-01 reste une archive : `docs/evidence/resume-2027-20261011/S-CI-RESULTS.md`. L'anomalie est clôturée sur le laboratoire à `50c70cfc`.

## Ce qui a été testé au cycle 5

Détail : `docs/cursor/PREUVE-CYCLE5-20261012.md`.

| Niveau | Quoi | Résultat |
| --- | --- | --- |
| JVM lab isolé, SHA `2e6cba8` | DigestCollisionsTest 4, map-v2 15, route-export 12, route-safety 8 | 39/39, 0 échec. Fixture du produit visible. JDK 17, Gradle 9.6.0, vérification stricte |
| JVM produit | `ConsolidationAdmissionTest` | 12/12, 0 échec |
| Compilation Android isolée, SHA `f7f97200` | `:app-ui:compileDebugKotlin` | échec. Seule erreur : `MainActivity.kt:532`. Aucun diagnostic sur `ExerciseAnatomyFigure2027.kt` |
| Instrumentés Outdoor | 10 tests | non lancés. Émulateur 37.2.12, AVD `outdoor34`, adb `emulator-5554` hors ligne. Le journal s'arrête sur le streamer Bluetooth. Deux démarrages, le premier resté 3 h 39 à 0,1 % CPU |

## Ce qui a été testé

| Niveau | Quoi | Résultat |
| --- | --- | --- |
| Compilation Android des tests | `:app-ui:compileDebugAndroidTestKotlin`, SDK hors dépôt, vérification stricte | succès, lot R10–R12 |
| JVM | `Family12Test` 10, `PedagogyTest` 5, `content` 3, `OutdoorPlanningTest` 12, `OutdoorPlanningBindingTest` 5 | 0 échec |
| Robolectric | famille 12 et instrumentés Outdoor | non exécuté par Cursor. L'audit a rejoué 110 Robolectric Outdoor sur `c25aff04` |
| Instrumentation lancée | les 10 tests Outdoor | non lancée. `emulator-5554` hors ligne, `boot_completed` absent |
| Banc desktop | 10 PNG clairs et 10 PNG sombres, 360 dp × 200 % | produits. Ce n'est pas un téléphone |
| Galaxy | — | aucune exécution sur cette branche |

## Bilan de reprise — 12 octobre 2026

Têtes lues avant cette note : assemblage `0ec7b155afbb6befcb47e7ef13f735736a602ad9` (documents ; code produit `b51a5998`), livraison `06b914c38851fee76a7a322f379aadf2c1b2635d` puis registre réconcilié à `e89d1999eeea895029a90bb6e6d6e7fa621c56e4`. Audit inchangé : `409077c7`, cycle 4.

### Contenu intégré

Sept niveaux, tenus séparés. « JVM exécutés » veut dire exécutés par Cursor sur la branche d'assemblage, sauf mention. La compilation Android citée est `:app-ui:compileDebugAndroidTestKotlin` avec le SDK hors dépôt. Aucune ligne n'a de test instrumenté lancé. Aucune ligne n'a de validation Galaxy.

| ID | SHA livré | SHA audité et verdict | SHA intégré | JVM exécutés | Compilation Android | Instrumentés lancés | Galaxy |
| --- | --- | --- | --- | --- | --- | --- | --- |
| L-WK-01 | `66f0d047` | `66f0d047`, passation, aucune action (cycle 2) | base de la branche | non rejoués ici | non rejouée ici | non | non |
| L-CU-01 | `58b196c5` | aucune | `37a4adbb` … `58b196c5` | ceux des fiches `LOT-*.md` | non rejouée dans cette reprise | non | non |
| L-CU-02 | raccord `1fe7fde2` | `395d849` conforme avec réserves ; `5f205d2` conforme, moteur intégrable | `1fe7fde2`, écran inchangé | 14 Python, port Kotlin, admission, au lot d'alors | non dans cette reprise | non | non |
| L-CU-03 | source `c469764d` | `c4415e1` EN ATTENTE DE PREUVES (lu, non exécuté) | `cd806d6f` | `Family12Test` 10/10, `PedagogyTest` 5/5, `content` 3/3 | non dans cette reprise | non. Robolectric famille 12 non exécuté par Cursor | non. Passage esthétique 1 du kit v1.1 |
| L-CU-04 | source `c25aff04` | `c25aff04` PRÊT À INTÉGRER (cycle 4), puis assemblé. Audit : 37/37 scènes, 110/110 Robolectric, compilation des tests Android | `b51a5998` | `OutdoorPlanningTest` 12/12, `OutdoorPlanningBindingTest` 5/5 | succès | 10 tests compilés, non lancés. `emulator-5554` hors ligne | non. L-CL-08 : corrections esthétiques demandées |

`5df238e3` (delta MA-09) n'est pas le SHA intégré de L-CU-02. Le kit v1.1 `637c6d55` est dans l'application via L-CU-04. Cycle 3 : conforme. Ce kit n'est pas une validation Galaxy.

### File admissible

Vide. Aucun SHA nouveau ne porte le mot PRÊT À INTÉGRER.

Étudiés, préparés dans `docs/cursor/RACCORDS-CANDIDATS-2027.md`, laissés sur leurs branches :

| ID | SHA livré | Pourquoi il attend |
| --- | --- | --- |
| L-ML-04 | `2e6cba8a` | non audité. Ne clôt pas SPORT-S-01 ni SPORT-S-02 |
| L-GK-08 | `50c70cfc` | non audité. Ne clôt pas GEO-S-01 |
| L-CL-07 | `2dbbe2a0` | non audité. Correctif RV-14, à reporter après qualification |
| L-CL-04, L-CL-05, L-CL-06 | `d254d001`, `f7f97200`, `1118c20d` | kits et correctifs non audités |
| L-CL-08 | `cf031a07` | revue esthétique. Rien à intégrer. R10–R12 non validés esthétiquement |
| L-GK-09 | fiche sans code nouveau | ne ferme aucune demande |

### Blocages

| ID | Sujet | Responsable |
| --- | --- | --- |
| SPORT-S-01, SPORT-S-02 | digest, encore ouverts sur le SHA audité `881530f` | Mistral Lab, puis Mistral Audit sur `2e6cba8a` s'il le nomme |
| GEO-S-01 | `.lock` lien. Texte conservé | Grok, puis Mistral Audit sur `50c70cfc` s'il le nomme |
| Localisation Outdoor | campagne instrumentée rouge, 0 position, lab `0a588e9` | Grok |
| MA4-01 | `MapStyleTest` au SHA audité `31be421`. Annonce à `bb26a071` non réaudité | Mistral Audit |
| MA-09 | catalogue audité à `395d849`. Delta `5df238e3` non réaudité | Mistral Audit |
| RV-13 | « Descendre » coupé. `ActionPair` chez Grok | Grok, puis audit, puis Cursor |
| RV-14 | ellipse de `ListRow` | audit de L-CL-07, puis Cursor |
| RV-15, RV-16 | guillemet, loupe | Grok |
| L-ML-03 | audit BLOQUÉ sur `325a322`. Livré ensuite à `91d7f06` | Mistral Audit |
| SEC-O2, G46-MAP-01/02/05, AI-01, HEALTH-01, P46-02 à P46-10 | ouverts, hérités | selon `KNOWN_ISSUES.md` |
| MA4-04 | 10 instrumentés Outdoor non lancés. Dernière tentative : image `google_apis` x86_64, 240 s, ADB sans appareil | un hôte où `adb` est `device` et `sys.boot_completed` vaut 1 |

### Tests restants

| Niveau | Reste à faire |
| --- | --- |
| JVM | rejouer, sur cette branche, les suites des SHA le jour où ils sont qualifiés. Les 1 514 JVM de L-ML-04 et les 5 JVM de L-GK-08 sont des déclarations d'auteur |
| Compilation Android | déjà verte pour les 10 instrumentés Outdoor. À refaire après chaque report |
| Instrumentés | `OutdoorPlanning2027InstrumentedTest` (9) et `OutdoorPositionDiagnosticInstrumentedTest` (1), compilés, non lancés |
| Robolectric | famille 12, non exécuté par Cursor. Outdoor `c25aff04` : 110/110 par l'audit, non rejoués ici |
| Rendus | passage 3 après RV-13 et L-CL-07 : 360×200 et 411×100, clair et sombre |
| Galaxy | aucune session A à J de `docs/RECETTE-GALAXY-EXPERIENCE-2027.md` |
| TalkBack | non exécuté |

## Reprise après interruption

1. `git fetch origin cursor/android-convergence-2027 handoff/experience-2027`
2. Lire ce fichier, puis `handoff/REGISTRE-GLOBAL.md` sur l'autre branche.
3. N'intégrer que les lignes devenues **Prêt à intégrer** depuis la dernière lecture.
4. Après coup, mettre à jour ce fichier et le registre commun, avec le même statut.
