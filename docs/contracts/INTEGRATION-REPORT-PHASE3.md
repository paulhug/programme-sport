# Rapport d'intégration — phase 3 (Claude, `claude/v2-specialized-systems`)

> 8 octobre 2026. Dernier HEAD Work observé : **`9f168bc`** (« docs(2027): separate guarantees from
> disposable experience and archive project memory », documentaire), précédé de `8fd0a2d`, `b33b910`,
> `a5616c7`, `122a2bf`. Aucune écriture
> sur la branche Work, aucune fusion, aucun APK, aucune Release, aucune micro-bêta.
> Mesures : **JVM de développement** et positions simulées ou données publiques archivées — rien
> n'est une mesure Galaxy (loi IV).

Phase 3 en quatre commits : `fa69a1a` (alignement et réponse à la revue Work), `1db63ef` (atlas
anatomique 2027), `5efd50f` (visuels d'exercice 2027), `1368068` (confiance par segment) ; puis
`493b16a` (traction en diptyque, mains et pieds construits au profil et dans l'atlas).

## 1. Nouveaux livrables

| Livrable | Où | État |
| --- | --- | --- |
| **Anatomy Visual Renderer 2027** : atlas face/dos, écorché (galbe, sillons, fibres, tendons, repères osseux), structures profondes en transparence, zones invisibles, 16 marqueurs articulaires, modes Corps / Muscles / Articulations, thèmes, rôles et intensités | `:anatomy-v2` (`AnatomyAtlas2027`, `AnatomyRenderer2027`, `AnatomySvg2027`), `tools/v2/anatomy/atlas2027*.py`, [contrat](ANATOMY-VISUAL-2027.md) | **prêt à brancher** derrière un interrupteur ; compatible avec `AnatomyHighlighter`/`AnatomyHitTester` existants |
| **Exercise Visuals 2027** : personnage de profil à longueurs d'os fixes, cinématique inverse sous contraintes réelles, matériel à l'échelle, phases, trajectoire, amplitude honnête, articulations, rôles musculaires du catalogue, carte face/dos, animation et image fixe | nouveau module `:exercise-visual-2027`, [contrat](EXERCISE-VISUALS-2027.md) | **références prêtes** (développé couché, traction, squat arrière, pompe, soulevé de terre) ; **non relues** |
| **Route Safety / Segment Confidence** : géométrie et praticabilité séparées, 5 verdicts explicables, sources IGN / OSM / résumé Work / carte hors ligne / relief / signalement | nouveau module `:route-safety-v2`, [contrat](ROUTE-SAFETY-V2.md) | **prêt** (pur, additif) ; seuils à recalibrer sur le terrain |
| Réponse à la revue de Work (`docs/REVUE-INTEGRATION-CLAUDE-V2.md`) | `:map-v2` (grille bornée, cos(latitude), antiméridien), `:navigation-v2` (règles de Work reprises) | **fait** (constat 8 du [journal](CLAUDE-WORK-ALIGNMENT.md)) |
| Contrôle D adopté par Work | `tools/v2/quality` = versions exactes de Work | Work en est propriétaire |

Garmin / montres : aucune priorité, aucun SDK, aucune licence, aucun compte ; interfaces génériques
de la phase 2 conservées sans changement ; partage et export standard suffisants.

## 2. Previews

| Sujet | Image |
| --- | --- |
| Carte musculaire face/dos + développé couché et traction (clair / sombre) | [clair](previews/anatomy-2027-light.png), [sombre](previews/anatomy-2027-dark.png) |
| Modes Corps (douleur genou + vaste latéral choisi) / Muscles / Articulations | [clair](previews/anatomy-2027-modes-light.png), [sombre](previews/anatomy-2027-modes-dark.png) |
| Planches d'exercice (5) | [clair](previews/exercise-2027-sheets-light.png), [sombre](previews/exercise-2027-sheets-dark.png) |
| Planche détaillée | [squat arrière, sombre](previews/exercise-2027-squat-dark.png), [développé couché, clair](previews/exercise-2027-bench-light.png), [traction en diptyque, clair](previews/exercise-2027-pullup-light.png) |
| Mains et pieds de l'atlas, agrandis × 4 (paume, dos de la main, pieds de face, talons) | [clair](previews/anatomy-2027-extremities-light.png) |

Toutes produites par les moteurs Kotlin eux-mêmes (ce que Compose dessinerait), rendues par le
Chromium local : `tools/v2/visual2027/render_previews.sh`.

## 3. Tests

| Module | Tests | Nouveaux en phase 3 |
| --- | --- | --- |
| `:anatomy-v2` | 37 | 9 (`AnatomyAtlas2027Test`) |
| `:exercise-visual-2027` | 7 | 7 |
| `:route-safety-v2` | 8 | 8 (dont 5 sur réponses publiques réelles) |
| `:map-v2` | 15 | 4 (`RouteIndexRobustnessTest`) |
| `:navigation-v2` | 24 | 1 (règles de Work) |
| `:route-export-v2`, `:exercise-media-v2`, `:media-factory-v2` | 12, 10, 9 | test GPX réécrit (juge l'ancien et le nouvel export de Work) |
| **Total local** | **122** | **29** |

Laboratoire contre Work `9f168bc` (`tools/v2/compat/run_compat.sh`, lecture seule) : **122/122**
(§5) ; il ignorait jusqu'ici un module dont le nom ne finit pas par `-v2` : corrigé.

## 4. Performances (JVM de développement)

| Mesure | Valeur |
| --- | --- |
| Atlas : chargement / scène à chaud / toucher | 64–107 ms (à froid) / **0,22–0,30 ms** (191 opérations) / **4,1–6,2 µs** |
| Atlas : taille | 358 Ko de JSON, 109 Ko compressés ; aucun pixel |
| Visuel d'exercice : image d'animation | **0,6–1,1 ms**, ≈ 250 opérations ; aucun asset embarqué |
| Confiance par segment | 110–840 ms pour 52–215 km, lecture JSON comprise (hors fil principal, une fois par itinéraire) |
| Navigation (adaptateur, règles Work) | 42 µs par position contre 4,4 ms pour `OutdoorProgress` |

## 5. Dernier HEAD Work observé et compatibilité

`9f168bc`, documentaire comme `8fd0a2d` au-dessus du produit Run57 `a5616c7` (2 015 tests verts, APK
0.46.0 / 56 vérifié) : nouvelles doctrines `BOUNDARIES-2027`, `EXPERIENCE-2027`, `VISUAL-DIRECTION-2027`
(l'expérience actuelle est réécrivable ; figures géométriques non cibles ; « comparer atlas/rig Claude
phase 3… remplacer ce qui est meilleur » ; phases honnêtes, image fixe en mouvement réduit, zoom
contrôlé du corps). Les travaux de ce rapport y sont conformes. À `8fd0a2d`, Work écrivait déjà :
« garder Work pour cette candidate n'en fait pas une cible visuelle définitive… une meilleure couche
Claude doit être reprise ou combinée lorsqu'un gain réel est démontré ».

| Vérification (lecture seule) | Résultat |
| --- | --- |
| Modules V2 (8, dont les 2 nouveaux) recompilés et testés contre `domain-model`/`content`/`engine-core` de Work (`9f168bc`) | **122/122** |
| Adaptateurs `OutdoorLocationFix`/`OutdoorRouteProgress` | **compilent** contre les vrais types |
| Fusion à blanc | **aucun conflit** |
| Contrôle qualité (version de Work) | **0 erreur, 0 avertissement** |

## 6. Chevauchements

| Domaine | Work | Claude phase 3 | Proposition |
| --- | --- | --- | --- |
| Carte du corps | `BodyMap.kt` (atlas vectoriel, 19 zones `BodyLocation`) | atlas 2027 sur les 141 structures, mêmes sites | brancher le rendu 2027 sur l'écran de Work (Work garde écran, sélection, persistance) |
| Illustrations d'exercice | figures Compose depuis `SketchPose`, matériel `drawSketchEquipment` | rig à proportions fixes, 5 références | garder le rendu Work pour le catalogue ; prendre les 5 références ; ensuite convertir les poses de Work en angles (§9) |
| Praticabilité | refus global d'un tracé (BRouter) ; `trailShare` ; notes de terrain | verdict par segment, localisé, expliqué | additif : un bloc « Praticabilité » dans le détail d'itinéraire |
| Progression Outdoor | `OutdoorProgress` sans état | continuité + règles de Work | inchangé : arbitrage de Work après sa recette Outdoor |
| Export GPX | correction reprise dans `RouteMath.gpx` | `:route-export-v2` | Work a gardé son export corrigé : pas de remplacement proposé |
| Contrôle qualité | **adopté** | — | Work propriétaire |

## 7. Gains mesurables

- **Anatomie** : 141 structures dessinables contre 19 zones ; 3 modes ; profonds en transparence ;
  toucher 4,1 µs ; silhouette pavée à ≥ 98,5 %.
- **Exercices** : longueurs d'os **constantes par construction** (contre une cuisse × 1,93 dans la
  recette squat et 21 séquences « à reprendre » mesurées en phase 2 sur les croquis) ; pieds et mains
  fixes à chaque image ; amplitude jamais trompeuse (course en cm hors plan).
- **Sécurité** : le tracé BRouter **refusé en bloc** par Work est **localisé** (km 139,3,
  `bicycle=no`) ; le trek public : 48 % probablement adapté, **52 % de sentiers déclarés incertains**
  au lieu d'un `trailShare` muet sur la difficulté.
- **Navigation, règles Work reprises** : progression disponible 100 % contre 51,9 %, distance restante
  annoncée sûre 65,9 % contre 18,8 %, prochaine étape 75,7 % contre 23,8 %.
- **Index carte** : saut de 1 500 km indexé en < 10 cellules (≈ 49 millions auparavant) ; toucher à
  78° N retrouvé ; antiméridien correct.

## 8. Risques

- Illustrations **non relues** par un professionnel (anatomie, technique) ; mains et pieds construits
  mais non articulés (une seule pose) ; tête volontairement sans visage ; une seule morphologie ;
  traction en diptyque, figure longue avec marges latérales dans le cadre 4:3.
- Coût Compose réel inconnu : 191 opérations à dégradé + halos flous par vue ; repli `AnatomyDetail.LIGHT`.
- Palette claire beige : question de goût du design system (palette remplaçable).
- Sécurité : seuils choisis, pas mesurés ; relief issu de modèles numériques ; OSM inégal ; beaucoup de
  « données insuffisantes » sur les sentiers IGN (honnête, mais peut décevoir) ; le stockage des
  signalements reste à faire par Work.
- 5 exercices seulement en rendu 2027.

## 9. Décisions restant réellement à prendre

| Décision | Qui | Recommandation |
| --- | --- | --- |
| Brancher l'atlas 2027 sur l'écran Corps | Work / propriétaire | oui, derrière un interrupteur interne, comparaison de captures et de temps de dessin sur Galaxy, puis retrait de figure-v2 |
| Afficher les 5 visuels 2027 dans les fiches | propriétaire | oui avec la mention « synthétique, non relue » ; désigner un relecteur |
| Étendre aux 201 exercices | Work + Claude | convertir les postures des croquis de Work en angles (longueurs fixes) : supprime les défauts de longueur sans toucher aux postures validées |
| Bloc « Praticabilité » dans le détail d'itinéraire | Work | oui, additif ; et garder chaque étape IGN dans `RouteTerrain` (ou `fromM`) pour placer le résumé |
| Stockage des signalements de segment | Work | table locale chiffrée, jamais synchronisée |
| Progression Outdoor par continuité | Work | inchangé : après sa recette Outdoor |
| Palette anatomique du thème clair | design system | garder la proposition ou passer à des neutres froids |

Fermé par Work ou par la directive : ABI (Work garde 4 ABI pour cette candidate), Garmin/TCX/FIT
(pas de priorité, rien d'activé).

## 10. Ordre d'intégration conseillé

1. `:route-safety-v2` — pur, additif, sans écran nouveau obligatoire (un texte de résumé suffit).
2. Atlas 2027 sur l'écran Corps derrière un interrupteur ; captures et mesures Galaxy.
3. Visuels 2027 des 5 exercices dans le cadre média des fiches (image fixe, puis animation si permise).
4. Conversion des poses de Work → rig 2027 pour le catalogue.
5. Navigation par continuité (adaptateur) après la recette Outdoor de Work.
6. Index carte révisé, si Work adopte l'index.

## 11. Retours bêta 0.43 / Run50 / Run51 → état V2 actuel

Vérifié sur le code et les tests de Work à `8fd0a2d`, et sur les modules Claude. « Testé » = tests
JVM/Robolectric de Work sur fixtures ; aucun n'est une recette Galaxy.

| # | Retour physique | État Work (`8fd0a2d`) | Preuve | État Claude | Encore à tester sur Galaxy |
| --- | --- | --- | --- | --- | --- |
| 1 | Archive Santé volumineuse → crash (0.43) | index compact, pages, lecture bornée, état explicite, aucune réduction de période | `HealthVolumeTest…`, `HealthArchiveBrowseRegressionTest`, `HealthArchiveMemoryProbe` | aucun accès Santé | archive privée réelle |
| 2 | Activités de mars affichées en octobre (0.43) | date source ≠ date de réception | `marchActivityReceivedAndModifiedInOctoberStaysInMarchAfterReopen`, `ActivityTimestampJourneyTest` | aucune horloge lue ; aucune date inventée (F, G, sécurité : dates fournies par l'appelant) | cause sur l'archive privée |
| 3 | Inspection tactile d'un point de courbe (Run50) | gestes conservés sur les graphiques V2 | `tappingDecimatedChartInspectsOriginalNanosecondPointAndOpensItsSource` | sans objet | re-recette (écrans refaits) |
| 4 | Pause / sortie / reprise de séance (Run50) | **parcours UI ajouté** : pause → quitter → recréer l'activité → reprendre, identité et résultats inchangés | `pauseSurvivesLeavingAndActivityRecreationWithoutInventingResults` (3/3, API 34/35/36), preuve `checkpoint-10-pause-recreation.json` | demandé par la matrice phase 2 : **comblé par Work** | mort réelle du processus |
| 5 | ProgramCreate introuvable (Run50) | reçus, lien canonique, hubs | `savedProgramReceiptSurvivesRecreationAndOpensSameProgramAsHub` | sans objet | parcours complet |
| 6 | Assistant et données Santé (Run50) | accès local sourcé, conversation générale préservée | `AssistantContextV2JourneyTest`, `noSelectionLeavesGeneralConversationUntouched` | sans objet | modèle réel |
| 7 | Outdoor : boucles, culs-de-sac, croisement ≠ connexion, A→B, multi-étapes (Run50/51) | itinéraires ordonnés, culs-de-sac refusés, aucun point fabriqué | `RouteItineraryTest` (dont `deadSpurRejected…`, `…NeverFabricatesConnector`) | navigation : aucun raccord au-dessus de 0,01 m n'est prouvé (règle Work reprise) ; **sécurité : géométrie et praticabilité séparées**, trek réel 52 % « incertain » | praticabilité sur place |
| 8 | Point-à-point trop enfoui (Run51) | action d'arrivée visible sans ouvrir la carte | `pointToPointModeMakesTheArrivalActionVisibleWithoutOpeningTheMap` | sans objet | trouvabilité réelle |
| 9 | Trek Guillestre → … → Ceillac refusé (contrôle départ/arrivée) (Run51) | recettes publiques Ceillac avec accès routés | `realPublicCeillacLakeRecipesKeepRoutedAccess…` | trek suivi (100 % de progression simulée), exporté, évalué segment par segment | sur place |
| 10 | « Une géométrie validée ne prouve pas la praticabilité » (KNOWN_ISSUES) | constat écrit, `trailShare`, notes | — | **traité** : `:route-safety-v2`, verdicts expliqués, jamais une garantie | recalibrage des seuils |
| 11 | Captures bloquées : FLAG_SECURE trop large (Run51) | protection arbitrée entre verrou et écrans santé | `HealthWindowPrivacyTest` et parcours Samsung | sans objet | capture réelle |
| 12 | Observations proactives qui détournent la conversation (Run51) | conversation générale intacte sans sélection | `noSelectionLeavesGeneralConversationUntouched`, `metadataAttachmentKeepsTheFreshHealthAnswerAndGeneralConversationIsUnchanged` | sans objet | modèle réel |
| 13 | Santé : verdict « fonctionne / ne fonctionne pas » introuvable (Run51) | refonte Santé V2 en cours | `HealthMetricV2JourneyTest` | sans objet | lisibilité réelle |
| 14 | Hors ligne : marge 5 km, centaines de POI et 40 libellés (Run51) | paquets chiffrés, réouverture sans réseau ; budget de libellés non vérifié ici | `downloadCloseDisableNetworkReopenAndZoomThePersistedZoneFromItsHub` | `PoiHierarchy` (rang + budget par zoom) proposé en phase 1, non intégré | lisibilité du fond |
| 15 | Sécurité, restauration, gros volumes (0.43) | SQLCipher, restauration additive et idempotente | `twentyThousandSourcesRestoreExactlyAndCancellationLeavesNoPartialData` | aucune persistance ; signalements : interface seulement, position masquée | Keystore, arrêt réel |
| 16 | Carte du corps et exercices « 2008 » (directive V2 §26) | renderer Work conservé pour la candidate, « pas une cible définitive » | revue Work du 8 octobre | **atlas 2027 et visuels 2027 livrés** (§1–2) | lisibilité, temps de dessin, captures |
