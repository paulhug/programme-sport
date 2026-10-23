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
