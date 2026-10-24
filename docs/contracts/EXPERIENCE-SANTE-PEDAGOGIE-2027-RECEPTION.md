# Santé, sources et pédagogie visuelle 2027 — réception Codex

23 octobre 2026. Nouvelle branche Claude indépendante **`claude/sante-sources-2027`**, partie de la tête Codex
`codex/studio-coach-20261020` @ **`c71725e2`** (vérifiée au départ ; elle avait avancé depuis `a5309ffe`, sur les
modèles locaux seulement). L'ancienne branche `claude/bold-bardeen-dq1fup` (`d90aa42d`) n'est pas reprise : ses trois lots
sont déjà reçus par Codex. Rien n'a été écrit sur Codex, GrokBot, Samsung ni `main` ; aucune APK, Release, signature,
secret, permission ni fusion.

Trois lots, publiés l'un après l'autre sur cette branche : **A** « Données et sources », **B** cartes et détails des
mesures Santé, **C** illustrations pédagogiques. Chaque lot ajoute sa section ici.

---

## Lot A — « Données et sources » (P1-2)

Référence : [DIAGNOSTIC-BETA-046-REEL](../design/DIAGNOSTIC-BETA-046-REEL.md), P1-2 (B28 à B30).

### A.1 Écarts corrigés

| Avant (code reçu `c71725e2`) | Maintenant |
| --- | --- |
| « Retour » pleine largeur sous le titre | Lien « ← Retour » en tête (`sync-back`), comme les autres pages 2027 ; le retour système fait la même chose (`MainActivity`, inchangé) |
| La synchronisation Health Connect complète (étapes, faits, garanties, trois arrêts) en premier, avant de savoir d'où viennent les données | **Carte d'état** : un titre, « Dernière lecture réussie » (toutes sources), « Tentative plus récente » si elle existe, **une seule action** selon l'état |
| Deux boutons primaires de même poids, « Samsung Health direct » et « Health Connect · archive multi-sources » | **Trois sources distinctes**, chacune avec son état en mots et ses faits : Samsung Health direct, Health Connect, Fichiers TCX et GPX ; toucher une source l'ouvre |
| Carte « État de mes données », carte « Votre journal sportif », section d'imports, puis bouton « Sources et diagnostic » | « Consulter et corriger » : *État de mes données* (calendrier), **Bibliothèque Santé** (nouvel accès direct, `SyncPage.HEALTH_LIBRARY`), comptes du journal en une ligne |
| Diagnostic : la vue d'archive complète (titre héros, deux boutons à nouveau), l'ancien import, l'origine, le registre | Replié dans « Sources et diagnostic » : lectures automatiques et leurs trois arrêts, bilans d'archive par canal (avec leur diagnostic), vérification et tentatives, origine du journal, registre des sources, version. Rien n'en est retiré |

### A.2 Règles tenues (vérifiées par `HealthSources2027Test`)

- **Une tentative récente ne cache jamais une réussite plus ancienne.** Un essai Samsung annulé ce matin s'affiche
  « Tentative plus récente : Samsung direct · aujourd'hui à 08:00 · annulé » sous « Dernière lecture réussie : Samsung
  direct · il y a 6 jours (lundi 5 octobre) · lecture confirmée » ; dans la carte : « la lecture confirmée reste
  conservée ».
- **Une autorisation n'est pas une lecture.** Health Connect autorisé mais jamais lu se dit « Autorisé, jamais lu » ;
  le nombre de catégories autorisées est une ligne à part ; aucune « réussite » n'en est déduite.
- **Une archive importée n'est pas une source synchronisée.** Les fichiers ont leur propre carte, jamais « à jour » ;
  le nombre vient des activités du domaine `USER_FILE` (TCX), pas d'`Origin.IMPORTED` (qui compte aussi Health Connect) ;
  note permanente sous les sources.
- **Samsung direct / Health Connect / TCX / GPX restent distincts.** Samsung absent de la version compilée :
  « Absent de cette version », jamais proposé en action ; Health Connect absent ou à mettre à jour : dit tel quel.
- **Rien n'est déduit d'un bilan non lu.** Bilans locaux en lecture ou illisibles : « Lecture de l'état local… » /
  « État local indisponible », aucune absence affirmée.

