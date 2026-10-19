# HEALTH-2027 — l'univers Santé, de la synthèse à la preuve

> Branche `claude/v2-specialized-systems`, ouvert le 9 octobre 2026 (HEAD Work `5f28f61`, relu
> jusqu'à `45d73aa`). Écran : `app-ui/…/Health2027.kt` branché sur l'onglet Santé.
> Doctrine, architecture et contrat du moteur `:experience-2027` paquet `health`. Les garanties de
> données (archive chiffrée, révisions, corrections, couverture, lectures bornées) sont celles de
> Work et ne changent pas ; l'expérience précédente (accueil à tuiles, listes) est jetable.

## 1. Ce qui existe réellement (inventaire du 9 octobre)

**Archive.** Chaque enregistrement source (`RawHealthRecord`) garde sa clé opaque
(fournisseur · type · identifiant), son intervalle de mesure (`start`/`end`, décalages horaires
s'ils sont fournis), sa provenance (application productrice, appareil, fabricant, modèle, méthode
d'enregistrement), son instant d'import, ses champs SDK projetés. Les versions successives sont des
**révisions** (`history`, `historyRevisions`) ; une suppression source est une révision datée.
Mesure, modification source, détection et import sont quatre instants distincts.

**Valeurs scalaires** (`HealthDashboard.values`) — une valeur par champ reconnu, jamais un total
inter-sources ; regroupées en séries par *(métrique, unité, source)* :

| Famille | Métriques (unité) | Nature |
| --- | --- | --- |
| Sommeil | durée fournie (s) ; score Samsung (score Samsung) ; fenêtre coucher→réveil (s, **calcul**) | par nuit |
| Cardio | FC fournie (bpm) ; FC au repos (bpm, repos **déclaré par la source**) ; SpO₂ (%) ; pression systolique / diastolique (mmHg) | échantillons, quotidien, ponctuel |
| Récupération | VFC RMSSD (ms) ; température cutanée (°C, min/max source) ; température corporelle (°C) ; fréquence respiratoire (resp/min) ; score d'énergie Samsung | quotidien / ponctuel |
| Activité | pas (intervalle source) ; énergie active / totale (kcal, intervalle source) | intervalles |
| Corps | poids (kg) ; masse grasse (%) ; muscle squelettique, masse maigre, eau corporelle (kg / L) | ponctuel |
| Nutrition | eau (L) ; énergie alimentaire (kcal) | enregistrements |

**Séries fines** : FC, vitesse, puissance, cadence, température cutanée, altitude dans les
enregistrements à échantillons (`samples`, `SERIES_DATA`) ; lues seulement par fenêtres ≤ 25 h
(`readHealthMetricWindow`) ou agrégées par jour en flux (`readHealthMetricAggregation` : nombre,
somme, vrais extrêmes, dernière valeur — jours vides **absents**, jamais zéro).

**Épisodes** (`HealthEpisodes.build`) : nuits et activités issues des enregistrements de sommeil et
d'exercice ; **identité multi-source** (`EventIdentityResolver` : une sortie vue par la montre et
par Health Connect est *un* événement, observations conservées, décision personnelle possible) ;
métriques canoniques choisies sans moyenne (`EventMetricResolver`, alternatives et conflits
gardés) ; mesures rattachées par inclusion temporelle (association, jamais causalité).
**Sommeil** (`HealthEpisodes.sleep`) : phases reçues (éveil, paradoxal, léger, profond, sommeil,
hors du lit), une seule chronologie source choisie par couverture cohérente, totaux seulement si
les phases ne se chevauchent pas, réveils comptés comme transitions, avertissements (phase
inconnue, chronologie partielle, plusieurs chronologies).

**Corrections personnelles** (`HealthCorrections`) : exclusion d'une mesure, choix de source par
métrique, rapprochement d'événements ; elles suivent les révisions et ne transfèrent jamais un
choix à une autre source. **Couverture** (`HealthCoverage`) : jours et familles réellement reçus
par canal et producteur, état de lecture (aucune, en cours, partielle, erreur, exhaustivité non
vérifiable) ; une limite invalide les absences et les totaux.

**Lectures existantes** : tableau de bord par jour (`readDashboard`, valeurs, épisodes,
descripteurs, `limited`), fenêtre fine, agrégation journalière, signaux du jour
(`readTodayHealthSignals`), couverture, source brute (`source(revision)`), historique des
révisions, corrections, recherche globale (dates source). Confidentialité : `HealthWindowPrivacy`.

## 2. Doctrine

1. **Absence ≠ zéro ; inconnu ≠ mauvais.** Un jour sans mesure n'a pas de barre ; il a une place
   vide marquée. Une valeur non interprétable n'est ni zéro ni « faible ».
2. **Chaque valeur montrée est une observation réelle ou un calcul nommé.** Un calcul dit sa
   règle (« moyenne des 12 mesures reçues ») et garde l'accès à ses observations.
3. **Une source par série.** Jamais de moyenne entre producteurs ; plusieurs sources sont des
   séries distinctes, comparables côte à côte, et un événement vu deux fois compte une fois.
4. **Précision de la source, pas plus.** Aucune décimale inventée ; un calcul a au plus une
   décimale de plus que ses mesures, et le dit.
5. **Pas de score, pas de diagnostic.** Les scores fournis par une source sont attribués (« score
   Samsung ») ; Programme Sport n'en fabrique aucun. Une valeur peut être **inhabituelle par
   rapport à vos observations** seulement si c'est démontrable, et la phrase le démontre
   (« plus haute que 27 de vos 30 mesures précédentes »). Aucune cause, aucune alerte clinique.
6. **De la synthèse à la preuve en quatre gestes au plus** : accueil → famille → métrique/période →
   point → source originale (et ses révisions, ses corrections).
7. **Le graphe est un instrument.** Toucher, glisser, changer d'échelle, comparer, inspecter ;
   chaque geste a un équivalent accessible ; le mouvement explique un changement, jamais
   permanent ; en mouvement réduit, état final immédiat et même information.
8. **Lire peu, calculer hors du fil principal.** Aucune lecture de plusieurs années pour dessiner
   six pixels : agrégats journaliers, fenêtres bornées, niveaux de détail, résultat « limité »
   affiché comme tel plutôt qu'un total partiel.

## 3. Grammaire graphique (une seule pour toute la Santé)

| État | Marque | Mot |
| --- | --- | --- |
| **Observé** | point plein ; segment plein entre deux observations rapprochées | — |
| **Absent** | rien n'est tracé ; bande neutre sur la durée, emplacement vide pour un jour | « aucune mesure » |
| **Partiel** | contour sans remplissage (jour en cours, nuit sans phases complètes, lecture limitée) | « en cours », « partiel » |
| **Calculé** | trait plus fin, teinte atténuée, suffixe | « · calcul » |
| **Résumé source** | crochet / pastille carrée | « résumé fourni par … » |
| **Corrigé (exclu)** | non tracé, compté en note, accès aux corrections | « exclue par vous » |
| **Révisé** | anneau au point inspecté, versions listées | « révisée le … » |
| **Autre source** | autre forme de marque (cercle / carré / losange), légende nommée | nom du producteur |
| **Inhabituel** | rien de rouge : un repère neutre et la phrase de comptage | « inhabituel pour vous » |

La couleur n'est jamais seule porteuse : forme, contour et texte disent l'état ; TalkBack lit le mot.

## 4. Architecture de navigation

```
Santé (accueil vivant) ───────────────────────────────────────────────
│ En-tête : date, dernière réception, état de lecture des sources
│ Objets du jour (seulement s'ils existent) : Nuit · Cœur · Mouvement · Corps · Récupération
│ Ce qui a changé (inhabituel démontrable, nouvelles mesures reçues)
│ Ce qui manque (familles silencieuses depuis N jours, lecture partielle/erreur)
│ Familles · Toutes mes données · Sources et couverture
├─ Sommeil : nuits (balayage), hypnogramme reçu, durée fournie vs fenêtre, régularité, tendance
│  └─ Nuit : nuit par nuit (‹ › datés par le réveil ; nuit non reçue ≠ nuit sans sommeil ; rien
│            avant l'archive), phases lues à l'ouverture, cœur pendant la nuit, sources
├─ Cardio : FC au repos (journalier + plage habituelle), FC d'une journée (courbe + répartition
│           des observations), SpO₂, tension (paires sys/dia), VFC
├─ Activité : pas par jour (jours absents, jour en cours partiel), séances dédoublonnées, énergie
│  └─ Séance : durée (intervalle source ≠ durée déclarée), distance, allure (calcul), énergie
│              déclarée, sources rapprochées ou non, cœur pendant la séance (aucune zone ni effort
│              déduits), sources et corrections → enregistrement original
├─ Corps : poids et composition, unités séparées
├─ Récupération / Nutrition : si présentes
└─ Métrique (universelle) : période ‹ › et échelle (jour, semaine, mois, 3 mois, année, tout),
   graphe propre à la nature, inspection d'un point, comparaison à la période précédente,
   plage habituelle, observations → source brute → révisions → corrections
```

Le retour conserve le contexte (famille, période, point inspecté). L'Assistant reçoit le contexte
explicite d'une métrique sur demande (« Comprendre avec l'Assistant »), jamais implicitement.

