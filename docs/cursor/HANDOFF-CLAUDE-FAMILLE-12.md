# HANDOFF Claude → Cursor — Famille 12 · Pédagogie sportive et apprentissage

Dépôt `paulhug/programme-sport`, branche **`claude/youthful-faraday-jfif52`** (isolée, avancée sans réécriture depuis
`claude/v2-specialized-systems` `023b590`). HEAD de livraison : le commit qui contient ce fichier (lire
`git log -1 origin/claude/youthful-faraday-jfif52`). Commits de la famille 12, dans l'ordre :

| Commit | Contenu |
| --- | --- |
| `29ae8ab` | moteur pur (`experience-2027/…/pedagogy`), lexique réaligné et complété, tests JVM |
| `ad5d423` | écrans (`Pedagogy2027.kt`), raccords `ExerciseDetails.kt` / `MainActivity.kt` / aperçu de séance, parcours desktop |
| `c4415e1` | contrat PEDAGOGY-2027 §8 à §11, ce HANDOFF, relais |
| ce commit | correction confirmée : cordes ondulatoires en « effort d'endurance » (pas « poids du corps ») ; HANDOFF complété pour Mistral Audit (conflits, vérifications par niveau) |

HEAD lus avant ce point : Cursor `1fe7fde` (désormais basé sur Work), Work `66f0d04`, `main` `b468ff3` ; lab Mistral
`mistral/sport-hardening-2027` `48e6215` (lecture seule). Aucun fichier commun avec leurs
commits récents. Aucune APK, Release, fusion, signature, secret ou modification de leurs branches.

## 1. Inventaire initial (avant la famille 12)

