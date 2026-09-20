# Diagnostic de la recette 0.33.0/code43 — causes racines et corrections architecturales

Date : 20 septembre 2026. Branche : `claude/programme-sport-handoff-jjr9go`.

Ce document précède toute modification de code. Il établit, pour chacun des dix points du
retour de recette Galaxy, **la cause racine vérifiée dans le code** plutôt qu'un symptôme, et
regroupe les dix points en **six défauts structurels**. Le retour physique prime sur toute
validation automatique (`release_go=false`).

## 0. Ce qui a rendu ce diagnostic vérifiable : un banc local

Jusqu'ici aucune vérification locale n'était possible et chaque hypothèse coûtait un run CI.
`dl.google.com` et `downloads.gradle.org` restent bloqués par la politique d'égress (donc pas
de Gradle ni d'AGP, pas de build Android local), **mais Maven Central est accessible**. Les
modules `domain-model`, `content` et `engine-core` sont du Kotlin/JVM pur : ils se compilent et
s'exécutent hors Gradle avec `kotlin-compiler-embeddable`.

Résultat : `tools/local-jvm-harness/` compile ces trois modules et exécute leurs suites JUnit
en ~11 s, **389 tests verts** comme référence de départ. Toute la couche moteur des correctifs
ci-dessous est donc vérifiable avant commit. Seul `app-ui` (Compose/Robolectric) reste
tributaire du CI.

## 1. Défaut structurel A — le repli déterministe est muet sur sa cause

**Symptôme (point 1)** : « Compréhension déterministe utilisée (modèle local indisponible ou
différé) » alors que Gemma est installé, y compris après réinstallation du modèle.

**Cause racine** : `AssistantSession.interpretAssistant` enveloppe tout le chemin d'inférence
dans un `catch (_: Throwable)` unique qui **jette la cause** et produit un message générique.
Or au moins sept conditions distinctes mènent à ce même message : modèle absent, garde mémoire
système, garde thermique, empreinte du modèle invalide, échec de liaison au processus
`:inference`, mort de ce processus, JSON du modèle refusé par `AssistantOrchestrator.decode`.
L'information existe (`AssistantTurn.model` distingue déjà `gemma4-e4b` de
`gemma4-e4b-fallback`) mais n'est **ni précise, ni persistée, ni affichée**.

**Correction architecturale** : introduire un type de résultat explicite
`AssistantEngineReport(engine, modelId, fallbackReason, latencyMs)` porté par
`AssistantTurn` (champs optionnels à valeur par défaut : aucune migration Room, le journal
est du JSON). Faire remonter la cause réelle par une exception typée
`LocalInferenceUnavailable(reason)` depuis `LocalAssistantRuntime` et à travers l'IPC
(`InferenceProtocol` gagne une clé `reason`). L'afficher dans le fil, par message.

## 2. Défaut structurel B — le garde-mémoire interdit Gemma sur un téléphone sain

**Symptôme (point 1b)** : Gemma installé, requêtes systématiquement repliées.

**Cause racine**, `LocalAssistantRuntime.systemMemoryHeadroomInsufficient()` :

```kotlin
info.lowMemory || info.availMem < selected.bytes + 512L * 1024 * 1024
```

`selected.bytes` vaut 3 659 530 240 (le fichier de poids). Le garde exige donc **4 002 Mio (≈ 3,9 Gio)
de RAM disponible** avant chaque inférence. Deux erreurs cumulées :

1. **Erreur de mesure** : `availMem` n'est pas « la RAM libre » au sens usuel. Android garde
   délibérément la mémoire occupée par des caches ; sur un Galaxy 8–12 Go en usage normal,
   `availMem` se situe couramment entre 2 et 4 Go. Le seuil n'est donc presque jamais atteint.
2. **Erreur de modèle mémoire** : LiteRT-LM **mappe** le fichier de poids (`mmap`) ; il
   n'alloue pas 3,66 Go de mémoire anonyme. Les pages du modèle sont du cache de fichier,
   récupérable par le système. Ce qui est réellement alloué, c'est le cache KV et les
   activations — quelques centaines de Mo à `maxNumTokens=1536`.

Comparer une allocation anonyme attendue à la taille d'un fichier mappé est une erreur de
catégorie : le garde est à la fois trop strict et conceptuellement faux. C'est la cause la
plus probable du repli systématique constaté.

**Correction architecturale** : extraire la décision dans `engine-core` sous forme de fonction
pure `InferenceMemoryPolicy.decide(availMem, totalMem, threshold, lowMemory)` — donc
**testable sur le banc local** avec des valeurs Galaxy réalistes — et la fonder sur le signal
que le système fournit pour cela (`MemoryInfo.threshold`, seuil sous lequel Android commence à
tuer des processus) plus une marge correspondant au budget anonyme réel, et non à la taille du
modèle. Le garde reste présent : il est recalibré, pas supprimé. Aucune régression de
stabilité n'est acceptable en échange.

## 3. Défaut structurel C — le vocabulaire conversationnel ne sait pas dire « objectif chronométré »