Action principale, dans cet ordre : un import d'archive qui attend la personne (confirmation, problème, partiel,
interrompu) → l'action de la scène Health Connect si les lectures automatiques sont en usage (le même `SyncAction`,
exécuté par les mêmes appels qu'avant) → sinon ouvrir Samsung Health direct (ou l'action Health Connect quand Samsung
n'est pas compilé). Quand l'action est en tête, la scène repliée ne répète pas son bouton (`showPrimary = false`).

### A.3 Préservé

- **Aucune écriture, permission ni appel de source nouveau.** Le SDK Samsung n'est pas touché ; la page lit les mêmes
  faits qu'avant (`healthSyncFacts`, `SyncRuns`) et les mêmes métadonnées locales que la vue d'archive
  (`importMilestones`, `pendingImports`, fenêtre protégée `HealthWindowPrivacy`). Le chargeur est extrait tel quel en
  `rememberHealthArchiveChannels` et partagé avec `HealthArchiveOverview`.
- Vérification (`checkHealthConnect`, `SyncRuns.record`), pause/déconnexion, « Effacer » renvoyé aux Réglages : code et
  libellés inchangés. Tags conservés : `health-sync-*`, `sync-last-run`, `sync-history`, `health-coverage-entry`,
  `health-archive-state-*`.
- Destinations : Samsung → `SyncPage.SAMSUNG` ; Health Connect → `SyncPage.HEALTH_CONNECT` (archive) ; import manuel
  → modal `health-connect` (diagnostic) ; TCX → `SyncPage.FILE_IMPORT` ; GPX → `routes` ; calendrier → écran de
  couverture (son lien « sources » rouvre le diagnostic).

### A.4 Fichiers

| Fichier | Nature |
| --- | --- |
| `experience-2027/.../health/HealthSources2027.kt` | nouveau, pur : faits → état, action, rangées |
| `app-ui/.../SyncHubScreen.kt` | page réécrite ; `SourcesOverview2027` (présentation pure) ; diagnostic replié ; `checkHealthConnect` inchangé |
| `app-ui/.../HealthArchiveOverview.kt` | chargeur extrait (`rememberHealthArchiveChannels`), `sourcesFacts()` ; carte de canal inchangée |
| `app-ui/.../HealthSync2027.kt` | `showPrimary` (défaut vrai) |
| `app-ui/.../OutdoorUniverseKit2027.kt` | `Disclosure(openState = …)` facultatif, comportement par défaut inchangé |
| `app-ui/.../MainActivity.kt` | une ligne : `onOpenHealthLibrary` |
| Tests | `HealthSources2027Test` (JVM, 8) ; `SourcesCaptureTest` (page réelle + quatre états, clair/sombre/200 %) |

Conflits attendus : aucun si `SyncHubScreen.kt` n'a pas bougé côté Codex depuis `c71725e2`.

### A.5 Preuves

| Nature | Résultat |
| --- | --- |
| JVM `experience-2027` | 394/394, dont `HealthSources2027Test` (8) |
| Robolectric ciblés (`*SourcesCapture*`, `*NavigationRoutes*`, `*SyncCrash*`, `*StartupNavigation*`, `*HealthSync*`, `*HealthCatchUp*`, `*DiagnosticsSurface*`, `*HealthArchive*`, `*HealthDataCoverage*`, `*PrivacySurface*`) | 60/60, sans modification des tests existants |
| Rendus synthétiques | page réelle (haut, sources, consulter, diagnostic ouvert) et quatre états (première ouverture, Samsung annulé après une lecture confirmée, import Health Connect à confirmer, lectures automatiques) ; clair, sombre, 360 dp à 200 % |
| Galaxy, TalkBack réel, SDK Samsung réel | non exécutés |

Dans l'hôte Robolectric, le magasin SQLCipher natif est absent : la page réelle y montre donc « L'état local des
archives n'a pas pu être relu » et Health Connect « Absent de cet appareil ». C'est le comportement voulu en cas
d'échec ; les états remplis sont rendus par `SourcesOverview2027` sur des faits de banc.

### A.6 Raccords pour Codex

- Si un fait manque pour dire mieux (par exemple les autorisations Samsung réellement accordées, connues seulement
  après initialisation du SDK), il n'est **pas** demandé ici : la carte Samsung dit « Autorisations et période se
  choisissent à l'ouverture ». Un fait local persistant « familles Samsung autorisées à la dernière ouverture » serait
  le raccord, à fournir par Codex si souhaité ; la rangée l'afficherait comme une ligne de plus.
- Les tests natifs Android qui cliqueraient « Samsung Health direct » dans le centre trouvent la carte de la source
  (même texte) ; « Sources et diagnostic » est désormais un bloc dépliable (`sync-diagnostics`).

