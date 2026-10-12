# Revue de conformité d'assemblage Outdoor — Mistral Audit, cycle 14

- SHA Cursor contrôlé : `31d98f6886052ec1f36163bc7c0012e7e8d8c670` (`feat(outdoor): confirmer un lieu avant d'en faire une étape`, figé — l'arbre de travail de Cursor n'a pas été touché)
- Méthode : copie de contrôle (worktree détaché), code relu + tests discriminants exécutés. **Ce document est une revue d'assemblage, pas une qualification des développements ultérieurs.**
- Date des contrôles : 12 octobre 2026

## Verdict : **ASSEMBLAGE CONFORME** — aucune correction demandée pour le périmètre contrôlé.

## Tests exécutés par l'audit (indépendants, sur copie du SHA figé)

| Suite | Niveau | Tests | Échecs |
| --- | --- | --- | --- |
| `PlaceAdmissionTest` (4 scénarios moteur d'admission) | JVM | 4 | 0 |
| `RoutePlaceChainJourneyTest` (4 scénarios chaîne visible) | Robolectric SDK 34 | 4 | 0 |
| `DesignSystemJourneyTest` (CL-13 conservé : troncature + hauteur icône/chevron) | Robolectric | 2 | 0 |
| `RouteItineraryJourneyTest` (réordonnancement/id) | Robolectric | 1 | 0 |
| **Total** | | **11** | **0** |

## Garanties présentes (les 8 exigées, vérifiées code + tests)

1. **Seuls les points suffisamment précis sont confirmables directement** : `PlaceAdmission.providerPointConfirmable` = ADDRESS (housenumber) ou FEATURE (sport/nature) uniquement — même seuil que le moteur Grok qualifié (`PlaceRoutePoint` exige `ADDRESS|FEATURE` pour PRECISE_RESULT : **l'écart d'adaptation n'existe pas, les contrats concordent**).
2. **Lac/cours d'eau/territoire/imprécis jamais automatiquement exacts** : WATER + commune/administratif → AREA (« n'est pas une position exacte ») ; quartier/lieu-dit → LOCALITY ; rue → STREET — aucun `place-confirm` affiché pour ces cas (test lac : bouton absent, étape absente).
3. **Placement volontaire conserve la coordonnée réellement sélectionnée** : `NativeMap.kt:446-458` — le tap convertit l'**offset écran en coordonnée géographique** (`geographic(world + (off - centre)/échelle)`) puis `choose(point, …)` : c'est bien le point touché, pas le centre de carte.
4. **Annulation et recherches vides ne créent rien** : `place-cancel` → `pendingIndex=-1`, rien d'inséré (test : repository vérifié vide après annulation lac) ; requête blanche → aucun appel fournisseur (`assertEquals(0, calls)`) + message « Recherche vide ».
5. **Homonymes distinguables** : `PlaceAdmission.sharesAName` (baseName avant le tiret cadratin) → bandeau `place-homonyms` ; aucune fusion ; test deux Annecy (France vs Nouvelle-Écosse) : aucun choix automatique, aucune étape.
6. **Modification/réordonnancement/réouverture conservent identifiants et choix** : `RouteWaypointEdits.replace(stops, editingStopId, …)` par id ; test adresse → modifier → « Revenir au point de départ » → l'étape éditée est conservée ; `RouteItineraryJourneyTest` verrouille les ids au réordonnancement.
7. **Tests d'interface réels, sans assertions permissives** : 9 `assertDoesNotExist` (négatifs avant geste : pas d'étape avant confirmation), vérification directe du repository après annulation, `assertEquals(0, calls)` sur le fournisseur — pas d'assertion tautologique.
8. **CL-13 : accessibilité/200 %** : `DesignSystemJourneyTest` **2/2 sur le SHA figé** (CL-12 jamais caché + CL-13 icône/chevron à hauteur du titre) ; `place-confirm` cible 48 dp (`heightIn(min = 48.dp)`).

## Écarts entre qualification moteur Grok et adaptation Cursor — constat

**Aucun écart sémantique.** Cursor a adapté la classification au géocodeur IGN du produit (`PlaceAdmission` sur `PlaceResult` avec catégories et `ignType` — classes WATER/NATURAL/SPORT explicites, plus fine que le `PlaceSearch.Precision` du lab) mais **le seuil d'admission est identique** (ADDRESS|FEATURE), la confirmation reste un geste explicite, et l'absence d'alternative reste honnête (le lac dit « Touchez la carte pour placer »). L'adaptation est une implémentation fidèle du contrat L-GK-13, pas une divergence.

## Réserves (n'exigeant aucune correction avant bêta, à traiter dans le cycle normal)

- Niveau de preuve : JVM + Robolectric uniquement — aucun instrumenté, aucun GPS réel, aucun Galaxy (chaîne testée avec géocodeur simulé borné, tuiles absentes : normal à ce stade).
- Le diff `c987cbb → 31d98f6` ne contient **pas** les moteurs L-ML-08→10 (commit message le dit, conforme aux verdicts en attente de report sportif).
- `PlaceAdmissionTest` couvre le moteur d'admission produit ; le banc `place` du lab (82/82, cycle 9) reste la référence pour la recherche/place du lab — les deux vivent en parallèle sans contradiction.

## Actions nécessaires pour Cursor avant la bêta (rappel des items ouverts, hors périmètre de ce SHA)

1. Raccord sportif (L-ML-07→10, référence lab `525746d`) — en cours, l'audit reprendra à publication.
2. Adaptation `HealthHistoryHost2027` (mapping `limited` → `HistoryRead.TooDense`) — verdict cycle 11.
3. Branchement `FirstUseMemory` (L-CL-11) — verdict cycle 11.
4. Instrumentés Outdoor avec `ProbeLocationService` + campagne localisation.

**Cette vérification est close. Aucune correction fictive produite.**
