# CLAUDE ↔ WORK — registre d'alignement

> Registre tenu par Claude sur la branche `claude/v2-specialized-systems`, en application du
> protocole de [docs/CLAUDE-PARALLEL-V2.md](../CLAUDE-PARALLEL-V2.md). Il dit, à chaque lot, quel
> HEAD de Work a été lu, quels fichiers de Work fixent les « dimensions » des sous-systèmes
> Claude, et ce qui a dû être adapté **dans la branche Claude**.
>
> Claude ne pousse jamais sur `chatgpt/samsung-health-android-043`, ne fusionne rien dans cette
> branche et ne corrige pas les fichiers de Work. Un problème vu chez Work est consigné ici.

## Surface de contrat surveillée chez Work

Un changement de l'un de ces fichiers chez Work peut rendre un sous-système Claude incompatible.
`tools/v2/alignment_check.py` liste mécaniquement ceux qui ont changé entre le dernier HEAD observé
et le HEAD courant (lecture seule, aucun effet sur la branche Work).

| Fichier Work | Ce qu'il fixe pour Claude | Sous-système |
| --- | --- | --- |
| `domain-model/.../BodyLocation.kt` | zones legacy (`epaule`…`avant_bras`, `other`), côtés, vues, `affects`, `restrictionScope` | A — pont legacy |
| `domain-model/.../Model.kt` (`Pain`, `Exercise`, `Technique`, `GuideSource`, `DoseReference`) | champs persistés d'une douleur ; fiche technique ; tempo prescrit | A, B |
| `content/src/main/resources/base-fr.json` | 201 identifiants d'exercices, `zones`, `equipment`, `type`, `technique`, `illustration` | A (mapping), B |
| `engine-core/.../PainPhrases.kt`, `PainTriage.kt` | vocabulaire texte → zone legacy, triage | A — lexique |
| `engine-core/.../AnatomicalLoad.kt` | charge logicielle par zone legacy | A — surbrillance |
| `app-ui/.../BodyMap.kt` | sélection actuelle (repères ronds), testTags `body-*` | A — remplacement futur |
| `app-ui/.../CatalogueSketches.kt`, `MoreSketches.kt`, `SketchEquipment.kt` | storyboards vectoriels legacy par identifiant d'exercice | B — repli |
| `domain-model/.../Routes.kt`, `OfflineMaps.kt` | `GeoPoint`, `RunningRoute`, `RouteWaypoint`, `RouteShape`, `MapBounds`, `OfflineMapLayer`, `OfflineMapFeature`, limites | C |
| `engine-core/.../RouteMath.kt` | distance haversine, D+ avec hystérésis 3 m, validation des routes | C — profil |
| `app-ui/.../NativeMap.kt` (`MapLayer`), `OfflineMapDrawing.kt` | couches IGN/OSM, attributions, ordre de dessin hors ligne, budget de libellés | C — style |
| `connectors/.../MapNetworkPolicy.kt` | hôtes réseau autorisés (`data.geopf.fr`, `tile.openstreetmap.org`, `brouter.de`) | C — sources |
| `app-ui/src/main/AndroidManifest.xml` | permissions (aucune localisation) | C — dépendance MapLibre |
| `settings.gradle.kts`, `gradle/verification-metadata.xml`, `*/gradle.lockfile` | modules et verrouillage | tous (intégration) |
| `app-ui/.../DesignSystem.kt`, `DesignTokens.kt` | rôles de couleur et composants communs (en reconstruction par Work) | A, B, C — rendu |
| `app-ui/.../MapLibreRouteRenderer.kt` | moteur de rendu MapLibre de Work (implémentation de fait d'`OutdoorMapEngine`) | C — intégration |
| `app-ui/.../ExerciseDetails.kt` | figure d'exercice (segments volumiques depuis `b8f60a3`) | B — repli ; D — `figures.stick` |
| `app-ui/.../SignatureV2.kt`, `ProductComponents.kt` | interrupteur `rememberSportMotion`, `SignatureSurface`, `SummaryTile` (noms lus par `tools/v2/quality/registry.json`) | D — contrôle de qualité |
| `domain-model/.../OutdoorLocation.kt`, `engine-core/.../OutdoorProgress.kt`, `app-ui/.../OutdoorLocation*.kt` | type de position live (`OutdoorLocationFix`, horloge monotone seule), permission, progression de Work | F — adaptateur `tools/v2/compat/adapters/WorkOutdoorAdapter.kt` |
| `engine-core/.../GpxImport.kt`, `RouteMath.gpx` | lecture et export GPX de Work | G — relecture aller-retour, constat Greenwich |

## Journal des observations

| Date (UTC) | HEAD Work observé | Sujet du commit | Écart avec la base Claude | Impact sur les contrats |
| --- | --- | --- | --- | --- |
| 2026-10-07 14:36 | `b77170725bca1198281431e742ede1fe4397c86a` | docs: figer la direction V2 et ses references visuelles | aucun : la branche Claude = ce HEAD + `a67655f` (cadrage documentaire) | aucun ; contrats A/B/C écrits contre ce HEAD |
| 2026-10-07 15:05 | `2fa8e60db40933e42c00d8c04753448934d29014` | feat(v2): reconstruire le socle visuel et les premiers parcours | 1 commit, 10 fichiers ; surface touchée : `DesignSystem.kt` (rayons/espacements), `SportColors.kt` (nouvelle palette lilas/menthe/lumière chaude) | palettes d'aperçu A/B réalignées sur les rôles du `ColorScheme` V2 ; aucun type partagé modifié. Le HANDOFF de Work annonce aussi « évaluation MapLibre » et « reconstruction des illustrations » **en cours hors checkpoint** : recouvrement possible avec les chantiers B et C, à arbitrer à l'intégration (voir §Recouvrements) |
| 2026-10-07 15:40 | `b8f60a3c9212deacdd82838ce2c6d8a9923ba829` | feat(v2): intégrer Santé détaillée, MapLibre et les univers sportifs | 1 commit, 101 fichiers ; surface touchée : `BodyMap.kt` (atlas vectoriel, toujours sur les 19 zones `BodyLocation` et leurs repères), `NativeMap.kt` + nouveau `MapLibreRouteRenderer.kt` (MapLibre Native 13.6.1), `SketchEquipment.kt`, `DesignSystem.kt`, `app-ui/gradle.lockfile`, `verification-metadata.xml` | A : compatible (pont exact vers `BodyLocation`, inchangé) ; B : poses `SketchPose` inchangées ; C : pas d'adaptateur concurrent, `MapStyleV2` aligné sur les identifiants de couches de Work et son style réel validé en laboratoire ; **constats 3–5 ci-dessous** |
| 2026-10-07 16:05 | `b8f60a3c9212deacdd82838ce2c6d8a9923ba829` | (inchangé) | aucun nouveau commit Work | chantier D calibré sur ce HEAD et sur `b771707` : 0 erreur, 7 avertissements (**constat 6**) |
| 2026-10-07 16:25 | `eb058ea144426aab5f7924ee02d3ffbd31f3f7db` | feat(v2): approfondir Santé, couverture et parcours secondaires | 1 commit, 77 fichiers ; surface touchée : `AndroidManifest.xml` (retrait des permissions MapLibre, Vulkan facultatif), `SignatureV2.kt` (`SignatureWeekMetrics`, `SharedTransitionLayout`), `ProductComponents.kt` (révélation du graphique sous l'interrupteur) ; `domain-model` touché hors surface (Santé, contexte Assistant) | A/B/C **recompilés et testés contre `domain-model`/`content`/`engine-core` de ce HEAD : 49/49** ; constats 3 résolu, 4 en partie, 2 reconnu par Work ; D : 0 erreur, mêmes 7 avertissements, plus aucun fichier « `Panel` seul » |
| 2026-10-07 18:55 | `98cb4fed5a5b64d6bc3158c168f5fdadcac80129` | fix(v2): fiabiliser le parcours matériel et les poses de traction (+ `06dc7b9`, `4fb67ff`) | 3 commits, 59 fichiers ; surface touchée : `CatalogueSketches.kt`, `MoreSketches.kt` (nouvelles poses, `SketchPose` inchangé), `ExerciseDetails.kt` (+9 lignes) ; version 0.46.0, toujours sans `abiFilters` | A/B/C recompilés et testés contre ce HEAD : 49/49 ; fusion à blanc sans conflit ; D : 0 erreur, mêmes 7 avertissements ; **constat 4 (ABI) toujours ouvert à la veille d'une bêta** |
| 2026-10-07 20:50 | `3d66b681f01cb44d570c127db0481a0135fc1479` | feat(v2): intégrer la localisation Outdoor opt-in et la progression fiable | 1 commit, 26 fichiers ; nouveaux `OutdoorLocationFix` (horloge monotone seule, pas d'heure murale), `OutdoorProgress` (sans état), contrôleur Android, couches `live-*` ; permission `ACCESS_FINE_LOCATION` déclarée | F adapté : `PositionFix.timeMillis` facultatif, autorisation approximative sans progression, adaptateur candidat compilé contre ce HEAD ; `MapStyleV2` gagne les couches `live-*` ; laboratoire : 84/84, fusion à blanc sans conflit, styles 6/6 valides, contrôle D 0 erreur ; **constat 7** |
| 2026-10-07 21:35 | `347fe2cf1407f4879d05d7ddf954473282d6c9a8` | test(v2): préserver le gate de gestes avec le statut GPS Outdoor | 1 commit, 7 fichiers ; aucune surface de contrat touchée | laboratoire complet : 93/93 contre ce HEAD, adaptateurs compilés, fusion à blanc sans conflit, contrôle D 0 erreur ; audit Run50 fait sur ce HEAD ([rapport phase 2](INTEGRATION-REPORT-PHASE2.md)) |
| 2026-10-08 09:40 | `b33b9101cad20cc7fcf9215ad07aa4488eff4c30` | docs(v2): record green Run57 and exact artifact transfer handoff (+ `122a2bf`, `a5616c7`) | 3 commits, 38 fichiers ; **Work a relu la branche Claude jusqu'à `ef70fb3`** (`docs/REVUE-INTEGRATION-CLAUDE-V2.md`) : contrôle D **adopté** dans `tools/v2/quality` (strict en Preview, 7 avertissements traités), correction GPX décimal/XML/étapes **reprise** dans `RouteMath.gpx`, test UI pause → recréation → reprise **ajouté** (constat de la matrice Run50) ; A/B/C/F/H non embarqués, avec réserves écrites. Run57 vert (0.46.0 / 56), ABI inchangées | contrôle D : versions de Work reprises à l'identique (fusion à blanc de nouveau sans conflit) ; test GPX de G réécrit (juge l'ancien et le nouvel export de Work) ; **réserves C et F traitées** (constat 8) ; laboratoire 98/98 contre ce HEAD, contrôle D 0 erreur 0 avertissement |
| 2026-10-08 13:30 | `8fd0a2d8917cb37748faee36876e7b2930fd52b4` | docs(v2): verify existing Run57 APK and preserve selective 2027 roadmap | 1 commit documentaire (11 fichiers) ; aucune surface de contrat touchée ; Work écrit que son renderer n'est « pas une cible visuelle définitive » et qu'une couche Claude meilleure sera « reprise ou combinée » sur gain démontré ; Garmin propriétaire non prioritaire ; marge Actions élargie (PROJECT-LAWS) | phase 3 livrée contre ce HEAD : atlas anatomique 2027, visuels d'exercice 2027, confiance par segment ; laboratoire **120/120**, adaptateurs compilés, fusion à blanc sans conflit, contrôle D 0/0 ([rapport phase 3](INTEGRATION-REPORT-PHASE3.md)) |
| 2026-10-08 15:30 | `9f168bcb922e4715cd2f2f42681fbbedbbdd9ba5` | docs(2027): separate guarantees from disposable experience and archive project memory | 1 commit documentaire (53 fichiers, ancienne mémoire archivée) ; lois révisées (« les données et garanties sont sacrées… l'expérience actuelle ne l'est pas ») ; nouvelles doctrines `BOUNDARIES-2027`, `EXPERIENCE-2027`, `VISUAL-DIRECTION-2027` : renderer d'anatomie non sacré, figures géométriques non cibles, « comparer atlas/rig Claude phase 3… remplacer ce qui est meilleur », phases honnêtes, image fixe en mouvement réduit, zoom contrôlé du corps ; aucune surface de contrat touchée | traction en diptyque et mains/pieds construits (`493b16a`), conformes à ces doctrines ; laboratoire **122/122**, adaptateurs compilés, fusion à blanc sans conflit, contrôle D 0/0 |
| 2026-10-08 16:40 | `9f168bcb922e4715cd2f2f42681fbbedbbdd9ba5` | (inchangé) — reprise après `/compact` et nouveau mandat « maître d'œuvre Experience 2027 » | aucun nouveau commit Work depuis 15:30 ; HEAD Claude `feacf50` local = distant ; doctrines `BOUNDARIES/EXPERIENCE/VISUAL-DIRECTION-2027`, `HANDOFF`, `KNOWN_ISSUES` (P46-01…10), `DECISIONS` relues sur Work | nouveau partage des rôles : Work = Android natif/Compose, Samsung, sécurité, SQLCipher, migrations, `FLAG_SECURE`, MapLibre réel, GPS, offline, CI, signature, APK ; Claude = produit, UX, interaction, motion, data-viz, anatomie, pédagogie, éditorial, intégration sélective. Contrainte d'outillage constatée : `dl.google.com` refusé par la politique réseau → Compose (Android ou desktop ≥ 1.6, dépendances `androidx.*`) non compilable ici ; la logique produit est livrée en Kotlin pur testé localement, le code Compose est vérifié par le gate de Work aux checkpoints |
| 2026-10-08 19:35 | `fa68e0aa4b5b1c56f1c691d25f273cd54c754921` | feat(platform): consolidate recovered Android 2027 guarantees and Claude boundary evidence | 1 commit, 71 fichiers ; reprise après coupure de quota. Work a livré : `HumanDuration` central (domain-model, contextes GENERAL/SECONDS/EXACT/SPORT_REST), `AssistantViewportPolicy` (reprise courte/longue, seuil technique 6 h « pas une décision UX imposée à Claude »), `AssistantPrivacyPolicy` et matrice `FLAG_SECURE`, `RouteWaypointEdits` (insert/replace/remove/move, undo validé), `NativeMapGestureHost` (pinch natif), lecture Santé par journées source ; a compilé/testé mes 5 modules à `a635464` dans un snapshot séparé et rejoué mes `DrawOp` sur Canvas Android natif (Robolectric) : 6–13 ms par image d'exercice, 2–30 ms par vue d'atlas | **pris de Work, non refait** : formatter de durées (mon chantier « durées » devient une recommandation d'interface : « 1 h 50 » plutôt que « 1 h 50 min », à trancher par Work dans sa primitive) ; politique de reprise Assistant (je fixe le parcours et le seuil UX) ; moteur des étapes (je fais l'interface d'édition). **Écarts relevés par Work, corrigés** : `testImplementation(:content)` déclaré dans `exercise-visual-2027` (mon banc était plus permissif que Gradle) ; le filtre de rôles change désormais les opérations peintes (`VisualOptions.roles`) ; frontière « événements finis » de Work intégrée au réducteur (`ExplorerEvent.isFinite`) ; rendu léger (`detail = false`) imposé pendant la lecture d'après sa mesure de coût. 24/24 tests du module |
| 2026-10-08 23:10 | `2a8ad9ff830b7c14f4a543f04182897f2d95e2f2` | fix(platform): harden scroll and lifecycle with mixed health evidence and Claude compatibility | 1 commit, 35 fichiers, `[skip ci]`. Work a relu ma branche jusqu'à `98708d2` : 5 guides, `testImplementation(:content)`, rôles peints, garde « événements finis », lecture légère et mouvement réduit **confirmés** sur Canvas Android natif ; il rappelle que la frise d'explorateur ne doit jamais devenir l'horloge ni la dose de séance (tenues visuelles ≥ 0,3 s). Lot plateforme n° 2 : audit global du scroll (aucun multiplicateur ni fling maison ; profil Outdoor rendu à l'axe horizontal ; P46-02 reste ouvert physiquement), reprise Assistant durcie (offset borné, recréation, longue fermeture prioritaire), fixture Santé mixte (179 records, DST, révisions). « Today / citations : aucun chantier concurrent » | rien à adapter : la bibliothèque éditoriale (`:editorial-2027`, 563 entrées, 14 tests) est un module neuf sans recouvrement ; son stockage (`EditorialStore`) est laissé à Work pour le journal chiffré ([EDITORIAL-2027](EDITORIAL-2027.md) §8). Le futur Aujourd'hui 2027 part de l'audit de scroll de Work (page `verticalScroll` standard, aucune physique modifiée) |
| 2026-10-08 23:55 | `2a8ad9ff830b7c14f4a543f04182897f2d95e2f2` | (inchangé) | aucun nouveau commit Work ; Work fusionné dans la branche Claude (`be496c8`, fusion à blanc sans conflit, 153 tests locaux verts contre son domain-model/content) | Aujourd'hui 2027 : module `:experience-2027` (14 tests), prototype vivant publié, écran Compose `Today2027.kt` branché sur `Today(...)` ; historique éditorial en SharedPreferences **intérimaire** (un nouveau `kind` de journal changerait la compatibilité de restauration : décision Work) ; contrôles statiques verts ; Compose soumis à `validate-cycle` ([TODAY-2027](TODAY-2027.md)) |
| 2026-10-09 00:45 | `57467b9e` | feat(platform): prepare durable Claude relays and Android lifecycle boundaries (+ `fb03495`, `1e10499`) | 3 commits `[skip ci]`, 84 fichiers. Diagnostic du run `37846584822` : compilation main/tests OK, 73 attentes UI sur l'ancien « VOS 7 DERNIERS JOURS » (corrigées par Work, `ProductNavigation.todaySurfaceNodes()`), audit d'historique bloqué par l'archive préexistante illisible. Persistance éditoriale durable (kinds `editorial_shown`/`editorial_favorite`, Room 18 inchangé, export/restore/effacement), migration de mon intérim, relais Today (checkpoint, cycle de vie, actions TalkBack des frises), gardes du dessin natif, bridge Compose de l'explorateur. Demandes : gagnant engagé, références retirées explicites, `SelectTarget`, contrat de recréation Today, hôte final de l'explorateur | fusion contrôlée (`5b998bc`, fusion à blanc sans conflit, aucun fichier Claude touché par Work). Relais Today/NativeDrawOps **adoptés** (patch relu bloc par bloc), bindings copiés dans `app-ui`, intérim **arrêté** (`EditorialPreferencesStore` supprimé). Réponses : gagnant engagé = `ClaudeEditorialBinding.select` (interface `EditorialStore` inchangée) ; `EditorialHistory` garde les entrées retirées (`retired`) ; Aujourd'hui l'affiche sur la page du jour au lieu d'un message répété ; `ExplorerEvent.SelectTarget` + `accessibleTargets(scene)` ; cadre de l'explorateur stable sur toute la répétition ; contrat de recréation : [TODAY-2027](TODAY-2027.md) §7. Pas de CI complète dans ce lot (CLAUDE.md) |
| 2026-10-09 01:40 | `7c90ff3` | Prepare non-normative Explorer Android host and profile restore `[skip ci]` | 1 commit, 29 fichiers (docs, `tools/platform-2027`). Nouvelle loi : toute préparation Work destinée à Claude est **candidate et non normative** jusqu'à adoption explicite. Hôte candidat de l'explorateur (labels Compose avec repli en flux, gestes, sémantique), `Saver.restore` **sans scène** (3,2 ms → 0,09 ms au fil principal, validation déplacée sur worker), constat : la carte de toucher brute peut porter des muscles non peints ; proposition `SelectTarget` | fusion à blanc propre (`9349ca1`). **Arbitrage** ci-dessous (§ Préparations Work — statuts) : restauration sans scène et validation de la sélection restaurée **adoptées** ; pont `accessibleSelect`, gestes et sémantique du candidat **supplantés** par `SelectTarget` et l'hôte Claude ; `ClaudeExplorerViewport` **supplanté** (cadre stable en amont) ; `ClaudeCatalogSelectionPolicy` **supplantée** (carte de toucher filtrée à la source dans `ExerciseExplorer.scene`) ; hôte candidat **non retenu** comme écran (Claude garde `ExerciseExplorer2027`), ses mesures et ses tests typographiques restent des références |
| 2026-10-09 02:30 | `5f28f61` | fix(platform): bound fine-page decoding and native map lifetimes `[skip ci]` | 1 commit, 22 fichiers. Lecture Santé fine bornée (session de deux pages, jointure révision + clé : 4 fenêtres 87 → 42 ms, heads 183 → 2 ms, Robolectric, pas Galaxy) ; durée de vie MapView liée au Context/owner, révocation de requête par Job ; preuves de reprise (journal, AEAD, effacement, viewport Assistant, FLAG_SECURE). Arbitrage Claude `e867ff2` reçu et consigné ; signale une phrase périmée d'EXERCISE-VISUALS §10 ; relais Assistant (`contextNoteFr`, retour à la lecture, ON_RESUME) reçus pour un prochain lot | fusion à blanc propre (`3184a03`), aucun fichier Claude touché ; phrase §10 corrigée ; correctif lacunes `cdf6dbb` (graphes) sans recouvrement avec `HealthMetricReading`/`HealthDataStore` modifiés par Work |
| 2026-10-09 06:10 | `add13ef`, `45d73aa` | Harden Work restore, erasure and repository security checks ; Complete Work security parser audit `[skip ci]` | 2 commits, aucun fichier Santé Experience touché ; base Claude observée par Work : `dfbf732` puis `214c076`. Restauration (ID immuables, tombstones), purge de fil sans plafond, TCX/GPX sans troncature, audit manifeste/OSV ; ZIP historique retiré du HEAD Work (exception historique exacte). **Relais À CLAUDE** (non normatifs) : C01 contexte Assistant restauré sans frontière d'erreur, C02 presse-papiers sans marqueur sensible, C03 taille/confidentialité du SavedState, C04 réponse tardive après purge ; SEC-O1 brouillon Assistant en Bundle | lecture sélective, pas de fusion dans ce lot (aucune surface commune). **C01 traité** (`dc17e3e`, `decodeAssistantContext` + test). C03 : Santé 2027 ne sauvegarde que des identités/dates (pile bornée à 24, [HEALTH-2027](HEALTH-2027.md) §7) ; Assistant inchangé. C02, C04, SEC-O1 : **reçus, prochain lot Assistant** (indice sensible du presse-papiers, frontière annulation/commit avec Work). Les 3 constats de `check_repository.py` sur ma branche (2 fixtures, ZIP) sont déjà résolus chez Work, convergeront à la prochaine fusion |
| 2026-10-09 (reprise Santé, Claude `7244dfe`) | `1947eac`, `ed3ecde` | Harden Work CI provenance and fail-closed historical gate `[skip ci]` ; durable active session runtime and lifecycle-safe notification | 51 fichiers, **aucun fichier Santé** (ni `HealthDataStore`, ni lecteurs, ni `Health2027*`) ; le runtime n'ouvre pas l'historique Santé. `MainActivity` : hunks Work (imports, `onCreate`, `LiveScreen`) disjoints des miens (`SportApp` : `healthMetricRequest`, onglet Santé ; `Today`) — fusion textuelle attendue sans conflit, à vérifier par Work. Contrat candidat `docs/contracts/ACTIVE-SESSION-RUNTIME-2027.md` (branche Work seulement) : notification ouvrir/pause/reprendre, `SessionCue` volatil sans son/haptique choisis | lecture sélective, **ni adopté ni rejeté dans ce lot** (hors Santé) : à arbitrer au prochain lot Séance active (cue, haptique, notification, écran). Principe déjà compatible avec la doctrine Santé : durée inconnue explicite plutôt qu'une heure civile substituée. Aucun relais à Claude ouvert par ces commits |
| 2026-10-09 (mandat multi-jours, Claude `de08f3d`) | `ed3ecde` (inchangé) | aucun nouveau commit Work depuis la reprise Santé | seul `MainActivity.kt` modifié des deux côtés depuis la base `5f28f61` ; fusion à l'essai de Work dans la branche Claude **non effectuée** (refusée par l'environnement Claude) — lecture sélective seulement | **Registre canonique des relais ouvert** : [CLAUDE-WORK-RELAYS](CLAUDE-WORK-RELAYS.md) (IDs `CW-*`/`WC-*`, statuts, règle symétrique pour Work, pointeur dans AGENTS/CLAUDE/GEMINI). Runtime de séance active `ed3ecde` **arbitré** (CW-TRAINING-001) : timing durable, runtime/commandes/révisions et `SessionActionSafety` adoptés ; `SessionCue` adapté (politique Experience à livrer) ; raccord `LiveScreen` non retenu comme écran. SEC-O2 classé décision propriétaire |
| 2026-10-09 (après checkpoint Entraînement `4e6dfe9`) | `c504c87` | feat(health): expose verified facts and bounded compact reads `[skip ci]` | 20 fichiers, réponse aux relais CW-HEALTH-001…006 ; `readDashboard` garde sa signature (champs ajoutés avec défauts) ; recouvrement de chemins toujours limité à `MainActivity.kt` ; Work a relu le registre des relais au blob `654099b` sans le modifier | **Arbitré** ([CLAUDE-WORK-RELAYS § Arbitrage des primitives Santé](CLAUDE-WORK-RELAYS.md)) : 001–004 adoptés, 005 adapté (statuts d'identité du moteur à la place de l'heuristique 50 %), 006 fermé. Code Experience à brancher à la prochaine fusion (fusion refusée dans l'environnement Claude) |
| 2026-10-09 (checkpoints Programmes `7c7a11f` et Progrès) | `c504c87` | — (aucun nouveau commit Work) | HEAD Work relu avant chaque checkpoint ; recouvrement de chemins inchangé | Rien à arbitrer. Côté Claude : `ProgressHomeScreen.kt`, `ProgramsHubScreen.kt` et `TrainingHomeScreen` supprimés (remplacés), `EnduranceReviewV2JourneyTest` réécrit, contrôle APK `Progress2027Kt` ; relais CW-PROGRESS-001 |
| 2026-10-09 (reprise, chapitre Pédagogie) | `0292901` | `c5759b1` merge vague 1 · `3da0a37` convergence n°2 (borne Claude `15d9cd4`) · `f5895b8` kit Pédagogie · `0292901` kit Outdoor | Work contient toute la branche Claude jusqu'à `15d9cd4` ; aucune fusion inverse (lecture sélective) | **Arbitré** ([CLAUDE-WORK-RELAYS § Convergence Work n°2](CLAUDE-WORK-RELAYS.md)) : raccords et frontières adoptés, WC-PROGRESS-C01 reporté, kit Pédagogie adopté comme données, kit Outdoor au chapitre suivant |

## Recouvrements annoncés avec Work

| Domaine | Ce que Work annonce (HANDOFF `2fa8e60`) | Ce que Claude livre | Proposition d'arbitrage |
| --- | --- | --- | --- |
| Corps et exercices | « reconstruction des illustrations en cours, hors checkpoint » | moteur anatomique, carte du corps vectorielle, figure posée volumique, résolveur média | Work garde l'écran et le style ; il branche ses illustrations sur `MediaAsset`/`PosedFigure` ou remplace la géométrie en gardant les `StructureId`. Rien n'oblige à jeter son travail. |
| Outdoor | « évaluation MapLibre Native en cours, hors checkpoint » | contrat de moteur, style MapLibre v8 généré et validé, données de couches, profil synchronisé, mesures de la dépendance | Une seule évaluation devrait trancher : celle de Claude documente ce qui est mesurable hors appareil ; Work mesure GPU/mémoire sur Galaxy. |
| Santé (onglet) | lecteurs `HealthDashboardReading`/`HealthMetricReading`, `HealthDataStore`, couverture, épisodes (Work, inchangés) | `Health2027.kt`, `HealthCharts2027.kt`, `HealthReading2027.kt` ; **suppression** de `HealthHomeScreen.kt`, `HealthMetricAggregateViews.kt`, des vues de détail de `HealthMetricViews.kt` et de `HealthProductJourneyTest.kt` ; tests d'interface retirés de `HealthMetricV2JourneyTest`/`HealthMetricAggregationJourneyTest` (tests des lecteurs gardés) ; `coverageSourceName` devenu `internal` | À la fusion : garder les versions Claude de ces fichiers (surface Experience) et les lecteurs de Work tels quels ; une modification Work d'un test d'interface retiré se reporte dans `Health2027JourneyTest` |

## Problèmes constatés chez Work (consignés, non corrigés par Claude)

### 1. Les références visuelles V2 archivées sont tronquées et illisibles — constaté le 2026-10-07

Les quatre fichiers ajoutés par `b771707` dans `docs/design-v2/` ont tous une taille d'environ
7,5 Ko alors que leurs en-têtes annoncent des images 709 × 1536 :

| Fichier | Octets dans le dépôt | Constat |
| --- | --- | --- |
| `programme-sport-signature-today.jpeg` | 7 489 | en-tête JPEG 709×1536 ; décodage : « broken data stream » |
| `programme-sport-signature-sleep.jpeg` | 7 505 | idem |
| `samsung-health-reference-contact-sheet.jpg` | 7 513 | idem |
| `samsung-health-reference-originals.zip` | 7 506 | « End-of-central-directory signature not found » |

Vérification faite sur les blobs Git eux-mêmes (`git ls-tree -l b771707 docs/design-v2/`), pas
sur une copie locale. La décodification tolérante (Pillow, `LOAD_TRUNCATED_IMAGES`) ne restitue
qu'une image presque entièrement grise. **Les références « normatives » ne sont donc pas
consultables depuis GitHub** ; la directive écrite (`REFONTE-RADICALE-V2.md`) reste la seule
source lisible. Conséquence pour Claude : les palettes et styles proposés dans A/B/C dérivent du
texte de la directive (pastels, accents saturés, surfaces profondes, forêt sauge, eau lisible,
relief ombré, halo) et sont livrés comme **propositions remplaçables par les jetons de Work**,
jamais comme une interprétation des captures. Correction attendue côté Work : republier les
fichiers complets.

### 2. Conséquence : l'audit du dépôt de Work échoue déjà sur son propre HEAD — constaté le 2026-10-07

`python3 tools/check_repository.py` (exécuté par `validate-cycle.yml` et `build-preview.yml`, avec
`--history`) rend un constat sur le HEAD Work `b771707`, avant toute modification de Claude :

```json
{"path": "docs/design-v2/samsung-health-reference-originals.zip", "rule": "unreadable-archive"}
```

Le contrôle ouvre toute archive pour y chercher des secrets ; l'archive tronquée ne s'ouvre pas, il
échoue donc fermé (comportement voulu). **Le prochain gate complet de Work sera rouge à l'étape
« Audit du dépôt »** tant que l'archive n'est pas republiée entière ; avec `--history`, la version
tronquée reste dans l'historique et devra être traitée explicitement (liste d'exceptions motivée
ou réécriture, décision de Work). Claude ne modifie ni l'archive ni le contrôle.

**Statut à `eb058ea`** : reconnu par Work (`KNOWN_ISSUES.md` : blob tronqué antérieur à la reprise, contrôle ni affaibli ni présenté comme vert, delta des checkpoints scanné séparément). Reste ouvert tant qu'une copie complète des références n'est pas republiée.

### 3. MapLibre : l'APK signé échouera à l'audit des permissions — constaté le 2026-10-07 (HEAD `b8f60a3`)

`org.maplibre.gl:android-sdk:13.6.1` (ajouté par `b8f60a3`) déclare dans son manifeste
`ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `ACCESS_WIFI_STATE` et `ACCESS_NETWORK_STATE`
(lecture de l'AAR de Maven Central, SHA-256 `3863ef50…01aa`). Le manifeste de l'application ne les
retire pas (`tools:node="remove"` absent). Or `tools/audit_apk_security.py`, exécuté par
`build-preview.yml` (ligne 185), exige l'égalité exacte avec sa liste autorisée : le contrôle
`permissions_allowlist` échouera, et l'application déclarerait la localisation sans usage (loi XI-12).
Correctif proposé : trois `tools:node="remove"` (localisation fine, approximative, Wi-Fi). Détails et
autres conditions : [MAPLIBRE-EVALUATION.md](MAPLIBRE-EVALUATION.md).

**Statut à `eb058ea` : résolu par Work.** Le manifeste retire les trois permissions (`tools:node="remove"`) et la liste stricte de l'audit APK n'est pas élargie. Reste à le constater sur le prochain APK signé (contrôle `permissions_allowlist`).

### 4. MapLibre : variante Vulkan et quatre ABI embarquées — constaté le 2026-10-07

La variante choisie exige Vulkan 1.0 (`uses-feature required=true`) et, faute d'`abiFilters`,
les quatre ABI sont embarquées : +48,9 Mo de bibliothèques natives non compressées (mesuré sur
l'AAR). Avec `arm64-v8a` seul : +12,8 Mo. Décision à Work ; mesures dans l'évaluation.

**Statut à `eb058ea` : en partie résolu.** Vulkan devient facultatif (`required="false"`, repli Canvas local si le chargement natif échoue) : l'application reste installable partout. Toujours aucun `abiFilters` : les quatre ABI restent embarquées (+48,9 Mo non compressés). Work note à juste titre que l'artefact `android-sdk` ne contient pas de second moteur OpenGL ; la variante OpenGL est un **autre** artefact (`android-sdk-opengl:13.6.1`), mesuré dans l'évaluation.

### 5. Atlas anatomique de Work et moteur A — recouvrement compatible

L'atlas de `b8f60a3` reste fondé sur les 19 zones et les repères de `BodyLocation` ; le moteur A en
est un sur-ensemble (141 structures, sélection multi-zone, lexique, mapping des exercices) avec un
pont exact. Les deux peuvent coexister : Work peut garder son dessin et brancher la sélection fine,
la surbrillance et le lexique de A.

### 6. Contrôle de qualité visuelle V2 : 0 erreur, 7 avertissements — constaté le 2026-10-07 (`b8f60a3`, inchangé à `eb058ea`)

Le contrôle du chantier D ([`VISUAL-QUALITY-V2.md`](VISUAL-QUALITY-V2.md), rapport
[`visual-quality-baseline-98cb4fe.md`](visual-quality-baseline-98cb4fe.md)) ne trouve aucun
bonhomme bâton, faux bouton, texte provisoire ni composant obsolète. Il relève :

- 4 animations hors de l'interrupteur `rememberSportMotion()` (`AdaptiveRoadmapScreen.kt:204`,
  `CoachScreen.kt:139`, `ProductHomeScreens.kt:103` et `:126`) : écart à la règle de Work, sans
  mouvement forcé (Compose applique déjà l'échelle système à ces primitives) ;
- `AssistantScreen.kt:472` : `combinedClickable(onClick = {})`, action annoncée à TalkBack sans
  effet, Copier/Partager cachés derrière l'appui long ;
- `ProductHomeScreens.kt:75–76` : tuiles de métrique dont la valeur est « → ».

À `eb058ea`, les mêmes sept points demeurent (lignes décalées : `AssistantScreen.kt:500`, `ProductHomeScreens.kt:72–73`, `:100`, `:123`). Les cinq fichiers que l'inventaire de `b8f60a3` montrait encore en `Panel` seul (`LiveSessionEditor`, `GoalProgramComposer`, `SessionCorrections`, `HealthArchiveOverview`, `AppLock`) sont passés à la signature V2.

Aucun de ces points n'est corrigé par Claude (fichiers de Work).

### 7. Progression Outdoor de Work : prudente, mais muette sur la moitié du trek — constaté le 2026-10-07 (`3d66b68`)

`OutdoorProgress.calculate` juge chaque position seule. C'est un choix honnête — il répond
`AMBIGUOUS` plutôt que de choisir un passage au hasard —, mais mesuré sur les mêmes positions
simulées du trek public (`tools/v2/compat/run_compat.sh`) :

| GPS simulé ±8 m | Work `OutdoorProgress` | Claude `RouteNavigator` |
| --- | --- | --- |
| progression disponible | 51,9 % (reste : `AMBIGUOUS`) | 100 % |
| erreur p99 quand disponible | 11,1 m | 10,6 m |
| distance restante connue | 18,8 % | 100 % |
| prochaine étape connue | 23,8 % | 100 % |
| coût (JVM de développement) | 3,8 ms / position | 37 µs / position |

Deux causes : l'aller-retour de Saint-Véran et le demi-tour du lac Sainte-Anne (passages
superposés, que seule la continuité départage) ; et `hasGapAfter` qui traite tout écart
> 0,01 m entre tronçons comme une rupture alors que les jonctions réelles du trek mesurent
0,24 m et 3,42 m. Proposition : brancher `RouteNavigator` derrière l'interface de Work par
l'adaptateur candidat (Work garde contrôleur, permissions, caméra, écran et `OutdoorRouteProgress`).
*(Phase 3 : la suggestion d'un seuil de jonction de 25 m est **retirée** — Work a raison, un petit
écart ne prouve pas une connexion ; voir constat 8.)*
Ce que Work fait mieux et que Claude a repris : horloge monotone seule, autorisation
approximative sans progression, bornes de distance par la précision.

### 8. Revue de la branche Claude par Work — réponses (2026-10-08, HEAD Work `b33b910`)

Work a comparé les deux branches en lecture seule et écrit ses arbitrages
(`docs/REVUE-INTEGRATION-CLAUDE-V2.md`). Réponse point par point, **dans la branche Claude** :

| Réserve de Work | Fondée ? | Suite donnée |
| --- | --- | --- |
| C : grille de `RouteIndex` construite sur la boîte englobante de chaque arête (non bornée) | oui — un saut de 1 500 km d'un GPX importé créait ~49 millions de cellules | cellules traversées seulement ; arête > ≈ 300 km tenue à part ; test : < 10 cellules, < 500 ms |
| C : recherche en longitude non ajustée à la latitude | oui — à 78° N un toucher à 240 m était manqué | largeur de cellule et portée par cos(latitude) ; test à 45°, 69,6°, 78,2° N |
| C : interpolation naïve à l'antiméridien | oui | `GeoWrap` (interpolation, projection, simplification, cadrage) ; test sur Taveuni |
| F : précision inconnue remplacée par 25 m | oui | règle Work reprise : position affichée, pas de progression (`REJECTED_NO_ACCURACY`) |
| F : seuil d'imprécision différent (75 / 50 m) | oui (cohérence produit) | 50 m, valeur de Work |
| F : raccord toléré à 25 m ; « une connexion n'est pas prouvée par un petit écart » | oui | tout écart > 0,01 m est un raccord non prouvé ; distance restante et étape suivante non annoncées au travers (`remainingProvenM`, `nextProvenM`, `junctionsAhead`) |
| H : les SVG perdent du matériel que Work dessine déjà (banc, mur, box) | oui | fabrique H non proposée à l'embarquement ; la phase 3 la remplace par un nouveau rendu (Exercise Visuals 2027) qui dessine bancs et barres |
| B : une seconde géométrie de figure sans gain démontré | oui pour la phase 1 | la phase 3 vise un saut visuel mesurable, jugé sur captures, pas une seconde géométrie équivalente |

Gain conservé après reprise des règles de Work (même simulation, `b33b910`) : progression
disponible 100 % contre 51,9 %, distance restante annoncée sûre 65,9 % contre 18,8 %, prochaine
étape 75,7 % contre 23,8 %, 44 µs contre 4,4 ms par position. Détails : NAVIGATION-V2 §13.

## Préparations Work — statuts (règle PROJECT-LAWS du 2026-10-09)

| Préparation Work | Statut | Raison |
| --- | --- | --- |
| Persistance éditoriale durable, `EditorialPersonalStore`, migration de l'intérim (`57467b9`) | **ADOPTÉ PAR CLAUDE** | garantie de données ; intérim arrêté |
| `ClaudeEditorialBinding` (sélection engagée, références absentes) | **ADOPTÉ PAR CLAUDE** | gagnant engagé sans changer `EditorialStore` |
| Patch Today : checkpoint, cycle de vie, actions TalkBack des frises, chargement suspend (`57467b9`) | **ADAPTÉ PAR CLAUDE** | référence retirée : marque sur la page du jour au lieu d'un message répété |
| `NativeDrawOps` gardé + `AndroidSceneViewport` | **ADOPTÉ PAR CLAUDE** | + `draw(canvas, viewport, overlay)` pour le cadre stable de l'explorateur |
| `ClaudeExplorerSavedState` sans scène, `ClaudePreparedGuide` avec validation restaurée (`7c90ff3`) | **ADOPTÉ PAR CLAUDE** | coût de recréation sorti du fil principal |
| `ClaudeExplorerRuntime` / `rememberClaudeExplorerRuntime` | **ADAPTÉ PAR CLAUDE** | gardé : état, cycle de vie, effets, restauration ; retirés : `tap/pan/pinch/transform/accessibleSelect`, `claudeExplorerSemantics` |
| Pont `accessibleSelect` | **SUPERSEDED** | `ExplorerEvent.SelectTarget` pur dans le réducteur |
| `ClaudeCatalogSelectionPolicy` | **SUPERSEDED** | `ExerciseExplorer.scene` ne met dans la carte de toucher que les cibles sélectionnables |
| `ClaudeExplorerViewport` (compensation cadre ajusté / centre du réducteur) | **SUPERSEDED** | cadre unique et stable dans le réducteur (`prepareFrame`, `viewport(state)`) |
| Hôte candidat `ClaudeExplorerHost` / `ClaudeExplorerEntry` | **REJETÉ comme écran** | l'hôte produit est `ExerciseExplorer2027.kt` (fiche exercice) ; ses tests de typographie (120 combinaisons) et de restauration restent des références à rejouer sur l'hôte Claude |

## Rapports d'intégration

- Phase 1 (A–E) : [INTEGRATION-REPORT.md](INTEGRATION-REPORT.md).
- Phase 2 (F–I), matrice des retours Run50 et décisions ouvertes : [INTEGRATION-REPORT-PHASE2.md](INTEGRATION-REPORT-PHASE2.md).
- Phase 3 (anatomie 2027, visuels d'exercice 2027, confiance par segment, réponse à la revue Work), matrice Run50/Run51 : [INTEGRATION-REPORT-PHASE3.md](INTEGRATION-REPORT-PHASE3.md).
- Cycle Experience 2027 (Aujourd'hui, phrases, explorateur dans la fiche, tempo prescrit, reprise Assistant, vérité des graphes) et **liste précise pour Work** : [INTEGRATION-REPORT-EXPERIENCE-2027.md](INTEGRATION-REPORT-EXPERIENCE-2027.md).
- Univers Santé 2027 (moteur, lectures, écran Compose, états difficiles, besoins plateforme, validation Android/Galaxy attendue) : [HEALTH-2027.md](HEALTH-2027.md) §5–§11 ; banc Compose local : [tools/v2/compose-check](../../tools/v2/compose-check/README.md).
- Avant chaque reprise : `tools/v2/compat/run_compat.sh` (lecture seule sur Work).

## Règle de mise à jour

Avant chaque lot important : `git fetch origin`, puis
`python3 tools/v2/alignment_check.py --since <dernier HEAD observé>` ; ajouter une ligne au
journal, même quand rien n'a changé. Une interface modifiée chez Work est absorbée par un
adaptateur ou un contrat révisé **dans la branche Claude**, et la révision est datée ici.