**Symptômes (points 5 et 6)** : « je veux un programme d'entraînement pour courir 23 km en
1 h 45 » est interprété « Course prévue » ; aucun plan n'est atteignable ensuite.

**Cause racine, vérifiée sur le banc local.** Le parseur déterministe ne produit **rien** sur
cette phrase et toutes ses variantes (mesuré : `intents = []`, issue « Aucune donnée
structurée… »). Le « Course prévue » observé provient donc du modèle qui, lui, **a bien
tourné** : il a choisi `plan_activity(sport=run)` — le seul outil disponible exprimant une
course future. Le modèle s'est comporté correctement au regard des instructions qu'on lui
donne.

Le défaut est dans le contrat, pas dans le modèle. `assistant-system-fr.txt` et
`AssistantOrchestrator.schemas` n'offrent aucun outil capable de porter *distance + chrono
cible*. `create_goal` se limite à `name/target/unit/lower_is_better` et son instruction dit
explicitement « objectif **libre** », « sans cible chiffrée » pour `create_program`.

Et même en forçant `create_goal`, la chaîne reste rompue :
`AssistantIntent.FreeGoal` → `AssistantIntake.materialize` → `Goal(metric = "custom_progress")`,
**métrique codée en dur**. Or `AdaptiveRoadmapEngine` chiffre une allure via
`RunningGoals.protocol(pack, goal)`, qui exige `metric == "run_custom_<mètres>_seconds"` (ou
une métrique du catalogue) et `unit == "s"`. Un objectif créé par conversation ne peut donc
**jamais** résoudre sa distance, et l'allure chiffrée livrée en 0.33 — réelle — est
inatteignable depuis l'Assistant.

Les points 5 et 6 ne sont donc pas deux bugs : c'est **un seul chaînon manquant** entre la
conversation et le moteur de feuille de route. Aucun correctif d'interface ne peut le combler.

**Correction architecturale** : ajouter un intent canonique `RunningGoal(distanceM,
targetSeconds, deadline)` ; l'exposer comme outil `create_running_goal` au modèle ; le
matérialiser vers la métrique que le moteur sait résoudre (métrique du catalogue quand la
distance correspond à une épreuve connue, `run_custom_<m>_seconds` sinon) ; ajouter la règle
déterministe correspondante pour que le chemin hors-ligne fonctionne aussi ; afficher distance,
chrono et **allure calculée** dans la revue *avant* confirmation ; enchaîner sur la feuille de
route après confirmation. Conforme à la règle normative d'extensibilité : la règle vise toute
cible chronométrée, pas « 23 km » ni « semi-marathon ».

## 4. Défaut structurel D — le fil affiche un reçu technique à la place d'une réponse

**Symptômes (point 4)** : bulles « 0 modification(s) proposée(s), sans enregistrement
automatique », « non confirmé », « Copier » ; salutation affichée deux fois.

**Cause racine** : `interpretAssistant` construit deux textes distincts et n'expose que le
mauvais. `receipt` est un **compte rendu technique** (« N modification(s) proposée(s)… ») ;
il est stocké dans `AssistantTurn.answer` et `AssistantBubble` affiche `item.text`, c'est-à-dire
ce reçu. La vraie réponse en langage naturel du modèle existe pourtant : `AssistantLanguagePlan.answer`,
transportée jusque dans `AssistantInterpretation.explanation` — et **jamais rendue, jamais
persistée**.

La duplication de la salutation a la même origine : pour un « bonjour », `greetingResponse(text)`
est écrit *à la fois* dans `receipt` (donc dans la bulle) *et* dans `interpretation.questions`,
que `AssistantBubble` rend ensuite via `questions.forEach { Empty(it) }`. Le même texte est donc
affiché deux fois, exactement comme constaté.

