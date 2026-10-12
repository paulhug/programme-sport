# Assemblage — diagnostic et lots

12 octobre 2026. Branche `cursor/android-convergence-2027`.
HEAD après reprise de la passation Work : voir le journal `git log`.
Aucune APK, aucune Release, aucune fusion vers `main`, aucune modification des branches Mistral, Grok, Claude ou Work.

## Dépôts

| Dépôt | Accès | Preuve |
| --- | --- | --- |
| `paulhug/programme-sport` | accessible | `gh repo view` (privé), `git ls-remote` des branches, fichiers de `cursor/android-convergence-2027` et de Work lus |
| `paulhug/programme-sport-lab` | accessible | `gh repo view` (privé), `git ls-remote`, fichiers de livraison lus, compilation tentée |
| `paulhug/programme-sport-editorial-collecte` | accessible | `gh repo view` (privé), `git ls-remote`, moteur et export lus, 14 tests Python rejoués |

L'issue de coordination `paulhug/programme-sport` #7 reste illisible : `gh issue view` ne résout pas le numéro, et l'API REST répond 403 `Resource not accessible by integration`. Les PR et `git ls-remote` restent lisibles.

## HEAD utiles

| Branche | HEAD | PR |
| --- | --- | --- |
| `cursor/android-convergence-2027` | passation Work cherry-pickée sur `c761a0f0`, cinq lots conservés dans l'historique `58b196c5` | [#6](https://github.com/paulhug/programme-sport/pull/6), base Work |
| `chatgpt/samsung-health-android-043` | `66f0d047` | passation documentaire ; base technique `c761a0f0` |
| `main` | `b468ff3e` | — |
| `mistral/sport-2027` | `881530f` | lab [#4](https://github.com/paulhug/programme-sport-lab/pull/4), brouillon |
| `mistral/sport-extended-2027` | `ee64333` | lab [#5](https://github.com/paulhug/programme-sport-lab/pull/5), brouillon |
| `mistral/sport-hardening-2027` | `45b4377` | lab [#6](https://github.com/paulhug/programme-sport-lab/pull/6), brouillon |
| `grok/outdoor-2027` | `0a588e9` | lab [#3](https://github.com/paulhug/programme-sport-lab/pull/3), brouillon |
| `grok/outdoor-finalisation-2027` | `3c06a70` | pas de PR ; non audité |
| `grok/consolidation-editoriale-2027` | `395d849` | pas de PR |
| `grok/citation-engine-2027` | `5f205d2` | éditorial [#3](https://github.com/paulhug/programme-sport-editorial-collecte/pull/3), brouillon pour Mistral Audit |
| `claude/v2-specialized-systems` | `023b590` | Experience, raccord sélectif déjà fait par Work au checkpoint R |
| `claude/youthful-faraday-jfif52` | `c469764d` | famille 12, PR [#8](https://github.com/paulhug/programme-sport/pull/8) brouillon, base Experience |
| `coordination/inventaire-experience-2027` | `433c5dbd` | référentiel des 16 familles |
| `mistral-audit/registre-2027` | `44df0d2` | cycle 2, dépôt éditorial |

## Audits

Mistral Audit a publié une décision, rattachée à un HEAD, sur la consolidation éditoriale seulement.

| Objet | HEAD | Décision | Conséquence pour Cursor |
| --- | --- | --- | --- |
| Catalogue consolidé, famille 14 | `395d849` | conforme avec réserves | consommable ; fiches contestées non présentées comme vérifiées ; anomalies 1 et 2 restent chez Grok |
| Moteur de tirage `5f205d2` | non couvert par cette entrée | candidat | le port Kotlin n'est pas branché à l'écran |
| Familles étendues `ee64333` et durcissement `48e6215` puis `a71266c` | citées comme nouveautés non auditées | candidat | non adoptées |
| Familles 1–6 | audit incrémental non refait | candidat | SPORT-S-01, SPORT-S-02, GEO-S-01 restent ouverts |

Les fichiers `HANDOFF-AUDIT` du laboratoire sont des dossiers destinés à l'audit, pas des décisions.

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
| 14 Culture | Grok ; audit Mistral sur le catalogue | consolidation `395d849` auditée ; moteur `5f205d2` candidat | éditorial #3 pour le moteur | catalogue oui | catalogue : conforme avec réserves. Moteur : non | 14 Python + admission | Tx Cursor : 14/14 Python ; recomptage 8 443 fiches ; admission 10/10 ; port tirage 13/13 | politique d'admission dans le module, écran inchangé (`DailySelector`) | anomalies Jaws et The Wire chez Grok ; le tirage n'est pas audité |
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

## Lot 2 — passation Work et catalogue qualifié

Work `66f0d047` n'ajoute que la passation documentaire au-dessus de `c761a0f0`. Ces deux commits sont repris par cherry-pick. Aucun module produit n'est remplacé. `docs/WORK-FINAL-HANDOFF-CURSOR-20261012.md` est la source des défauts encore ouverts.

Le durcissement `a71266c` ajoute `AssistantSportBridges` et 7 contre-tests. Le diff ne touche pas `TrainingCalendar.kt`, `TeachingEngine.kt` ni `MultisourceActivities.kt`. La compilation refusée au lot 1 reste donc le dernier constat sur ce module. Famille non auditée, non adoptée.

### Recomptage du catalogue `395d849`

Lecture de `consolidation/export/citations.jsonl` et de `citations-contestees.jsonl`, sans modification.

| Annonce d'audit | Recompté |
| --- | ---: |
| 8 443 fiches, ids uniques | 8 443 |
| 8 436 grappes | 8 436 |
| A 3 161, B 4 385, C 881, D 14, E 2 | identique |
| 7 545 usage privé, 896 incertains, 2 bloquées | identique |
| 2 823 vérifiées (A, fragment lu, auteur ou personnage) | 2 823 |
| 18 contestations ouvertes | 18, toutes présentes dans l'export |
| provenance vide | 0 |

Écart relevé : 16 fiches ont `consolidation_status=contested`, une contestation ouverte est `pending_audit`, une autre `duplicate_candidate`. Les 18 sont en droits incertains (16) ou bloquées (2). Une fiche de grade B est contestée : le grade seul ne suffit pas à la présenter comme vérifiée.

`admit` encode cette règle. Le fichier de 8 443 fiches n'est pas copié dans l'application.

### Tests JVM du produit, cette session

Modules purs, SDK Android non requis pour cette sélection. JDK 17, Gradle 9.6.0, `--dependency-verification=strict`. Les modules `app-ui`, `connectors` et `data-local` n'ont pas été configurés : pas de Robolectric, pas de test instrumenté.

| Module | Tests | Échecs |
| --- | ---: | ---: |
| `domain-model` | 96 | 0 |
| `content` | 3 | 0 |
| `engine-core` | 1 033 | 0 |
| `editorial-2027` | 38 | 0 |

Les 1 033 tests `engine-core` sont ceux de l'application (base Work plus le brouillon de course). Ils ne sont pas les 1 245 du laboratoire `881530f`.

## Suite

1. Mistral rend compilables `TrainingCalendar`, `TeachingEngine` et `MultisourceActivities`, puis l'audit examine le HEAD.
2. Les familles 1 à 6 restent candidates tant que SPORT-S-01, SPORT-S-02 et GEO-S-01 sont ouverts.
3. Le raccord de la pédagogie Claude `c4415e14` se fait par hunks sur `MainActivity.kt`, sans copier la branche.
4. Le tirage `CitationEngine` ne remplace `DailySelector` qu'après audit du moteur.
5. Robolectric et tests instrumentés attendent un SDK `compileSdk` 37. Ils ne sont pas déclarés exécutés.

## Reprise — kit design Claude, 12 octobre 2026

Consigne : avant toute nouvelle interface, chercher le HANDOFF design de Claude dans l'issue #7, puis le kit `docs/design-system/` et ses références Git.

| Contrôle | Résultat |
| --- | --- |
| Issue #7 | illisible. GraphQL : numéro non résolu. REST : 403 `Resource not accessible by integration` |
| `docs/design-system/` | absent de toutes les branches distantes de `programme-sport`, y compris `claude/youthful-faraday-jfif52` `c469764d` |
| Nouveau commit Claude `c469764d` | correction pédagogique (cordes ondulatoires en effort d'endurance) et complément du HANDOFF famille 12. Pas un kit esthétique |
| Archives `docs/design-v2/` | références antérieures à l'Experience. Ce n'est pas le kit annoncé |

Aucune interface nouvelle n'est ouverte. Les règles esthétiques ne sont pas inventées.

Écrans qui attendront le kit avant intégration Android :

- Fiche d'exercice `ExercisePedagogy2027` et les paramètres ajoutés à `ExerciseDetailScreen` (dose, résistance, matériel, muscles, étape).
- « Comprendre cette séance » (`SessionGuide2027`) dans l'aperçu `TrainingPreview2027`.
- Lexique ouvert sur place (`GlossaryTerms2027`).
- Parcours Découverte, Technique, Consolidation, Perfectionnement.
- Habillage des niveaux HYROX, laissé à Claude par la matrice familles 1 à 5.
- Présentation d'une citation sur Aujourd'hui, le jour où le tirage audité remplacera `DailySelector`.

Mistral et Grok peuvent coder ces écrans à partir du kit. Claude garde l'autorité esthétique. Cursor garde l'assemblage Android.

## Reprise — audit cycle 2 `44df0d2`

Lu : `audits/MISTRAL-AUDIT-CYCLE2-2026-10-12.md` et `audits/HANDOFF-TO-CURSOR-2026-10-12.md`.

| Objet | Décision d'audit | Suite Cursor |
| --- | --- | --- |
| Catalogue `395d849` et moteur `5f205d2` | conforme, moteur intégrable | déjà portés à côté de l'écran ; l'écran attend le kit |
| Familles 1 à 5, `881530f` | acceptables, qualification formelle à Cursor | non adoptées : SPORT-S-01 et SPORT-S-02 sont encore dans le source |
| Famille 6, `0a588e9` | intégrable sous réserve | non adoptée : GEO-S-01 et localisation instrumentée rouge |
| Familles 7, 8, 9, 10, 12 moteur, 13 | bloquées | non adoptées |
| Famille 12 Claude `c4415e1` | conforme en méthode, non exécutée | non assemblée : audit d'écran à refaire, arbitrage MA-06, kit absent. Le HEAD a depuis avancé à `c469764d` |
| Work `66f0d04` | mandat clos | base déjà reprise |

Le cycle 2 a audité le durcissement à `48e6215`. Le HEAD actuel `45b4377` ne corrige que le décompte des séances `PLANNED`. Les quatre erreurs de compilation restent : `TrainingCalendar.kt` (parenthèse dans le modèle de chaîne), `TeachingEngine.kt:322` (`step.technique`), `TeachingEngine.kt:372` (`ex.zones` vers `List<String>`), `MultisourceActivities.kt:233` (`origin` nullable).

`grok/outdoor-finalisation-2027` `3c06a70` (journal coupé, positions masquées dans `GpsSample.toString`, parcours GPS) n'est pas dans le cycle 2. Non adopté.

### SPORT-S-01 et SPORT-S-02, toujours ouverts

Sur `SportDecisions.inputsDigest` à `881530f` et encore à `45b4377`, la ligne d'objectif est :

`g:` + id + `§` + nom + `§` + qualité + `§` + métrique + `§` + cible + `§` + unité + le reste des champs listés.

Le séparateur est le caractère `§` (`U+00A7`). Deux objectifs distincts produisent la même chaîne : id `g§label` / nom `name`, et id `g` / nom `label§name`. La charge de référence d'un `ExerciseGoalSpec` n'est pas dans cette ligne : 60 kg et 65 kg donnent la même empreinte. Reproduction de la concaténation, hors moteur, le 12 octobre 2026 : les deux chaînes sont égales ; `exerciseTarget` est absent des champs canoniques. Ces défauts restent chez Mistral. Les familles 1 à 5 ne remplacent pas les moteurs de l'application.

## Reprise — organisation UI et kit v1

Référence exploitable : `docs/design/DESIGN-UX-HANDOFF-2027.md`, branche `claude/youthful-faraday-jfif52`, commit `0e6b4493`. `docs/design-system/` n'existe pas. Le registre des responsabilités, la matrice à six statuts et les messages aux agents sont dans `docs/cursor/REGISTRE-UI-2027.md`.

Famille 12 raccordée depuis `c469764` (scènes, `Pedagogy2027`, fiche, aperçu). La `MainActivity` de Claude n'est pas reprise : le produit passe `liveOpen`. Neuf termes de lexique ajoutés au pack. Tests Cursor : `Family12Test` 10/10, `PedagogyTest` 5/5, `content` 3/3. Robolectric non exécuté. Statut : intégrée techniquement, validation esthétique en attente, pas une acceptation définitive.

HEAD lab relus ensuite : durcissement `c3a1217` (les quatre erreurs de compilation restent), outdoor `31be421` (note documentaire, non audité).

## Lot Outdoor R10–R12

PR #10, HEAD `c25aff043400d45114fa038cbccb8932fb9f67bb`, qualifiée conforme et intégrable au cycle 4. Avance rapide sur cette branche, puis raccord dans `RoutePlanner` et `OutdoorPlanningBinding`. PR #9 fermée sans fusion. Le laboratoire n'est pas repris. GEO-S-01 reste dans `docs/evidence/resume-2027-20261011/S-CI-RESULTS.md`.

Revue pour Claude : `docs/cursor/REVUE-POUR-CLAUDE-OUTDOOR.md`. Rendus : `docs/cursor/revue-outdoor-r10-r12/`. JVM `OutdoorPlanningTest` 12/12 et `OutdoorPlanningBindingTest` 5/5. Les 10 tests instrumentés compilent et ne sont pas lancés. Statut : intégrés techniquement, validation esthétique en attente.

## Point de livraison commun

Branche `handoff/experience-2027`, créée à `70eb1c902e159904cadb452edeb364560d7a280b` depuis `main` `b468ff3e`. Fiches des propriétaires à `06b914c38851fee76a7a322f379aadf2c1b2635d`. Relecture des PR #12 à #17 et pointeur Claude : `e89d1999eeea895029a90bb6e6d6e7fa621c56e4`. Elle ne contient pas cet assemblage. L'état de reprise est `docs/cursor/ETAT-ASSEMBLAGE-2027.md`. Les raccords non appliqués sont `docs/cursor/RACCORDS-CANDIDATS-2027.md`. Aucune intégration nouvelle n'accompagne ce pointeur.
