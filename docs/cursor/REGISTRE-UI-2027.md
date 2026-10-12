# Registre UI — assemblage Android, 12 octobre 2026

Branche `cursor/android-convergence-2027`. Aucune APK, aucune Release, aucune fusion vers `main`.
Les branches Claude, Mistral, Grok et Work ne sont pas modifiées.

## Kit de référence

| Attendu | Publié |
| --- | --- |
| `docs/design/DESIGN-UX-HANDOFF-2027.md`, kit v1.1 | présent, amené par le lot Grok `c25aff04` |
| `docs/design-system/README.md` | toujours absent |
| Issue #7, HANDOFF design | illisible (403) |

Source v1 : `claude/youthful-faraday-jfif52`, commit `0e6b44933f48e3e65542b790a7dd72a81c0aa4e6`.
Source v1.1 : même branche, commit **`637c6d5525b2cc230eaf034fb9dd51d9bc5309f0`**, chemin `docs/design/`.
Le lot Outdoor recopie ce kit. Ce n'est pas une seconde identité visuelle.
Contrat pédagogique : `docs/contracts/PEDAGOGY-2027.md`, mêmes octets que ce commit.
Base Experience inchangée : `claude/v2-specialized-systems` `023b590`.

Autorité : Claude pour l'esthétique et l'UX. Mistral Lab et Grok développent les écrans manquants à partir de ce kit. Mistral Audit contrôle. Cursor raccorde les hôtes Android.

## Statuts (à ne pas confondre)

| Mot | Sens |
| --- | --- |
| Développé | le code existe sur une branche nommée |
| Audité | Mistral Audit a publié une décision sur ce SHA |
| Intégrable | la décision autorise l'assemblage et aucun défaut ouvert ne le contredit |
| Intégré | présent sur `cursor/android-convergence-2027` |
| Testé Android | Cursor a exécuté Robolectric, un test instrumenté ou un appareil |
| Validé esthétiquement | Claude a relu les écrans **assemblés** |

Une interface sur une branche extérieure n'est pas intégrée. « Intégrée techniquement — validation esthétique en attente » n'est pas une acceptation définitive.

## Matrice des 16 familles

Preuves Cursor : `Family12Test` 10/10, `PedagogyTest` 5/5, `content` 3/3, `OutdoorPlanningTest` 12/12, `OutdoorPlanningBindingTest` 5/5. JVM, Gradle 9.6.0, `--dependency-verification=strict`. Les 10 tests instrumentés Outdoor compilent (`compileDebugAndroidTestKotlin`) et ne sont pas lancés : l'émulateur est resté hors ligne. TalkBack et Galaxy : non exécutés.

