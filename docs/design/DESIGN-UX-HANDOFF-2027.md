# HANDOFF DESIGN / UX GLOBAL — Programme Sport 2027 · v2.6 (2026-10-17)

Auteur et autorité : **Claude** — identité visuelle, design, ergonomie, accessibilité et UX des 16 familles. Ce kit ne
recrée rien : il **décrit et référence** le système déjà en code. Tout ce qui est écrit ici est vérifiable dans les
fichiers cités.

- **Dépôt de référence** : `paulhug/programme-sport`. **Branche de référence UI** : `claude/youthful-faraday-jfif52`.
  **Base des branches d'écran** : `cursor/android-convergence-2027` (le produit assemblé) + le banc `tools/v2` de la
  référence ; noms de fichiers et hôtes réservés : `docs/cursor/REGISTRE-UI-2027.md` (branche Cursor). Point
  d'entrée : [README](README.md). Les références `fichier:ligne` visent la référence ; sur la base Cursor, chercher
  par nom.
- **Version** : v2.6 (journal §18 ; révision d'audit des contributions Claude : v1.2 `936ed4d`, figée). Le commit qui contient ce fichier en est la version publiée ; son SHA est inscrit dans
  le [README](README.md). Décisions : [ARBITRAGES-UX-2027](ARBITRAGES-UX-2027.md).
- **Chaîne** (issue #7) : développeurs (Mistral Lab, Grok, Claude) → **Mistral Audit** → **Cursor** (assemblage Android
  exclusif) → recette finale. Claude relit l'esthétique et l'UX des livraisons et signale les écarts.
- **Fichiers sources** du système : `app-ui/src/main/kotlin/com/programmesport/adaptive/` (abrégé `adaptive/`) et
  `experience-2027/src/main/kotlin/com/programmesport/experience/` (abrégé `experience/`).
- **Doctrine** (à lire une fois) : [EXPERIENCE-2027](../EXPERIENCE-2027.md), [VISUAL-DIRECTION-2027](../VISUAL-DIRECTION-2027.md)
  (grille des gestes, grand texte, états d'attente), [DATAVIZ-TRUTH-2027](../contracts/DATAVIZ-TRUTH-2027.md).

---

## 1. Principes (non négociables)

1. **Simple en surface, profond en dessous** : en quelques secondes, quoi faire aujourd'hui, pourquoi, où j'en suis ;
   le détail expert reste à un geste, jamais supprimé.
2. **Les chiffres sont le sujet** : allure, durée, charge s'écrivent en `SportType.metric`, unité rétrogradée à côté.
3. **Vérité avant décoration** : absence ≠ zéro, estimation dite « estimation », lacune ≠ pente, aucune valeur
   inventée (charge, allure, durée, score). Un manque se **dit** (« Charge non prescrite… »).
4. **Prescriptions complètes** : allures en **min/km** chiffrées, charge en kg avec sa convention ou « Poids du corps »,
   séries, répétitions, repos, tempo, RIR — formatés par `Prescriptions` (`experience/training/TrainingPrescription.kt`),
   jamais réécrits à la main.
5. **Une seule couleur d'accent par écran**, dépensée sur l'action principale ; le reste est surface et typographie.
6. **L'écran ne décide rien** : il présente une scène calculée ailleurs (moteur, scène Experience). Aucune règle
   sportive dans un composable.
7. **Action volontaire** : rien ne démarre, n'enregistre ni n'efface sans geste explicite ; succès affiché seulement
   après effet réel (reçu).
8. **Un rythme** : grille de 4 dp (`Spacing`), une échelle typographique (`SportTypography`), une échelle de rayons
   (`SportShapes`).
9. **Le mouvement dit quelque chose** (profondeur, état, conséquence) ; mouvement réduit = rien ne bouge, même
   information.
10. **Accessible par construction** : 360 dp et police 200 %, TalkBack, thème sombre, cibles ≥ 48 dp.

## 2. Couleurs et usages sémantiques

Jetons : `sportColors(dark)` — `adaptive/SportColors.kt`. Toujours via `MaterialTheme.colorScheme.*`, jamais en dur.

| Rôle | Clair | Sombre | Usage |
| --- | --- | --- | --- |
| `primary` / `onPrimary` | `#6750B7` / blanc | `#C3B2FF` / `#271850` | **l'action principale** de l'écran, liens d'action, sélection active |
| `primaryContainer` | `#EAE2FF` | `#353050` | encart de contexte fort (dose de la séance, objet en cours) |
| `secondary` / `secondaryContainer` | `#276B5F` / `#D9F3EB` | `#84DCCA` / `#173E3A` | positif, réussi, élément choisi (puces `FilterChip` sélectionnées), définition ouverte |
| `tertiary` / `tertiaryContainer` | `#915139` / `#FFE5D7` | `#FFBB9E` / `#4A3230` | **prudence** : « À apprendre accompagné », « Quand s'arrêter », attention non bloquante |
| `error` / `errorContainer` | thème M3 | thème M3 | **blocage réel ou saisie invalide uniquement** — jamais pour une attente échouée (`Unavailable2027`) |
| `background` = `surface` | `#F7F7FC` | `#0A0D16` | fond de page |
| `surfaceContainerLow` … `Highest` | blanc → `#E2E1ED` | `#141824` → `#30364B` | paliers de surfaces ; `surfaceVariant.copy(alpha = .45–.5)` pour un bloc teinté |
| `onSurfaceVariant` | `#646577` | `#B7BED0` | texte secondaire, légendes, provenance |
| `outline` / `outlineVariant` | `#77788C` / `#DADAE7` | `#858DA4` / `#353D54` | bordures de puces, grilles de graphes |

Teintes de domaine (seules exceptions autorisées aux jetons, déjà en code) :

- Familles Santé `HealthHues` (`adaptive/HealthCharts2027.kt:46`) : Sommeil `#5558C4`/`#A2A5F6`, Cardio `#B8436A`/`#EE7C9F`,
  Activité `#3B7F55`/`#74C28F`, Corps `#2A7480`/`#63C4CF`, Récupération `#9A6A12`/`#E3B45C`, Nutrition `#6F6430`/`#C9BB7C`.
- Blocs de séance `blockColor` (`adaptive/Training2027.kt:93`), **une seule palette pour toute l'app** (Aujourd'hui,
  aperçu, partition, rail, séance) : Échauffement `#C26A1A`/`#F2A862`, Travail `#2F4FE8`/`#8EA0FF`, Gainage
  `#179E86`/`#45C9AD`, Mobilité `#9A6BE0`/`#B996F2`, Retour au calme `#6F8399`/`#9FB1C4` (clair/sombre). Remplissages,
  bordures et points seulement, jamais une couleur de texte ; ≥ 3:1 sur le fond clair. `primary` n'est **jamais** une
  couleur de bloc (il reste à l'action principale).
- Aube d'Aujourd'hui `Dawn` (`adaptive/TodayModules2027.kt:51`) : dégradé et encres du héros d'Aujourd'hui, nulle part
  ailleurs.
- Familles de sport `familyColor` (`adaptive/TodayModules2027.kt:64`) : force, course, marche, vélo, natation, autre ;
  toujours doublées d'une légende écrite. La régularité de Progrès (`rhythmColor`) passe par les jetons.
- Rôles anatomiques (principal / secondaire / stabilisateur) : `anatomy-v2/…/AnatomyRenderer2027.kt:96`.

Règles : la couleur n'est **jamais seule** (forme, texte, hachure, icône disent aussi l'état) ; contraste vérifié dans les
deux thèmes ; un nouveau domaine coloré passe par Claude.

## 3. Typographie et hiérarchie

`SportTypography` et `SportType` — `adaptive/DesignSystem.kt:95` à `:155`. Police système (pas de police embarquée).

| Style | Taille / interligne | Graisse | Usage |
| --- | --- | --- | --- |
| `headlineMedium` | 24 / 30 sp | Bold | **titre de page** (via `Page`, `FitText`) |
| `headlineSmall` | 20 / 26 | SemiBold | titre d'un grand objet dans la page |
| `titleLarge` | 19 / 25 | SemiBold | titre de bloc (« Avec charge », étape d'apprentissage) |
| `titleMedium` | 16 / 22 | SemiBold | titre de section, nom d'exercice, ligne importante |
| `bodyLarge` / `bodyMedium` | 16 / 24 · 14 / 21 | Normal | lecture courante (`bodyMedium` par défaut) |
| `bodySmall` | 13 / 19 | Normal | légende, provenance, note |
| `labelLarge` | 14 / 18 | SemiBold | libellé de champ ou de fait, puce, bouton |
| `SportType.metric` + `metricUnit` | 34 / 38 + 14 / 18 | Bold + Medium | **le chiffre** et son unité (`Metric`, `DesignSystem.kt:185`) |
| `SportType.overline` | 11 / 14, interlettrage 1 sp | SemiBold | surtitre structurel en CAPITALES (`Overline`, `DesignSystem.kt:171`) |
| **Tailles d'instrument** (exceptions) | `metric` agrandi à 28 / 40 / 44 sp ; axes de graphes 10 sp monospace ; ± des pas 24 sp ; étiquettes 3D 13 sp | — | seulement pour **le** chiffre dominant d'un écran (durée du héros, anneau de temps, prescription en séance, écart Santé), les axes dessinés (marges mesurées) et les glyphes de pas ; jamais pour un titre ou un paragraphe |

Hiérarchie type d'un écran : `Overline` (contexte) → titre (`FitText`) → résumé `bodyMedium` `onSurfaceVariant` → sections
(`titleMedium` + `heading()`). Un titre ne coupe **jamais** un mot : `FitText` (`LargeText2027.kt:80`).

Typographie française (v1.5, RV-15) : dans les guillemets « », une espace insécable (`\u00A0`) à l'intérieur quand le
texte cité est dynamique (requête, nom saisi) — jamais un « » » seul en début de ligne. Une ligne de liste (`ListRow`) ne
tronque jamais son titre ni son sous-titre (v1.5, CL-12) : elle grandit ; son icône et son chevron restent à hauteur
du titre et de la première ligne du sous-titre (v1.6, CL-13).

## 4. Espacements, dimensions, rayons, élévations

`Spacing` — `adaptive/DesignSystem.kt:66` ; `SportShapes` — même fichier.

| Jeton | Valeur | Usage |
| --- | --- | --- |
| `Spacing.unit` | 4 dp | tout est multiple de 4 |
| `pageMargin` | 16 dp | marge latérale de page |
| `pageGap` | 24 dp | entre groupes d'une page |
| `headingGap` | 8 dp | entre un titre de section et son contenu |
| `rowGap` | 2 dp | entre lignes d'une même liste |
| `panelPadding` / `panelGap` / `panelCorner` | 20 / 12 / 26 dp | `Panel` |
| Écarts courants 2027 | 6 · 8 · 12 · 18 · 28 dp | titre→résumé 6 ; puces 8 ; blocs d'une fiche 28 |
| Formes | 6 · 10 · 14 · 26 · 32 dp | `extraSmall` … `extraLarge` ; encarts 2027 : `RoundedCornerShape(16–22.dp)` |
| Cible tactile | **≥ 48 dp** | `heightIn(min = 48.dp)` sur toute puce ou bouton texte |
| Élévation | à plat par défaut | réservée aux objets qui **flottent au-dessus du contenu** : barre d'action fixe (`tonalElevation = 3.dp, shadowElevation = 6.dp`, `TrainingPages2027.kt`, `Training2027.kt`), barre de reprise (`LiveSessionBar2027`, ombre 6), panneau posé sur la carte (`OutdoorOuting2027`, tonal 3), carte héros d'Aujourd'hui (ombre 6). Jamais sur une ligne de liste, une section ou une carte de contenu : la profondeur se dit par la teinte de surface |

## 5. Composants réutilisables (à utiliser, pas à recréer)

| Composant | Fichier:ligne | Rôle | Règle |
| --- | --- | --- | --- |
| `Page(title, subtitle, scrollState) { }` | `MainActivity.kt:231` | page défilante, titre `FitText` + `heading()`, fondu d'entrée 240 ms | une page = un `Page` |
| `Panel` | `MainActivity.kt:185` | groupe plat | ne pas empiler panneaux et ombres |
| `SignatureSurface(tone)` / `SignatureTone` | `SignatureV2.kt:98` / `:73` | surface expressive (AURORA, WARM, CALM) | réservée aux résumés expressifs, pas à l'analyse |
| `SectionHeader(title, trailing)` | `DesignSystem.kt:220` | titre de section + action | passe en pile à grand texte (`LabelAndTrailing`) |
| `Overline` · `Metric` · `ListRow` · `EmptyState` · `GroupDivider` | `DesignSystem.kt:171` · `:185` · `:234` · `:281` · `:301` | surtitre, chiffre, ligne de liste, vide, séparation | — |
| `Field` · `Choose` · `FormDialog` | `Forms.kt:29` · `:79` · `:117` | champ, choix, dialogue de formulaire | clavier adapté (contrôle `tools/check_field_keyboards.py`) |
| `WideButton` · `Empty` | `MainActivity.kt:258` · `:268` | bouton pleine largeur, note vide | — |
| `SignatureNavigation` | `SignatureV2.kt:132` | barre de navigation principale | 5 destinations, ne pas en ajouter sans Claude |
| `SportIcons` | `SportIcons.kt:36` | icônes de l'app | une icône a toujours un texte ou une description |
| `LabelAndTrailing` · `ActionPair` · `FitText` · `largeText()` | `LargeText2027.kt:39` · `:72` · `:80` · `:29` | **grand texte** : côte à côte ou empilé, paire d'actions, titre sans coupure | jamais de `SubcomposeLayout` dans `LabelAndTrailing` |
| `Reading2027` · `Unavailable2027` · `depthTransition` | `States2027.kt:41` · `:53` · `:65` | lecture en cours, échec + « Réessayer », passage de lieu | voir §7 et §10 |
| `FirstUseHint2027` · `rememberFirstUseHint` · `FirstUseMemory` | `FirstUse2027.kt` | indication de première fois (R21) ; mémoire des indications fermées = capacité de l'hôte | une règle par écran dans `FirstUse.rules`, jamais un second mécanisme |
| `HealthSyncGlance2027` · `SyncGlance` | `HealthSync2027.kt`, scène `experience/health/HealthSync.kt` | état de la synchronisation d'un coup d'œil : une ligne si tout va bien, sinon titre + quatre faits fixes | jamais « à jour » au-delà de 36 h ; la dernière tentative dit son résultat ([contrat](../cursor/HANDOFF-CLAUDE-SANTE-SYNC.md)) |
| `SessionSwitch2027` · scène `SessionSwitch` | `SessionSwitch2027.kt`, `experience/training/SessionSwitch.kt` | « Changer ma séance » : une question par écran (sport, type, durée), fil des réponses, proposition prête | trois touchers au plus ; étape à un seul choix passée et dite ; « Garder … » à chaque étape ; jamais l'Assistant ([contrat](../cursor/HANDOFF-CLAUDE-CHANGER-SEANCE.md)) |
| `GlossaryTerms2027` · `SessionGuide2027` · `ExercisePedagogy2027` | `Pedagogy2027.kt:166` · `:198` · `:63` | mots du lexique sur place, explication de séance, fiche complète | famille 12 |
| `SessionScore2027` · `BlockFrieze` | `SessionScore2027.kt:41` · `TrainingPages2027.kt:143` | partition / frise d'une séance | couleurs `blockColor` |
| `LiveSessionBar` | `LiveSessionBar2027.kt:40` | barre de reprise de séance (hors écran de séance) | jamais plein écran confisqué |
| `HealthSeriesChart` · `HealthDaysChart` (+ hypnogramme, régularité, tension, semaines) | `HealthCharts2027.kt:121` · `:194` | **graphes-instruments** : toucher/glisser = observation réelle, actions TalkBack | marges mesurées (`chartPx`), dates sans chevauchement (`drawXLabel`) |
| `OutdoorMap2027` · `OutdoorTopBar2027` · `OutdoorGpsChip2027` · `OutdoorCompass2027` · `OutdoorZoom2027` · `OutdoorLocateFab2027` · `OutdoorPanelSurface2027` · `OutdoorSearchOverlay2027` | `OutdoorMap2027.kt` | **Outdoor « la carte d'abord »** (L-CL-22) : carte nue plein écran, commandes placées par une disposition mesurée, panneau seulement à la demande | aucune commande sur une autre, de 320 × 640 au paysage et de 100 % à 200 % de texte ; une commande qui ne tient pas est retirée (zoom offert à TalkBack) ; aucune phrase ne décrit l'interface ([contrat](../cursor/HANDOFF-CLAUDE-OUTDOOR-V2.md)) |
| `OutdoorShell2027` · `MapFab` · `OutdoorSearchField2027` · `RouteModePicker2027` · `RouteSummary2027` · `OutdoorRouteActions2027` · `MapLayersSheet2027` | `OutdoorShell2027.kt` | **coque Outdoor** (L-CL-14, remplacée par `OutdoorMap2027` ; `RouteModePicker2027`, `RouteSummary2027`, `OutdoorRouteActions2027` restent les contenus du panneau) : carte plein écran, panneau à trois crans (aperçu, moitié, déplié), boutons ronds de carte, couches | la carte n'est jamais un bloc dans une page ; réglages rares dans les couches ou la recherche, jamais sur l'arrivée ([contrat](../cursor/HANDOFF-CLAUDE-OUTDOOR-SHELL.md)) |
| Profil Outdoor, courbes Progrès | `OutdoorRoute2027.kt`, `Progress2027.kt`, `ProgressRhythm2027.kt` | profil-instrument, lignes comparables, régularité | même grammaire |
| `ExerciseIllustration2027.kind` · `AuthoredFigure2027` · `AuthoredPose2027` · `IllustrationReview2027` | `ExerciseIllustration2027.kt`, `exercise-visual-2027/…/AuthoredPose2027.kt`, `IllustrationReview2027.kt`, `illustration-review-2027.json`, `poses2027/` | **illustrations admises par revue** (L-CL-22) : guide, posture rédigée en angles articulaires, planche gardée ou rien, selon le registre, pour la fiche et toutes les vignettes | une image n'est montrée que si une revue visuelle l'a admise étape par étape ; sinon étapes écrites et « Démonstration retirée » ; la conversion `SketchRig2027` n'est plus montrée ([processus](ILLUSTRATIONS-2027-VALIDATION.md), [contrat](../cursor/HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md)) |
| `ExerciseExplorer2027` · `Movement3DEntry2027` | `ExerciseExplorer2027.kt:99` · `Movement3D2027.kt:126` | explorateur 2D, 3D des guides | ne pas reconstruire le moteur anatomique |
| `GlobalSearch2027` | `GlobalSearch2027.kt:47` | recherche globale | — |
| Mouvement / haptique | `rememberSportMotion()` `SignatureV2.kt:59`, `rememberForegroundMotion()` `ForegroundAnimation.kt:8`, `LocalSportHaptics` `SignatureV2.kt:56` | interrupteurs uniques | tout composant animé les lit |

Onglets, menus, puces : Material 3 (`FilterChip` pour un choix exclusif ou un mot à ouvrir, `TextButton` pour une
action secondaire, `OutlinedButton` pour une action réversible, `Button` pour l'unique action principale). Pas de menu
« ⋮ » pour une action fréquente : elle est visible.

## 6. Navigation et interaction

- **Univers** (Aujourd'hui, Entraînement, Santé, Progrès, Outdoor, Assistant…) : chacun garde **sa pile de lieux**.
  Modèle : `AnimatedContent` + `depthTransition(motion, deeper)` + `rememberSaveableStateHolder` (Santé
  `Health2027.kt`, Progrès `Programs2027Host.kt` → `Progress2027Host`). Plus précis = entre par la droite ; retour =
  par la gauche ; **au retour, la position de défilement est retrouvée**.
- **Retour système** : `BackHandler` ferme d'abord le lieu le plus profond, jamais une donnée.
- **Une action principale par écran** ; en page d'action longue, elle vit dans une **barre fixe en bas**
  (`TrainingPreview2027`).
- **Gestes** : grille par élément de [VISUAL-DIRECTION-2027 §Grille](../VISUAL-DIRECTION-2027.md#grille-de-manipulation-par-élément)
  — toucher ouvre l'objet réel ; glisser parcourt sans inventer ; pincer seulement si l'échelle le justifie ; le
  défilement parent ne vole pas un geste de graphe ou de carte.
- **Toute manipulation a son alternative accessible** : `customActions` (« Mesure précédente / suivante »), boutons.
- **Haptique** : `HapticFeedbackType.TextHandleMove` en parcours de graphe, si `LocalSportHaptics.current` ; jamais
  pour décorer.
- **Séance en cours** : ne confisque jamais l'app ; réduite en `LiveSessionBar`, reprise d'un toucher.
- **Contenu pédagogique** : s'ouvre **sur place** (définition sous les mots, explication repliable), sans quitter une
  séance.

## 7. États

| État | Composant / règle | Exemple |
| --- | --- | --- |
| Chargement | `Reading2027(textFr, tag, announce)` : barre + phrase de ce qui se lit ; une figure garde sa place | « Lecture du journal et des tests… » |
| Échec d'un calcul | `Unavailable2027(UNAVAILABLE_FR, retry)` : ce qui reste vrai + « Réessayer » qui relance vraiment ; pas de couleur d'erreur | Programmes, Progrès |
| Vide | `EmptyState(icon, titre, phrase d'action)` ou phrase d'absence | « Aucune séance avec ce geste dans votre journal. » |
| Absence de donnée | dite en mots, jamais 0 ; « non prescrit » / « non reçu » / « inconnu » | « Allure non prescrite : renseignez… » |
| Trop dense | jamais une lecture partielle : la phrase (« Rien n'est montré à moitié ») et **un geste qui aboutit** (échelle plus large, une année, « Toutes mes données ») ; « Réessayer » seulement quand réessayer peut réussir | historique Santé, accueil, nuit, séance |
| Période incomplète | dite (« en cours », « depuis le 4 mars ») ; sur un graphe, plus pâle, moyenne en cercle creux ; comparée seulement en le disant | historique Santé |
| État d'une activité | `ActivityOutcome` (`experience.journal`) : les mots du journal (réalisée, partiellement réalisée, abandonnée, annulée, prévue, proposée, commencée) ; « N réalisées · M partielles », jamais fusionnés ; une partielle garde ses séries dites ; un abandon reste une ligne, jamais compté ; « corrigée » à côté de l'état ; une intention n'est jamais une réalisation | Entraînement, Aujourd'hui, Progrès, journal |
| Hors connexion | l'app est locale : on dit **ce qui manque** (fond de carte, modèle, synchronisation) et ce qui reste disponible ; jamais un écran bloqué | Outdoor (fond hors ligne), Santé (synchronisation) |
| Succès | **après effet réel** : reçu sobre (objet + où le retrouver), pas de célébration sans fait | fin de séance, enregistrement |
| Écriture réversible | `Receipt2027(textFr, undo, whereFr)` (`States2027.kt`, D6) : reçu + « Annuler » 10 s, une fois ; irréversible : `undo = null` après confirmation préalable | « Séance déplacée à jeudi » · Annuler |
| Première fois (R21, D6 §8) | `FirstUseHint2027(hint, close)` + `rememberFirstUseHint(screen, faits)` (`FirstUse2027.kt`), règle pure `experience.discovery.FirstUse` : **en complément** d'un état vide ou d'un écran que l'on ne comprend pas sans historique ; au plus une par écran, en ligne, « Compris », retenue ; jamais en séance ; elle tombe d'elle-même quand sa condition n'est plus vraie | « Pour commencer — Sans historique, la séance proposée est une prise de repères… » |
| Prudence | encart `tertiaryContainer` | « Quand s'arrêter », « À apprendre accompagné » |
| Blocage | `error` / `errorContainer`, cause + action | prescription manquante empêchant un démarrage |

## 8. Accessibilité (critères vérifiés au banc)

- **360 dp × police 200 %** : aucun mot coupé (`FitText`), aucune étiquette réduite à une colonne de lettres
  (`LabelAndTrailing`, `ActionPair`), toute action atteignable en défilant ; `largeText()` (≥ 130 %) peut simplifier une
  disposition. Règles : [VISUAL-DIRECTION §Grand texte](../VISUAL-DIRECTION-2027.md#grand-texte-et-petit-écran-banc-360-dp-police-200-).
- **TalkBack** : titres `semantics { heading() }` ; ligne fait+valeur `mergeDescendants` ; icône ou graphe avec
  `contentDescription` qui dit la donnée ; puce `stateDescription` (« ouverte / fermée ») ; attente `liveRegion = Polite`
  (pas d'annonce à chaque pas d'avancement) ; graphe avec `customActions`.
- **Cibles ≥ 48 dp** ; contraste des deux thèmes ; couleur jamais seule ; mouvement réduit respecté.
- **Langue** : français clair, phrases courtes, unités françaises (`5:30 /km`, `57,5 kg`, `1 h 05 min` via
  `HumanDuration`), espaces insécables entre nombre et unité (` `).

## 9. Modèles d'écrans (à copier)

| Modèle | Référence | Variantes |
| --- | --- | --- |
| **Page de lecture** | `Page` + sections ; ex. `Programs2027.kt`, `Progress2027.kt` | avec `SignatureSurface` en tête (Aujourd'hui) |
| **Univers à lieux** | `Health2027.kt` (accueil → famille → métrique → nuit) ; Progrès accueil → détail | retour = même position |
| **Page d'action plein écran** | `TrainingPreview2027` (`TrainingPages2027.kt:35`) : contenu défilant + barre fixe | bouton secondaire au-dessus du principal |
| **Séance vivante** | `Training2027.kt` + `LiveSessionBar2027.kt` | grand texte : en-tête et rail défilent, action fixe |
| **Graphe-instrument** | `HealthCharts2027.kt`, profil `OutdoorRoute2027.kt` | toucher/glisser + lecture exacte sous le graphe |
| **Fiche d'objet** | `ExercisePedagogy2027` (dose → faits → étape → fiche → mots) | avec explorateur/3D pour les 5 guides |
| **Recherche** | `GlobalSearch2027.kt` | résultats par nature, alias |
| **Formulaire / dialogue** | `FormDialog` (`Forms.kt:117`) | brouillon conservé, validation explicite |

## 10. Animations et transitions (seulement si elles disent quelque chose)

| Mouvement | Durée | Sens | Où |
| --- | --- | --- | --- |
| Entrée de page (fondu) | 240 ms | une nouvelle page | `Page` |
| Passage de lieu (`depthTransition`) | glissement 1/10 de largeur 240 ms + fondu 200 ms ; sortie 200 / 140 ms | profondeur | Santé, Progrès |
| Révélation de graphe | 520 ms, une fois | la donnée arrive | `HealthCharts2027` (`reveal`) |
| Expansion d'un objet | fondu 180 / 120 ms + ressort (amortissement .88) | même objet, plus de détail | `SignatureWeekMetrics` |
| Repliement d'explication | instantané | lecture sur place | `Pedagogy2027`, aperçu |

Toutes passent par `rememberSportMotion()` / `rememberForegroundMotion()` : **mouvement réduit ou hors premier plan =
`EnterTransition.None`, état final immédiat**. Pas de parallaxe, de flou ni de boucle autonome.

## 11. Écrans déjà conçus — spécifications de référence

| Univers / écran | Contrat (spécification) | Code | Banc de rendu | Parcours | Aperçus |
| --- | --- | --- | --- | --- | --- |
| Aujourd'hui | [TODAY-2027](../contracts/TODAY-2027.md) | `Today2027.kt`, `TodayModules2027.kt` ; scène `experience/today` | `desk/TodayRender.kt` | (Robolectric Work) | — |
| Entraînement (accueil, aperçu, séance, bilan) | [TRAINING-2027](../contracts/TRAINING-2027.md) | `Training2027.kt`, `TrainingHome2027.kt`, `TrainingPages2027.kt`, `SessionScore2027.kt`, `LiveSessionBar2027.kt` | `desk/TrainingRender.kt` | `Training2027JourneyTest`, `SessionScore2027JourneyTest` | — |
| Programmes / objectifs / tests | [PROGRAMS-2027](../contracts/PROGRAMS-2027.md) | `Programs2027.kt`, `Programs2027Host.kt` | — | — | — |
| Progrès | [PROGRESS-2027](../contracts/PROGRESS-2027.md) | `Progress2027.kt`, `ProgressRhythm2027.kt` | `desk/Render.kt` | `Progress2027JourneyTest`, `ProgressRhythm2027JourneyTest` | `previews/progress-rhythm-*.png` |
| Santé (accueil, familles, métriques, nuits, historique, synchronisation, brief) | [HEALTH-2027](../contracts/HEALTH-2027.md) | `Health2027.kt`, `HealthCharts2027.kt`, `HealthHistory2027.kt`, `HealthSync2027.kt`, `HealthBrief2027.kt` | `desk/Render.kt`, `HistoryRender.kt`, `SanteSyncRender.kt` | `Health2027JourneyTest` (samsungTest), `HealthHistory2027JourneyTest`, `HealthSync2027JourneyTest` | — |
| Outdoor (coque carte, parcours, profil, praticabilité, préparation, sortie) | [OUTDOOR-2027](../contracts/OUTDOOR-2027.md), [coque](../cursor/HANDOFF-CLAUDE-OUTDOOR-SHELL.md) | `OutdoorShell2027.kt`, `OutdoorRoute2027.kt`, `OutdoorReadings2027.kt` | `desk/OutdoorRender.kt` | `OutdoorShell2027JourneyTest`, `OutdoorRoute2027JourneyTest` | `evidence/claude-l-cl-14` |
| Assistant (états, conversation) | [ASSISTANT-2027](../contracts/ASSISTANT-2027.md) | `AssistantReadiness2027.kt` | `desk/AssistantRender.kt` | — | — |
| Recherche globale | [SEARCH-2027](../contracts/SEARCH-2027.md) | `GlobalSearch2027.kt` | `desk/SearchRender.kt` | `GlobalSearch2027JourneyTest` | — |
| Pédagogie (fiche, explorateur, 3D, lexique, explication de séance, parcours) | [PEDAGOGY-2027](../contracts/PEDAGOGY-2027.md), [EXERCISE-VISUALS-2027](../contracts/EXERCISE-VISUALS-2027.md) | `Pedagogy2027.kt`, `ExerciseSheet2027.kt`, `ExerciseExplorer2027.kt`, `Movement3D2027.kt` | `desk/PedagogyRender.kt`, `Movement3DRender.kt` | `Pedagogy2027JourneyTest`, `ExerciseSheet2027JourneyTest`, `Movement3D2027JourneyTest` | `previews/exercise-*`, `movement3d-*`, `rig3d-*` |
| Anatomie | [ANATOMY-VISUAL-2027](../contracts/ANATOMY-VISUAL-2027.md) | `anatomy-v2` (`AnatomyRenderer2027`), focus dans `Today2027.kt:602` (`MuscleFocusRow`), atlas partagé `Today2027.kt:344` | — | — | `previews/anatomy-2027-*` |
| Éditorial (citations, « Mes phrases ») | [EDITORIAL-2027](../contracts/EDITORIAL-2027.md) | `EditorialLibrary2027.kt` | — | — | — |
| Dataviz (vérité) | [DATAVIZ-TRUTH-2027](../contracts/DATAVIZ-TRUTH-2027.md) | tous les graphes | — | — | — |

## 12. Conventions de code et contrats UI

1. **Trois couches**, toujours :
   - **Scène pure** dans `experience-2027` (`com.programmesport.experience.<univers>`) : `data class …Scene` avec
     chaînes françaises déjà écrites (suffixe `Fr`), nombres et unités formatés, manques explicites ; **tests JVM**.
   - **Écran Compose** dans `app-ui/…/adaptive/<Nom>2027.kt` : `internal fun …2027(scene, callbacks…)`, aucun accès à
     `AppModel`, aucune règle métier, jetons uniquement.
   - **Hôte** (`…Host.kt` ou `MainActivity.kt`) : branche `AppModel` ↔ scène ↔ écran. **Les agents ne modifient pas
     les hôtes partagés** ; ils décrivent le raccord (quelques lignes) dans leur HANDOFF : **Cursor** l'applique.
2. **Nouveaux paramètres** d'un composable existant : toujours **avec valeur par défaut** (appels existants valides).
3. **`testTag`** en kebab-case préfixé par l'univers (`training-preview-understand`, `glossary-term-<id>`).
4. **Formatage** : `Prescriptions` (doses), `HumanDuration` (durées), `Prescriptions.paceFr` (min/km),
   `Prescriptions.loadFr` (charges) ; jamais de formatage maison d'une prescription.
5. **Pas de dépendance nouvelle**, pas de couleur en dur hors des tables §2, pas de `SubcomposeLayout` dans
   `LabelAndTrailing`.
6. **Preuves au banc** (sans Android) :
   - `ONLY=experience-2027 tools/v2/harness.sh test` (scènes, JVM) ;
   - `tools/v2/compose-check/compose-check.sh types` / `types-host` (ajouter le fichier aux listes `SANTE` / `TRAINING`) ;
   - `compose-check.sh journeys` (parcours `app-ui/src/test/…/*2027JourneyTest.kt`, ajoutés à `FILES` et `DEFAULT` ; un parcours écarté par le banc est nommé, jamais compté) ;
   - `RENDER_MAIN=demo2027.<X>RenderKt compose-check.sh render <dir> [dark]`, avec et sans
     `DESK_WIDTH_DP=360 DESK_FONT_SCALE=2` (banc `tools/v2/compose-check/desk/`).
   Le banc desktop **n'est pas Android** : le dire. Robolectric/ART/Galaxy : Cursor.
7. **Ne jamais lancer** `harness.sh` et `compose-check.sh` en même temps (sorties partagées `tools/v2/.out`).

---

## 13. Inventaire des interfaces des 16 familles

Légende : **C** conçu (contrat), **I** implémenté (code 2027), **R** restant. Données : contrats existants à consommer.
Critères : §15 (génériques) + critères propres ci-dessous.

| # | Famille | C / I | R (restant) | Composants | Données | Interactions / états propres | Critères propres |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 01 | Coach | C+I : Programmes 2027, aperçu « pourquoi cette dose », accueil Entraînement (stabilité du créneau), Assistant | **R1** écran « Trajectoire » (séances à venir, objectifs liés, attentes) ; **R2** formulaires objectif 2027 (exercice, course) ; **R3** simulation d'objectif | `Page`, `ListRow`, `SectionHeader`, `Field`/`Choose`/`FormDialog`, `Reading2027` | `TrajectoryExplainer` / `TrajectoryScene` (`experience/engines/TrajectoryExplainer.kt`), `SportDecisions`, `RunningGoalForm`/`ExerciseGoalForm` (legacy) | créneau « piste, pas un rendez-vous » ; objectif en attente d'un repère = **pas une erreur** | jamais d'heure inventée ; la priorité de programmation ≠ effort |
| 02 | Course | I : allures min/km en séance et aperçu ; tests guidés (legacy `BenchmarkScreens`) | **R4** tests course 2027 (Luc Léger, Cooper, distances) : protocole → chrono → résultat ; **R5** zones FC en séance | séance vivante, `Metric`, graphes-instruments | `TestProtocol`, `RunningPrograms`, moteur Mistral | chrono plein écran, pause/reprise | allure toujours chiffrée ; absence dite |
| 03 | Musculation | I : séance vivante (charge, RIR, tempo, repos), fiches 201 exercices | **R6** records / meilleures séries ; **R7** matériel et charges disponibles (refonte 2027) | `Metric`, `ListRow`, `LabelAndTrailing`, `Field` | `SetResult`, `Equipment`, `Prescriptions` | correction d'une série depuis le bilan | charge en kg + convention ou « poids du corps » |
| 04 | HYROX | — | **R8** séance course ↔ stations, transitions chronométrées, simulation | partition `SessionScore2027` | moteur Mistral | enchaînement sans perdre le chrono | D1 tranché : [ARBITRAGES §D1](ARBITRAGES-UX-2027.md) — transition inconnue jamais dessinée en durée |
| 05 | Multisport | — | **R9** séances enchaînées multi-sports, métriques par sport, transitions | `SessionScore2027`, `Metric` | `MultisportContract` (lab Mistral) | — | D1 tranché : [ARBITRAGES §D1](ARBITRAGES-UX-2027.md) — transition inconnue jamais dessinée en durée |
| 06 | Outdoor | C+I : parcours, profil-instrument, praticabilité, préparation, sortie | **R10** recherche de lieux mondiale et désambiguïsation ; **R11** itinéraires longs / boucles multiples ; **R12** zones hors ligne ; **R13** guidage et alertes | profil `OutdoorRoute2027`, `ListRow`, `Reading2027` | contrats GEO (Grok), `OUTDOOR-2027` | carte : le parent ne vole pas le pincement ; étapes réordonnables avec alternative boutons | R13 : D3 tranché ([§D3](ARBITRAGES-UX-2027.md)) |
| 07 | Récupération | I : Santé (VFC, sommeil, FC repos), reprise expliquée dans l'aperçu | **R14** carte des douleurs 2027 | `AnatomyRenderer2027` (anatomy-v2), `FilterChip` | `BodyLocation`, restrictions du moteur | jamais de diagnostic ; mesure ≠ estimation | D2 tranché : [§D2](ARBITRAGES-UX-2027.md) — urgence d'abord, intensité jamais présélectionnée |
| 08 | Santé connectée | C+I : univers Santé complet | **R15** sources / consentements / montres (écrans de réglage 2027) ; **R16** rapprochement prévu / réalisé dans le bilan | `Page`, `ListRow`, états §7 | `HEALTH-2027`, `MultisourceActivities` (lab) | consentement explicite et révocable | provenance et fuseau toujours dits |
| 09 | Séance en direct | C+I : séance vivante, barre de reprise, partition | **R17** mode une main ; **R18** vocal (si faisable) | `Training2027` | `TrainingSession` | pause/reprise immédiates | D4 tranché : [§D4](ARBITRAGES-UX-2027.md), Claude implémente ; vocal : faisabilité Cursor |
| 10 | Calendrier | — (régularité Progrès, semaine d'Aujourd'hui) | **R19** vues jour / semaine / mois, replanification | `ProgressRhythm2027` (grille) | moteur Mistral (disponibilités) | aucune dette de séance, aucune semaine imposée | D5 tranché : [§D5](ARBITRAGES-UX-2027.md) — aucune séance « manquée » |
| 11 | Experience | C+I : Aujourd'hui, navigation, anatomie, grand texte, recherche | **R20** annuler / rétablir global ; **R21** mode découverte | — | — | — | **Claude** |
| 12 | Pédagogie | C+I : livrée (PR #8) | **R22** carte anatomique 2D dans la fiche — livrée par Claude (post-audit) | `AnatomyRenderer2027`, focus `Today2027.kt:602` | `ExerciseAnatomyCatalogV2` | — | reprise par Claude |
| 13 | Analyse | C+I : Progrès, graphes Santé | **R23** journal / historique des activités 2027 ; **R24** exports (interface) ; **R25** badges prévu / observé / inféré / confirmé | `ListRow`, `Metric`, graphes, `FilterChip` | `Activity`, provenance | inspection = observation réelle | lacune ≠ pente, zéro compté ≠ absence |
| 14 | Culture | C+I : bibliothèque éditoriale, citation d'Aujourd'hui | **R26** intégration du corpus Grok (attribution, témoins, traductions étiquetées) | `EditorialLibrary2027`, `ListRow` | `EDITORIAL-2027` | — | traduction de travail **toujours étiquetée** ; source vérifiée ≠ trouvée |
| 15 | Sécurité | legacy (`DataManagementScreen`, sauvegarde, verrou) | **R27** sauvegarde / restauration / effacement 2027 ; **R28** consentements centralisés | `Page`, `FormDialog`, états §7 | `DataGuard` (lab), garanties PROJECT-LAWS | confirmation explicite, reçu après effet | aucune perte silencieuse ; effacement dit ce qu'il efface |
| 16 | Intégration | — | diagnostics seulement | — | — | — | **Cursor** |

## 14. Délégation

### 14.1 Confiable immédiatement (spécification suffisante ici)

| Tâche | Agent proposé | Spécification de départ |
| --- | --- | --- |
| R1 Trajectoire | Mistral Lab | `TrajectoryScene` → modèle « Page de lecture » ; une ligne par `SessionCard` (`header.priorityFr` / `intensityFr` / `stabilityFr` + `decision`) ; attentes = `PendingGoal` (`titleFr`, `stepsFr`, une action `actionFr` au plus, que l'hôte ouvre) ; `recoveryFr`, `engineNotesFr` attribuées au moteur, `staleFr` si périmé |
| R2 Formulaires objectif | Mistral Lab | `FormDialog` + `Field`/`Choose` ; brouillon conservé ; reçu après enregistrement |
| R4 Tests course 2027 | Mistral Lab | modèle « Séance vivante » réduit : protocole (fiche) → chrono plein écran → résultat (`Metric`) ; conditions du test dites |
| R5 Zones FC en séance | Mistral Lab | teinte Cardio `HealthHues` ; zone = plage chiffrée + mot ; jamais seule couleur |
| R6 Records, R23 Journal, R25 badges | Mistral Lab | modèle Progrès (`Progress2027`) ; badges = `FilterChip` non interactifs avec texte |
| R7 Matériel, R15 Sources, R27 Sauvegarde, R28 Consentements | Mistral Lab | « Page de lecture » + `ListRow` + `FormDialog` + états §7 |
| R10 Lieux, R11 Itinéraires, R12 Hors ligne | Grok | OUTDOOR-2027 + grille des gestes ; listes `ListRow` ; attente `Reading2027` ; échec `Unavailable2027` |
| R26 Corpus éditorial | Grok | `EditorialLibrary2027` ; attribution et étiquette de traduction visibles sur chaque entrée |
| R22 Carte 2D dans la fiche | **Claude** (repris post-audit : aucune branche ne l'avait pris, composant Claude) | livré : `ExerciseAnatomyFigure` dans la fiche, focus anatomique d'Aujourd'hui réutilisé, légende en mots + liste existante |
| R8 / R9 Séances enchaînées (depuis v1.2) | Mistral Lab | adaptateurs `HyroxPrograms` / `MultisportSession` → `Plan` + `ChainedPlan` ; bilan `ChainedSummary2027` ; partition et séance : Claude ([D1](ARBITRAGES-UX-2027.md)) |
| R14 Saisie de douleur (depuis v1.2) | Mistral Lab | `PainEntryScene` + `PainEntry2027` sur `BodyMap` ([D2](ARBITRAGES-UX-2027.md)) |
| R19 Calendrier (depuis v1.2) | Mistral Lab | `CalendarScenes` + `TrainingCalendar2027` ([D5](ARBITRAGES-UX-2027.md)) |
| R4 chrono (précision v1.2) | Mistral Lab | fichier `RunningTest2027.kt`, anneau `TimeRing` (`Training2027.kt:572`, désormais `internal`) — `Training2027.kt` non modifié ([A3](ARBITRAGES-UX-2027.md)) |
| R13 Guidage Outdoor (depuis D3) | Grok | adaptateur pur `LiveGuidance.Update` → `GuidanceLine` ; emplacement d'écran : Claude ([D3](ARBITRAGES-UX-2027.md)) |
| R20 Annuler (depuis D6) | Mistral Lab, Grok | chaque écriture réversible de leurs écrans affiche `Receipt2027(texte, annuler)` ([D6](ARBITRAGES-UX-2027.md)) |
| R21 Découverte (depuis D6) | Mistral Lab, Grok | état vide de chaque écran livré : une phrase + une première action réelle ([GRILLE-REVUE-2027 §4](GRILLE-REVUE-2027.md)) |
| R3 Simulation (depuis D7) | Mistral Lab | `GoalSimulationScene` + `GoalSimulation2027` sur `ScenarioSimulation` ([D7](ARBITRAGES-UX-2027.md)) |

### 14.2 Décisions esthétiques Claude

| ID | Sujet | État | Où |
| --- | --- | --- | --- |
| D1 | Séances enchaînées HYROX / multisport (R8, R9) | **tranché (v1.2)** — partition par phases, transitions hors échelle si inconnues ; Claude étend la partition et la séance, Mistral Lab écrit les adaptateurs et le bilan `ChainedSummary2027` | [ARBITRAGES-UX-2027 §D1](ARBITRAGES-UX-2027.md) |
| D2 | Saisie de douleur (R14) | **tranché (v1.2)** — urgence d'abord, `BodyMap` par zone, intensité 0–10 sans présélection ; Mistral Lab écrit `PainEntry2027` | [§D2](ARBITRAGES-UX-2027.md) |
| D3 | Guidage et alertes Outdoor (R13) | **tranché (post-audit)** — suivre un tracé, manœuvres géométriques, hors tracé en prudence, politique d'alerte (vibration oui, son non par défaut, voix en option, trois rappels au plus) ; Grok : adaptateur `GuidanceLine` ; Claude : emplacement dans la sortie ; Cursor : service, notification, alertes | [§D3](ARBITRAGES-UX-2027.md) |
| D4 | Séance à une main (R17) | **tranché (v1.2)** — pas de mode : zone du pouce pour tous ; **Claude implémente** (`Training2027.kt` est un composant Claude) | [§D4](ARBITRAGES-UX-2027.md) |
| D5 | Calendrier jour / semaine / mois (R19) | **tranché (v1.2)** — semaine principale, mois en points, aucune dette ; Mistral Lab écrit `TrainingCalendar2027` | [§D5](ARBITRAGES-UX-2027.md) |
| D6 | Annuler / rétablir, mode découverte (R20, R21) | **tranché (post-audit)** — pas de pile globale : « Annuler » sur le reçu de chaque écriture réversible (`Receipt2027`), confirmation avant toute irréversible ; découverte par les états vides, aucune donnée inventée | [§D6](ARBITRAGES-UX-2027.md) |
| D7 | Simulation d'objectif (R3) | **tranché (post-audit)** — « Aujourd'hui » contre « Si… », hypothèse toujours étiquetée, rien n'est écrit ; Mistral Lab : `GoalSimulation2027` sur `ScenarioSimulation` | [§D7](ARBITRAGES-UX-2027.md) |

## 15. Critères d'acceptation UX (relecture Claude)

Une livraison d'écran est **acceptable** si :

1. Scène pure + tests JVM ; l'écran ne contient aucune règle sportive.
2. Jetons uniquement (§2 à §4) ; composants du §5 réutilisés au lieu d'équivalents recréés.
3. Vérité : aucune valeur inventée ; absence dite ; allure min/km ; charge explicite ou « poids du corps ».
4. 360 dp × 200 % : aucun mot coupé, toute action atteignable — **capture du banc fournie**.
5. Thème sombre : capture fournie, contraste lisible.
6. TalkBack : titres, descriptions, lignes fusionnées, actions alternatives aux gestes.
7. Cibles ≥ 48 dp ; mouvement réduit respecté.
8. États §7 tous traités (chargement, vide, échec, absence, hors connexion si pertinent, succès après effet).
9. Navigation : retour au même endroit ; une action principale.
10. Livraison : branche, SHA, PR brouillon, tests exécutés vs non exécutés, raccord d'hôte décrit pour Cursor.

Gravité des écarts signalés : **Bloquant** (vérité, donnée, accessibilité, action inaccessible) · **Majeur** (grammaire
incohérente, composant recréé, état manquant) · **Mineur** (détail esthétique) — **un écart mineur ne bloque jamais
une famille** : il est noté et corrigé au passage suivant.

## 16. Références Git exactes

| Jalon | Commit (branche `claude/youthful-faraday-jfif52`, héritée de `claude/v2-specialized-systems`) |
| --- | --- |
| Aujourd'hui 2027 | `125f1e0`, bas de page `e9d3f7e` |
| Entraînement 2027 | moteur `a560f9f`, accueil `4ff8ec2`, séance réductible `ab2b029`, partition `ad1175d` |
| Santé 2027 | moteur `de6cbfb`, écrans `cc9b399`, profondeur `8d07cdc`, historique `b85782c`, synchronisation `2443be6` |
| Progrès 2027 | `0330601`, régularité `01445b8`, profondeur et position `023b590` |
| Outdoor 2027 | `063766d` |
| Assistant 2027 | `15d9cd4` |
| Recherche globale | `50e9d71` |
| Grand texte (tous univers) | `3154a33`, graphes Santé `ff7987e`, profil Outdoor `f6d5d7b` |
| États d'attente partagés | `9b66820` |
| Pédagogie / 3D | explorateur `a635464`, guides `98708d2`, 3D `62e1cd6`, fautes `b804c87`, muscles `b9b6189` |
| Famille 12 | `29ae8ab`, `ad5d423`, `c4415e1`, `c469764` (PR #8, brouillon) |
| Famille 12 assemblée | Cursor `cd806d6` (`cursor/android-convergence-2027`), validée esthétiquement (revue passage 1) |
| Kit design / UX | v1 `0e6b449` ; v1.1 `637c6d5` ; v1.2 `936ed4d` (révision d'audit), même chemin `docs/design/` |

Autres branches (lecture seule pour Claude) : Work `chatgpt/samsung-health-android-043`, Cursor
`cursor/android-convergence-2027` (PR #6), lab Mistral `paulhug/programme-sport-lab` `mistral/sport-hardening-2027`,
Grok `grok/outdoor-2027` (lab) et `grokbot/android-integration-pilot-2027`.

---

## 17. Messages prêts à transmettre

### 17.1 À Mistral Lab

> Mistral Lab — tu peux implémenter des écrans 2027 à partir du kit `docs/design/DESIGN-UX-HANDOFF-2027.md` (dépôt
> `paulhug/programme-sport`, branche `claude/youthful-faraday-jfif52`, point d'entrée `docs/design/README.md`). Crée
> **`mistral/ui-2027-<famille>`** dans ce dépôt **depuis `cursor/android-convergence-2027`**, puis récupère le banc de
> la référence : `git checkout origin/claude/youthful-faraday-jfif52 -- tools/v2 docs/design`. Tâches confiables tout
> de suite (§14.1) : R1 Trajectoire, R2 formulaires objectif, R4 tests course, R5 zones FC, R6 records, R7 matériel,
> R15 sources, R23 journal, R25 badges, R27 sauvegarde, R28 consentements — un fichier neuf par tâche, au nom fixé par
> `docs/cursor/REGISTRE-UI-2027.md`. Méthode (§12) : scène pure + tests JVM dans `experience-2027`, écran
> `adaptive/<Nom>2027.kt` qui n'utilise que les jetons et composants du §2 à §5, aucun hôte modifié (raccord décrit
> pour Cursor), preuves au banc (JVM, `types`, parcours, rendus 360 dp × 200 % et sombre). Critères : §15. Livraison :
> PR brouillon + rapport sur l'issue #7 → Mistral Audit → Cursor. D1, D2, D4 et D5 sont tranchés
> (`docs/design/ARBITRAGES-UX-2027.md`) : R8 / R9 (adaptateurs + `ChainedSummary2027`), R14 (`PainEntry2027`) et R19
> (`TrainingCalendar2027`) sont ouverts ; R17 revient à Claude ; R3 attend D7. Tes moteurs restent la source des données ; l'écran ne décide rien.
> Pédagogie : frontière proposée dans `docs/contracts/PEDAGOGY-2027.md` §12 (MA-06) — règle « poids du corps » unique
> fondée sur `Equipment.kind`, tests du lexique par identifiants et non par compte (`109`, `202`).

### 17.2 À Grok

> Grok — Outdoor et Culture : implémente à partir du kit `docs/design/DESIGN-UX-HANDOFF-2027.md` (dépôt
> `paulhug/programme-sport`, point d'entrée `docs/design/README.md`), sur une branche **`grok/ui-2027-<famille>`**
> créée **depuis `cursor/android-convergence-2027`**, avec le banc de la référence (`git checkout
> origin/claude/youthful-faraday-jfif52 -- tools/v2 docs/design`). Tâches confiables (§14.1) : R10 recherche de lieux
> et désambiguïsation, R11 itinéraires longs et boucles multiples, R12 zones hors ligne, R26 intégration du corpus
> éditorial (attribution, témoins, traductions étiquetées) — fichiers neufs nommés par `docs/cursor/REGISTRE-UI-2027.md`.
> Spécifications : `docs/contracts/OUTDOOR-2027.md`, grille des gestes de `docs/VISUAL-DIRECTION-2027.md` (le
> défilement parent ne vole jamais le pincement de la carte, réordonner a une alternative boutons),
> `docs/contracts/EDITORIAL-2027.md`. Réutilise le profil-instrument et les états `Reading2027` / `Unavailable2027`.
> R13 guidage et alertes attend une décision de Claude (D3). Méthode §12, critères §15, livraison PR brouillon +
> rapport issue #7 → Mistral Audit → Cursor. Aucune modification de `OutdoorMapHost`, `NativeMap*`, `DailySelector`.

### 17.3 À Cursor

> Cursor — le kit reste à `docs/design/` (ton chemin) ; v1.1 et le point d'entrée `docs/design/README.md` sont sur
> `claude/youthful-faraday-jfif52`. Ton registre `docs/cursor/REGISTRE-UI-2027.md` est repris par le kit pour les noms
> de fichiers, les hôtes réservés et les statuts. (1) **Famille 12 assemblée (`cd806d6`) : validée esthétiquement** —
> fichiers identiques à `c469764`, raccords conformes, banc desktop sur ta base : `types` OK, pédagogie 7/7, rendus
> clair / sombre / 360 dp × 200 % relus ; Robolectric, ART, Galaxy, TalkBack restent à toi. (2) Un majeur produit,
> RV-06 : n'afficher « Diagnostic de position local » d'Outdoor que si `developerDiagnosticsEnabled`. (3) Un majeur
> d'outillage, RV-11 : ta branche porte un banc desktop ancien ; reprends `tools/v2` de la référence (outillage
> seulement, compile ta base : stubs Work U, cas Robolectric écartés et nommés). Relais CW-DESIGN-006. (4) Les
> nouveaux paramètres ont toujours une valeur par défaut ; les livraisons d'écran décrivent leur raccord. Un écart
> **mineur** ne doit jamais bloquer ton intégration ; revue : `docs/design/REVUE-ESTHETIQUE-2027.md`.
> **v1.2** : (5) reporte CL-01 — une seule `blockColor` (`Training2027.kt`, teintes de domaine, plus de `primary`)
> et suppression du doublon privé de `Today2027.kt` ; (6) décisions D1 / D2 / D4 / D5 (`docs/design/ARBITRAGES-UX-2027.md`) :
> raccords à venir pour `PainEntry2027` (callback `pain` de la séance, « Douleurs et restrictions »), `TrainingCalendar2027`
> (semaine d'Aujourd'hui, accueil Entraînement), `chain` des séances enchaînées ; aucune nouvelle destination ; (7)
> captures demandées pour l'audit esthétique final : matrice dans `REVUE-ESTHETIQUE-2027.md`.

## 18. Révisions

| Version | Date | Changement |
| --- | --- | --- |
| v1 | 2026-10-12 | première publication (`0e6b449`, sous `docs/design/`) |
| v1.1 | 2026-10-12 | point d'entrée `README.md` ; chemin **`docs/design/`** confirmé (celui que Cursor a repris en `cd806d6`) ; base des branches d'écran = `cursor/android-convergence-2027` + banc `tools/v2` de la référence, mis à niveau pour compiler cette base ; registre UI de Cursor repris pour les noms de fichiers ; frontière pédagogie MA-06 ([PEDAGOGY-2027 §12](../contracts/PEDAGOGY-2027.md)) ; revue passage 1 ([REVUE-ESTHETIQUE-2027](REVUE-ESTHETIQUE-2027.md)), famille 12 assemblée validée esthétiquement ; correctifs Galaxy de Work sur Aujourd'hui (`cba8d41`) adoptés |
| v1.2 | 2026-10-12 | **Décisions** D1, D2, D4, D5 tranchées ([ARBITRAGES-UX-2027](ARBITRAGES-UX-2027.md)) et réponses A1 à A3 aux questions de Mistral Lab ; **dossier d'audit** des contributions Claude ([AUDIT-CLAUDE-2027](AUDIT-CLAUDE-2027.md)) ; protocole de revue et plan de l'audit esthétique final ([REVUE-ESTHETIQUE-2027](REVUE-ESTHETIQUE-2027.md)). **Obligatoire** : une seule palette de blocs (`blockColor`, §2 ; CL-01) — `primary` n'est plus une couleur de bloc ; R4 sans modifier `Training2027.kt` (A3). **Clarifications** (aucune livraison invalidée) : élévation (§4), tailles d'instrument (§3), teintes `Dawn` / `familyColor` (§2), références `fichier:ligne`. **Recommandé** : A1 (badge sous le titre), A2 (ordre du Journal). **Impacts** : écrans déjà livrés par Mistral Lab et Grok inchangés ; Cursor reporte deux hunks (`blockColor` dans `Training2027.kt`, suppression du doublon dans `Today2027.kt`) — les couleurs de bloc de l'aperçu, de la partition et de la séance passent de l'accent violet aux teintes de domaine |
| v1.3 | 2026-10-12 | Post-audit (la révision d'audit `936ed4d` reste figée). **Décisions** D3 (guidage Outdoor), D6 (annuler / découverte), D7 (simulation) tranchées : plus aucune décision ouverte ; D1 et D4 précisées sur ce qui est livré (R17 `65e3489`, D1 `eeac62d`). **Nouveau** : [GRILLE-REVUE-2027](GRILLE-REVUE-2027.md) (axes jugés, continuité, états vides, captures Cursor), seuils de contraste écrits (texte ≥ 4,5:1, éléments d'information ≥ 3:1). **Délégable** : R13 (Grok), R20 / R21 (Mistral Lab, Grok), R3 (Mistral Lab). **Impacts** : aucune livraison existante invalidée ; R4 inchangé ; Cursor reporte R17 et D1 (CW-DESIGN-008) |
| v1.4 | 2026-10-12 | Post-audit, **composants livrés** (aucune signature existante changée) : `Receipt2027` (§7, D6) — **obligatoire** pour toute écriture réversible d'un nouvel écran, **recommandé** pour les écrans déjà livrés au prochain passage ; emplacement de guidage `OutdoorOuting2027(…, guidance, returnToStart)` et contrat `GuidanceLine` / `OffRouteLine` + politique d'alerte en données (D3) ; R22 carte des muscles dans la fiche (`ExerciseAnatomyFigure`), reprise par Claude. **Impacts** : écrans de Mistral Lab et Grok inchangés ; Cursor reporte les hunks du [HANDOFF post-audit](../cursor/HANDOFF-CLAUDE-POST-AUDIT.md) (CW-DESIGN-009) |
| v1.5 | 2026-10-12 | Revue passage 2 (R10–R12 assemblés, [REVUE-ESTHETIQUE-2027](REVUE-ESTHETIQUE-2027.md)). **Correctif de composant** : `ListRow` ne tronque plus (CL-12, `2dbbe2a`) — **obligatoire** à reporter (un fait caché est bloquant), aucune signature changée. **Règle ajoutée** (§3) : espaces insécables dans les guillemets autour d'un texte dynamique — **recommandée**. **Impacts** : écrans R10 / R12 de Grok corrigés par le seul report du composant ; R11 demande une correction de Grok (RV-13, `ActionPair`) |
| v1.6 | 2026-10-13 | Revue passage 3 (R10–R12 assemblés par Cursor `49fba88`, **validés esthétiquement**). **Correctif de composant** : `ListRow` centre icône et chevron sur la tête de la ligne (CL-13, `89524b4`) — **recommandé** (mineur), aucune signature changée. **Impacts** : aucun écran à modifier |
| v1.7 | 2026-10-13 | R21 (D6 §6 à §9) : inventaire des états vides sur installation vierge ([HANDOFF-CLAUDE-R21](../cursor/HANDOFF-CLAUDE-R21.md)). **Composant** `FirstUseHint2027` + règle `FirstUse` (§5, §7) — à employer pour toute indication de première fois. **Correctif** Santé vide (CL-14) : phrase vraie au-delà de la fenêtre, « 8 septembre » sans double point. **Impacts** : Aujourd'hui (une indication), Santé (texte) ; aucun écran d'un autre agent |
| v1.8 | 2026-10-13 | Santé longitudinale ([HANDOFF](../cursor/HANDOFF-CLAUDE-SANTE-LONGITUDINALE.md)) : historique multi-années conservé ; **règles** §7 « trop dense » et « période incomplète » ; écart avec la période précédente, arrondi comme les valeurs, avec effectifs ; graduations jamais superposées (CL-15). **Impacts** : `HealthHistory`, `HealthHistory2027`, `Health2027` (trois états) ; Cursor : `HistoryRead.TooDense` dans son lecteur |
| v1.9 | 2026-10-13 | Fidélité du journal ([HANDOFF](../cursor/HANDOFF-CLAUDE-JOURNAL-FIDELITE.md)) : **règle** §7 « État d'une activité », `ActivityOutcome` ; compteurs sans fusion (CL-16). **Impacts** : Entraînement (compteur, dernières séances, bilan), Aujourd'hui, Progrès ; Mistral Lab : constats M1 à M6 sur `SportHistory`, `JournalScenes`, `ActivityJournal2027` |
| v2.0 | 2026-10-14 | Redressement visuel après la bêta 0.46 (Galaxy) — premier lot : **coque Outdoor** à carte dominante ([HANDOFF](../cursor/HANDOFF-CLAUDE-OUTDOOR-SHELL.md)), composants §5, couches à onglets, modes Boucle · A → B · Étapes, actions empilées à grand texte. **Règle** : sur une carte, l'arrivée ne montre que la recherche, les modes et les boutons de carte ; tout réglage rare est rangé (couches, recherche, détail), jamais supprimé. **Impacts** : `RoutePlannerScreen` (Cursor) devient l'hôte de la coque ; moteurs, hors ligne, gestes et caméra inchangés |
| v2.1 | 2026-10-14 | Synchronisation Santé ([HANDOFF](../cursor/HANDOFF-CLAUDE-SANTE-SYNC.md)) : **défaut** de la bêta (« À jour » neuf jours après la dernière lecture, CL-17) corrigé par l'état `STALE` ; **composant** `HealthSyncGlance2027` (§5) et **règle** : un état de synchronisation se lit en quatre faits fixes (réussite, tentative et son résultat, attente, automatique), jamais « à jour » au-delà de 36 h. **Impacts** : accueil Santé (paramètre `syncGlance`, raccord Cursor), page de synchronisation ; lecteur et planification inchangés |
| v2.2 | 2026-10-14 | « Changer ma séance » sans assistant ([HANDOFF](../cursor/HANDOFF-CLAUDE-CHANGER-SEANCE.md)) : **composant** `SessionSwitch2027` et scène `SessionSwitch` (§5). **Règle** : un choix guidé = une question par écran, des tuiles ≥ 72 dp, le fil des réponses toujours visible, la sortie sans rien changer toujours à un toucher, un choix indisponible dit sa raison. **Impacts** : Aujourd'hui (action à raccorder, Cursor) ; moteur : `switchCatalog` / `switchProposal` demandés à Mistral Sport |
| v2.3 | 2026-10-14 | Langage d'illustration généralisé, premier lot ([HANDOFF](../cursor/HANDOFF-CLAUDE-ILLUSTRATIONS.md)) : **composant** `SketchFigure2027` (§5), 35 exercices redessinés avec le personnage des guides (CL-18). **Règle** : un seul langage de figure dans l'application ; une conversion qui ne dit plus le geste de sa planche est écartée, jamais montrée. Synthèse du redressement : [REDRESSEMENT-BETA-046](REDRESSEMENT-BETA-046.md). **Impacts** : fiches et vignettes d'exercice (bibliothèque, séance, Aujourd'hui) ; guides, anatomie et pédagogie inchangés |
| v2.4 | 2026-10-14 | Captures réelles de la bêta 0.46 ([diagnostic](DIAGNOSTIC-BETA-046-REEL.md), [HANDOFF](../cursor/HANDOFF-CLAUDE-BETA-REELLE.md)) : correctifs CL-19 (barre basse jamais tronquée, sigles et ancienneté de synchronisation, « Changer ma séance » au lieu de quatre puces, « à compléter » dépliable, dates et accords). **Règles** : un libellé de navigation n'est jamais coupé ; une couleur d'alerte n'est jamais répétée sur chaque carte ; un sigle garde sa casse dans une phrase ; un retour nomme le lieu d'où l'on vient. **Impacts** : barre basse, Aujourd'hui, Programmes, Progrès, Lexique, Santé ; hôte : N1 à N7 |
| v2.4.1 | 2026-10-14 | Complément Santé (photos, CL-20) : **règle** de vocabulaire de synchronisation — *lue* (aperçu sur le téléphone), *confirmée* (au journal), *tentée* (essai) ; jamais « complète » pour un aperçu non confirmé. Une dimension vide tient en une ligne, après celles qui ont des repères. Une source se nomme par son application, jamais par son paquet |
| v2.4.2 | 2026-10-14 | Accueil Santé réel (CL-21) : **règle** — une métrique montre sa valeur la plus récente, toutes sources confondues ; un silence se dit en jours au-delà de 48 h ; la source n'est pas répétée quand elle est unique ; la cause d'un silence commun (lecture qui attend) se dit une fois, en tête, avant les manques ; une liste de manques montre quatre lignes puis se déplie. Chiffres de mesure en police de l'application, tabulaires |
| v2.4.3 | 2026-10-14 | Accueil Santé terminé (CL-22) : **règles**. (1) Une cause d'absence ne se dit que si elle est connue ; « attend » est réservé à un aperçu à vérifier ; un état inconnu date le silence sans l'expliquer. (2) Une source se dit une fois par groupe et dans le détail, jamais sur chaque ligne. (3) Une courbe qui s'arrête dit sa source, sa dernière mesure et depuis combien de jours ; rien n'est prolongé. (4) Un groupe ouvre sa famille par « Tout voir » ; une liste de navigation ne répète pas ce qui est au-dessus. (5) Une mention de limite (médicale) une fois par page. (6) Le surtitre d'un détail est sa famille ; la source est un texte neutre |
| v2.5 | 2026-10-17 | Retour Galaxy 0.47.0 ([diagnostic](DIAGNOSTIC-BETA-047-REEL.md)) : correctif CL-23. **Composants** : `OutdoorMap2027` et `ExerciseIllustration2027` / `AuthoredFigure2027` (§5) ; `SketchFigure2027` retiré. **Règles**. (1) Une illustration n'est montrée que si une revue visuelle l'a admise étape par étape (Départ, Geste, Retour) contre le nom, les consignes, la vue et les muscles ; un test qui passe n'admet rien. (2) Sans démonstration fidèle, aucune image : les étapes écrites restent et la fiche dit « Démonstration retirée » ; vignette neutre. (3) Une figure rédigée se dit « relue visuellement, pas validée par un professionnel ». (4) Outdoor : à l'arrivée l'écran est la carte ; le panneau n'apparaît qu'à la demande ; aucune commande n'en recouvre une autre, à toute taille et toute police ; une commande qui ne tient pas est retirée, jamais posée sur une autre ; aucune phrase ne décrit l'interface ; les crédits du fond actif restent visibles. **Impacts** : fiches et vignettes d'exercice (bibliothèque, séance, Aujourd'hui), Outdoor ([illustrations](../cursor/HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md), [Outdoor](../cursor/HANDOFF-CLAUDE-OUTDOOR-V2.md)) |
| v2.6 | 2026-10-17 | Guides corrigés (L-CL-23, CL-24) : tractions, squat arrière, soulevé de terre admis après revue. **Règles**. (1) Les étapes d'un guide suivent l'ordre du geste partout (frise, description TalkBack, puces de la 3D, captures) : le soulevé de terre part du sol. (2) Une erreur dessinée se montre au moment où elle se produit (champ `moment`), sur le même corps que la posture juste quand seule une partie change, et ne montre que l'erreur nommée. (3) Le matériel touche le corps comme en vrai : barre posée sur le dos ou contre les cuisses, jamais dedans ni flottante ; le visage ne traverse jamais une barre ; une charge tombe au-dessus des sécurités. (4) La 3D et la mention « guide complet » suivent le registre : un guide retiré l'est partout. (5) Barre fixe murale : on fait face au mur. **Impacts** : fiche des trois guides, 3D, planche de contrôle ([illustrations §5](../cursor/HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md)) |