## 5. Moteur (`com.programmesport.experience.health`, Kotlin pur)

Aucune lecture de stockage, aucun Android : des valeurs de Work (`HealthDashboardValue`,
`HealthMetricDayAggregate`, épisodes traduits) entrent, des **scènes** sortent (positions 0–1,
étiquettes françaises, descriptions accessibles). Un écran ne calcule rien.

| Fichier | Rôle | Règles portées |
| --- | --- | --- |
| `HealthCatalog` | Nature de chaque métrique (`SAMPLES`, `DAILY_VALUE`, `SPOT`, `INTERVAL_QUANTITY`, `SOURCE_SCORE`, `CALCULATED_DURATION`), famille, précision, unité française | jamais plus de décimales que la valeur ; calcul = une décimale au plus, dit comme tel ; inconnue → mesure ponctuelle, visible |
| `SeriesComposer` (`HealthSeries`) | Série d'une source sur une fenêtre | lacunes intérieures, de tête (bornée au début de l'archive) et de queue ouverte ; tranche dense → plage min–max de **vraies** observations ; plage habituelle (IQR, ≥ 8 précédentes) ; inspection/pas à pas sur une observation réelle |
| `DailyComposer` (`HealthDaily`) | Jours civils (fuseau, changement d'heure) | somme d'intervalles (quantité) ≠ dernière mesure ≠ moyenne d'agrégat, chaque genre nommé ; absent ≠ zéro ; jour en cours partiel (quantités seulement) ; **avant l'archive : ni absent ni hachuré** |
| `SleepComposer` (`HealthSleep`) | Nuits datées par le réveil, hypnogramme reçu, régularité 18 h → 14 h, tendance | durée fournie ≠ fenêtre ; phases **non lues** ≠ phases **absentes** ; nuit vue par plusieurs sources que Work n'a pas rapprochées = un seul emplacement, l'autre source dite (`alsoFr`) ; score Samsung attribué à Samsung |
| `CardioComposer` | Journée cardiaque, répartition des **mesures** (pas du temps), tension | contexte reçu (nuit, séance) en fond, jamais une cause ; systolique/diastolique appariées par enregistrement, jamais par proximité |
| `ActivityComposer` | Séances, semaines | allure = calcul ; durée déclarée ≠ intervalle ; séance reçue de deux sources non rapprochées comptée une fois |
| `HealthHomeComposer` | Accueil | objets seulement s'ils existent ; changements = comptages démontrables (« plus haute que 27 de vos 30 mesures précédentes ») ; silences mesurés par la cadence propre de chaque série ; aucun score global |
| `FamilyComposer`, `MetricDetailComposer`, `HealthNav` | Univers par famille, détail universel, pile de lieux | une section par source (jamais fusionnées) ; la nature choisit le graphe ; comparaison à la période précédente sans jugement ; pile bornée (24) et sauvegardable sans valeur de santé, décodage tolérant |

## 6. Lectures (`app-ui` · `HealthReading2027`)

Uniquement les lectures existantes de Work ; aucune requête de stockage nouvelle.

| Lieu | Lecture | Borne |
| --- | --- | --- |
| Accueil | `readDashboard` 35 jours + phases de la dernière nuit + `readStatus` (couverture) | refus en bloc si dense (aucune synthèse partielle) |
| Famille | `readDashboard` période + ≥ 60 jours précédents (plage habituelle) | semaine, mois, 3 mois |
| Métrique · jour | `readHealthMetricWindow` (≤ 25 h) ; si trop dense : **tranches** 6 h / 1 h / 15 min lues seules | jamais un aperçu partiel de la journée |
| Métrique · semaine → 3 mois | `readDashboard` (période + précédente) ; mesures fines → agrégats | |
| Métrique · année, tout | `readHealthMetricAggregation` (jours calculés en flux, extrêmes réels) | ≤ 3661 jours, sinon refus |
| Nuit | `readDashboard` sur deux jours + **phases** : `data.current` limité aux types sommeil, fenêtre commune des sources de la nuit | les synthèses de Work sont compactes et **ne transportent pas les phases** |
| Recherche | `readDashboard(query)` sur la plage datée de la phrase (« vélo mars 2024 ») ou tout l'historique | refus en bloc si trop large ; requête gardée au retour |

## 7. Écran Compose (`Health2027.kt`, `HealthCharts2027.kt`)

- **Pile de lieux** `HealthNav` dans `rememberSaveable` : identifiants de métrique (métrique, unité,
  clé de source), dates, identifiant de point ou de nuit — **jamais une valeur de santé** ; profondeur
  bornée à 24 ; ligne illisible → accueil. État de défilement par lieu (`SaveableStateHolder`).
  Nuit par nuit et séance : la nuit voisine **remplace** la page (`swap`), le retour ramène donc
  au sommeil, pas à travers chaque nuit parcourue ; une séance s'ouvre depuis la famille, l'accueil,
  la recherche ou le contexte d'une journée cardiaque.
- **Lectures** mises en cache pendant la visite (8 lieux + 64 nuits), effacées après une correction
  ou un retour dans l'app après plus de 2 minutes ; scènes calculées hors fil principal.
- **Ouverture depuis Aujourd'hui** : `initialMetricKey` + `metricRequest` numéroté — la même métrique
  rouverte à chaque demande, jamais à une simple recréation.
- **Minuterie** d'une minute seulement au premier plan (`repeatOnLifecycle(RESUMED)`).
- **FLAG_SECURE** acquis pendant toute la présence de l'univers (`HealthWindowPrivacy`).
- **Accessibilité** : chaque graphe a une description et des actions « mesure précédente / suivante »
  (« jour … », « nuit … » pour les durées et la régularité du sommeil, qui partagent la nuit choisie) ; la lecture exacte est un seul nœud annoncé (`liveRegion`) ; valeurs en un seul texte ;
  cibles ≥ 48 dp via les composants Material ; mouvement : révélation unique des graphes et glissement
  directionnel entre lieux (plus précis → par la droite, retour → par la gauche ; une autre période ou la
  nuit voisine ne glisse pas), état final immédiat en mouvement réduit ; aucune information seulement animée.
- **Capacités conservées** de l'ancien écran (supprimé) : recherche globale, épingles
  `dashboard_favorites`, fenêtres fines, agrégats, preuve de chaque point, épisodes et corrections
  (`HealthEpisodeBrowser`), enregistrement original (`SamsungRecordDetail`), couverture, archive,
  sources, « Comprendre avec l'Assistant » (contexte de métrique explicite).

## 8. États difficiles → où ils sont prouvés

| État | Preuve |
| --- | --- |
| Aucune donnée / une seule mesure / très clairsemé | moteur (`emptyAndLimitedHomesAreHonest`, `emptySeriesSaysSoAndSparseSeriesInventsNoGapCadence`) ; prototype « vide », « une seule mesure » |
| Très dense / historique énorme | 150 000 mesures → ≤ 240 points réels (moteur `aHugeHistoryNeverDrawsMoreThanTheBudgetAndKeepsExtremes`) ; lecture trop dense → refus en bloc puis tranches (écran) |
| Plusieurs années / tout l'historique | agrégats année/tout ; jours avant l'archive ≠ absences (moteur `daysBeforeTheArchiveBeginsAreNotAbsences`) ; parcours `allHistoryHasNeitherPreviousWindowNorComparison` |
| Changement d'heure | moteur `daylightSavingDaysKeepTheirOwnValues` (25 octobre 2026) |
| Plusieurs sources | sections séparées ; nuit/séance de deux sources non rapprochées comptée une fois (moteur) |
| Nuit non reçue entre deux nuits | « Aucune nuit reçue … rien n'a été transmis », jamais une nuit courte ; ‹ bloqué au début de l'archive (parcours `nightsFollowEachOtherByWakeDayAndAMissingNightIsNotANightWithoutSleep`) |
| Nuit choisie dans un graphe de sommeil | lecture exacte (durée fournie et sa source, fenêtre, ou « aucune nuit reçue ») puis « Ouvrir » (moteur `eachNightOfTheSleepChartsReadsExactlyAndANightAfterMidnightKeepsItsEve`, parcours `aNightChosenOnTheDurationsChartReadsExactlyAndOpens`) |
| Fenêtre très courte (séance, zoom 15 min) | repères en minutes (moteur `shortWindowsAreGraduatedAtTheScaleOfTheirMinutes`) ; cœur d'une séance sans zone ni effort (parcours `aSessionOpensOnItsOwnPageWithTheHeartMeasuredDuringIt`) |
| Corrigé (exclu) | lecteurs de Work (`detailReaderNeverConverts…`, `excludedOriginalAliases…`) ; épisodes corrigés via le navigateur d'épisode |
| Révisé, source retirée | révision portée par chaque valeur ; une nuit disparue (corrigée, rapprochée, retirée) → « Nuit introuvable », originaux dans Toutes mes données |
| Période partielle | journée en cours, lecture limitée (moteur) |
| Import récent de mesures anciennes | moteur (`aLateImportOfOldMeasuresLandsOnItsMeasureDateNotOnToday`) |
| Unité inutilisable | lecteur de Work (`unknownSkinSeriesUnit…`) : jamais un zéro |
| Provenance absente/incomplète | moteur `missingProvenanceStaysVisibleAsSuch` (« Producteur non fourni ») |

## 9. Preuves de ce lot

- Moteur : **64 tests** JUnit verts (`ONLY=experience-2027 tools/v2/harness.sh test`).
- Écran : **15 parcours** `Health2027JourneyTest` verts sur Compose desktop avec les vrais lecteurs de
  Work (`tools/v2/compose-check/compose-check.sh journeys`) ; types de toutes les sources Santé vérifiés
  (`… types`) ; captures clair/sombre (`… render`). **Pas** une compilation Android ni Robolectric.
- Contrôles du dépôt : `check_compose_imports`, `check_sealed_when`, `check_duplicate_types`,
  `check_internal_exposure`, `check_destinations`, `check_modal_routes` OK.
- Prototype : `tools/v2/health2027/build_health.sh` (fixtures **DÉMO** uniquement).

## 10. Besoins plateforme (contrat de besoin pour Work, non implémenté côté Claude)

> **2026-10-09 — réponse Work `c504c87`** : les six besoins ci-dessous ont reçu une primitive
> candidate ; arbitrage et usage prévu dans [CLAUDE-WORK-RELAYS](CLAUDE-WORK-RELAYS.md)
> (001–004 adoptés, 005 adapté, 006 fermé). Branchement dans les écrans à la prochaine fusion.

1. **Phases dans les synthèses** — aujourd'hui une lecture détaillée par nuit affichée (≤ 7 à la fois).
   Utile : un résumé compact par nuit (totaux par stade + chronologie compressée) dans la projection.
2. **Quantités par intervalle** — le total d'un jour additionne les intervalles reçus ; Work est le seul
   à pouvoir vérifier le recouvrement d'intervalles d'une même source. Utile : un indicateur
   « recouvrement possible » par jour, ou un total vérifié.
3. **Mesures exclues** — compter, par fenêtre, les points exclus par l'utilisateur pour dire « n mesures
   exclues par vous » sans relire les corrections dans l'écran.
4. **Révisions** — un marqueur « valeur révisée » sur `HealthDashboardValue` pour la grammaire « révisé ».
5. **Identité des épisodes** — l'écran compte une fois deux nuits/séances qui se recouvrent à ≥ 50 % et
   le dit ; si `identityCandidates` exprime déjà « candidates non rapprochées », Claude préfère s'y appuyer.
6. **Index « dernière valeur par série » / résumé journalier** — l'accueil relit 35 jours à chaque
   ouverture de l'onglet ; un index rendrait l'accueil instantané sur de grosses archives.

## 11. Ce que Work doit valider (Android réel, Galaxy)

- Compiler `:app-ui` (BOM 2026.09) ; exécuter `Health2027JourneyTest` (15 parcours, dont nuit par
  nuit, page de séance, nuit choisie dans les durées), `PrivacySurfaceLifecycleTest`,
  `AssistantContextRestoreTest`, les tests restants de `HealthMetricV2JourneyTest` et
  `HealthMetricAggregationJourneyTest` ; `HealthProductJourneyTest` est remplacé.
- Intégration : `MainActivity` porte côté Claude `healthMetricRequest` (onglet Santé, `SportApp`) ;
  les hunks Work `ed3ecde` (imports, `onCreate`, `LiveScreen`) sont disjoints — à confirmer à la fusion.
- Galaxy : FLAG_SECURE sur tous les lieux Santé (Recents, capture) ; TalkBack sur les graphes
  (actions « mesure / jour / nuit précédente ou suivante », lecture exacte annoncée) ; grand texte ;
  mouvement réduit (aucun glissement entre lieux) ; thème sombre.
- Gestes sur téléphone : un graphe se glisse horizontalement **dans** une page qui défile
  verticalement — vérifier qu'un défilement vertical commencé sur un graphe défile la page, et qu'un
  toucher sur « Durées » ou « Régularité » choisit une nuit sans ouvrir la ligne de nuit voisine.
  Le banc desktop ne le prouve qu'avec l'horloge automatique des parcours (le rendu à horloge
  manuelle passe par l'action d'accessibilité).
- Performances réelles (SQLCipher, archive de plusieurs années) : ouverture de l'accueil (35 jours),
  famille 3 mois (≈ 182 jours lus), mois de FC fine en agrégats, lecture des phases d'une nuit,
  mémoire du cache de visite. Les 761–925 ms du test « 150 000 mesures » sont une JVM de
  développement, **pas** une mesure Galaxy.

## 12. Clôture du chapitre (2026-10-09, HEAD Work `ed3ecde`)

Relu avant de quitter Santé : 64 tests moteur et 15 parcours desktop verts au HEAD `4bafe76` ;
textes affichés relus (aucune phrase ne qualifie une mesure de bonne, mauvaise, normale ou à
risque ; « exact » ne désigne que la valeur reçue). Les besoins §10 sont les relais
`CW-HEALTH-001` à `006`, la validation §11 est `CW-HEALTH-007` dans le
[registre des relais](CLAUDE-WORK-RELAYS.md) ; aucun n'est bloquant pour l'Experience. Santé n'est
rouverte que pour un défaut réel, une primitive Work nouvelle ou un gain démontré.

## 13. Historique long : des années aux jours (recette Galaxy 0.46, 2026-10-11)

Sur le Galaxy, « fenêtre trop dense » apparaissait dès quelques mois : la longue période était
refusée au lieu d'être lue à une échelle plus large. L'historique (`experience/health/HealthHistory.kt`,
écran `HealthHistory2027.kt`, relais **CW-HEALTH-008**) la lit par **années, mois ou jours** :

- **Échelle conseillée** selon la période (≤ 62 jours : jours ; ≤ 36 mois : mois ; au-delà : années) ;
  une échelle qui ferait plus de 120 colonnes est désactivée **et dit pourquoi** (« 2 841 jours :
  choisissez d'abord une période plus courte ») — jamais un refus muet.
- **Descendre et remonter** : une année s'ouvre sur ses mois, un mois sur ses jours, un jour sur sa
  journée (vue Jour existante) ; fil d'Ariane « Tout l'historique › 2024 › mars 2024 » ; « Ouvrir »,
  double toucher ou pincer pour agrandir descend, pincer pour réduire remonte.
- **Une source à la fois** (la plus fournie d'abord, puces pour les autres) : jamais de moyenne entre
  producteurs.
- **Ce qu'une colonne montre dépend de la nature** : une mesure (FC, poids, VFC, sommeil…) → plage
  minimum–maximum et moyenne des mesures ; une quantité par intervalle (pas, énergie, eau) →
  **moyenne journalière des totaux journaliers vérifiés** seulement ; sans ces totaux, la colonne dit
  « N intervalles reçus ; total non vérifié à cette échelle » et rien n'est tracé.
- **Une période sans mesure est un vide dit** (« 2023 : aucune mesure de cette source », tiret au
  pied de la colonne), jamais un zéro ; la couverture est écrite (« Mesures sur 41 mois des 60 ·
  18 420 mesures · 2 sources, montrées séparément ») ; un résumé nomme la moyenne la plus basse et
  la plus haute et la dernière mesure, sans tendance inventée.
- **Une période pas encore relue n'est pas un vide** (CV-SANTE-5, 2026-10-18) : « Août 2026 : pas encore
  relu depuis Samsung Health direct (rattrapage en cours) », « Avant le 18 septembre 2026 : non lisible
  sans l'autorisation d'historique Health Connect » ; contour pointillé, sans tiret ; couverture « Mesures
  sur 41 mois des 60 · 3 mois pas encore relus » ; « Rattraper cette période » ouvre « Sources et
  imports » sur le bloc du canal. Les plages viennent du plan de rattrapage (`HealthSync.unreadSpans`) ;
  Work fournit la correspondance source → canal.
- **Lecture** : progression réelle (« 184 250 enregistrements parcourus… ») ; un refus de la
  plateforme (archive modifiée pendant la lecture, ou budget dépassé — les deux causes sont dites)
  propose « Réessayer » et « Échelle plus large ». Une panne n'est pas un changement d'archive
  (CV-SANTE-11) : « Lecture impossible : l'archive locale n'a pas pu être lue. Rien n'a été effacé. »,
  avec « Réessayer ».
- **Entrées** : la page d'une mesure (« Tout l'historique, par années et mois »), et l'état « trop
  dense » d'une longue période, qui devient « Cette période se lit par mois ou par années ». Les deux
  n'apparaissent que si l'hôte fournit la synthèse (`Health2027(openHistory = …)`).

Preuves : `HealthHistoryTest` (4), `HealthHistory2027JourneyTest` (2, Compose desktop), parcours
`Health2027JourneyTest` inchangés (15), captures (`HistoryRender`). Non vérifié ici : la synthèse
réelle de Work sur l'archive privée, Robolectric, Galaxy.

## 14. Synchronisation lisible (recette Galaxy 0.46, WC-G46-SYNC-01, 2026-10-11 ; réécrit le 2026-10-18)

État : **conçu et codé par Claude** ; réconcilié le 18 octobre 2026 avec la version Work de `HealthSync.kt`
(`15a15423`), sans fusion ([CONVERGENCE-EXPERIENCE-20261018](CONVERGENCE-EXPERIENCE-20261018.md)
CV-SANTE-4, 6 et 7) ; compilation Android, Robolectric et Galaxy : Work (CW-HEALTH-009, CW-HEALTH-011).

**Ce qui a changé, et pourquoi.** Cette section promettait une confirmation « toujours demandée, jamais
automatique » et écartait « la confirmation automatique après consentement ». C'est dépassé : PROJECT-LAWS
dit que « la synchronisation automatique peut conserver le périmètre explicitement autorisé », et deux canaux
le font déjà à l'ouverture de leur écran (Samsung Health direct, Health Connect · archive multi-sources). Le
comportement était conforme ; seuls les mots étaient faux. Rien n'est affaibli : on dit le vrai.

En tête de « Données et sources » (`SyncHubScreen`), `HealthSyncOverview2027` dit l'histoire d'une
synchronisation Health Connect en une page, à partir des faits déjà tenus par la plateforme
(`HealthAutoState`, `HealthAccess`, aperçu manuel) — moteur pur `HealthSync` :

- **Où l'on en est**, en une phrase : « 12 éléments attendent votre confirmation. », « Lecture aboutie ·
  hier à 23:04. Aucun nouvel élément n'a été confirmé dans le journal par cette lecture. », « Aucune
  lecture réussie depuis 9 jours. », « Sommeil quotidien : autorisation retirée, plus lu. », « Lectures
  automatiques en pause : rien n'est relu sans vous. », « Dernière lecture interrompue ; nouvel essai
  prévu aujourd'hui à 15:00. », « Rien n'est lu depuis Health Connect : aucune donnée n'y est autorisée. »
- **Une lecture qui n'aboutit plus se voit** (règle de L-CL-15, reportée) : lectures automatiques actives
  et plus de 36 h sans réussite, ou des tentatives sans aucune réussite, la carte dit « Aucune lecture
  réussie depuis 9 jours. », prend la teinte problème, se déplie et propose « Relire maintenant ». Une
  catégorie retirée ne cache plus cette ancienneté. Des réglages tout juste enregistrés, sans tentative
  ni réussite, ne sont pas encore un problème (« Réglages enregistrés »).
- **Les quatre étapes** en frise verticale — lecture (« aboutie », jamais une confirmation), aperçu
  (chiffré sur le téléphone), **votre confirmation : « demandée à chaque aperçu, sauf pour la
  synchronisation à l'ouverture que vous avez autorisée »** (l'exception n'est dite que si une
  synchronisation à l'ouverture est autorisée), journal (« fait » seulement pour une confirmation
  enregistrée, `confirmedAt` ; sinon « non indiqué ») — chacune dite « fait / à vous / en attente /
  bloqué / non indiqué » en mots et en signe.
- **L'action utile maintenant** (vérifier l'aperçu, lire maintenant, relire, reprendre, revoir les
  autorisations), puis les faits : données autorisées, voulues mais non autorisées, arrière-plan.
