# Assemblage — diagnostic et premier lot

12 octobre 2026. Branche `cursor/android-convergence-2027`.
HEAD de convergence avec Work : `32ea87b3128d07d2ac23b438faa6c49e5212bd84`.
Aucune APK, aucune Release, aucune fusion vers `main`, aucune modification des branches Mistral, Grok, Claude ou Work.

## Dépôts

| Dépôt | Accès | Preuve |
| --- | --- | --- |
| `paulhug/programme-sport` | accessible | `gh repo view` (privé), `git ls-remote` des branches, fichiers de `cursor/android-convergence-2027` et de Work lus |
| `paulhug/programme-sport-lab` | accessible | `gh repo view` (privé), `git ls-remote`, fichiers de livraison lus, compilation tentée |
| `paulhug/programme-sport-editorial-collecte` | accessible | `gh repo view` (privé), `git ls-remote`, moteur et export lus, 14 tests Python rejoués |

L'issue de coordination `paulhug/programme-sport` #7 n'est pas lisible avec le jeton de cet environnement (`Could not resolve` sur `gh issue view`, `Resource not accessible by integration` sur la liste des issues). Les PR le sont.

## HEAD utiles

| Branche | HEAD | PR |
| --- | --- | --- |
| `cursor/android-convergence-2027` | `32ea87b3` (parent publié `58b196c5`) | [#6](https://github.com/paulhug/programme-sport/pull/6), base retournée vers Work |
| `chatgpt/samsung-health-android-043` | `c761a0f0` | checkpoint U, pas de PR d'intégration |
| `main` | `b468ff3e` | — |
| `mistral/sport-2027` | `881530f` | lab [#4](https://github.com/paulhug/programme-sport-lab/pull/4), brouillon |
| `mistral/sport-extended-2027` | `ee64333` | lab [#5](https://github.com/paulhug/programme-sport-lab/pull/5), brouillon |
| `mistral/sport-hardening-2027` | `48e6215` | lab [#6](https://github.com/paulhug/programme-sport-lab/pull/6), brouillon |
| `grok/outdoor-2027` | `0a588e9` | lab [#3](https://github.com/paulhug/programme-sport-lab/pull/3), brouillon |
| `grok/consolidation-editoriale-2027` | `395d849` | pas de PR |
| `grok/citation-engine-2027` | `5f205d2` | éditorial [#3](https://github.com/paulhug/programme-sport-editorial-collecte/pull/3), brouillon pour Mistral Audit |
| `claude/v2-specialized-systems` | `023b590` | Experience, raccord sélectif déjà fait par Work au checkpoint R |
| `claude/youthful-faraday-jfif52` | `c4415e14` | famille 12 à l'écran, HANDOFF pour Cursor, pas de PR |
| `coordination/inventaire-experience-2027` | `433c5dbd` | référentiel des 16 familles |

## Audits

Aucun document signé Mistral Audit, rattaché à un HEAD, avec une décision qualifiable / avec réserves / bloqué, n'est publié. Les fichiers `HANDOFF-AUDIT` sont des dossiers **destinés** à l'audit. Les commentaires de PR sont des livraisons d'auteurs ou des revues Work. Les moteurs ne sont pas adoptés dans l'application.

Work U (`c761a0f0`) laisse ouverts, sur les candidats qu'il a qualifiés :

- SPORT-S-01 et SPORT-S-02, digests, candidat `881530f`
- GEO-S-01, fichier `.lock` qui crée une cible extérieure, candidat `ebc86ba` ; les commits jusqu'à `0a588e9` ajoutent des preuves, pas une correction de ce verrou

## Stratégie de convergence

La base Android vivante est Work, 469 commits devant `main`. Les cinq lots Cursor étaient sur `main`. Les fusionner vers `main` aurait proposé d'y déposer tout Work. La PR #6 vise donc `chatgpt/samsung-health-android-043`. Le diff utile est celui des correctifs Cursor que Work n'a pas.

Conservés dans le code : cache carte (remplacement et temporaire abandonné), refus d'une durée de course sans unité. Les tests HTTP ajoutés par Work dans `MapResourceAuditTest` restent.

Lots 1 et 5 : Work a réécrit `UiJourneyTest` et ouvre le programme de course par `openProductDestination("running-program")`. Ces correctifs de test ne sont pas rejoués. Leur histoire reste dans `58b196c5` et dans `docs/cursor/LOT-1` à `LOT-5`.

Les familles dont l'audit n'est pas publié ne remplacent pas les moteurs de l'application. Le tirage culturel est compilé à côté de `DailySelector`, sans être appelé par l'écran.

## Matrice des 16 familles

Légende : **D** code livré sur la branche indiquée, **Au** audit Mistral publié, **Te** tests écrits, **Tx** tests exécutés, **In** intégré dans l'application Android. « Tx Grok » ou « Tx Mistral » est une déclaration d'auteur. « Tx Cursor » est une exécution de cette session.

| Famille | Responsable | Branche / HEAD | PR | D | Au | Te | Tx | In | Risques |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 01 Coach | Mistral | `mistral/sport-2027` `881530f` | lab #4 | oui | non | oui | Tx Cursor : `engine-core` 1245/1245, 0 échec, JDK 17, Gradle 9.6.0, vérification stricte. Hors de cette suite : SPORT-S-01/02 | non | digests Work encore rouges |
| 02 Course | Mistral | même HEAD | lab #4 | oui | non | oui | même suite | non | côtes liées au relief Outdoor |
| 03 Musculation | Mistral | même HEAD | lab #4 | oui | non | oui | même suite | non | une seule paire de substitution dans le pack |
| 04 HYROX | Mistral | même HEAD | lab #4 | oui | non | oui | même suite | non | niveaux d'habillage laissés à Claude |
| 05 Multisport | Mistral | même HEAD | lab #4 | oui | non | oui | même suite | non | SPORT-S-01/02 |
| 06 Outdoor | Grok | `grok/outdoor-2027` `0a588e9` | lab #3 | oui | non | oui | Tx Grok : JVM 1457, Robolectric 48, instrumentés 4/5 sur émulateur logiciel. Cursor ne les a pas rejoués. Suite instrumentée complète interrompue | non | GEO-S-01 ; campagne `LocationManager` rouge (0 position reçue) ; pas de GPS réel ni de Galaxy |
| 07 Récupération | Mistral | `a37f807` puis `ba1fc85` / `ee64333` / `48e6215` | lab #5, #6 | oui | non | oui | `a37f807` : voir le bloc ci-dessous. `48e6215` : ne compile pas | non | `RecoveryAdvisorTest` 2 échecs sur 11 au HEAD compilable |
| 08 Santé connectée | Mistral | `ee64333` | lab #5 | oui | non | 7 scénarios annoncés | Tx Cursor : **non**, `MultisourceActivities.kt:233` ne compile pas | non | provenance nullable ; Work a déjà Sync/Health Connect dans l'application |
| 09 Séance en direct | Mistral | `a37f807` puis durcissement | lab #5, #6 | oui | non | oui | `LiveSessionSupportTest` 5 échecs sur 9 à `a37f807` (`Étape inactive`) | non | le réducteur existant refuse `VALIDATE` hors échauffement / travail / retour au calme |
| 10 Calendrier | Mistral | `a37f807` puis `ba1fc85` | lab #5, #6 | oui | non | oui | `TrainingCalendarTest` 1 échec sur 11 à `a37f807`. Dès `ba1fc85`, guillemets imbriqués : le fichier ne compile pas | non | le durcissement annoncé n'est pas exécutable |
| 11 Experience | Claude | `023b590`, sélectif dans Work `94c155d` | — | oui | non | Robolectric Work R : 25 exécutions annoncées par Work | Cursor ne les a pas rejouées | partielle dans Work | pas de Galaxy / TalkBack physique |
| 12 Pédagogie | Claude (écran) et Mistral (`TeachingEngine`) | Claude `c4415e14` ; Mistral `ee64333` | — / lab #5 | oui des deux côtés | non | Claude : JVM 158 et banc desktop 45, annoncés. Mistral : 8 scénarios | Mistral : **non**, `TeachingEngine.kt` ne compile pas. Android de Claude : non exécuté ici | non | deux modèles pédagogiques distincts ; le pack Claude (118 termes) et le moteur Mistral ne sont pas le même contrat |
| 13 Analyse | Mistral | `a37f807` puis `48e6215` | lab #5, #6 | oui | non | oui | `SportHistoryTest` ne compile pas tel que publié (`duration: Long?`, argument `Int`). Après un littéral local non publié `3600L` : 3 échecs sur 13 | non | `deduplicatedImports` corrigé seulement dans `48e6215`, qui ne compile pas à cause du calendrier |
| 14 Culture | Grok | consolidation `395d849`, moteur `5f205d2` | éditorial #3 | oui | non | 14 Python | Tx Cursor : 14/14 Python. Port Kotlin : 13/13 JVM. Le 14e (export réel) reste le test Python | non : `DailySelector` reste le tirage de l'écran et pondère encore selon l'effort | le moteur nouveau refuse le contexte sportif ; le sélecteur embarqué l'utilise (`contextBoost`) |
| 15 Sécurité | Mistral (`DataGuard`) ; stockage Android déjà chez Work | `ee64333` | lab #5 | oui | non | 10 scénarios annoncés | **non** : le module ne compile pas (calendrier, enseignement, multisource) | non | `DataGuard` ne remplace pas Keystore / sauvegarde chiffrée déjà présents |
| 16 Intégration | Cursor | `cursor/android-convergence-2027` `32ea87b3` | #6 | en cours | — | correctifs cache et brouillon | ces tests n'ont pas été rejoués ici : pas de SDK `compileSdk` 37 | partielle : base Work + deux correctifs | pas d'APK tant que les 16 familles n'ont pas convergé |

### Exécution Cursor, familles 1 à 5

HEAD `881530f13a49f7563c0cc949b82688b51b01a980`, tâche `:engine-core:test`, `--dependency-verification=strict`, JDK 17.0.20, Gradle 9.6.0.

134 classes, **1245 tests, 0 échec, 0 erreur, 0 ignoré**. JVM seulement. Ce n'est pas une qualification Android, ni une clôture des défauts SPORT-S-01 et SPORT-S-02, ni un audit.

### Exécution Cursor, familles 7, 9, 10, 13

HEAD publié `a37f807` : `:engine-core:compileKotlin` réussit. `:engine-core:compileTestKotlin` échoue sur `SportHistoryTest.kt:194` (`Int` fourni là où `Long?` est attendu). La branche n'a pas été modifiée.

Pour observer le moteur, le littéral d'appel a été écrit `3600L` dans une copie locale `/tmp`, non committée. Résultat : **50 tests, 13 échecs**.

| Suite | Tests | Échecs |
| --- | ---: | ---: |
| `FamiliesCrossTest` | 6 | 2 |
| `LiveSessionSupportTest` | 9 | 5 |
| `RecoveryAdvisorTest` | 11 | 2 |
| `SportHistoryTest` | 13 | 3 |
| `TrainingCalendarTest` | 11 | 1 |

Messages utiles : `Étape inactive` (reprise de séance), `expected:<[Progression]> but was:<[Tendance non établie]>`, `rien de nouveau à proposer`, frontière de semaine `1790546400000` contre `1791151200000`. Ces échecs ne sont pas présentés comme une validation, ni comme la campagne du HEAD durci.

### Compilation refusée, HEAD `48e6215` et `ee64333`

`:engine-core:compileKotlin` échoue. Les 25 contre-tests des familles 8, 12 et 15, les 8 scénarios de durcissement et les suites durcies 7/9/10/13 **ne sont pas exécutés**. JDK et Gradle étaient disponibles ; le code livré ne passe pas le compilateur Kotlin 2.4.20.

- `TrainingCalendar.kt:168` — guillemets imbriqués dans la phrase « raison consignée », présents depuis `ba1fc85`
- `MultisourceActivities.kt:233` — `it.third?.origin.ordinal` sur un `Origin?`
- `TeachingEngine.kt:322` — `Step` n'a pas de `technique` ; le constructeur de `StepBriefing` ne correspond pas aux arguments
- `TeachingEngine.kt:372` — `ex.zones` est un `Set<String>`, `primaryMuscles` attend une `List<String>`

À remonter à Mistral et à Mistral Audit. Cursor n'a pas corrigé ces moteurs.

### Famille 14

Python, HEAD `5f205d2408a639fa964b34a66aa8badb21af0daf` :

`python3 -m unittest citation-engine/tests/test_engine.py` — **14 tests, OK**, 0,605 s, y compris 30 tirages sur `consolidation/export/citations.jsonl`.

Port Kotlin dans `editorial-2027`, package `citation`. Il reprend le contrat (éligibilité, cycle, assouplissement, historique JSON). Il n'est pas appelé par `DailySelector` ni par l'écran Aujourd'hui. Le catalogue n'est pas copié dans l'application. Les graines `kotlin.random.Random` ne reproduisent pas celles de Python. Les clefs utilisent `Locale.ROOT` en minuscules, là où Python utilise `casefold`.

Tests du port, mêmes sources, projet JVM isolé (le module Android n'a pas été configuré : SDK `compileSdk` 37 absent) : **13 tests, 0 échec**. Le quatorzième, celui de l'export réel, reste la preuve Python.

## Prochain lot autorisé

1. Mistral publie une correction compilable de `TrainingCalendar`, `TeachingEngine` et `MultisourceActivities`, rattachée à un HEAD, puis l'audit.
2. Cursor rejoue alors les suites, y compris les 25 contre-tests, et ne les présente comme verts que si cette exécution l'est.
3. Le raccord Android de la famille 12 Claude (`c4415e14`) est indépendant du moteur Mistral qui ne compile pas. Il touche `MainActivity.kt`, déjà divergé par Work : portage sélectif, pas une copie de branche.
4. Le tirage `CitationEngine` ne remplace `DailySelector` qu'après audit, précisément parce que le sélecteur actuel dépend de l'effort du jour.
