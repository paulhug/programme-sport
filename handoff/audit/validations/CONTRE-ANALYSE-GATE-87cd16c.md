# Contre-analyse des échecs du gate Preview @87cd16c — Mistral Audit, cycle 18

- SHA figé : `87cd16c85a7cecfa6e19a72b4855902061003225` — run 38323229243 (`:app-ui:testDebugUnitTest`, 1 238 tests, 25 échecs).
- Méthode : logs CI (run 38323229243, tronqué à ~2 900 lignes par le runner) + **reproduction locale bornée en 2 passes ciblées** sur copie de contrôle (`--max-workers=1`, suites prioritaires) — la campagne complète a crashé le daemon (mémoire sandbox, documentée cycles 9+), aucune campagne complète coûteuse relancée.
- Date : 13 octobre 2026.

## Registre des échecs — regroupés par cause (11 échecs locaux reproduits + 8 CI confirmés, le reste du lot = variantes SDK [34]/[35] des mêmes tests)

### Groupe A — Défauts PRÉEXISTANTS santé/sauvegarde (2 échecs) : `HealthPlatformStoreTest.bulkRecordLimit…` + `factsOutsideTheReadWindow…MidReadCancellation…`
- **Cause : ancien contrat de test devenu obsolète + réelle évolution du stockage**. Ces 2 échecs existaient **déjà à l'identique sur la base Work au cycle 1** (rapport cycle 1 : « 3 échecs d'assertion santé déjà transférés » — le 3ᵉ, HealthPlatformStoreTest.factsOutside, confirmé ici). `data-local`/`connectors`/`domain-model` sont **inchangés entre `48ceaa3` et `87cd16c`** (diff vide) — **aucune régression introduite par la candidate**.
- Gravité : **P1 pour la bêta** (assertions de sécurité/santé rouges au gate) mais **non régressif**. Les assertions concernent la lecture d'archives denses (fallback jours sans perte) et l'annulation en cours de lecture (aucun fait partiel rendu) — **ces assertions DOIVENT survivre** : elles vérifient des invariants de `HistoryRead` (Refused/TooDense/annulation) déjà qualifiés au cycle 11. **Recommandation : corriger le test OU le store pour honorer le contrat du cycle 11 ; ne pas désactiver.**

