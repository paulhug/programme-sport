# HANDOFF Claude → Cursor — corrections issues des captures réelles de la bêta 0.46

Branche `claude/youthful-faraday-jfif52`. Rien n'est poussé chez Cursor. Statut : **livré, non audité, non
intégré**. Diagnostic complet : [DIAGNOSTIC-BETA-046-REEL](../design/DIAGNOSTIC-BETA-046-REEL.md).

## 1. À reporter tel quel (CL-19, code Claude)

| Fichier | Changement | Visible |
| --- | --- | --- |
| `app-ui/…/SignatureV2.kt` | `SignatureNavigation` : libellé via `FitText`, `letterSpacing = 0.sp`, `minScale = .8f`, tag `nav-label-<id>` | « Entraînement » entier dans la barre basse |
| `experience-2027/…/health/HealthSync.kt` | `inSentence` (sigles intacts) ; état `STALE` avant une perte d'autorisation **partielle** ; fait `lost` dans `glance` ; alerte sur la dernière réussite ancienne | « Aucune lecture réussie depuis 9 jours » au lieu de « Vfc / hrv rmssd : … » |
| `experience-2027/…/today/TodayInteraction.kt`, `TodayComposer.kt` ; `app-ui/…/Today2027.kt` | `TodayEvent.OpenQuickActions` ; bouton « Changer ma séance » (tag `today-change-session`) ; feuille titrée, choix en `ListRow` ; puces seulement pour ce qui est actif | Une action au lieu de quatre puces |
| `app-ui/…/Programs2027.kt` | `MissingDetails` : « N informations à compléter », dépliable | Plus de murs orange « À préciser » |
| `app-ui/…/ProductActivityVisuals.kt`, `Glossary.kt` | `frDay`, `recorded`, accords | « 17 juil. 2026 », « 1 activité », « 118 termes » |

Aucune signature publique ne change ; `TodayEvent` gagne un cas (le `when` de `TodayInteraction` est à jour).

## 2. Hôte (Cursor) — spécifications

