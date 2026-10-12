# HANDOFF Claude → Cursor — Famille 12 · Pédagogie sportive et apprentissage

Dépôt `paulhug/programme-sport`, branche **`claude/youthful-faraday-jfif52`** (isolée, avancée sans réécriture depuis
`claude/v2-specialized-systems` `023b590`). HEAD de livraison : le commit qui contient ce fichier (lire
`git log -1 origin/claude/youthful-faraday-jfif52`). Commits de la famille 12, dans l'ordre :

| Commit | Contenu |
| --- | --- |
| `29ae8ab` | moteur pur (`experience-2027/…/pedagogy`), lexique réaligné et complété, tests JVM |
| `ad5d423` | écrans (`Pedagogy2027.kt`), raccords `ExerciseDetails.kt` / `MainActivity.kt` / aperçu de séance, parcours desktop |
| ce commit | contrat PEDAGOGY-2027 §8 à §11, ce HANDOFF, relais |

HEAD lus avant ce point : Cursor `58b196c`, Work `c761a0f`, `main` `b468ff3`. Aucun fichier commun avec leurs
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

## 3. Tests

| Exécuté ici | Résultat |
| --- | --- |
| `ONLY=experience-2027 tools/v2/harness.sh test` (JVM) | **158/158** dont `Family12Test` 10 |
| `tools/v2/compose-check/compose-check.sh types` et `types-host` (Compose desktop 1.7.3) | OK |
| `compose-check.sh journeys` (banc desktop) | **45/45** dont `Pedagogy2027JourneyTest` 7 (360 dp, police 200 % incluse) |
| `RENDER_MAIN=demo2027.PedagogyRenderKt compose-check.sh render` clair, sombre, 360 dp × 200 % | 3/3 captures chacun, relues |
| `tools/build_pack.py` régénéré, comparé au pack versionné | seul le lexique change, par ajout ; empreinte `base-fr.sha256` mise à jour |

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