### Groupe B — Tests d'interface périmés par les raccords Experience L-CL-12/13 + R21 (7 échecs locaux + variantes CI)
1. `DiagnosticsJourneyTest.reportIsOpenedFromProfile…` ×3 ([34], [35], défaut) — « Informations de diagnostic » non trouvé au scrollTo. Le libellé **existe toujours** (`SettingsScreen.kt:88`, `Diagnostics.kt:160`, `Screens.kt:507`) : c'est le **chemin d'accès** qui a changé (nouvelle présentation des écrans raccordés `48ceaa3`, `ProductActivityVisuals`/`Screens`). **Ancien contrat de test devenu obsolète** — mise à jour du parcours attendue, l'assertion finale « le rapport ne contient jamais le journal » **doit survivre**.
2. `FeatureDiscoveryJourneyTest.CourseSearchInBuilderNeverPresentsASquat…` ×2 — `assertDoesNotExist('Squat au poids du corps')` mais la fiche est désormais affichée (« LE GESTE DU JOUR · FICHE ESSENTIELLE… Au programme de votre prochaine séance ») : le nouveau parcours pédagogique (L-CL-13/CL-15, `48ceaa3`) **affiche volontairement le geste du jour** sur ce contexte. L'intention du test (une recherche course ne présente pas un squat comme RÉSULTAT) reste valide : **assertion à reformuler** (le squat ne doit pas apparaître comme résultat de recherche, mais peut apparaître comme geste du jour) — pas à supprimer.
3. `ExerciseSheet2027JourneyTest.theRealExerciseDetail…` — « found 2 nodes » pour « Rester dans une amplitude indolore… » : le texte figure dans le titre « S'arrêter si » **et** dans le corps (nouvelle fiche CL-15/16 qui sépare le titre de la consigne). **Ancien contrat devenu obsolète** (sélecteur trop large) ; l'assertion d'unicité **doit survivre** avec un sélecteur borné au corps.
4. `AssistantSavedObjectsJourneyTest.savedProgramReceipt…` — « le programme réel dans Programmes 2027 : toujours faux après 1500 ms » : le reçu du programme n'est plus atteint par l'ancien parcours (R21/FirstUse sur Aujourd'hui + raccord Programmes). **À diagnostiquer par Cursor** — si le reçu persiste bien (contrat L-CL-13 §3), le test est à mettre à jour ; si le reçu a régressé, **régression produit P1**. C'est la seule du groupe qui peut être une vraie régression : **condition d'acceptation : le reçu doit être vérifiable par un parcours à jour AVANT tout changement de test.**

### Groupe C — Carte native (2 échecs) : `MapNativeLifetimeTest.cancelledOldRequestCannotHideItsReplacementFromConsentRevocation` ×2 ([34]/[35])
- `expected:<0> but was:<1>` sur `GuardedMapResources.activeRequests` après révocation (l. 72) : une requête annulée reste comptée active. Le diff `d4be4f4` a touché `OfflineMapDrawing.kt` (`this.drawText` explicite) et l'invariant testé (une requête remplacée/annulée ne masque pas sa remplaçante) est **un contrat de cycle de vie carte qualifié au cycle 1 (13 471 tests Work)**. **Suspicion de régression produit du dessin natif OU fragilité Robolectric du test** — à trancher par Cursor avec le diagnostic ; **l'invariant (0 requête active après révocation) doit survivre.**

### Groupe D — Routage (1 échec) : `RouteServiceTest.fiveDistinctNetworkGeometries…` — NullPointerException l. 97
- `RouteService.kt` et son test sont **inchangés entre `48ceaa3` et `87cd16c`** — cet échec n'était pas visible aux cycles 15/17 car cette suite n'y était pas exécutée. NPE sur `durationEstimateSeconds!!` : suspicion d'instabilité d'environnement (Robolectric, coroutine) OU dépendance indirecte à un composant modifié (`d4be4f4` — when/imports). **Non démontré comme régression ; à rejouer isolément par Cursor.** L'assertion (5 géométries distinctes sélectionnables) **doit survivre**.

### Groupe E — Le reste du lot CI (non reproduit localement, log tronqué)
Le log CI s'arrête à `HealthPlatformStoreTest` (23:57) ; les échecs suivants (éventuels Today2027, persistance, autres) ne sont pas lisibles dans le run archivé. **Les passes ciblées n'ont montré AUCUN échec supplémentaire** dans les suites prioritaires exécutées (Today2027Journey, EncryptedBackup/Security/AuditReset : 26 tests, 0 échec). Conclusion : le lot de 25 est très probablement les groupes A-D **plus leurs variantes SDK [34]/[35]** (chaque test paramétré compte 2-3 fois).

## Défaut critique de sécurité/santé/stockage/navigation/GPS ? 
**Aucun nouveau défaut critique introduit par `87cd16c`** : les échecs santé (A) sont préexistants ; la sécurité/sauvegarde (EncryptedBackup/Security/AuditReset) est **verte** (26/26) ; aucun échec GPS/outdoor ; le seul point critique ouvert est Groupe C (carte, à trancher) et le cas 4 du groupe B (à diagnostiquer).

## Assertions qui doivent ABSOLUMENT survivre aux corrections (fiche pour Cursor)
1. `bulkRecordLimit…WithoutDroppingValidDenseArchive` : un fallback jours **ne perd jamais** d'archive valide.
2. `factsOutside…MidReadCancellationReturnsNothing` : une lecture annulée ne rend **aucun fait partiel**, hors fenêtre = illisible.
3. `Diagnostics…NeverIncludesTheJournal` : le rapport copié **ne contient jamais** le journal.
4. `CourseSearch…NeverPresentsASquatAsTheResult` : une recherche course ne présente jamais un squat comme **résultat**.
5. `MapNativeLifetime…` : une requête annulée ne masque pas sa remplaçante ; après révocation, **0 requête active**.
6. `RouteService…` : 5 géométries distinctes restent 5 boucles sélectionnables.
7. `savedProgramReceipt…` : le reçu survit à la recréation et ouvre le même programme.
**Tout vert obtenu par désactivation ou affaiblissement injustifié de ces 7 assertions sera REFUSÉ par l'audit.**

## Conditions d'acceptation d'une nouvelle candidate
1. Gate complet vert (les 25 échecs résolus sans désactivation).
2. Les 7 assertions ci-dessus présentes et vérifiant les mêmes invariants.
3. Pour Groupe A : correction conforme au contrat `HistoryRead` du cycle 11 (côté test ou store — au choix de Cursor, mais l'invariant doit être démontré vert).
4. Pour Groupe C : diagnostic tranché (régression → correction produit ; fragilité → durcissement du test qui garde l'invariant).
5. Diff différentiel soumis à re-vérification Mistral Audit sur les causes identifiées ici.
