# Qualification du correctif Cursor c77fa26 — Mistral Audit, cycle 19

- SHA candidat : `c77fa26ee7263adcfa288fc586a3f1015998e7f2` (PR #48, base du dernier gate `87cd16c`, run 38323229243).
- Date : 13 octobre 2026. Aucune branche de développement modifiée ; aucun workflow lancé.

## 1. Correction de la méthode du cycle 18 (transparence)

Le cycle 18 s'est appuyé sur un log `gh --log` **tronqué à ~2 900 lignes** et a conclu à tort « aucun nouveau défaut critique ». Le cycle 19 a récupéré le **journal complet (4 515 lignes)** via l'API `actions/runs/…/logs` : **25 échecs nominatifs confirmés**, dont 4 groupes manqués au cycle 18 :
- **`LiveEditJourneyTest.pauseSurvives…[35]` — NPE PRODUIT réel** (`Today2027.kt:231` : `ClaudeTodayCheckpoint.resolve` sur valeur nulle de `rememberSaveable` après restauration API 35) — **défaut critique crash Aujourd'hui, manqué au cycle 18**. Corrigé par c77fa26 (voir §3).
- `HealthSessionJourneyTest.activeProgrammeAnnotation…` — ComposeTimeout 20 s (bouton d'interruption déplacé dans la feuille « Adapter ou signaler ») — **le classement cycle 18 en « réserves liées au SDK » était partiel : c'est un parcours à mettre à jour, corrigé par c77fa26 côté test** (non exécutable ici, AAR Samsung absent — reste une **réserve CI**).
- `PlanningJourneyTest` ×2 (`nextSessionShows…`, `recoveryPreview…`) — anciens libellés (« Adapté : » générique ; « Reprise · étape 1/3 ») remplacés par les formulations Experience ; `progress-history` maintenant asynchrone.
- `UiJourneyTest` ×7 (journal vide [34][35]+défaut, équipement, préférences ×2, « Votre profil » non trouvé) — recherche résolue sur `Dispatchers.Default` après le clic : assertions partaient trop tôt ou un autre onglet reprenait la main.
- `NearbyVenueJourneyTest` ×2 — le toucher ne prépare que le lieu (L-GK-13 confirmé au cycle 14) : le test exigeait la sélection sans confirmation.
La conclusion « aucun défaut critique » du cycle 18 est **retirée** pour le run source ; elle reste valable pour ce que le cycle 18 avait réellement analysé.

## 2. Environnement de l'audit — méthode abandonnée et documentée

Campagne complète (1 238 tests) **non tentée** (daemon Gradle : crash mémoire reproductible ≥ 3 fois sur cet hôte — même cause environnementale, règle des 2 échecs appliquée ; le gate CI de référence utilise Java 21 GitHub-hosted, non reproduisible ici). **Aucun sleep long supplémentaire** après recadrage. Les contre-tests indépendants ont été exécutés en **passes bornées, une à trois suites par daemon** :

| Contre-test indépendant exécuté par l'audit @c77fa26 | Résultat |
| --- | --- |
| `LiveEditJourneyTest` (crash Today2027, 15 tests) | **15/15, 0 échec** |
| `HealthPlatformStoreTest` (16 tests) | **16/16, 0 échec** |
| `MapNativeLifetimeTest` + `RouteServiceTest` | **8/8, 0 échec** |
| `Training2027JourneyTest` + `PlanningJourneyTest` + `FeatureDiscoveryJourneyTest` + `ExerciseSheet2027JourneyTest` + `NearbyVenueJourneyTest` | **27/27, 0 échec** |
| `AssistantSavedObjectsJourneyTest` + `SportJournalJourneyTest` | **7/7, 0 échec** |
| **Total indépendant** | **73/73, 0 échec** |

Non exécutés par l'audit : `UiJourneyTest`/`DiagnosticsJourneyTest` (correction = helper `ProductNavigation` partagé, vérifié statiquement ci-dessous), `HealthSessionJourneyTest` (**AAR Samsung absent — réserve CI**, jamais vert localement), variantes [34]/[35] non ciblées.

## 3. Revue différentielle des 12 fichiers — par priorité

**Aujourd'hui (crash P0 du run source)** : `Today2027.kt` — le checkpoint `rememberSaveable` redevient nullable (`MutableState<ClaudeTodayCheckpoint?>`) ; **un null restauré (API 35) est reconstruit depuis la scène via `ClaudeTodayCheckpoint.of(savedKey, scene, TodayUi.initial(scene))` — aucune séance inventée** (le commentaire in situ l'exprime), l'écriture repasse par `checkpointState.value` (sauvegarde conservée). La séance active vit dans le checkpoint reconstruit depuis l'état réel : pas de perte d'état valable démontrée. **Contre-test 15/15 vert, y compris pause/recréation.** Conforme.

**Santé** : `HealthDashboardReading.kt` — le cache chaud **signale chaque jour demandé puis `ensureActive()` avant de publier** : une annulation en cours de lecture ne publie plus le cache (invariant 2 du cycle 18 rétabli, défaut réel corrigé côté produit, pas côté test). Le repli quotidien trie désormais `start` descendant puis révision ascendante (« l'ordre de l'oracle ») — l'invariant 1 (aucune archive valide perdue) reste : le refus > 2000 est conservé et le tri ne supprime rien. **Contre-test 16/16 vert.** Conforme — ce sont des **corrections produit, pas des affaiblissements**.

**Outdoor/carte** : `MapNativeLifetimeTest` sépare désormais `successes` et `denials` — **0 requête active, 1 refus, 0 tuile reçue après révocation** : l'invariant 5 est renforcé (le compteur unique confondait succès et refus — le test d'origine comptait les deux dans `replies`). `RouteServiceTest` exige maintenant **durée nulle + note « dénivelé reste inconnu »** pour des boucles sans dénivelé — l'invariant 6 (5 géométries distinctes) est conservé et **l'absence d'invention de durée est ajoutée** (le `!!` du test d'origine plantait sur une durée nulle légitime). **Contre-tests 8/8 verts. Conformes — renforcements, pas affaiblissements.**