- **Ce qui ne se fait jamais**, en tête : « Rien n'entre dans votre journal sans votre accord : un aperçu
  à confirmer, ou la synchronisation à l'ouverture autorisée pour une sélection précise. Une lecture
  incomplète attend toujours votre vérification. » Puis : une absence n'est ni un zéro ni une
  suppression ; une correction source arrive comme une révision datée ; rien n'est envoyé à un serveur.
- **Le canal est nommé** : ces faits ne portent que sur Health Connect. La carte dit « Health Connect non
  connecté » (et non « Santé non connectée ») ; elle ne s'affiche pas sur l'accueil quand Samsung Health
  direct a des données ou une synchronisation à l'ouverture active (`SyncGlance.onHome`).
- **Arrêter : trois choses différentes**, un sélecteur ; chacune liste ce qui change (×) et ce qui
  reste (✓) **avant** le bouton. *Pause* : lectures automatiques arrêtées, autorisations, aperçu et
  journal gardés. *Déconnecter* : autorisations retirées, lectures désactivées, **aperçu non confirmé
  abandonné** (comme `HealthImporter.disconnect`), journal gardé. *Effacer* : le journal local
  **entier** (pas seulement la santé), autorisations et source inchangées — **aucun bouton ici** :
  Réglages, avec sa confirmation protégée ; une seule copie importée se retire ligne par ligne.