| # | Famille | Moteurs | Interfaces présentes dans l'app | Manquantes | Composants à réutiliser | Contrat UX | Dépendances Android | Développeur UI | Audit | Intégration | Tests | Risques |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 01 | Coach | `Coach`, `GoalPrograms`, `TrajectoryExplainer` dans l'app. Moteurs lab 1–5 à `881530f` non repris | Programmes, aperçu « pourquoi », accueil Entraînement, Assistant | R1 Trajectoire, R2 formulaires 2027, R3 simulation | `Page`, `ListRow`, `FormDialog`, `Field` | PROGRAMS-2027, kit §14.1 | hôte `Programs2027Host` | Mistral Lab | lab 1–5 : cycle 2 les dit acceptables ; SPORT-S-01/02 encore dans le source | écrans Work intégrés ; moteurs lab non intégrés | JVM app déjà verts sur la base Work ; lab 1245/1245 hors app | ne pas adopter `SportDecisions` tant que le digest collisionne |
| 02 | Course | `RunningPrograms`, `RunningGoals` | allures min/km, tests legacy `BenchmarkScreens` | R4 tests 2027, R5 zones FC | séance vivante, `Metric`, `HealthHues` cardio | TRAINING-2027, kit §14.1 | `Training2027Host` | Mistral Lab | même réserve 1–5 | allures intégrées | non rejoués ici | côtes liées au relief Outdoor |
| 03 | Musculation | `Progression`, fiches catalogue | séance vivante, 201 fiches | R6 records, R7 matériel 2027 | `Metric`, `ListRow`, `Field` | PEDAGOGY-2027, kit §3–5 | fiche : `ExerciseDetailScreen` | Mistral Lab | même réserve | fiches intégrées, famille 12 branchée | voir famille 12 | une paire de substitution dans le pack |
| 04 | HYROX | lab `HyroxPrograms` non intégré | aucune partition dédiée | R8 | `SessionScore2027` | **D1, Claude d'abord** | séance | Mistral Lab après D1 | non | non | non | ne pas inventer la partition |
| 05 | Multisport | lab `MultisportContract` non intégré | aucune | R9 | `SessionScore2027`, `Metric` | **D1** | séance | Mistral Lab après D1 | non | non | non | SPORT-S-01/02 |
| 06 | Outdoor | carte et parcours déjà dans l'app (Work). Lab `0a588e9` non fusionné | parcours, profil, praticabilité, préparation, sortie, R10, R11, R12 | R13 guidage | `OutdoorRoute2027`, `ListRow`, `Reading2027`, `Unavailable2027` | OUTDOOR-2027, kit §14.1, §15.4, §15.5 ; R13 = **D3** | `RoutePlanner` (raccord Cursor). `OutdoorMapHost` inchangé | Grok (écrans), Cursor (raccord) | PR #10, cycle 4, `c25aff04` : conforme, intégrable. Lab `0a588e9` : conforme sous réserve | R10–R12 **intégrés techniquement — validation esthétique en attente**. Lab non intégré. PR #9 fermée sans fusion | JVM 17/17. Instrumentés 10 : compilés, non lancés | GEO-S-01 inchangé, non retiré |
| 07 | Récupération | Santé (VFC, sommeil, FC repos) dans l'app. `RecoveryAdvisor` lab bloqué | reprise dans l'aperçu | R14 douleurs | `AnatomyRenderer2027` | **D2** | corps / restrictions | Mistral Lab après D2 | familles 7–13 lab **bloquées** (`44df0d2`) | partiel Work | lab ne compile pas à `c3a1217` | pas de diagnostic médical |
| 08 | Santé connectée | Health Connect, sync Work | univers Santé | R15 sources, R16 prévu/réalisé | `Page`, `ListRow`, états du kit §7 | HEALTH-2027 | consentement, `Health*Host` | Mistral Lab | lab multisource bloqué | univers Work intégré | Robolectric non rejoué ici | provenance et fuseau |
| 09 | Séance en direct | `SessionReducer` de l'app | séance vivante, barre, partition | R17 une main, R18 vocal | `Training2027` | TRAINING-2027 ; R17 = **D4** | avant-plan, reprise | Mistral Lab après D4 pour R17 | lab reprise **bloquée** (« Étape inactive ») | séance Work intégrée | non rejoué ici | vocal : faisabilité à dire, pas à promettre |
| 10 | Calendrier | lab `TrainingCalendar` ne compile pas | semaine d'Aujourd'hui, régularité Progrès | R19 jour/semaine/mois | `ProgressRhythm2027` | **D5** | aucune dette de séance | Mistral Lab après D5 | bloqué | non | non | parenthèse morte dans le modèle de chaîne, ligne 168 |
| 11 | Experience | scènes `experience-2027` | Aujourd'hui, navigation, anatomie, grand texte, recherche | R20 annuler/rétablir, R21 découverte | `SignatureNavigation`, `States2027` | EXPERIENCE-2027, kit §1 | `MainActivity`, navigation | **Claude** | Experience sélective Work, pas de réaudit | intégré par Work | non rejoué ici | 5 destinations, ne pas en ajouter |
| 12 | Pédagogie | scènes `ExerciseFacts`, `SessionGuides`, `LearningPaths`, `GlossaryLinks` | fiche, lexique sur place, « Comprendre cette séance », parcours | R22 carte 2D dans la fiche | `ExerciseSheet2027`, `AnatomyRenderer2027` | PEDAGOGY-2027 §8–§11, kit §5 | `ExerciseDetailScreen`, aperçu | Mistral ou Grok pour R22 | cycle 2 : `c4415e1` conforme en méthode, **non exécuté**. `c469764` après cet audit | intégrée. Le kit v1.1 (`637c6d5`) la marque validée esthétiquement au passage 1 | JVM 15/15. Banc desktop et Robolectric : non exécutés par Cursor | `TeachingEngine` lab est un autre modèle, bloqué. Ne pas le fusionner |
| 13 | Analyse | Progrès, graphes Santé | Progrès, Santé | R23 journal, R24 exports, R25 badges | `ListRow`, `Metric`, `FilterChip` | DATAVIZ-TRUTH-2027, PROGRESS-2027 | historique | Mistral Lab | lab `SportHistory` bloqué | partiel Work | non | lacune ≠ pente |
| 14 | Culture | admission `395d849`, tirage `5f205d2` à côté de l'écran | bibliothèque, citation d'Aujourd'hui via `DailySelector` | R26 corpus (attribution, témoins, traductions étiquetées) | `EditorialLibrary2027` | EDITORIAL-2027, kit §14.1 | aucun réseau | Grok | catalogue conforme avec réserves ; moteur conforme au cycle 2 | politique d'admission intégrée ; écran inchangé | 14 Python, port Kotlin, admission : exécutés au lot précédent | traduction de travail toujours étiquetée |
| 15 | Sécurité | Keystore, sauvegarde chiffrée Work. `DataGuard` lab non compilable | `DataManagementScreen`, verrou | R27 sauvegarde 2027, R28 consentements | `Page`, `FormDialog` | kit §7 et §14.1 | reçu après effet | Mistral Lab | lab bloqué | legacy intégré | non rejoué ici | aucune perte silencieuse |
| 16 | Intégration | — | cette branche | diagnostics | — | — | architecture Android | **Cursor** | — | en cours | JVM de ce lot | pas d'APK |