**Correction architecturale** : séparer les deux champs jusqu'au stockage.
`AssistantTurn.answer` porte la **réponse en langage naturel** (persistée, donc présente aussi
à la relecture d'une conversation) ; un champ `receipt` distinct porte le compte rendu
technique, rendu en second plan, compact et repliable. La salutation n'est émise qu'une fois.

## 5. Défaut structurel E — les insets système ne sont pas gérés sous edge-to-edge imposé

**Symptôme (point 2)** : clavier ouvert, le champ et le dernier échange passent dessous.

**Cause racine** : `targetSdk = 37`. Depuis l'API 35, Android **impose** l'edge-to-edge :
la fenêtre ne se redimensionne plus, et `android:windowSoftInputMode="adjustResize"` — présent
au manifeste — n'a plus l'effet attendu. Sous ce régime l'application doit consommer
elle-même `WindowInsets.ime`. Or `imePadding()` n'apparaît **nulle part** dans `app-ui` :
`ChatInputBar` n'applique que `navigationBarsPadding()`, et le `LazyColumn` du fil n'a aucun
`contentPadding` lié au clavier. Le maintien en bas (`stickToBottom`) ne se redéclenche pas non
plus à l'ouverture du clavier, puisqu'il n'observe que le nombre d'éléments.

Ce n'est pas un défaut de l'écran Assistant : c'est un défaut d'application, qui touche tout
écran comportant une saisie.

**Correction architecturale** : `enableEdgeToEdge()` explicite, consommation cohérente des
insets au niveau du `Scaffold`, `imePadding()` sur les barres de saisie, `contentPadding` du
fil tenant compte de l'IME, et re-défilement sur changement de visibilité du clavier — sans
casser la reprise du défilement manuel déjà en place.

## 6. Défaut structurel F — des primitives de mise en page qui ignorent la largeur réelle

**Symptômes (points 3, 7, 8, 10)** : « Outils » écrit verticalement lettre par lettre, barre
supérieure débordante, six onglets qui ne tiennent pas, « Aujourd'hui » tronqué, modale « J'ai
compris » occupant tout l'écran pour une ligne, bouton « Tout enregistrer » grisé sans raison.

**Causes racines**, toutes dans des primitives partagées :

- `AssistantTopBar` est un `Row` à `SpaceBetween` contenant sept contrôles textuels
  (`← Retour`, `Assistant`, `Nouveau`, `Fils`, `Outils`) sans aucune stratégie de débordement.
  Un `Row` ne replie pas : il **comprime** ses enfants jusqu'à forcer le retour à la ligne du
  texte caractère par caractère. C'est exactement le « Outils » vertical observé.
- La barre supérieure de `MainActivity` ajoute `Synchro`, `Assistant` et `Rechercher` à côté du
  titre, en concurrence directe avec les précédents.
- `NavigationBar` à six éléments sur ~411 dp laisse ~68 dp par item : « Aujourd'hui » ne peut
  pas tenir. Le sixième élément ajouté en 0.33 a aggravé une barre déjà pleine.
- `FormDialog` impose `fillMaxWidth()` **et `fillMaxHeight(.93f)`** à *toutes* les modales.
  D'où une fenêtre à 93 % de l'écran pour afficher « Course prévue ». Le défaut est dans la
  primitive, pas dans la modale de l'Assistant.
- `AssistantReviewDialog` fait `enabled = proposal.issues.isEmpty()` sans jamais rattacher la
  raison au bouton ; les `issues` sont rendues plus haut dans une zone défilante de 93 % de
  hauteur, donc potentiellement hors écran. Et quand `intents` est vide, la ligne de boutons
  n'est pas affichée du tout.

**Correction architecturale** : traiter ces points comme **une seule refonte des primitives**
— barre d'application avec débordement explicite (menu ⋮), suppression des commandes
redondantes, navigation inférieure redimensionnée, `FormDialog` dont la hauteur épouse le
contenu sous un plafond, et règle transverse « aucun bouton désactivé sans raison affichée à
côté de lui ». Corriger chaque écran séparément reproduirait le défaut au prochain ajout.

## 7. Point 9 — apparence claire/sombre/système

Le sélecteur **existe** (`SettingsForm`, `Choose("Apparence", …)` avec Système/Clair/Sombre) et
persiste correctement (`kind="settings"`, `id="preferences"`, relu par `Snapshot.settings`).
`MainActivity` applique bien `theme == "dark" || (theme == "system" && isSystemInDarkTheme())`.

Ce qui est réellement défaillant :

1. **Découvrabilité** : le réglage est enfoui dans une modale « Préférences » atteignable
   seulement depuis Profil.
2. **Application incomplète** : le thème de plateforme est figé en clair —
   `AppTheme` hérite de `android:style/Theme.Material.Light.NoActionBar` avec
   `android:windowLightStatusBar=true` en dur, et il n'existe **aucun** `values-night/`. En mode
   sombre, le fond de fenêtre et les icônes de barre d'état restent donc ceux du mode clair : le
   choix paraît ignoré ou à moitié appliqué.

**Correction** : thème de plateforme jour/nuit, style de barres système piloté par le mode
effectivement choisi, et remontée du réglage à un endroit atteignable.

## 8. Ordre d'exécution retenu

Les dix points se ramènent à six défauts structurels, avec une dépendance forte :
**B** (mémoire) conditionne l'usage réel de Gemma, **A** (diagnostic) est ce qui permettra de
le *prouver* en recette, et **C** (vocabulaire) conditionne à lui seul les points 5 et 6. Ces
trois-là vivent dans les modules Kotlin purs, donc vérifiables localement.

1. **A + B** — moteur réellement utilisé, diagnostic visible, politique mémoire recalibrée.
2. **C** — objectif de course chronométré de bout en bout : conversation → revue chiffrée →
   confirmation → objectif canonique → feuille de route.
3. **D** — réponse en langage naturel d'abord, actions ensuite, plus de duplication.
4. **E** — insets IME sur toute l'application.
5. **F** — primitives de navigation, de modale et d'état désactivé.
6. **Thème** jour/nuit complet et atteignable.

Tests de non-régression ajoutés à chaque étape, sur les cas exacts du retour Galaxy. Aucune
bêta intermédiaire : un seul lot de stabilisation, conformément à l'instruction reçue.