| Exigence | État trouvé |
| --- | --- |
| Fiche de chaque exercice (but, installation, geste, respiration, rythme, erreurs + corrections, quand s'arrêter, plus facile / plus difficile, apprentissage accompagné) | **existait** : 196 fiches essentielles + 5 guides complets illustrés = 201/201 (PEDAGOGY-2027 §1 à §7) |
| Démonstrations | **existait** : explorateur interactif et 3D des 5 guides, planches de poses pour les autres |
| Matériel, autres noms, poids du corps / charge | **manquant à l'écran** (données présentes au catalogue) |
| Charge prescrite dans la fiche | **manquant** : la fiche ne recevait que le tempo de la séance en cours |
| Muscles principaux / secondaires | **manquant** hors des 5 guides 3D (mapping anatomique présent pour 201 exercices) |
| Explication de la séance (pourquoi, développe, échauffement, enchaînement, récupération, effort, retour au calme) | **partiel** : raisons du moteur et doses ; aucune explication pédagogique |
| Allures min/km | **existait** dans les prescriptions (`Prescriptions.paceFr`) |
| Glossaire | **partiel** : 109 termes, accessible seulement depuis la bibliothèque et la recherche ; VO2max, zones cardiaques, FC max / repos, volume, intensité absents ; source `tools/glossary.py` désalignée du pack (5 termes retouchés dans le JSON seul) |
| Parcours d'apprentissage par niveau | **absent** |

## 2. Livré

- **Fiche complète** (`ExercisePedagogy2027`) : dose de la séance d'où l'on vient (ou son manque dit), résistance
  (poids du corps / avec charge / machine / endurance), matériel, autres noms, muscles principaux, secondaires et
  stabilisateurs, étape d'apprentissage, fiche existante, mots du lexique ouverts sur place.
- **Comprendre cette séance** dans l'aperçu (fermé par défaut) : six parties tirées de la prescription (PEDAGOGY-2027 §9),
  allures en min/km.
- **Lexique** : 118 termes (+9), source réalignée, repérage sur place (sigles respectés).
- **Parcours** : Découverte → Technique → Consolidation → Perfectionnement d'après le journal, lecture d'une autre
  étape sans verrou ; aucune décision du moteur changée.

## 2 bis. Classes, points d'entrée et contrats publics

| Classe / fonction | Module | Contrat |
| --- | --- | --- |
| `ExerciseFactsBuilder.of(e, pack, step = null): ExerciseFacts` | experience-2027 | résistance (`Resistance`), matériel, autres noms, `MuscleRoles?`, niveau, `SessionDose?` (seulement si `step.exercise == e.id`) |
| `ExerciseFactsBuilder.resistance(e, pack): Resistance` | experience-2027 | `ENDURANCE` si type cardio/course/marche ou engin de conditionnement ; `LOADED` si matériel à masse ; `MACHINE` ; sinon `BODYWEIGHT` |
| `GlossaryLinks.find(texts, glossary, linked = [], limit = 12)` | experience-2027 | termes cités, ordre d'apparition, sigles en capitales tels quels |
| `SessionGuides.of(plan, exercises, qualities, glossary): SessionGuideScene` | experience-2027 | six parties (`develops`, `warmup`, `sequence`, `recovery`, `effort`, `cooldown`) + termes ; lit `Plan`, ne le modifie pas |
| `LearningPaths.practice(id, activities)`, `.stage(p, advanced, now)`, `.scene(sheet, p, advanced, now, chosen = null)` | experience-2027 | étape de présentation, jamais une décision |
| `ExercisePedagogy2027(e, pack, hasFullGuide, step = null, activities = [], now = now)` | app-ui | point d'entrée écran de la fiche |
| `SessionGuide2027(g)`, `GlossaryTerms2027(terms, title, tag)` | app-ui | explication de séance, mots sur place |
| `ExerciseDetailScreen(…, pack = null, sessionStep = null, activities = [], onBack)` | app-ui | nouveaux paramètres **avec valeurs par défaut** : appels existants inchangés |
| `TrainingPreview2027(…, route = null, guide = null)` | app-ui | sans `guide`, l'aperçu est identique à avant |

Interactions : `experience-2027` → `anatomy-v2` (déjà en `api`), `domain-model` (`Pack`, `Plan`, `Step`, `Activity`,
`GlossaryTerm`) ; `app-ui` → `content` (`ContentPack.load()` en repli si l'hôte ne passe pas le pack).

## 3. Tests

| Exécuté ici | Résultat |
| --- | --- |
| `ONLY=experience-2027 tools/v2/harness.sh test` (JVM) | **158/158** dont `Family12Test` 10 |
| `tools/v2/compose-check/compose-check.sh types` et `types-host` (Compose desktop 1.7.3) | OK |
| `compose-check.sh journeys` (banc desktop) | **45/45** dont `Pedagogy2027JourneyTest` 7 (360 dp, police 200 % incluse) |
| `RENDER_MAIN=demo2027.PedagogyRenderKt compose-check.sh render` clair, sombre, 360 dp × 200 % | 3/3 captures chacun, relues |
| `tools/build_pack.py` régénéré, comparé au pack versionné | seul le lexique change, par ajout ; empreinte `base-fr.sha256` mise à jour |

Vérifications par niveau (HEAD de ce commit) :

| Niveau | Quoi | Résultat |
| --- | --- | --- |
| Exécuté et réussi | JVM `experience-2027` 158/158 ; banc desktop : `types`, `types-host`, 45 parcours dont 7 famille 12 ; 3 rendus × 3 configurations | OK |
| Vérification statique | `tools/check_*.py` (13 contrôles) | aucun signalement dans les fichiers de la famille 12 ; les 4 signalements restants sont antérieurs et hors périmètre (`OfflineMapDrawing.kt` de Work, deux littéraux de test, une archive) |
| Vérification statique partielle | `ExerciseDetails.kt` compilé au banc (`compose-check.sh types` + ce fichier) | l'appel `ExercisePedagogy2027(…)` et ses paramètres se résolvent ; les erreurs restantes sont des dépendances absentes du banc (`ContentPack` du module `content`, `ExplorerGuides`, `Panel`, composants Android) — pas une compilation Android |
| Relecture seule | hunk `MainActivity.kt` (5 lignes) | types relus (`Plan?`, `List<Step>`, `List<Activity>`, `Pack`) ; non compilé |
| Écrits et compilés au banc, non exécutés sous Android | `Pedagogy2027JourneyTest` (Robolectric) | exécuté au banc desktop seulement |
| Impossible ici | Gradle Android, Robolectric Android, ART, émulateur | pas d'outillage dans cet environnement |
| À faire sur Galaxy | voir §4.6 | rien n'est validé sur appareil |

**Non exécuté ici** (pas de Gradle Android ni d'émulateur dans cet environnement) : compilation Android de `app-ui`
(`ExerciseDetails.kt`, `MainActivity.kt` ne compilent qu'en Android), Robolectric Android de
`Pedagogy2027JourneyTest`, `ExerciseSheet2027JourneyTest`, `Training2027JourneyTest`, `UiJourneyTest`,
`GlobalSearch2027JourneyTest` ; tests `content` / `engine-core` sous Gradle ; ART ; **Galaxy, TalkBack physique,
taille d'affichage maximale**. Rien n'est validé sur Galaxy.

## 4. Contrats pour Cursor (assemblage Android)

1. **Fichiers à reporter** (tous de la branche Claude, aucun moteur SPORT touché) :
   `experience-2027/src/main/kotlin/com/programmesport/experience/pedagogy/{ExerciseFacts,GlossaryLinks,SessionGuide,LearningPath}.kt`,
   `experience-2027/src/test/…/pedagogy/Family12Test.kt`, `app-ui/src/main/…/adaptive/Pedagogy2027.kt`,
   `app-ui/src/test/…/adaptive/Pedagogy2027JourneyTest.kt`, `tools/glossary.py`,
   `content/src/main/resources/base-fr.json` **et** `base-fr.sha256` (ensemble, ou régénérer par `python3 tools/build_pack.py`
   depuis `tools/` : sortie identique au JSON versionné), `docs/contracts/PEDAGOGY-2027.md`.
2. **Hunks à appliquer sélectivement** (Work a divergé sur `MainActivity.kt`) :
   - `ExerciseDetails.kt` : `ExerciseDetailScreen(e, returnLabel, tempo, pack: Pack? = null, sessionStep: Step? = null,
     activities: List<Activity> = emptyList(), onBack)` ; le corps monte `ExercisePedagogy2027` à la place de
     `ExerciseVocabulary(e)` + construction de la fiche. Paramètres par défaut : les autres appels (`LiveSessionEditor`)
     restent valides. `ExerciseVocabulary` (Glossary.kt) n'est plus appelé ; le retirer est sans risque.
   - `MainActivity.kt` (appel de `ExerciseDetailScreen`) : `pack = vm.pack`,
     `sessionStep = (chosenPlan ?: state.live?.takeIf { liveVisible }?.plan)?.steps?.firstOrNull { it.exercise == exercise.id }`,
     `activities = state.activities`.
   - `TrainingPages2027.kt` : paramètre `guide: SessionGuideScene? = null` de `TrainingPreview2027` et bouton
     `training-preview-understand` ; `Training2027Host.kt` construit `SessionGuides.of(plan, exercises, qualities, glossary)`.
3. **Dépendances** : aucune nouvelle ; `experience-2027` dépend déjà de `anatomy-v2` (api).
4. **Contrôles Android attendus** : compilation stricte `:app-ui` ; Robolectric des suites ci-dessus ;
   dans `Pedagogy2027JourneyTest`, `TestSportApplication` et `sportColors` existent déjà.
5. **Invariants à ne pas casser** : une fiche ne prescrit jamais (dose seulement depuis la séance, manque dit) ; aucune
   charge inventée (tests `doseComesFromTheSession…`, `everyTemplateIsExplained…`) ; le parcours ne modifie aucune décision ;
   l'apprentissage accompagné n'est jamais retiré (PEDAGOGY §3 bis) ; la description anatomique n'est pas une restriction.
6. **Galaxy à vérifier** : fiche ouverte depuis une séance en cours (dose, lexique sur place sans quitter la séance),
   police et taille d'affichage maximales (puces d'étape et de lexique), TalkBack (titres, « Définition de … », état
   ouverte/fermée des puces), thème sombre.

## 4 bis. Conflits connus avec les autres agents

**Work et Cursor** (Cursor est désormais basé sur Work) : `ExerciseDetails.kt`, `TrainingPages2027.kt`, `Glossary.kt`,
le pack et `tools/glossary.py` sont **identiques** chez eux à ma base `023b590` : report direct. `MainActivity.kt` et
`Training2027Host.kt` divergent : appliquer les hunks à la main ; dans leur `MainActivity.kt`, la variable
`liveVisible` s'appelle **`liveOpen`** (ligne `tempo = state.live?.takeIf { liveOpen && … }`), le hunk devient
`sessionStep = (chosenPlan ?: state.live?.takeIf { liveOpen }?.plan)?.steps?.firstOrNull { it.exercise == exercise.id }`.
Dans leur `Training2027Host.kt`, `PlanPreviews.of(plan, …)` puis `TrainingPreview2027(…, route)` existent : ajouter le
`guide` après la scène et le passer en dernier argument.

**Mistral Sport (lab, `paulhug/programme-sport-lab`, famille 12 « moteur de connaissances »)** — lu, non modifié :

1. **Compteurs verrouillés** : `TeachingEngineTest` affirme `assertEquals(109, pack.glossary.size)` et
   `assertEquals(202, pack.exercises.size)`. Avec ce pack : 118 termes (échec du premier) et 201 exercices (le second
   échoue déjà sur ce dépôt). Proposition : vérifier la présence d'identifiants plutôt qu'un compte exact. Propriétaire :
   Mistral Sport ; arbitrage : Mistral Audit / Cursor.
2. **Règle « poids du corps » divergente** : `SessionBriefing.exerciseSheet` pose `bodyweight = ex.equipment.isEmpty()`.
   33 exercices du catalogue (tractions, dips, anneaux, box, équilibres au mur, suspension…) n'ont qu'un support et y
   seraient classés « avec matériel » ; `ExerciseFactsBuilder.resistance` les classe « poids du corps » d'après
   `Equipment.kind`. Une seule règle doit survivre à la convergence (proposition : celle fondée sur `Equipment.kind`).
3. **Recouvrement fonctionnel** : `SessionBriefing.brief` (données moteur) et `SessionGuides` (présentation Experience)
   expliquent tous deux la séance depuis `Plan`. Ils ne se contredisent pas sur les doses (même source) ; à la
   convergence, l'écran peut lire `Briefing` comme source de données sans dupliquer de texte. Aucun des deux ne décide.

Proposition de frontière (audit MA-2026-10-12-06) : `docs/contracts/PEDAGOGY-2027.md` §12 — moteur = données,
Experience = présentation, un seul formateur (`Prescriptions`), une seule règle « poids du corps », lexique à source
unique ; les écrans s'intègrent sans `TeachingEngine`, un adaptateur `Briefing` → `SessionGuideScene` viendra ensuite.

## 5. Limites

- Contenus **non relus par un professionnel** (dit sur chaque fiche) ; décision du propriétaire.
- Seuils du parcours : réglage Experience, sans mesure d'usage ; étape lue non enregistrée (session seulement).
- « Ce que la séance développe » repose sur les qualités du catalogue, pas sur une mesure.
- Pas de carte anatomique 2D dans la fiche (liste des muscles seulement) ; la 3D reste réservée aux 5 guides.
- Une étape de séance n'est passée à la fiche que pour le **premier** pas de cet exercice dans la séance.
- Le lexique ne se cherche pas par ses alias dans le texte (faux amis) ; il reste cherchable par alias dans la recherche.

## 6. Statuts (INVENTAIRE-FONCTIONNEL-EXPERIENCE-2027)

| Capacité | Codé | Testé moteur (JVM) | Testé banc desktop | Intégré Android | Testé Galaxy |
| --- | --- | --- | --- | --- | --- |
| Fiche complète (dose, résistance, matériel, muscles) | oui | oui | oui | **non** | **non** |
| Comprendre la séance | oui | oui | oui | **non** | **non** |
| Lexique sur place, 118 termes | oui | oui | oui | **non** | **non** |
| Parcours d'apprentissage | oui | oui | oui | **non** | **non** |