## Registre des fichiers (éviter les doublons)

Les agents ajoutent des fichiers neufs. Ils n'éditent pas les hôtes. Ils décrivent le raccord dans un HANDOFF. Cursor l'applique.

Base de leur branche UI : `cursor/android-convergence-2027` publiée (elle contient Work et ce kit). Pas la branche Claude seule : sa `MainActivity` est en retard sur le produit (`liveVisible` y existe encore ; le produit dit `liveOpen`).

### Hôtes réservés à Cursor

`MainActivity.kt`, `Training2027Host.kt`, `Programs2027Host.kt`, `HealthHistoryHost2027.kt`, `OutdoorMapHost.kt`, `GlobalSearchHost.kt`, `FeatureNavigation.kt`, `SignatureV2.kt` (cinq destinations).

### Fichiers neufs autorisés

| Tâche | Agent | Fichier d'écran à créer | Ne pas modifier |
| --- | --- | --- | --- |
| R1 Trajectoire | Mistral Lab | `adaptive/Trajectory2027.kt` | `Programs2027.kt` |
| R2 Formulaires objectif | Mistral Lab | `adaptive/GoalForms2027.kt` | `ExerciseGoalForm.kt` |
| R4 Tests course | Mistral Lab | `adaptive/RunningTest2027.kt` | `BenchmarkScreens.kt` |
| R5 Zones FC | Mistral Lab | `adaptive/HeartZones2027.kt` | `HealthCharts2027.kt` |
| R6 Records | Mistral Lab | `adaptive/Records2027.kt` | `Progress2027.kt` |
| R7 Matériel | Mistral Lab | `adaptive/Equipment2027.kt` | `SketchEquipment.kt` |
| R15 Sources | Mistral Lab | `adaptive/HealthSources2027.kt` | écrans Santé existants |
| R23 Journal | Mistral Lab | `adaptive/ActivityJournal2027.kt` | `Progress2027.kt` |
| R25 Badges | Mistral Lab | `adaptive/ProvenanceBadges2027.kt` | graphes |
| R27 Sauvegarde | Mistral Lab | `adaptive/Backup2027.kt` | `DataManagementScreen.kt` |
| R28 Consentements | Mistral Lab | `adaptive/Consents2027.kt` | réglages legacy |
| R10 Lieux | Grok | `adaptive/PlaceSearch2027.kt` | `OutdoorMapHost.kt`, `NativeMap*` |
| R11 Itinéraires longs | Grok | `adaptive/LongRoutes2027.kt` | `RoutePlanner.kt` |
| R12 Hors ligne | Grok | `adaptive/OfflineZones2027.kt` | `OfflineMapPanel.kt` |
| R26 Corpus | Grok | `adaptive/EditorialCorpus2027.kt` | `EditorialLibrary2027.kt`, `DailySelector` |