---

## Lot B — cartes et détails des mesures Santé

Base : la branche intègre Codex `739c25aa` (fusion `0e71f736`, sans conflit). **Aucun lecteur, cache ni agrégat
touché** : `HealthReading2027`, `HealthMetricReading`, `HealthMetricPersistentCache`, `MetricDetailComposer`,
`DailyComposer` et les moteurs de graphes restent tels quels. Seule la présentation de `Health2027.kt` change, plus un
petit modèle pur.

### B.1 Écarts corrigés

| Avant | Maintenant |
| --- | --- |
| Accueil : « Pas · hier à 22:00 · 4403 pas » — une valeur d'intervalle lue comme un total du jour | « Dernier intervalle reçu · hier à 22:00 » pour une quantité, « Dernière mesure · … » sinon |
| Détail : aucune valeur avant un toucher ; la lecture était sous le graphe | La valeur d'abord, au-dessus du graphe. Sans sélection : la dernière mesure de la période (« Dernière mesure de la période · date »), ou la moyenne des jours avec valeur pour des jours (« Calcul »), ou le dernier jour reçu quand aucune moyenne n'est possible |
| Rien ne disait si un nombre était observé, calculé, partiel ou absent | Une pastille en mots devant chaque valeur : **Mesure observée**, **Calcul**, **Somme reçue, non vérifiée**, **Partielle**, **Sans mesure** (`health-nature-*`) |
| Couverture d'une période de jours seulement dans les notes | « 14 jours sur 30 avec une mesure » sous le graphe (`health-coverage-line`) ; une période vide dit « Aucune mesure dans cette période — ce n'est pas une valeur nulle » |
| « Même mesure, autres sources » tout en bas de la page | Choix de source sous le titre : la source montrée, puis les autres en puces (`health-other-source`), « montrée séparément, jamais additionnée » |
| Retour « ‹ Santé » en texte | Lien avec flèche, cible de 48 dp, lieu précédent nommé (`health-back`, texte conservé : « Historique », « Santé »…) |
| Titre et source vides pendant la lecture d'une autre période | Titre et source déjà lus restent affichés ; le reste de l'en-tête n'apparaît qu'avec la période qu'il décrit |
| Actions en vrac en pied de page | « Aller plus loin » : épingler, Assistant, toutes mes données, sources et couverture ; « Tout l'historique » reste dans l'en-tête, atteignable même pendant une lecture ou devant une période trop dense |

Défaut trouvé et corrigé pendant le lot : une période de pas reçus mais non vérifiés n'a pas de moyenne (les jours
partiels en sont exclus par `DailyComposer`). La première version disait alors « Aucune mesure » ; elle montre
désormais le dernier jour reçu, marqué « Partielle ». Le banc l'interdit (`health-nature-uncovered` absent).

### B.2 Préservé

- Sélection, zoom par tranche, extrêmes, preuve (« Mesure originale »), « Voir cette journée », épisodes, contexte
  cardiaque, répartition, comparaison, exclusions, épingles, Assistant : mêmes appels, mêmes tags.
- La sélection et la période sont gardées comme avant (clé de page par mesure ; `rememberSaveable`). Changer de source
  reste un `swap` : la période est gardée, la sélection non (une mesure d'une autre source n'est pas la même).
- TalkBack : la lecture reste une région annoncée (`health-readout`) ; pastille, valeur et date sont lues d'un trait ;
  la consigne « suivante / précédente » est conservée. Mouvement réduit : rien de nouveau n'est animé.

### B.3 Fichiers

| Fichier | Nature |
| --- | --- |
| `experience-2027/.../health/HealthMeasureNature.kt` | nouveau, pur : nature d'une valeur, légende de ligne, couverture |
| `app-ui/.../Health2027.kt` | `SanteTop`, `SanteLineRow`, en-tête de `SanteMetric`, ordre de `SanteMetricContent`, `SanteNature`, `SanteSourceSwitch` |
| Tests | `HealthMeasureNatureTest` (JVM, 3) ; `HealthMeasuresCaptureTest` (archive de banc réelle, lecteurs réels : accueil → poids → point → année → retour → FC jour → pas → jour), clair, sombre, 360 dp à 200 % |

### B.4 Preuves