**Parcours** : `Training2027JourneyTest` exige la phrase exacte de `TrainingReport` (PARTIAL formulée et non comptée — invariant du cycle 17) ; `PlanningJourneyTest` exige la cause réelle (« +2,5 kg », « étape 1 sur 3, 70 % de la dose d'avant », 7 répétitions, série enregistrée 10/10) via un tag précis — **les assertions métier sont conservées et précisées** ; `FeatureDiscoveryJourneyTest` borne l'absence du squat **au dialogue du compositeur** (`isDialog()`) tout en exigeant « Choisir dans les résultats » — invariant 4 respecté dans son intention (le squat-geste-du-jour sur Aujourd'hui n'est pas un résultat) ; `ExerciseSheet2027JourneyTest` borne le sélecteur au bloc `exercise-sheet-stop` (invariant d'unicité conservé) ; `NearbyVenueJourneyTest` **ajoute** l'étape `place-confirm` (invariant : sélection seulement après confirmation — conforme au cycle 14). `ProductNavigation` attend la surface réelle (`awaitOrDump`, pas de délai artificiel) et `AssistantSavedObjects` attend le hub (`programs-back|reading|unavailable`) : **invariant 7 (reçu persistant) démontré par parcours à jour, pas affaibli** — contre-test 7/7 vert (y compris `SportJournalJourneyTest` 6/6 : reçu, legacy, PARTIAL non comptée).

## 4. Les sept invariants du cycle 18 — statut

1. Fallback jours sans perte : **préservé et prouvé vert** (correction produit du tri, 16/16).
2. Annulation = aucun fait partiel : **préservé et prouvé vert** (correction produit du signalement de progression).
3. Rapport sans journal : préservé (Diagnostics corrigé via `ProductNavigation`, vérifié statiquement — non exécuté isolément par l'audit).
4. Pas de squat comme résultat course : **préservé** (borné au dialogue, intention conservée, 8/8).
5. 0 requête active après révocation, tuile jamais acceptée : **préservé et renforcé** (compteurs séparés, 4/4).
6. 5 géométries distinctes : **préservé** + durée jamais inventée sans dénivelé (4/4).
7. Reçu survit à la recréation : **préservé** (parcours à jour, hub attendu, 7/7).
**Aucune assertion affaiblie détectée. Aucune désactivation.**

## 5. Anomalie détectée dans le correctif : secret-test-fixtures (à corriger avant le gate)

**Constat démontré** : `c77fa26` **supprime les 2 exceptions** ajoutées par `87cd16c` dans `tools/secret-test-fixtures.json` (blob `3f016544` ≠ blob Samsung `f17a5ab31`), alors que **le message de la PR #48 affirme que le fichier « reste le blob Samsung f17a5ab »** — affirmation **inexacte**. Les fichiers concernés (`SportJournalJourneyTest.kt`, `SportConsolidationTest.kt`) sont **inchangés** entre les deux SHA et contiennent toujours la phrase synthétique « motdepasse-local-uniquement » : **le contrôle d'historique (secret-scanner) rejettera vraisemblablement ces deux fichiers au prochain gate**, recréant un échec évitable. **Action Cursor avant le nouveau gate : rétablir les 2 exceptions (blob `f17a5ab31`) ou éliminer les phrases des tests — l'un des deux, pas un dépassement silencieux du scanner.** Ce n'est pas un défaut produit, c'est un **risque de gate détectable immédiatement** (l'objectif du cycle).

## 6. Réserves

- `HealthSessionJourneyTest` : corrigé côté test mais **jamais exécuté** (AAR Samsung absent de cet hôte ET de l'hôte Cursor) — **réserve CI obligatoire** : doit être vert au gate GitHub avant APK. Ce n'est pas une preuve verte.
- Variantes SDK [34]/[35] des suites corrigées : non rejouées isolément par l'audit (passe ciblée sur le variant par défaut) — le gate complet les couvrira.
- Aucun test instrumenté/émulateur/Galaxy exécuté (inchangé).

## 7. Verdict

**PRÊT POUR NOUVEAU GATE CI, SOUS RÉSERVE d'une correction** : rétablir les 2 exceptions secret-fixtures (ou retirer les phrases synthétiques des tests). Tout le reste du correctif est conforme : corrections produit réelles (crash Today2027, santé), tests mis à jour **sans affaiblissement** (les 7 invariants préservés, plusieurs renforcés), 73/73 contre-tests indépendants verts sur les suites ciblées. Le point secret-fixtures est le seul obstacle immédiatement détectable avant une campagne de 26 minutes — le corriger d'abord économise le cycle.