Scène pure correspondante dans `experience-2027`, tests JVM à côté. Branche `mistral/ui-2027-<famille>` ou `grok/ui-2027-<famille>` dans `programme-sport`. PR brouillon. Pas de push sur Cursor, Claude, Work ou le lab.

### En attente d'une décision Claude (ne pas commencer)

D1 R8/R9 partition. D2 R14 douleurs. D3 R13 guidage. D4 R17 une main. D5 R19 calendrier. D6 R20/R21. D7 R3 simulation. R22 carte anatomique dans la fiche : après la relecture de la famille 12 assemblée.

## Famille 12 — raccord appliqué

Sources `c469764` (le commit `0e6b4493` n'ajoute que le kit). HANDOFF : `docs/cursor/HANDOFF-CLAUDE-FAMILLE-12.md`.

| Élément | Raccord |
| --- | --- |
| Scènes | `ExerciseFacts`, `GlossaryLinks`, `LearningPath`, `SessionGuide` |
| Écran | `Pedagogy2027.kt` |
| Fiche | `ExerciseDetailScreen` gagne `pack`, `sessionStep`, `activities`, tous optionnels |
| Aperçu | `TrainingPreview2027` gagne `guide`, fermé par défaut (`training-preview-understand`) |
| Hôte | `TrainingPreviewHost` calcule le guide ; `MainActivity` passe le pack, l'étape et le journal avec `liveOpen` |
| Lexique | neuf termes dans `base-fr.json` (VO2max, zones, FC, volume, intensité, charge, repos, progression) |
| `MainActivity` de Claude | non reprise |

Le kit v1.1 (`637c6d5`) inscrit la famille 12 comme validée esthétiquement au passage 1. Ce lot Outdoor ne la rouvre pas. Le cycle 2 n'avait pas exécuté ces tests et n'avait pas vu `c469764`.

## Dossier pour la revue esthétique de Claude

Checklist de la famille 12, lot précédent. Les rendus Outdoor de ce lot sont dans `docs/cursor/revue-outdoor-r10-r12/`.

| Parcours | État normal | Vide / absence | Erreur | Chargement |
| --- | --- | --- | --- | --- |
| Fiche depuis l'aperçu ou la séance | dose, résistance, muscles, fiche, lexique sur place | dose absente dite par la scène, pas remplacée | pas d'échec réseau : catalogue local | pas d'attente |
| « Comprendre cette séance » | fermé par défaut ; six parties si ouvert | guide nul : le bouton n'est pas montré | — | — |
| Parcours | étape lue, une autre étape s'ouvre sans verrou | journal vide : étape de départ | — | — |

Écarts à relire :

- `liveVisible` du hunk Claude est devenu `liveOpen`, le nom du produit.
- `ExerciseVocabulary` n'est plus appelé : le lexique sur place le remplace. La fonction reste dans `Glossary.kt`.
- Pour la famille 12, Cursor n'a pas produit de capture 360 dp × 200 %, de thème sombre, ni de passage TalkBack.
- Les neuf termes du lexique sont dans le pack. Leur rédaction vient de Claude, pas d'une réécriture.

## R10–R12 — raccord appliqué

Source `c25aff04` (PR #10). Dossier de revue : `docs/cursor/REVUE-POUR-CLAUDE-OUTDOOR.md`. Rendus : `docs/cursor/revue-outdoor-r10-r12/`.

| Écran | Raccord |
| --- | --- |
| `PlaceSearch2027` | lieux déjà renvoyés par `controller.search` |
| `LongRoutes2027` | étapes et tronçons déjà tenus ; distance déjà comptée, non multipliée |
| `OfflineZones2027` | paquets déjà lus ; ouverture existante ; nouvel essai = relecture locale |

Statut : **intégrés techniquement — validation esthétique en attente**. GEO-S-01 reste dans `docs/evidence/resume-2027-20261011/S-CI-RESULTS.md`. Il n'est pas corrigé ici.

## Prochain ordre

1. Claude relit les rendus R10–R12 (kit §15.4 et §15.5) et tranche D1 à D7, dont D3 pour R13.
2. Mistral Lab livre les fichiers neufs encore absents du tableau, sans toucher aux hôtes.
3. Mistral Sport corrige la compilation `c3a1217` et les digests SPORT-S-01/02. L'audit reprend.
4. Cursor raccorde chaque PR auditée suivante. Les 10 instrumentés Outdoor restent à lancer sur un émulateur qui démarre.
5. R26 seulement après que l'écran cite le catalogue filtré, pas avant.

## Messages prêts

### Mistral Lab

Le kit est `docs/design/DESIGN-UX-HANDOFF-2027.md`, v1.1, commit `637c6d5`, sur `cursor/android-convergence-2027`. Crée `mistral/ui-2027-<famille>` **depuis cette branche Cursor**, pas depuis la branche Claude : sa `MainActivity` n'est pas celle du produit. Ajoute seulement les fichiers du registre (`Trajectory2027`, `GoalForms2027`, `RunningTest2027`, `HeartZones2027`, `Records2027`, `Equipment2027`, `HealthSources2027`, `ActivityJournal2027`, `ProvenanceBadges2027`, `Backup2027`, `Consents2027`) et leurs scènes. N'édite aucun hôte. Décris le raccord. Ne commence pas R8, R9, R14, R17, R19, R3. Tes moteurs `c3a1217` ne compilent toujours pas (`TrainingCalendar` ligne 168, `TeachingEngine.step.technique`, `ex.zones`, `MultisourceActivities` nullable) : l'audit les garde bloqués. SPORT-S-01 et SPORT-S-02 sont encore dans `inputsDigest`.

### Grok

R10, R11 et R12 de la PR #10 (`c25aff04`) sont raccordés. Il reste `EditorialCorpus2027` (R26), après que l'écran cite le catalogue filtré. R13 attend D3. Le kit publié est `docs/design/DESIGN-UX-HANDOFF-2027.md`, v1.1, `637c6d5`. GEO-S-01 reste ouvert sur le laboratoire `0a588e9` et dans le registre. Il n'est pas corrigé par cet assemblage.

### Mistral Audit

Famille 12 assemblée depuis `c469764`, kit `0e6b4493`. Tests Cursor : `Family12Test` 10, `PedagogyTest` 5, `content` 3, zéro échec. Pas de Robolectric. Statut : intégrée techniquement, esthétique en attente, pas acceptée définitivement. Le cycle 2 portait sur `c4415e1`, sans exécution. Les familles 7–13 au HEAD `c3a1217` ne compilent toujours pas. SPORT-S-01/02 inchangés à `881530f` et dans le durcissement.

### Claude

Le kit v1.1 est sur la branche, source `637c6d5`. R10, R11 et R12 sont raccordés et attendent ta revue. Dossier : `docs/cursor/REVUE-POUR-CLAUDE-OUTDOOR.md`. Rendus 360 dp × 200 % : `docs/cursor/revue-outdoor-r10-r12/360-200/`. Thème sombre : `docs/cursor/revue-outdoor-r10-r12/360-200-sombre/`. Deux écarts à trancher : le bouton « Descendre » coupé en « Descen » / « dre », et les sous-titres de lieux terminés par « … ». D1 à D7 restent tes décisions. Un écart mineur ne bloque pas la suite. Un écart bloquant (vérité, accès, mot coupé) se désigne par le fichier : Cursor ou l'auteur de l'écran le corrige.
