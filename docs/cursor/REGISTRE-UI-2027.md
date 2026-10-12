# Registre UI — assemblage Android, 12 octobre 2026

Branche `cursor/android-convergence-2027`. Aucune APK, aucune Release, aucune fusion vers `main`.
Les branches Claude, Mistral, Grok et Work ne sont pas modifiées.

## Kit de référence

| Attendu | Publié |
| --- | --- |
| `docs/design-system/README.md`, kit v1.1 | **absent** de toutes les branches |
| Issue #7, HANDOFF design | illisible (403) |
| Référence exploitable | `docs/design/DESIGN-UX-HANDOFF-2027.md` |

Source : `paulhug/programme-sport`, branche `claude/youthful-faraday-jfif52`, commit **`0e6b44933f48e3e65542b790a7dd72a81c0aa4e6`**.
Le fichier décrit le système déjà en code. Il est recopié tel quel sur la branche Cursor. Ce n'est pas une seconde identité visuelle.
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

Preuves Cursor de cette reprise : `Family12Test` 10/10, `PedagogyTest` 5/5, `content` 3/3, JVM, JDK du banc Gradle 9.6.0, `--dependency-verification=strict`. Robolectric non exécuté : pas de SDK `compileSdk` 37. Aucune capture, aucun TalkBack, aucun Galaxy.