**N1 — le retour nomme le lieu d'où l'on vient.**
- Constat : depuis Entraînement → Outdoor, l'en-tête dit « ← Retour à Aujourd'hui ».
- Attendu : « ‹ Entraînement » (le libellé de l'onglet actif, ou celui du lieu précédent de la pile) ; dans la coque
  Outdoor, `MapFab(SportIcons.Back, "Retour vers Entraînement")`.
- Critère : le libellé du retour = le libellé de l'onglet surligné dans la barre basse, ou celui du lieu précédent.

**N2 — en-tête allégé.**
- Constat : trois icônes sans libellé sur chaque page ; ⇄ est ambigu.
- Attendu : la loupe seule à droite du titre de page, plus un « ⋮ » qui regroupe ⇄ (sous son vrai nom) et les
  réglages ; chaque icône a une description TalkBack ; cibles ≥ 48 dp.
- Critère : aucune icône d'en-tête sans nom ; le titre de page est sur la même ligne que les icônes.

**N3 — Santé, « Données et sources ».**
- Supprimer le bouton « Retour » pleine largeur (retour par l'en-tête).
- En tête : `HealthSyncGlance2027(rememberHealthSyncScene(vm, now).glance, …)` (L-CL-15).
- Les deux sources (« Samsung Health direct », « Health Connect · archive multi-sources ») deviennent des `ListRow`
  avec leur état en sous-titre. Elles ne sont plus deux boutons primaires.
- « Arrêter : trois choses différentes » et « Sources et diagnostic » sont repliés sous « Gérer les sources ».
- Critère : une seule action principale par état (celle de `SyncScene.primary`).

**N4 — Progrès.** Retirer « Votre rythme » (le calendrier `ProductActivityCalendar` de `ExerciseProgressScreen`) de la
page Progrès : `Progress2027` montre déjà la régularité. Le garder dans l'analyse détaillée.

**N5 — Entraînement, univers.** Les quatre tuiles restent. La liste dessous ne garde que : Tests physiques, Prendre
des repères, Activité libre, Historique, Matériel et charges, Douleurs et restrictions (plus de doublon de
Programmes, d'Outdoor, de la Bibliothèque ni de « Composer »).

**N6 — Bibliothèque.**
- Le lien « Course et tests · Luc Léger, Cooper, distances » quitte l'en-tête des onglets et rejoint la liste des
  tests.
- Matériel : une ligne de tête « N matériels à confirmer » au lieu de « · à confirmer » sur chaque ligne.
- Chevron unique `ListRow` (pas de « → »).

**N7 — Outdoor.** Héberger la coque L-CL-14 ([contrat](HANDOFF-CLAUDE-OUTDOOR-SHELL.md)). Cela règle aussi « Trek
multiétape / s » : la coque emploie « Étapes ».

## 2 bis. Santé — complément photos (L-CL-19)

**Report (CL-20, code Claude)** :
- `HealthSync.kt` : aperçu en attente = « aperçu lu », les lectures automatiques sont dites suspendues.
- `CapacitiesScreen.kt` : `sourceAppFr` (nom d'application au lieu du paquet) ; cardio « depuis 24 h ».
- `ObservationProgressPanel.kt` : « 1 mesure », pas d'heure sur un regroupement par jour.
- Le test `ObservationProgressJourneyTest` est mis à jour en conséquence.

**S2 — un seul vocabulaire, une seule source de vérité.**

| Mot | Événement | Registre |
| --- | --- | --- |
| *lue* | des données sont arrivées dans un aperçu chiffré sur le téléphone | lecteur auto ou import manuel |
| *confirmée* | l'aperçu est entré au journal | confirmation |
| *tentée* | un essai a commencé | lecteur auto, import manuel |

- `rememberHealthSyncScene` alimente `SyncFacts` depuis **tous** les canaux :
  - `lastSuccess` = dernière lecture *lue*, quel que soit le canal ;
  - un nouveau fait « dernière confirmation » est ajouté quand Cursor l'expose ;
  - `pending` = aperçus auto **et** manuels.
- La feuille Health Connect (`HealthConnectScreen`) ne dit plus « Dernière lecture complète » pour un aperçu non
  confirmé : « Lue le 14 oct. à 13:29 · aperçu à vérifier ».
- Le bilan (`HealthDataCoverageScreen`) garde « confirmée ».
- Critère : pour un même instant, les quatre écrans donnent les mêmes dates sous les mêmes mots.

**S3** (`HealthDataCoverageScreen`) : le titre dit l'état (« Lecture interrompue »). « 30 / 30 » descend en fait
secondaire : « 30 jours sur 30 avec au moins un enregistrement ».

**S4** (diagnostic) :
- `DatePicker` au lieu du champ texte « AAAA-MM-JJ ».
- Les fenêtres trop grandes sont désactivées, avec leur raison en texte secondaire (pas d'erreur rouge à l'état
  normal).

**S5** : « Toutes mes données » et « État de mes données » suivent N1 (retour par l'en-tête) et N3 (lignes,
explications repliées).

**S7** : les Réglages ne changent pas l'onglet actif (aujourd'hui `syncHubOpen` force l'onglet 6, Santé). Ils
s'ouvrent depuis le menu d'en-tête (N2).

**Cause racine à corriger côté données (Cursor, connecteurs)** :
- `HealthAutoReader` n'ouvre aucune nouvelle fenêtre de lecture tant qu'un aperçu attend (`NEEDS_REVIEW`).
- C'est sûr (rien n'est importé sans l'utilisateur), mais l'accueil Santé et Progrès vieillissent sans le dire.
- Demandes :
  - afficher `HealthSyncGlance2027` sur l'accueil Santé (N3), ton ACTION : l'attente se voit alors dès l'accueil ;
  - la confirmation relance une lecture (à vérifier sur Galaxy).

## 2 ter. Accueil Santé (L-CL-20)

**Report (CL-21, code Claude)** :
- `HealthHome.kt` (`HealthHomeComposer`) :
  - valeur la plus récente toutes sources confondues ;
  - silences en jours, source non répétée ;
  - note de lecture en tête ;
  - phrase de tête qui nomme l'attente de lecture.
- `Health2027.kt` :
  - chiffres en police de l'application ;
  - « Ce qui manque » : quatre lignes, puis dépliable ;
  - FC détaillée : dernière journée mesurée.

Aucune signature ne change.

**Raccord demandé** : `syncGlance` (L-CL-15) passé à `Health2027` (N3). Avec un aperçu en attente, la carte en tête
dit « 49 éléments à vérifier » et mène à la vérification : c'est l'action qui débloque toutes les lectures.

## 2 quater. Accueil Santé terminé (L-CL-21)

**Report (CL-22, code Claude)**. Fichiers et changements :

| Fichier | Changement |
| --- | --- |
| `experience-2027/…/health/HealthHome.kt` | Nouveaux types `SourceReadKind`, `SourceRead` ; `HealthHomeInputs.reads` (défaut vide) ; `HomeObject.Lines.trendNoteFr` (défaut nul) ; courbe du poids arrêtée à sa dernière pesée et note ; tête sans cause inventée |
| `experience-2027/…/health/HealthCatalog.kt` | « Température cutanée minimale / maximale fournie » |
| `experience-2027/…/health/HealthBrief.kt` | « N mesures sans nouvelles » (la note de lecture n'est plus comptée) |
| `app-ui/…/HealthReading2027.kt` | `readStatus` rend `List<SourceRead>` ; `readKind(HealthCoverageReadState)` |
| `app-ui/…/Health2027.kt` | `SanteGroupHeader` (« Tout voir », tag `health-family-<FAMILLE>`) ; lignes sans source ; « Autres familles » seulement pour les familles absentes ; mention médicale unique (`SANTE_BOUNDARY_FR`) ; détail : surtitre famille, source `health-metric-source` |
| `app-ui/…/HealthBrief2027.kt` | `showBoundary` (défaut vrai), faux sur l'accueil ; filet dessiné (`drawBehind`) au lieu d'une hauteur intrinsèque, ce qui supprime la troncature à 200 % |
| `app-ui/…/Health2027.kt` (suite) | `SanteBigValue` : hauteur de ligne libre (unité repliée à 200 %) |
| `app-ui/src/samsungTest/…/Health2027JourneyTest.kt` | trois parcours : accueil réel, 320 dp × 200 %, accueil vide |

Compatibilité :
- `readStatusFr` (texte libre) reste accepté, mais il ne permet plus d'affirmer une cause.
- Les tags `health-family-<FAMILLE>` gardent leur sens : un seul nœud par famille (en-tête du groupe, ou ligne « Autres familles »).

**Raccords demandés à Cursor** (sans toucher aux connecteurs ni à la synchronisation) :
1. **Autorisation retirée.**
   - Ajouter `SourceRead(<source>, PERMISSION)` à `reads` quand `SyncFacts` signale une perte d'autorisation pour une source.
   - La couverture ne la calcule pas ; sans ce raccord, l'accueil n'en dit rien, et ne dit rien de faux.
2. **Si la couverture gagne un état**, le traduire dans `HealthReading2027.readKind`. Un état non traduit reste `UNKNOWN`, et donc sans cause affirmée.
3. **`syncGlance` (N3)** reste demandé. La tête et la carte disent alors la même cause, et la carte porte l'action.
4. **Galaxy.**
   - Vérifier la tête sur l'état réel : aperçu Samsung à vérifier et Health Connect interrompu donnent « …un aperçu de vos sources attend votre vérification, et une autre lecture est interrompue. »
   - Vérifier aussi la note de courbe avec les vraies pesées, « Tout voir » avec TalkBack, et l'accueil à la plus grande police.

**Critères d'acceptation** :
- « attend » n'apparaît jamais sans un aperçu `REVIEW` ;
- aucune ligne de mesure ne répète sa source ;
- la mention médicale apparaît une fois par page ;
- une courbe qui s'arrête dit depuis quand et pourquoi ;
- la valeur, la date et la source d'une ligne sont celles du détail qu'elle ouvre.

## 3. Preuves (ce lot)

| Test | Niveau | Résultat |
| --- | --- | --- |
| `HealthSyncTest.aRemovedCategoryNeverHidesNineDaysWithoutReadingAndAcronymsKeepTheirCase` (cas exact de la capture B28) | JVM | vert |
| `TodayInteractionTest.changeMySessionOpensTheSameSheetWithoutAGesture` | JVM | vert |
| `NavigationLabels2027Test` (300 dp, police 110 %, cinq libellés entiers) | Robolectric SDK 34 | 1 / 1 |
| Non-régression : voir le [checkpoint](../evidence/claude-l-cl-18/README.md) | JVM, Robolectric, bancs | voir checkpoint |
| Police Samsung, TalkBack parlé, Galaxy | — | **non exécuté** ; la largeur réelle du libellé dépend de la police de l'appareil |