| Nature | Résultat |
| --- | --- |
| JVM `experience-2027` | 398/398 |
| Robolectric ciblés (`*HealthMeasuresCapture*`, `*HealthHistory*`, `*PrivacySurface*`, `*StatesAndHealthCharts*`, `*HealthJourney*`, `*HealthIntegration*`, `*ObservationProgress*`, `*HealthDenseHistory*`, `*HealthLongArchive*`, `*HealthSync*`, `*SourcesCapture*`, `*HealthCatchUp*`) | 93/93 ; un échec intermédiaire (lien d'historique déplacé hors de l'en-tête, introuvable pendant une lecture) corrigé en le remettant en tête |
| Galaxy, TalkBack réel | non exécutés |

### B.5 Raccords pour Codex

- Aucun contrat moteur demandé. Si Codex souhaite une valeur de tête plus riche pour les quantités non vérifiées
  (par exemple un total vérifié de la veille), elle viendrait de `DailyComposer` ; la lecture l'afficherait à la place
  du « dernier jour reçu ».

---

## Lot C — illustrations pédagogiques d'exercices

Les lots A et B ont été reçus par Codex (`162b213e`, `f8808b89`, avec une précision sur l'état d'une archive non lue) ; la
branche les reprend tels que reçus (fusion `27b79c7e`, version Codex des trois fichiers du lot A). Le commit du lot C
ne touche aucun de ces fichiers.

État de départ (registre effectif, Codex `767f7c79`) : 134 postures rédigées, 5 guides, 21 anciennes planches, 41
exercices sans démonstration. Aucun moteur de rendu, peintre, résolveur ni guide n'est modifié ; aucune 3D, vidéo ou
anatomie nouvelle n'est revendiquée.

### C.1 Ce que la fiche dit désormais du dessin

| Avant | Maintenant |
| --- | --- |
| Trois images toujours libellées « Départ · Geste · Retour », y compris pour une planche, une suspension ou un porté | Libellés selon le rythme du mouvement (`MovementRhythm2027`, d'après le type du catalogue) : répétition **Départ · Geste · Retour** ; tenue **Installer · Tenir · Relâcher** ; porté **Saisir · Marcher · Poser** ; effort continu **Position** ; et une phrase qui le dit (« pas des répétitions ») |
| Les consignes contrôlées de chaque planche (`checks`) restaient internes | **Points clés de cette position** sous la légende : les consignes vérifiées par l'outil pour l'image montrée, sans en inventer quand une planche n'en a pas (la planche de gainage n'en affiche donc aucun) |
| Rien ne distinguait un schéma d'un mouvement modélisé | « Schéma de positions clés : pas un mouvement filmé ni modélisé. » sous la vue ; les guides modélisés (5) gardent leur explorateur et leur 3D dite prototype |
| Mode statique / mouvement réduit | Inchangé : chaque position se choisit à la main ; rien n'est réservé à l'animation |

### C.2 Cinq nouvelles postures rédigées (registre : 139 rédigées, 36 sans démonstration)

| Exercice | Étapes | Ce qui est dessiné et vérifié | Limite dite |
| --- | --- | --- | --- |
| Tractions prise neutre | 3 | bras allongés en bas ; coudes tirés devant le tronc ; menton à hauteur des poignées ; nuque neutre ; sans élan | de profil, les poignées parallèles ressemblent à une barre |
| Squat sumo (kettlebell) | 3 | kettlebell contre la poitrine ; cuisses proches de l'horizontale ; buste redressé ; équilibre au-dessus du pied ; loupe d'appui vue de dessus (pieds écartés, pointes ouvertes) | la largeur ne se voit qu'en loupe |
| Tirage à la corde vers le visage | 3 | poulie à hauteur du visage, corde ; mains au niveau des yeux ; coudes écartés à hauteur d'épaules ; tronc vertical, nuque neutre | coudes écartés raccourcis par le profil |
| Extension sur banc à 45° | 3 | coussin au pli des hanches, chevilles calées ; tronc incliné depuis les hanches ; retour à l'alignement sans cambrer ; nuque dans l'axe | cadre du banc non dessiné, seuls ses appuis |
| Lancer de ballon au sol | 4 | ballon contre le buste ; monté au-dessus de la tête sans cambrer ; lancé devant les pieds en charnière ; ramassé ballon immobile, devant les pieds | ballon dessiné à l'impact |

Écartés après essai, faute de pouvoir les montrer fidèlement de profil : **épaulé de médecine-ball** (ballon entre les
pieds : il traverserait les jambes), **wall ball** et **pompe en équilibre au mur** (le mur n'est placé qu'à portée de
main), **gainage latéral**, **woodchop**, **Pallof**, **haussement d'épaules**, **traction scapulaire** (plan frontal,
rotation ou omoplates : le gréement de profil ne les porte pas). Ils restent sur leurs consignes écrites.