| # | Famille | Moteurs | Interfaces présentes dans l'app | Manquantes | Composants à réutiliser | Contrat UX | Dépendances Android | Développeur UI | Audit | Intégration | Tests | Risques |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 01 | Coach | `Coach`, `GoalPrograms`, `TrajectoryExplainer` dans l'app. Moteurs lab 1–5 à `881530f` non repris | Programmes, aperçu « pourquoi », accueil Entraînement, Assistant | R1 Trajectoire, R2 formulaires 2027, R3 simulation | `Page`, `ListRow`, `FormDialog`, `Field` | PROGRAMS-2027, kit §14.1 | hôte `Programs2027Host` | Mistral Lab | lab 1–5 : cycle 2 les dit acceptables ; SPORT-S-01/02 encore dans le source | écrans Work intégrés ; moteurs lab non intégrés | JVM app déjà verts sur la base Work ; lab 1245/1245 hors app | ne pas adopter `SportDecisions` tant que le digest collisionne |
| 02 | Course | `RunningPrograms`, `RunningGoals` | allures min/km, tests legacy `BenchmarkScreens` | R4 tests 2027, R5 zones FC | séance vivante, `Metric`, `HealthHues` cardio | TRAINING-2027, kit §14.1 | `Training2027Host` | Mistral Lab | même réserve 1–5 | allures intégrées | non rejoués ici | côtes liées au relief Outdoor |
| 03 | Musculation | `Progression`, fiches catalogue | séance vivante, 201 fiches | R6 records, R7 matériel 2027 | `Metric`, `ListRow`, `Field` | PEDAGOGY-2027, kit §3–5 | fiche : `ExerciseDetailScreen` | Mistral Lab | même réserve | fiches intégrées, famille 12 branchée | voir famille 12 | une paire de substitution dans le pack |
| 04 | HYROX | lab `HyroxPrograms` non intégré | aucune partition dédiée | R8 | `SessionScore2027` | **D1, Claude d'abord** | séance | Mistral Lab après D1 | non | non | non | ne pas inventer la partition |
| 05 | Multisport | lab `MultisportContract` non intégré | aucune | R9 | `SessionScore2027`, `Metric` | **D1** | séance | Mistral Lab après D1 | non | non | non | SPORT-S-01/02 |
| 06 | Outdoor | carte et parcours déjà dans l'app (Work). Lab `0a588e9` non fusionné. `31be421` non audité | parcours, profil, praticabilité, préparation, sortie | R10 lieux, R11 itinéraires longs, R12 hors ligne, R13 guidage | `OutdoorRoute2027`, `ListRow`, `Reading2027`, `Unavailable2027` | OUTDOOR-2027, kit §14.1 ; R13 = **D3** | `OutdoorMapHost`, `NativeMap*` | Grok | delta jusqu'à `0a588e9` : conforme sous réserve | écrans Work intégrés ; lab non intégré | Cursor n'a pas rejoué les instrumentés | GEO-S-01 ; 0 position reçue en instrumentation |
| 07 | Récupération | Santé (VFC, sommeil, FC repos) dans l'app. `RecoveryAdvisor` lab bloqué | reprise dans l'aperçu | R14 douleurs | `AnatomyRenderer2027` | **D2** | corps / restrictions | Mistral Lab après D2 | familles 7–13 lab **bloquées** (`44df0d2`) | partiel Work | lab ne compile pas à `c3a1217` | pas de diagnostic médical |
| 08 | Santé connectée | Health Connect, sync Work | univers Santé | R15 sources, R16 prévu/réalisé | `Page`, `ListRow`, états du kit §7 | HEALTH-2027 | consentement, `Health*Host` | Mistral Lab | lab multisource bloqué | univers Work intégré | Robolectric non rejoué ici | provenance et fuseau |
| 09 | Séance en direct | `SessionReducer` de l'app | séance vivante, barre, partition | R17 une main, R18 vocal | `Training2027` | TRAINING-2027 ; R17 = **D4** | avant-plan, reprise | Mistral Lab après D4 pour R17 | lab reprise **bloquée** (« Étape inactive ») | séance Work intégrée | non rejoué ici | vocal : faisabilité à dire, pas à promettre |
| 10 | Calendrier | lab `TrainingCalendar` ne compile pas | semaine d'Aujourd'hui, régularité Progrès | R19 jour/semaine/mois | `ProgressRhythm2027` | **D5** | aucune dette de séance | Mistral Lab après D5 | bloqué | non | non | parenthèse morte dans le modèle de chaîne, ligne 168 |
| 11 | Experience | scènes `experience-2027` | Aujourd'hui, navigation, anatomie, grand texte, recherche | R20 annuler/rétablir, R21 découverte | `SignatureNavigation`, `States2027` | EXPERIENCE-2027, kit §1 | `MainActivity`, navigation | **Claude** | Experience sélective Work, pas de réaudit | intégré par Work | non rejoué ici | 5 destinations, ne pas en ajouter |
| 12 | Pédagogie | scènes `ExerciseFacts`, `SessionGuides`, `LearningPaths`, `GlossaryLinks` | fiche, lexique sur place, « Comprendre cette séance », parcours | R22 carte 2D dans la fiche | `ExerciseSheet2027`, `AnatomyRenderer2027` | PEDAGOGY-2027 §8–§11, kit §5 | `ExerciseDetailScreen`, aperçu | Mistral ou Grok pour R22, après relecture | cycle 2 : `c4415e1` conforme en méthode, **non exécuté**. `c469764` et `0e6b4493` après cet audit | **intégrée techniquement — validation esthétique en attente**. Pas une acceptation définitive | JVM 15/15. Banc desktop et Robolectric : non exécutés par Cursor | `TeachingEngine` lab est un autre modèle, bloqué. Ne pas le fusionner |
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

Statut : **intégrée techniquement — validation esthétique en attente**. Le cycle 2 n'a pas exécuté ces tests et n'a pas vu `c469764`.

## Dossier pour la revue esthétique de Claude

Pas de capture dans cet environnement (pas de banc desktop lancé, pas de SDK).

| Parcours | État normal | Vide / absence | Erreur | Chargement |
| --- | --- | --- | --- | --- |
| Fiche depuis l'aperçu ou la séance | dose, résistance, muscles, fiche, lexique sur place | dose absente dite par la scène, pas remplacée | pas d'échec réseau : catalogue local | pas d'attente |
| « Comprendre cette séance » | fermé par défaut ; six parties si ouvert | guide nul : le bouton n'est pas montré | — | — |
| Parcours | étape lue, une autre étape s'ouvre sans verrou | journal vide : étape de départ | — | — |