**La synchronisation à l'ouverture, dans ses écrans** (mots tenus par `HealthSync`, reportés par Work) :
- case des écrans d'import : « Après cette confirmation, lire à chaque ouverture de cet écran (au plus
  toutes les 15 min) ces familles, du 1 janvier 2024 jusqu'à aujourd'hui, et les conserver sans nouvel
  aperçu. Une lecture incomplète attendra votre vérification. » (`openingSyncConsentFr`, date choisie) ;
- boutons du centre, quand elle est active : « Samsung Health direct · synchronisation à l'ouverture
  activée », « Health Connect · imports et synchronisation à l'ouverture » (`channelEntryFr`) ;
- « Mes données » : « Vos données conservées. À l'ouverture, la synchronisation que vous avez autorisée
  lit les derniers jours (dernière lecture : aujourd'hui à 09:12). » (`myDataFr`) ;
- sous-texte d'un bouton de rattrapage : « Entre dans votre journal sans nouvel aperçu, comme la
  synchronisation que vous avez autorisée. » (`CATCH_UP_NOTE_FR`).

Le coup d'œil de l'accueil ne parle pas du rattrapage : les trois champs `backfill*` de `SyncFacts` sont
retirés. Le rattrapage a son propre bloc (`HealthSync.catchUp`, CV-SANTE-7 : « Lu et conservé », « Reste
à relire », « Non lisible », jamais « curseur » ni « tranche »).

Aucune politique nouvelle : la conservation sans aperçu n'existe que pour la sélection autorisée, une
lecture incomplète attend toujours votre vérification, pas de rétention inventée (WC-SEC-O2 reste au
propriétaire). Preuves : `HealthSyncTest` (37, JVM), `HealthSync2027JourneyTest` et
`HealthSyncGlance2027JourneyTest` (Robolectric). Ni Galaxy, ni recette.

## 15. Le brief (recette Galaxy 0.46, WC-G46-HEALTH-01, 2026-10-11)

État : **conçu et codé par Claude**, raccordé dans `Health2027` (accueil) ; hôte : CW-HEALTH-009.

Sous le titre de l'accueil Santé, `HealthBrief2027` (moteur `HealthBrief`) : un court texte **daté**
(« Ce matin · vendredi 9 octobre, 09:30 ») qui suit l'heure — **matin** : la nuit, le cœur, la séance
récente ; **après-midi** : le mouvement en cours, la séance, la nuit ; **soir** : la journée, la séance,
le cœur. Il ne lit que la scène d'accueil déjà composée : faits sourcés, changements démontrables
**rattachés à leur ligne** (« FC au repos 58 bpm, aujourd'hui à 06:54 (Samsung Health) — plus haute que
27 de vos 30 mesures précédentes »), au plus deux autres écarts ; « Les écarts sont comparés à vos
propres mesures récentes, sans autre conclusion », dit une fois. **Au plus une ouverture**, facultative
et toujours vers du réel : « Voir vos nuits » (une nuit hors de vos habitudes, sans dire si c'est bien
ou mal), « Voir la récupération » (un signal cardio ou de récupération hors habitudes, « sans cause
connue ici »), « Ouvrir « Mobilité et contrôle » » (après une séance, l'après-midi ou le soir, si l'hôte
sait ouvrir la séance type). Aucun score, aucune cause, aucun diagnostic ; « pas un avis médical ».
Rien reçu ou lecture limitée : pas de brief (l'accueil dit déjà pourquoi). **Aujourd'hui** n'en reçoit
pas de copie : pas de surcharge, ses « Signaux reçus » restent la synthèse discrète.

Preuves : `HealthBriefTest` (4) sur les fixtures synthétiques, `HealthSync2027JourneyTest` (brief daté,
ouverture transmise), parcours Santé existants inchangés (17/17 au banc desktop).