### C.3 Admission et verrou

- `illustration-admissions-lcl30.json` : cinq entrées, **chaînée** à l'admission L-CL-25 par son empreinte SHA-256,
  contrôlée au chargement (`IllustrationReview2027.effectiveEntries`) comme L-CL-25 : AUTHORED seulement, raison et date,
  et uniquement des exercices auparavant NONE ou LEGACY. Le snapshot L-CL-24 et l'admission L-CL-25 sont intacts.
- `authored-render-lock-lcl30.json` : 5 postures, 21 images ; le verrou historique est inchangé (un essai
  intermédiaire l'avait réécrit sur une compilation périmée ; il a été restauré depuis git avant toute publication).
  Le générateur accepte désormais `<fichier> <id…>` pour verrouiller une admission séparée.
- Revue : visuelle, par Claude, étape par étape contre le nom, les étapes et contrôles du catalogue et la vue de
  profil ; pas de contradicteur indépendant cette fois, pas de validation biomécanique professionnelle. Chaque entrée
  porte ses limites dans `issuesFr`.

### C.4 Fichiers

| Fichier | Nature |
| --- | --- |
| `exercise-visual-2027/.../MovementRhythm2027.kt` | nouveau, pur : rythme, libellés, note, points clés |
| `exercise-visual-2027/.../IllustrationReview2027.kt` | admission L-CL-30 chaînée |
| `exercise-visual-2027/src/main/resources/poses2027/{neutral_pullup,sumo_squat,face_pull,back_extension,slam_ball}.json` | postures, angles explicites (aucune résolution dans l'app) |
| `exercise-visual-2027/src/main/resources/illustration-admissions-lcl30.json` | admission |
| `app-ui/.../ExerciseDetails.kt` | `SketchCard(exerciseType)` : libellés, note de rythme, nature du dessin, points clés |
| Tests | `MovementRhythm2027Test` (3) ; `AuthoredRenderLock2027Test` (trois verrous) ; `ExerciseIllustration2027JourneyTest` (139 / 36) ; banc `ExerciseSheetCaptureTest` (face pull, slam ball, planche ; clair, sombre, 200 %) |

### C.5 Preuves

| Nature | Résultat |
| --- | --- |
| JVM `exercise-visual-2027` | 74/74 |
| Robolectric (`*ExerciseSheetCapture*`, `*ExerciseIllustration2027*`, `*VisualComponents*`, `*AnatomyMediaV2*`, `*ExerciseDetail*`, `*ExerciseExplorer*`, `*Pedagogy*`, `*GuideThumbnail*`, `*IllustrationAudit*`, `*GlobalSearch*`) | 51/51, 16 classes |
| Après fusion de Codex `37b4d4cb` | JVM `experience-2027` 398/398 ; `*ExerciseSheetCapture*`, `*ExerciseIllustration2027*`, `*SourcesCapture*`, `*HealthMeasuresCapture*` : 22/23, puis `ExerciseIllustration2027JourneyTest` relancé seul : vert. L'échec isolé (`newlyAdmittedDeadliftGuideIsAccessible`, vue 3D `m3d-canvas` pas encore montée) apparaît quand plusieurs bancs de rendu tournent ensemble ; ni ce lot ni Codex ne touchent la 3D |
| Planches | rendues par `AuthoredPreviews` (rapport sans écart bloquant, contrôles tenus) puis relues image par image |
| Galaxy, TalkBack réel, relecture professionnelle | non effectués |

### C.6 Raccords pour Codex

- `tools/check_lcl24_admission.py` décrit le snapshot L-CL-24 seul ; il était déjà en écart depuis L-CL-25 (134
  postures embarquées pour 80 historiques) et n'est pas modifié. À réaligner sur le registre effectif si Codex le garde
  dans une chaîne de contrôle.
- Un mur placé à distance (wall ball) et une colonne de câble hors du plan (Pallof, woodchop) seraient les deux
  capacités qui débloqueraient le plus d'exercices restants ; ce sont des demandes d'outil, pas des décisions.

---

## Lot C2 — deuxième lot d'illustrations : machines guidées et haltères

Base : branche à `fc8a4203` (lot C), Codex `f247d213` vérifié au départ et à la fin (fusion sans conflit). Registre :
**150 postures rédigées**, 5 guides, 14 anciennes planches, 32 exercices sans démonstration (avant : 139 / 21 / 36).

### C2.1 Onze postures

| Exercice | Avant | Étapes | Ce qui est dessiné et vérifié | Limite dite (`issuesFr`) |
| --- | --- | --- | --- | --- |
| Développé couché avec haltères | ancienne planche | 3 | bras allongés au-dessus de la poitrine ; haltères au bord de la poitrine ; avant-bras verticaux ; coudes vers les hanches ; dos à plat, pieds au sol | — |
| Presse à cuisses | aucune | 3 | dos et bassin au dossier ; genoux pliés jusqu'à la limite où le bassin reste posé ; plateau repoussé sans verrouiller | machine simplifiée, ni pile ni sécurités |
| Squat guidé à la Smith | aucune | 3 | barre sur les trapèzes, glissière verticale ; cuisses proches de l'horizontale ; buste maîtrisé ; nuque neutre | butées non dessinées |
| Squat à la machine hack | aucune | 3 | dos sur le dossier qui coulisse, épaules sous les coussins ; genoux fléchis pieds à plat | plateau horizontal : dossier dessiné à 22° |
| Curl incliné avec haltères | ancienne planche | 3 | épaules au dossier ; bras verticaux qui n'avancent pas ; coudes fléchis ; loupe de supination | — |
| Extension triceps buste incliné | ancienne planche | 3 | main libre au banc ; bras le long du tronc, immobile ; avant-bras allongé derrière | — |
| Thruster avec deux haltères | ancienne planche | 5 | haltères sur l'avant des épaules ; squat buste redressé ; impulsion ; bras et jambes allongés ; équilibre au-dessus du pied | — |
| Développé épaules à la machine | ancienne planche | 3 | dos au dossier ; poignées près des épaules ; poussée sur la trajectoire guidée | glissière devant le visage, coudes raccourcis |
| Développé à la machine | ancienne planche | 3 | dos au dossier ; poignées autour de la poitrine ; poussée devant soi ; pieds au sol | pile non dessinée |
| Curl au pupitre | aucune | 3 | arrière du bras posé, bras immobile ; coude allongé sans verrouiller, puis fléchi ; buste sans élan ; loupe de supination | pupitre dessiné comme un coussin rond |
| Redressement du buste sur GHD | ancienne planche | 3 | assis, pieds calés ; buste abaissé jusqu'à l'horizontale au plus ; retour assis ; nuque neutre | cadre du GHD non dessiné |

Écartés après essai : **tirage haltères poitrine sur banc** (le banc incliné de l'outil est un siège avec dossier, on
ne peut pas s'y allonger ventre contre). Restent sur l'ancienne planche ou sans démonstration, pour les raisons du lot C
(plan frontal, rotation, matériel absent : landmine, traîneau, corde, ergomètres, corde à sauter) : élévations
latérales, fentes latérales et cosaques, développé Arnold, écartés, soulevé à la trap bar, rameur, etc.

### C2.2 Outil : la glissière servie pour la première fois

La glissière du kit machines (`rail`, atelier L-CL-24) n'était utilisée par aucune posture. Ce lot l'emploie pour
cinq machines (plateau de presse, dossier de hack, barre de Smith, poignées de deux développés). Une seule retouche de
dessin : le dossier guidé (`to: shoulder`) est désormais tracé **derrière** le dos (`BACK_SHIFT`), sinon le tronc le
masquait et la figure semblait adossée au vide. Aucune posture admise auparavant n'utilise la glissière : le verrou
historique et ceux de L-CL-25 et du lot C sont respectés à l'identique (`AuthoredRenderLock2027Test`). Un corps
appuyé sur un dossier qui coulisse se déclare `back@rail` : l'outil ne lui demande alors pas de tenir en équilibre
sur ses pieds, comme pour un coussin.

### C2.3 Contrôle légende ↔ image

Chaque planche suit l'ordre des légendes de sa fiche. Un écart a été trouvé sur la fiche réelle et corrigé avant
publication : la presse commençait jambes allongées alors que sa légende d'étape 2 dit « Repousser le plateau » ; le
départ est désormais genoux pliés. Les cinq planches du lot C ont été revérifiées sur le même critère.

### C2.4 Admission, verrou, fichiers

- `illustration-admissions-lcl31.json` : onze entrées, chaînée à l'admission du lot C par son empreinte, mêmes
  contrôles au chargement ; `authored-render-lock-lcl31.json` : 11 postures, 46 images.
- `exercise-visual-2027/.../MachineKit2027.kt` (dossier guidé derrière le dos), `IllustrationReview2027.kt` (chaîne),
  `poses2027/*.json` (11, angles explicites), tests (`AuthoredRenderLock2027Test`, `ExerciseIllustration2027JourneyTest`
  150 / 14 / 32, `ExerciseSheetCaptureTest` + fiche de la presse).

### C2.5 Preuves

| Nature | Résultat |
| --- | --- |
| JVM `exercise-visual-2027` | 74/74 (dont les trois verrous antérieurs inchangés) |
| Robolectric (`*ExerciseSheetCapture*`, `*ExerciseIllustration2027*`, `*VisualComponents*`, `*AnatomyMediaV2*`, `*ExerciseDetail*`, `*ExerciseExplorer*`, `*Pedagogy*`, `*GuideThumbnail*`, `*IllustrationAudit*`, `*GlobalSearch*`) | 51/51, 16 classes ; chaque posture a le nombre d'étapes de sa fiche |
| Planches | `AuthoredPreviews` sans écart bloquant ni contrôle manqué, relues image par image |
| Galaxy, TalkBack réel, relecture professionnelle | non effectués ; revue visuelle par Claude seul |

### C2.6 Raccords pour Codex

- Le plus utile ensuite : un **plateau incliné** (hack squat, mollets), un **plan d'appui ventral** (tirage poitrine,
  leg curl incliné), le **landmine** et le **traîneau** dans le monde des postures rédigées (ils existent déjà dans les
  anciennes planches). Demandes d'outil, pas décisions.

---

## Lot D — illustrations restantes (mandat : les terminer toutes)

Point de départ (après C2) : 150 postures rédigées, 5 guides, 14 anciennes planches, 32 exercices sans démonstration.
Règle tenue jusqu'au bout : une posture n'est admise que si la vue de profil la montre fidèlement ; sinon l'exercice
garde son ancienne planche (si elle est juste) ou ses consignes écrites, avec une raison déclarée. Pas de 3D, de
vidéo ni d'anatomie inventées.

### D1 — omoplate mobile et mur généralisé (8 postures)

**Outil** (aucune image déjà admise ne change : les quatre verrous antérieurs sont respectés à l'identique) :
- **omoplate** : `scapulaUp` / `scapulaForward` par image, l'épaule se déplace par rapport au tronc (bornes −20..35 et
  −25..25 unités) ; contrôles possibles sur ces valeurs ; le test « deux images différentes » en tient compte ;
- **mur généralisé** : un mur à droite ou à gauche de la figure, placé par les parties qui s'y appuient
  (`near_toes@wall`, `near_heel@wall`…), ou posé à distance (`wall.offset`) ; chaque appui doit l'atteindre et rien ne
  doit le traverser ; un corps appuyé au mur n'a pas à tenir en équilibre sur ses seuls appuis au sol.
- La chaîne d'admissions est désormais une liste vérifiée maillon par maillon (empreinte, taille, AUTHORED, ancien
  statut NONE ou LEGACY).

| Exercice | Avant | Étapes | Limite dite |
| --- | --- | --- | --- |
| Haussement d'épaules avec haltères | aucune | 3 | omoplates non dessinées : l'épaule monte par rapport au tronc |
| Traction scapulaire | aucune | 3 | idem ; le corps remonte de quelques centimètres, coudes allongés |
| Pompes scapulaires (à quatre pattes) | ancienne planche | 3 | effet lu à la hauteur du thorax |
| Squat et lancer de ballon au mur | aucune | 4 | mur à distance de lancer ; cible non dessinée (hauteur selon la séance) |
| Équilibre sur les mains face au mur | aucune | 3 | ventre vers le mur, orteils au mur ; partenaire non dessiné |
| Marche au mur sur les mains | aucune | 4 | — |
| Pompes en équilibre au mur strictes | aucune | 3 | dos au mur, talons au mur ; support de tête non dessiné |
| Tractions en cycle butterfly | aucune | 4 | positions proches du kipping ; l'arc continu ne se voit qu'en mouvement |

Admission `illustration-admissions-lcl32.json` (8), verrou `authored-render-lock-lcl32.json` (8 postures, 35 images).
Preuves : JVM `exercise-visual-2027` 74/74 ; Robolectric illustration 51/51 (16 classes).

### D2 — accessoires dessinés (16 postures)

**Outil** : `Props2027` — le matériel sans modèle dans l'atelier est décrit par des formes simples (trait, courbe,
corde ondulée, tracé, disque, disque vu par la tranche, bloc, polygone, poignée) accrochées à des points nommés du corps
ou fixées au sol à la première image. Ce sont des **schémas** : seuls comptent les appuis déclarés `partie@accessoire`
(écart mesuré comme pour un support), la **barre rigide** (landmine, T-bar : longueur constante, la main décrit l'arc),
le **disque posé au sol** et le **bassin fixé sur la selle** (`pelvis@…`). Une image sans appui au sol peut déclarer sa
**hauteur d'envol** (`lift`) ; `dx` et `lift` peuvent être laissés au résolveur. Aucune image déjà admise ne change :
les cinq verrous antérieurs sont respectés à l'identique.

| Exercice | Avant | Étapes | Limite dite |
| --- | --- | --- | --- |
| Développé landmine | aucune | 3 | disque vu par la tranche ; ancrage sans support |
| Rowing T-bar | aucune | 3 | barre dessinée derrière les jambes (elle passe entre elles) |
| Poussée de traîneau | aucune | 3 | deux appuis du pas ; troisième étape = première |
| Tirage de traîneau à la corde | aucune | 3 | traîneau à courte distance ; images distinguées par la main avant |
| Corde à sauter | ancienne planche | 3 | de profil les deux brins se superposent |
| Double sous | ancienne planche | 3 | second passage suggéré en clair |
| Cordes ondulatoires | aucune | 3 | ondes schématiques ; profil au lieu de face |
| Montée de corde | aucune | 4 | hauteurs schématiques ; verrou réduit à l'appui du pied |
| Rameur | ancienne planche | 5 | rameur schématique |
| SkiErg | aucune | 4 | tour et poulie haute seulement |
| Air bike | aucune | 3 | pédalier et bras mobiles schématiques |
| Vélo facile | aucune | 3 | selle, guidon, pédalier (manivelle ≈ 17 cm) |
| Rowing poitrine en appui | ancienne planche | 3 | banc ventral schématique |
| Épaulé au médecine-ball | aucune | 4 | ballon juste devant les pieds plutôt qu'entre eux |
| Burpee par-dessus la barre | ancienne planche | 4 | disques techniques ≈ 25 cm ; demi-tour non montré |
| Soulevé à la trap bar | ancienne planche | 3 | seul le disque éloigné, derrière le corps ; poignées hautes |

Admission `illustration-admissions-lcl33.json` (16, chaînée à L-CL-32), verrou `authored-render-lock-lcl33.json`
(16 postures, 70 images).

### D3 — gestes de face et déclarations finales

Aucune figure de face n'est inventée : la figure est dessinée dans le plan sagittal, et un geste frontal ou en rotation
montré de profil serait faux. Chaque exercice restant a désormais une raison déclarée, vérifiée par
`IllustrationRegister2027Test` (une raison par exercice LEGACY ou NONE, aucune pour les autres), dans
`illustration-declarations-2027.json`, lisible par `IllustrationReview2027.declaredLimitFr`.

- **Ancienne planche de face gardée (7)** : élévations latérales (haltères, poulie), écarté à la poulie, développé
  Arnold, fente latérale, fente cosaque, glissés au mur — le geste est dans le plan frontal, la planche est juste.
- **Sans démonstration (15)** : écartés couché, pec deck, pec deck inversé, oiseau, abduction et adduction à la machine,
  planche latérale, cercles de bras (plan frontal) ; crunch à la poulie, chat-vache (le tronc rigide de la figure
  montrerait une flexion de hanche) ; ouverture thoracique, rotations 90/90, Pallof, bûcheron (rotation, traction
  latérale) ; get-up turc (six passages qui changent de plan).

Registre final : **174 postures rédigées, 5 guides, 7 anciennes planches, 15 sans démonstration** (201 exercices).
Preuves D2/D3 : JVM `exercise-visual-2027` 75/75 (verrous antérieurs inchangés) ; Robolectric illustration 50/51 en
passe groupée lancée en parallèle de la suite JVM — `VisualComponentsTest` en erreur de fil (`CalledFromWrongThread`),
puis 2/2 relancée seule : échec de charge, sans lien avec les images. Captures synthétiques, pas une preuve Galaxy.

Raccord possible pour plus tard, non fait ici : afficher la raison déclarée sous « démonstration retirée » dans la fiche.