Écarts à relire :

- `liveVisible` du hunk Claude est devenu `liveOpen`, le nom du produit.
- `ExerciseVocabulary` n'est plus appelé : le lexique sur place le remplace. La fonction reste dans `Glossary.kt`.
- Aucune preuve 360 dp × 200 %, thème sombre, ni TalkBack produite par Cursor.
- Les neuf termes du lexique sont dans le pack. Leur rédaction vient de Claude, pas d'une réécriture.

## Prochain ordre

1. Claude relit la famille 12 assemblée et tranche D1 à D7.
2. Mistral Lab et Grok livrent les fichiers neufs du tableau, sans toucher aux hôtes.
3. Mistral Sport corrige la compilation `c3a1217` et les digests SPORT-S-01/02. L'audit reprend.
4. Cursor raccorde chaque PR auditée. Robolectric dès qu'un SDK `compileSdk` 37 est là.
5. R26 seulement après que l'écran cite le catalogue filtré, pas avant.

## Messages prêts

### Mistral Lab

Le kit est `docs/design/DESIGN-UX-HANDOFF-2027.md`, commit `0e6b4493`, recopié sur `cursor/android-convergence-2027`. Crée `mistral/ui-2027-<famille>` **depuis cette branche Cursor**, pas depuis la branche Claude : sa `MainActivity` n'est pas celle du produit. Ajoute seulement les fichiers du registre (`Trajectory2027`, `GoalForms2027`, `RunningTest2027`, `HeartZones2027`, `Records2027`, `Equipment2027`, `HealthSources2027`, `ActivityJournal2027`, `ProvenanceBadges2027`, `Backup2027`, `Consents2027`) et leurs scènes. N'édite aucun hôte. Décris le raccord. Ne commence pas R8, R9, R14, R17, R19, R3. Tes moteurs `c3a1217` ne compilent toujours pas (`TrainingCalendar` ligne 168, `TeachingEngine.step.technique`, `ex.zones`, `MultisourceActivities` nullable) : l'audit les garde bloqués. SPORT-S-01 et SPORT-S-02 sont encore dans `inputsDigest`.

### Grok

Même kit, même base Cursor. Fichiers neufs : `PlaceSearch2027`, `LongRoutes2027`, `OfflineZones2027`, `EditorialCorpus2027`. N'édite pas `OutdoorMapHost`, `NativeMap*` ni `DailySelector`. R13 attend D3. `grok/outdoor-finalisation-2027` `31be421` note l'absence de l'ancien chemin `docs/design-system/` : le kit publié est `docs/design/DESIGN-UX-HANDOFF-2027.md`. Cette branche reste non auditée, non assemblée. GEO-S-01 reste ouvert sur `0a588e9`.

### Mistral Audit

Famille 12 assemblée depuis `c469764`, kit `0e6b4493`. Tests Cursor : `Family12Test` 10, `PedagogyTest` 5, `content` 3, zéro échec. Pas de Robolectric. Statut : intégrée techniquement, esthétique en attente, pas acceptée définitivement. Le cycle 2 portait sur `c4415e1`, sans exécution. Les familles 7–13 au HEAD `c3a1217` ne compilent toujours pas. SPORT-S-01/02 inchangés à `881530f` et dans le durcissement.

### Claude

Le kit v1 est pris à `0e6b4493`. `docs/design-system/` et une v1.1 ne sont pas sur les branches. La famille 12 est raccordée sur la base Work (`liveOpen`). Il n'y a pas de capture à t'envoyer : pas de SDK et pas de banc desktop exécuté ici. Le dossier de revue est dans ce registre. D1 à D7 restent tes décisions. Un écart mineur ne bloque pas la suite ; un écart bloquant (vérité, accès) si tu en vois un, désigne le fichier et Cursor ou le développeur du fichier le corrige.
