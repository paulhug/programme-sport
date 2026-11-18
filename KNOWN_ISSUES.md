# État au 18/11/2026 (branche claude/sharp-knuth-ox64hf)

- CI : le rejeu isolé (une JVM par classe) couvre les trois étapes de tests ; un test bloqué est rejoué seul et les suites non atteintes sont relancées (`tools/ci_v11_regressions.py`). Un vrai défaut échoue deux fois et bloque l'APK.
- Corrigés depuis le 15/11 : `OutdoorTraceConsultationRace` (l'IO finissait avant la suspension ; scénario rejoué), `WeekReviewJourneyTest` (bouton qui bouge après défilement), `FirstGripReference` (arbre non fusionné), `SportLoop` (proposition encore en calcul), six défauts de l'audit Fable (`docs/AUDIT-FABLE-BETA.md`), import TCX rattaché au fuseau de l'appareil, temps d'effort des séances guidées (`activeDuration`).
- Instables sous charge, verts seuls : `LiveStepGuidance`, `LiveEditAdmission`, `FinishedCorrection`, `ProgressLongitudinal`, `SessionContributionOrigin`, `GoalLifecycle`, `PrivateSurfaceSavedState`, `BodyAmbitionHostRevision`.
- Limite d'environnement : `OutdoorTraceRestoreJourneyTest` (restauration atomique indisponible sur l'hôte).
- À vérifier sur téléphone : terrain 3D MapLibre (source Terrarium), contour de commune et chef-lieu (WFS ADMIN EXPRESS), fiche du corps à mi-hauteur, rendu de la nouvelle peau.
- Ouverts : soupçons A, B, C, E, G de l'audit Fable (session dédiée) ; branche `v2/illustrations-minimax` non compilable depuis le lot 9 (`facing` absent de `solveSplitPose`), deux tests rouges avant (bird_dog, burpee) — rien n'est intégré.
- Les listes « Résidus V1.1 » du 15/11 ci-dessous sont périmées : la suite complète du 18/11 (8 628 tests, app-ui + connecteurs + moteur) n'a échoué sur aucun de ces cas ; la préparation du dimanche soir bascule déjà sur la semaine suivante (`WeekActions.prepare`) et `CreationNavigationApplicationJourneyTest` (dont `threeSkippedQuestions`) passe 7/7. Elles restent pour l'historique.
- Anciennes polices Space Grotesk / Barlow conservées inutilisées : la provenance D58 n'admet pas leur suppression.

# Résidus V1.1 — mise à jour du 15/11 au soir

- Relance complète (GrokBot, TZ=UTC, code à jour) : logique métier et données 3356/0 ; app-ui 4196 tests, tout vert hors cas ci-dessous.
- Décision Claude : le dimanche soir, la revue de semaine doit proposer de préparer la semaine qui vient. Aujourd'hui, `WeekReviewJourneyTest#copilotAdoptionOpensTheCanonicalPlannedActivityAndItsStartPreview` échoue le dimanche soir (vert le lundi) : la préparation ne trouve plus de créneau dans la semaine finissante (`WeekActions.prepare` / chapitre du dimanche). Correctif produit à faire : ancrer la proposition sur la semaine suivante quand la semaine en cours n'a plus de jour planifiable.
- Instables, verts seuls : AmbitionMeasuredMethodsApplicationJourneyTest (descente de course déclarée), FirstGripReferenceApplicationJourneyTest, WeekReviewJourneyTest#sourceAndRecreation….
- Limites d'environnement (à vérifier sur téléphone) : rendu BodyImage et DigitalBody, restauration atomique de la trace extérieure.
- Défaut fuseau : HealthPlatformStoreTest suppose un fuseau système UTC (projection préparée en `ZoneId.systemDefault()`, lue en UTC par le test). Sans effet sur l'appli.

# Résidus V1.1 — 15/11/2026 (branche claude/sharp-knuth-ox64hf)

Intégrés : helper/planning-tests, health-tests, misc-tests, live-tests, outdoor-tests, outdoor-fixes (B1, B2, B4 corrigés). Rouges restants, non affaiblis :
- Création : `threeSkippedQuestions` (objectif course perdu au parsing) ; brouillons GoalDraftForms (nom après restauration), FinishedCorrection B6, AmbitionDeclaration B5, Calibration B1 ; RecapCorrectionRevision B7 (conflit).
- SessionRecovery « +30 s » (horloge différente du test).
- Santé P1, P2, P3 (contrat dense), P4, P7, P9 (refus mémorisé bloque Progrès).
- Narration B5, LocalSpeech (simulateur) ; NativeMap caméra B3 (documenté par le helper).
- Limites d'environnement : DigitalBody/BodyImage (rendu), OutdoorTraceRestore (restauration atomique).
- Instables : PlanningSourceReturn, OutdoorTraceConsultationRace (verts en relance).
APK : la CI build-preview ne part que de codex/convergence-experience-20261102 ; le push vers cette branche demande l'accord explicite du propriétaire.

# Réserves V1 actuelles — source reçue 756308, verdicts séparés

Réception Studio supplémentaire : `fa92dfed` rouge causal (reprise autosave après correction bloquée), `1e2b6938` trois PASS/OS0 ; texte corrigé durable, dose appliquée inchangée. Full neuf des neuf modules réellement lancé sur `1e2b6938` à16:44:48UTC, sans filtre et avec compilation AndroidTest/Lint frais ; verdict en attente. Les sources ciblées antérieures restent distinctes, pas un Full composite.

## État courant — correctifs locaux et qualifications distinctes

Candidate locale issue de `615ac5b1` et de la garde de requête Assistant reçue ensuite, non publiée : correctifs de propriété des brouillons Studio/Planning, admission/contexte Assistant et confirmation Santé reçus ; leur présence ne constitue pas une qualification verte.
Source `264f` close : 15 PASS / 1 FAIL, compilation AndroidTest/Lint exécutées, 0 erreur / 98 Warning / 8 Hint ; verdicts conservés séparément.
Confirmation Santé baseline C8 : 1 FAIL causal ; Studio `420` : 1 FAIL causal ; Planning `23e` : 1 FAIL causal après cours canonique20h, deux révisions et zéro activité.
Contexte Assistant même fil `e197` : échec NON CAUSAL reclassé après lecture du bytecode ; l’action sémantique après idle appelle le handler courant. Sur `81748e34`, 9 PASS/1 FAIL de ce témoin, OS1 ; AndroidTest/Lint frais0/98/8. Le protocole corrigé `f27169dc` atteint la frontière effet R2→R3 et échoue causalement ; `36df76c2` passe ensuite1cas/OS0 avec la garde. Production suivie identique817/36df ; native/Lint non sélectionnés sur ce seul supplément.
Les neuf PASS de817 restent ciblés dans leur parent OS1, pas un succès global. [Réception brève et XML bruts](docs/evidence/v1-async-owners-20261105/RESULTS.md) ; les originaux et l’ancien témoin restent inchangés. Une qualification neuve des neuf modules est préparée après les changements de production.
f220 : présence de la vue APP au décor implique par ordre du code retour de onCreate et de l’appel APP getMapAsync pour cette instance ; génération et callback livré non attestés. D52, SDK/GL, FullBE et livraison finale restent non déduits de ces ciblés.
Tout le contenu ci-dessous est conservé ; les résultats récents précisent l’état courant sans réécrire les originaux historiques.

## Réception D52 focus/retrait — sources distinctes

`5c2de9f1` / `removingTheActualComponentCancelsItsTimerAndReinsertionStartsAFreshCounter` : retrait/réinsertion PASS dans parent OS1 (précondition du cas focus FAIL). `c898ce1f` / `actualWindowFocusLossExcludesHiddenTimeAndResumeUsesOnlyVisibleTime` : PASS/OS0 à14:01 UTC, vraie propagation ViewRoot Android/WindowInfo. Native/Lint non sélectionnés ; aucun SDK/GL/S21 acquis.

Présentation sans observateur `2ace2d73` : PASS/OS0 distinct. P4 `fe020d65` : PASS dans parent OS1 ; contrelecture produit STOP → revue → confirmation → activité MEASURED unique, sans écriture avant confirmation ni dépendance à mapReady. JNI/S21 inconnu ; aucun quatre-PASS composite.

Précision Claude #6659357438 et contrôle propriétaire #6659995584 reçus : aucun nouveau manifeste, revue d'archive ou rejeu de présentation. Originaux déjà produits conservés hors publication supplémentaire. f220 reste UNKNOWN : MapView trouvée à313ms, étapes APP onCreate/getMapAsync/callback indiscernables dans les traces existantes.

Candidat `81ec7ac3` isolé/non fusionné, retry FALSE : cinq cas contrôleur/lifecycle et compilation AndroidTest/Lint en cours, verdict non anticipé. Aucun banc/signature/clé le5novembre.

| État | Réserve / réception | Preuve et limite |
|---|---|---|
| OUVERT | Carte S21 et reprise offline | Paire f220 installée : writer FAIL avant callback, reader NON EXÉCUTÉ. Trois séries SDK/Compose API34/API35 à 4 PASS chacune ne réparent pas ce cas et ne prouvent ni pixels ni seuil physique 1s. Attente UI examinée sans cause SDK attribuée. |
| NON ACQUIS GLOBAL | Full actuel | FullBE source `bebf2b70…` : 6797 PASS + 1 FAIL export / 6798, zéro skip, gate FALSE. Les succès ciblés ultérieurs n’en font pas une campagne globale verte sur 756308. |
| RISQUE BORNÉ | Mutation export historique | Original.large `e3e82cf7…` : une tentative stable, zéro rejet, NON-REPRODUCTION instrumentée. Cause FullBE UNKNOWN ; la réacquisition n’a pas été exercée, aucune cause de chargement/animation déduite. |
| ACQUIS CIBLÉ | Coach pause et D51 | Coach13 `d842c7c4…` PASS et D51 GREEN13 `4c141a41…` PASS, nativecompile/Lint 0/98/8. Les lignes «qualification attendue» historiques ne sont plus actives. La preuve de réouverture Room est reçue séparément sur31d4, dans la ligne dédiée. |
| ACQUIS CIBLÉ | D51 accessibilité | Source `756308124e8da658c8f954c9f6e4ee395481a5d0`, 1 PASS, archive SHA256 `43fc00910358c10514fd3c74b93cc0bac07384943b4f97536b31498d808cbb8d`, contre-réception D favorable. 360dp/LocalDensity2/palette sombre, scroll/texte/boutons et callback 2401/720/respect/FCnull ; pas Room, IME, TalkBack ou HC physique. Native/Lint NON SÉLECTIONNÉS. |
| ACQUIS CIBLÉ | D51 vraie réouverture Room | `31d4e0dbdd484707dca0e868577a26883b66077b` : 1 PASS/OS0/gate TRUE ; refus frais sans écriture, sauvegarde explicite puis nouvelle instance Room/Repository relisant exactement2640.123456 et l’historique. Gateway provider/clé synthétiques, aucune permission OS/provider physique ou mort de processus prouvés. |
| ACQUIS CIBLÉS / ACCEPTANCE À FINIR | D-52 attente carte et continuité hôte | fe020 : C GPS→trace→P4 canonique PASS dans une campagne1PASS/1FAIL/OS1/gateFALSE, nativecompile/Lint0/98/8 séparés.2ace : présentation sans observateur1PASS/OS0/gateTRUE après application des arguments avant budgets, Main identique. Les trois campagnes antérieures restent archivées. Focus et retrait/réinsertion reçus séparément ci-dessus ; retry isolé désactivé, aucune admission SDK/GL/S21 ou réparation D-50. |
| RÉTABLI | Transport Git | Vrais push normaux et lecture rétablis, cause du 401 UNKNOWN. Les passages historiques «401 actif» ne bloquent plus la publication actuelle. |
| RÉSERVÉ | Réceptions privées distinctes | CW0818+2/visa, C14 selon oracle, mesure HC et dossier final restent à recevoir selon leurs contrats ; les protections de dépenses cloud restent inchangées, sans garantie fournisseur inventée. |

Voir [l’état opérationnel et la matrice des sept places](HANDOFF.md). La réserve Grid UNKNOWN n’est pas un nouveau blocage V1 ni une demande de répétition. Le test Room `31d4e0db…` est clos 1 PASS/OS0/gate TRUE avec contre-réception D ; ses limites sont conservées dans la ligne propre. Compilation AndroidTest/Lint e634 close OS0/gate TRUE à 11:25:49.615441 UTC, 0 erreur/98 Warning/8 Hint ; aucun JUnit/GL/APP/appareil sélectionné par cette campagne. La première tentative infrastructure a quitté OS1 avant toute tâche et reste séparée. D-52 est adopté, ses trois premières campagnes sont archivées avec leurs échecs et son contrôle sans observateur reçu séparément ; aucun retry prématuré ni réparation D-50 déduite. La recette native surface refuse désormais tout build tant qu’une provision de signature admissible n’est pas établie, sans recherche ou création de clé. Aucune campagne physique le 5 novembre ; aucun nouveau main/Release/signature/clé ou visa final déduit. Les preuves originales et tous les anciens rouges restent inchangés.

---

<details>
<summary>Tout l’historique antérieur — preuves et verdicts conservés sur leurs sources, pas l’état courant</summary>

<details>
<summary>Historique conservé — états antérieurs, dont transport 401 et Coach encore attendu ; ne pas les lire comme état courant</summary>

# Réserves V1 — publication rétablie, P0 carte physique encore ouvert

Transport Git résolu par push normaux des originaux : secoursd842 puis central/intégration/PR285b8ad contrôlés indépendamment. Coach13PASS surd842, bilan/relecture à9 et activité unique acquis ; pas de claim rotation/processdeath. D51UI2699 rouge causal puis GREEN4c14113PASS/nativeLint0, précision exacte du champ et callback SAVE, cinq seuls textes Claude reçus ; pas de preuve Roomreopen/HCphysique. Grid original.large e3e82 clos1PASS/15paires/0mutation/0rejet, NON_REPRODUCTION instrumentée ; le FullBE reste son rouge historique à cause UNKNOWN. Upgrade carte conditionnel non exécutable faute de provisions APK/certificats/APP/cache attestées ; aucun nouveau run surface/upgrade ou banc5novembre.

FullBE clos6798/1FAILexport, gateFALSE conservé ; Grid3ec5 clos3PASS/45paires, Trust4d897 clos4PASS nouveaux sans changement produit. Aucun total composite/globalvert inventé. [Preuves et limites](HANDOFF.md).

SDKAPI34,ComposeAPI34 etComposeAPI35 chacun4PASS authentiques NON_REPRODUCTION_NO_CULPRIT, campagnes distinctes. API35run41964683975/188 clos SUCCESS, callbacks1476–2126ms sousseuil diagnostique5s ; aucunbudgetphysique1s validé. DernierS21f220 writerFAILavantcallback, reader offline NON EXÉCUTÉ ; aucune réparationS21 déduite. Nouvelle perturbation surface0/25ms préparée, compilationhôte attendue avantGO, aucune exécution acquise.

Sombre200% reçu sur61fa :1PASS/15paires/4probes, vraie fin Paramètres6976/6976 et StudioAjouter atteint ; aucun nouveau défaut inaccessible démontré ni visa esthétique. HCfractionborne1PASSef7 ; Assistant2PASS complets7e6 après supplément de synchronisation testseul, anciens rouges conservés. Nouveau rouge causal Coach5067 :9répétitions saisies deviennent8 après pause/reprise, vrai commit de série ; correctif appliqué, qualification13 attendue. Le premier mixte7e6 reste rouge de fixture avantpause, distinct du vrai rouge. Repro3359 restehypothèse, prérequisAPI35 reçu/harnais compilé ; publication bloquée par transportGit, aucunrunSurface. GardeAPPD20 intacte. CW0818+2/C14/latenceHC/plafondcloud/visa privé réservés ; aucun banc5novembre, main/Release/signature/clé nouvelle. Wear/directV2.

États historiques ci-dessous, non réouverts automatiquement.


</details>

---


# Réserves V1 — réception aa713, blocage natif non clos

**Carte physique f220** : MapView trouvée à+313ms, map_async_ready=0, writer FAIL après66,774s, reader avion NON EXÉCUTÉ. [Reçu](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6643049378). Aucun verdict cache ni nouveau GO ; les acquis02a restent distincts. Aucun appel au banc le5novembre, aucune nouvelle clé/signature ou donnée effacée.

**Qualification hôte close aa713** :15 tests frais PASS, AndroidTest et Lint exécutés0erreur/98warnings/8hints, sources/SDK inchangés. [Reçu et archive](docs/evidence/map-lifecycle-gateway-aa713-20261104/README.md). Le défaut déterministe de nettoyage pause/stop possède deux rouges avant correction ; destruction désormais tentée malgré ces exceptions. Cela ne démontre pas la cause de getMapAsync f220 ni une libération native effective. Smokes SDK/Compose et sonde APP/HARNESS compilés, NON EXÉCUTÉS en natif.

**D51** :55 PASS sur2d164460 avec deux erreurs Lint initiales conservées ; correction d’indentation2c96, puis Lint04fb et aa713 sans erreur. Trois nouveaux tests exécutent le vrai gateway HC avec client SDK contrôlé ; fournisseur/Watch physiques et latence restent non mesurés. HC minimal V1 uniquement, mesures proposées à confirmer ; aucun score automatique. Wear/SDK Samsung direct restent V2.

**Acquis distincts** :Chemin/formulaires c26,14 tests frais PASS avec AndroidTest/Lint0erreur et trois rouges antérieurs conservés. PR329 déjà reçue sélectivement avec gardes plus récentes à préserver ; pas d’ancien HEAD à fusionner. Full6692 E07 sur sa propre source, aucun total composite.

**Encore ouverts** : création native/reader D50, réception CW0818+2, oracle C14 de première lecture utile scène/région, latence réelle D51 et visa final Claude. CI375a clos INFRA avant guest : build strict02a réussi17m1, puis espace AVD4122Mo<7373Mo. Aucun callback testé ; reprise du runner préparée et contrôlée, résultat non anticipé. [Original](docs/evidence/native-ci-375a-infra-20261104/README.md). Un complément Compose conditionnel est préparé sans déclenchement. Les sections suivantes sont historiques et ne rouvrent pas les campagnes acquises.

---

# Réserves actuelles — full E07 reçu, cache hors ligne et CLOCK encore ouverts

Le full **source `e07da8e4f65636fec6c68123c439e226a371013f`** est reçu vert :6692cas frais/6692PASS/0FAIL/0ERROR/0SKIP, compilation AndroidTest et Lint EXECUTED,0erreur/98avertissements. [Preuves et SUMMARY gatePassed](docs/evidence/final-e07-full-20261104/README.md). Archive SHA256 `c062bba5c8929ac1e6be7ed62fac066e211a6382db7c1638b48e79c363ab1de2`. Il ne qualifie pas les modifications cache de l’intégration `7a0ae6767d083db0eb3bd19fe81cd813fcc3bdc0` ni son WIP réseau à trois états. Les anciens échecs restent conservés sur leurs sources respectives.

**CLOCK : rouge historique conservé, supplément CLOCK2 reçu sur hôte.** Sonde indépendante `/workspace/clock-independent-review/three-second-policy/MemoryQueueProbe.kt`, attente3,115s, politique3s : `max-age=0` livré au SDK mais mémoire et disque encore considérés frais, sortie1. L’horloge d’admission/rétention après attente ne doit pas renouveler la durée calculée avant attente. Le témoin2s échoue également pour la mémoire. Le supplémentCLOCK2 `ab8ea3ca…` corrige cette fenêtre : replay indépendant des mêmes sondes2s/3s reçu vert, SDKmax-age0 et caches mémoire/disque expirés. Les anciens rouges restent conservés. La qualification Gradle du lot composé et le contrôle final de réutilisation vieillie avant callback restent à exécuter ; aucun succès physique ou fraîcheur prolongée n’est déduit de ces sondes.

**Réouverture carte hors ligne : non acquise sur source02a9 installée.** Reçu [6640275158](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6640275158) :3PASS (froid915ms/en ligne868ms/chaud89ms) et1FAIL hors ligne (0géographie pendant10008ms,44témoins,0hitcache/0tentativeSDK valide). La caméra retrouvée ne prouve pas le fond. [Demande de correction6640301166](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6640301166). Prochaine sélection après qualification et GO exacts : référence indispensable puis seul reader après mort en mode avion, sans rejouer les acquis. Seuils1s/10s, vraie géographie/caméra et zéro tentativeHTTP conservés.

Aucun nouveau GO, APK de l’intégration, succès physique hors ligne, FPS, visa esthétique/final ou livraison finale n’est déduit du full hôte. Les sections suivantes restent historiques et ne décrivent pas l’état courant.

---

# Réserves courantes après corrections — 4 novembre2026

Les deux rouges du full29 sont corrigés dans7ea et les8cas concernés passent, avec nativecompile/Lint0/106. Le défaut service est un effacement de la carte terminale par nettoyageforeground concurrent ;DETACH avantworker le corrige. La fixtureLifecycle attend les commits éditoriaux avantprojection ;garde canonique inchangée. Originauxfull29 conservés, pas de full frais global7ea. [Réception](docs/evidence/cw082-final-reception-20261104/README.md).

Restent externes : APK/mesures carte980 et imagesCW081 surS21, C14nouvellelecture utile, vraiCIpublié/finalvisa. CléD20absente du cloud ;posteWindows détenteur nécessaire, pas de substitution de certificat. APIActions Forbidden avantdispatch. Anticipationcaméra read-only aprèsunlock qualifiée26sur29 ;IO encorependante bloque volontairement une privacy inconnue, arbitrageClaude6636074508 ouvert. C18budget250ms acquis163,4ms ;FPSphysiques nonmesurés. PHANTOM-02 n’est pas clos par une correction de helper.

---

# Réserves actives CW081/CW082 — 4 novembre 2026

C18 est acquis sur83415aad : première lecture10k163,4ms,430rapports/0perte/cleanup ; FPS non mesurés. Carte834 : première demande PixelCopy1088ms, fond1551ms, baseline refusée, reader non exécuté. Le correctif de collecte sans barrière idle et les diagnostics sont qualifiés sur980 (28cas/native/Lint), mais pas encore mesurés sur appareil.

Full6ba :6623cas/6622PASS/1PhantomFAIL/0SKIP. Le rouge montre7px visibles puis un pager déplacé123px ; helper stabilisé intégré, assertions journal conservées, retest PASS sur980. Aucun full global vert revendiqué.

CW081 :32cas/native/Lint0erreur106warnings sur6ba. Le traitement générique des footways est accepté par Claude d40 ; déplacement sous les rues intégré,8cartes+2attributions encore à recevoir. C14 scène/région après lecture-first restent à mesurer. CW082 anticipation de lecture caméra production intégrée, qualification26/native/Lint à faire ; aucun défaut de journal ni fermeture PHANTOM-02 déduits du helper.

CI publiée finale toujours ouverte ; api.github.com bloqué par la politique réseau Work. Worktrees et exports originaux conservés.

---

# Convergence Experience #249 — réserves — 31 octobre 2026

Source compilée/testée `202c059d`, base Claude #246 `e549c3b6`. 128 cas hôte ciblés réussis, zéro échec/ignoré ; Lint zéro erreur ; principales sources et AndroidTest Kotlin compilées. Le défaut « partiellement fait puis reporté → non fait » est corrigé avec contre-épreuve rouge conservée et parcours UI vert. Invariants Goose Bay/routage et origine Santé conservés ; ProfileScreen non réintroduit.

**Qualification native encore ouverte** : GitHub n'a attribué aucun runner à la campagne ciblée 41147264127, zéro étape/cas. **Packaging APK encore ouvert** : refus du contrôle automatique avant assemblage, après réexamen également ; accord explicite requis pour les fixtures privées avant label `native-fixtures-approved`. Les compilations Kotlin ne valent pas DEX/packaging ou instrumentation. [Résultats exacts, deux blocages et conditions de reprise](docs/evidence/experience-convergence-batch-20261031/RECEPTION.md).

Windows non exécuté (empreintes aapt2 officielles vérifiées, cache testé Linux). Galaxy/TalkBack physiques non qualifiés. Nouvelles missions MiniMax et GLM non reçues. PHANTOM-02 et SEC-O2 ouverts. Ces limites ne réattribuent pas les anciennes réceptions ci-dessous à la candidate courante.

---

# Candidate croisée #243 — réserves actuelles — 30 octobre 2026

Source combinée `1d8d3c152cc48a761240db81b50279e9d75745b6` : **l'ancien rouge connectors de route partielle est levé sur cette candidate** (MiniMax reçu à l'identique). 3 129 cas hôte réussis, zéro échec/ignoré. Divergence GLM de changement de mois reproduite puis corrigée par repli historique sur jours non ordonnés ; oracle et tests existants conservés. Trois alertes préexistantes d'import caractérisées comme faux positifs, garde ciblé et compilation Kotlin reçus.

Cinq parcours natifs API34/KVM reçus sur `1d8d3c15` ; Lint sans erreur après correction des deux fixtures uniquement unitaires (`8459bcb9`), sans suppression ni changement d’assertion. [Réception native, verdict et limites de la PR brouillon #243](docs/evidence/cross-integration-20261030/RECEPTION.md). Les anciennes réserves ci-dessous restent l'historique de leurs sources, pas des échecs attribués à nouveau à la candidate. Acquisition/écart/recentrage physiques Galaxy toujours non qualifiés. Aucune autorisation de fusion ; PHANTOM-02 ouvert, SEC-O2 inchangée.

---

# Outdoor — corrections de pipeline, réserves physiques conservées (30/10)

Code `175632e585542e5865b8ce546e92ec6de70429b0`, [PR brouillon #241](https://github.com/paulhug/programme-sport/pull/241) vers la centrale. Fraîcheur HTTP du cache raster, callbacks annulés, preuve 304/408 et maintien du mode libre corrigés avec rouges/verts. Diagnostic local enrichi ; source d'enregistrement séparée ; préparation GeoJSON hors Main. [Réception et résultats Android](docs/evidence/outdoor-gps-map-reliability-20261030/RECEPTION.md). Quatre parcours natifs API34/KVM réussis sur `2b344aca`, zéro échec/incomplet/ignoré ; aucune qualification physique Galaxy.

Hôte : 686 réussites/687 cas, un échec connectors de route partielle également présent sur la base centrale isolée ; aucune règle de route modifiée pour le faire passer. Les causes physiques de l'acquisition lente, de l'écart historique ~200 m et de l'absence de recentrage après 20–30 s restent ouvertes. Aucune mesure Galaxy nouvelle, aucun verdict « corrigé sur Galaxy ». [Recette en sept scénarios](docs/evidence/outdoor-gps-map-reliability-20261030/RECETTE-GALAXY.md). C3/PR239 et sa réserve C0 restent séparées ; PHANTOM-02 ouvert, SEC-O2 inchangée.

## État antérieur conservé

# Copilote — longue réponse et clavier : corrigé et reçu sur API 34/KVM (28/10)

Le composeur pouvait sortir de l’écran avec une longue réponse et le clavier ouvert (reçu D : IME vrai, saisie/envoi faux). La conversation réserve maintenant l’espace IME avant de mesurer le fil et la saisie ; bandeaux et navigation en faible hauteur restent défilants. La réponse et le brouillon ne sont pas raccourcis. Le défilement automatique attend aussi le placement de la liste, évitant sa mesure encore détachée.

Source qualifiée **6baeba765b9a4a2193d61cd1f967ad2f74bad3b7** : 33 tests CI ciblés, 102 contrôles du banc et deux passages natifs obligatoires réussis. Cinq géométries reçues avec vrai clavier, dont paysage à 200 % et recréation ; Retour, contexte et P4 et identité de l’activité reçus. Les échecs intermédiaires restent conservés. [Reçu, APK et limites](docs/evidence/candidate-20261028/COPILOT-IME.md). Galaxy et TalkBack physique restent à qualifier avec la [procédure dédiée](docs/evidence/candidate-20261028/RECETTE-PHYSIQUE.md) ; aucun résultat physique revendiqué.

## État antérieur conservé

# CW-UX27-002 — pause puis reprise immédiate : corrigé dans le runtime (27/10, Copilot #201)

Cause racine démontrée : après une commande engagée, `ActiveSessionRuntime.command` rendait la main et l'écran relâchait `busy` **avant** que l'état publié (runtime puis `vm.state`) contienne cette commande. Le geste suivant portait la révision d'avant (`RESUME rendered=WARMUP/0 expected=3b5a113a store=PAUSED/1` → `STALE`). Correction : le runtime ne rend `APPLIED`/`REPLAY` qu'après publication de la révision engagée, et la passerelle écran garde `busy` jusqu'à ce que l'instantané rendu la porte (bornés à 5 s, diagnostics `publication_timeout` / `render_publication_timeout`). Motifs de refus distincts par statut. Aucune donnée perdue ni inventée ; un refus `STALE` légitime (révision réellement dépassée) reste refusé. Non vérifié sur Galaxy physique. Relais [CW-UX27-002](docs/contracts/CLAUDE-WORK-RELAYS.md).

## État antérieur conservé

# Refonte totale 26/10 — pause puis reprise immédiate refusée (préexistant)

Dans une séance guidée, une reprise envoyée juste après la pause peut être refusée (« La commande n'a pas été engagée ; relisez la séance conservée. »). Reproduit à l'identique sur la base `deaa660a` : ce n'est pas une régression de la refonte. Aucune donnée perdue ni inventée. Relais [CW-UX27-002](docs/contracts/CLAUDE-WORK-RELAYS.md).

## État antérieur conservé

# Run99 — un test de guide synchronisé, livraison encore à recevoir

Un assertExists immédiat sur m3d-canvas échoue parmi4248 tests ;le même cas passait au run98. Attente bornée de l'état réel ajoutée au seul helper, sans modifier les illustrations ni les assertions. Run99 rouge et aucune APK. [Réception](docs/evidence/beta-revelation-20261024/RUN-99.md).

## État antérieur conservé

# Run98 — budget de collecte corrigé, livraison encore à qualifier

Aucun défaut de test observé avant l'arrêt imposé à48min ; la fin app-ui n'a pas de reçu complet. Nouvelle marge technique 60min/70min, sans changement applicatif ni assouplissement de signature. Ancien run rouge, aucune APK. [Réception](docs/evidence/beta-revelation-20261024/RUN-98.md).

## État antérieur conservé

# Run97 — correctif reçu, qualification et signature finales attendues

Le défaut de confirmation Santé et la seconde attente Samsung sont corrigés par les cinq blobs finaux Claude approuvés. Le run97 demeure rouge historiquement ; seule la nouvelle candidate exacte peut être qualifiée. Aucun APK officiel revendiqué. Réserves Galaxy/Gemma, PHANTOM-02 et SEC-O2 inchangées. [Réception](docs/evidence/beta-revelation-20261024/RECEPTION-RUN97-CLAUDE.md).

## État antérieur conservé

# Run96 — livraison non qualifiée, un test Samsung corrigé

Android Lint et préflight verts ; la campagne s'est arrêtée sur Health2027JourneyTest (samsungTest), mois attendu minuscule alors que l'action est capitalisée. Correction de l'attendu uniquement, sans affaiblir les assertions ni changer le produit. La variante complète avec SDK officiel doit encore terminer ; aucune APK/signature revendiquée. [Réception](docs/evidence/beta-revelation-20261024/RUN-96.md).

## État antérieur conservé

# Blocages run95 — corrections reçues, qualification finale attendue

NativeMap/Screens suivent désormais leurs états observés. Trois tests périmés masqués par l'arrêt anticipé sont repris par les blobs Claude exacts, avec son visa étendu et l'autorisation propriétaire ; fixture Codex précédente conservée. Résultats locaux Claude : app-ui1479/1479, lint0erreur, sans SDK officiel/signature. Le run95 reste un échec historique et ne prouve aucune livraison ; seul le prochain run final peut qualifier la signature/APK. [Réception](docs/evidence/beta-revelation-20261024/RECEPTION-RUN95-CLAUDE.md). Réserves physiques Galaxy, vrais poids Gemma, PHANTOM-02 et SEC-O2 inchangées.

## État antérieur conservé

# Blocages de livraison constatés dans le run 95

Deux erreurs Android Lint réelles StateFlowValueCalledInComposition : NativeMap.kt:313 et Screens.kt:738. Corrections produit minimales proposées mais non appliquées hors mandat technique/visa courant. Une fixture de reçu Assistant legacy est remise au format sha256-v2 en gardant toutes ses assertions ; sa réexécution Robolectric reste à recevoir. Préflight CI vert, campagne hôte partielle et run rouge, aucune signature/APK. [Réception vérifiée](docs/evidence/beta-revelation-20261024/RUN-95.md).

## État antérieur conservé

# Préflight Preview — état après réception locale consolidée

Les faux positifs d'import et d'exhaustivité sont corrigés ; 18 commandes statiques réussies, scanner historique inchangé. La fixture ZIP locale manquante est retrouvée et ses tests passent. Quatre scénarios V2 historiques restent ignorés faute de leurs commits ; ne pas les compter verts.

Réserve UI non bloquante conservée pour la bêta : Health2027.kt:522, la pastille déjà sélectionnée annonce une action sans effet. Le gate la conserve INFO pour ses seuls octets/ligne/état ; les autres boutons restent contrôlés. Aucun défaut produit déclaré corrigé. [Réception et limites avant CI](docs/evidence/beta-revelation-20261024/PREFLIGHT-94.md). La compilation/signature de cette livraison reste à recevoir, aucun APK disponible revendiqué.

## État antérieur conservé

# Correctif borné du préflight Preview — valeurs de fixture synthétiques

Autorisation propriétaire explicite reçue : les cinq exceptions exactes et la reconnaissance de cette seule liste épinglée par SHA-256 dans le workflow sont approuvées. Aucun changement supplémentaire du scanner ou de l’application.

Le run [40096855647](https://github.com/paulhug/programme-sport/actions/runs/40096855647) a correctement arrêté la livraison avant SDK, compilation et signature : huit signalements `credential-literal` historiques, correspondant à cinq couples exacts chemin/empreinte de valeurs `SYNTHETIC…` dans les fixtures Outdoor. Aucun secret réel identifié. Les cinq entrées sont ajoutées au mécanisme existant `tools/secret-test-fixtures.json` ; aucun motif du scanner, aucune analyse historique ni détection de vraie clé n'est supprimé. Les copies historiques de TraceRestore ont la même empreinte revue.

Le visa Experience reste sur `733c0eb` (= `c6b9a253` + les deux seuls fichiers Claude admis). Aucun code d'application ni test Kotlin n'est modifié par ce correctif. La seule nouvelle donnée de livraison hors documents/workflow est la liste de fixtures ; le garde de correspondance ne l'accepte qu'à l'empreinte SHA256 exacte consignée dans le reçu technique. Pas d'exclusion générale des tests, pas de réécriture d'historique, pas de clé/secret modifié.

Contrôles locaux : structure de chaîne valide, empreintes des cinq fichiers actuels et des trois versions historiques de TraceRestore reçues. Quatorze contrôles existants du scanner réussissent ; un contrôle local ne s'exécute pas faute de l'ancien blob ZIP dans cet instantané partiel. Ce cas n'est pas déclaré vert localement ; la chaîne Actions dispose du checkout historique complet et garde ce contrôle obligatoire. Aucun nouveau banc. La compilation, les tests et la signature restent à exécuter sur le nouveau SHA de livraison, sans réutiliser le run rouge.

## État précédent conservé

# Bêta Révélation — prérequis et limites au 24 octobre 2026

- **Convergence R1–R4 publiée** sur `5ed4e0f` ; 21 contrôles hôtes ciblés et un parcours natif/sept captures réussis avec SDK officiel au même SHA ; reçus et empreintes dans HANDOFF. Aucune preuve physique Galaxy déduite.
- **SDK approvisionné et octets vérifiés avant compilation** via le blob retrouvé par le propriétaire `cc5663cca21cae8b2acf1f0558b98d3bb574bbb8` : 501608 octets, SHA256 officiel. Le constat d'indisponibilité `9adf4af` n'utilisait pas ce paramètre et reste historique, plus un blocage actuel. Aucune connexion Samsung physique déduite de la présence du SDK.
- **Visa final Claude favorable reçu** : [verdict](https://github.com/paulhug/programme-sport/pull/146#issuecomment-6384351473), commit `ce2dadaa`. La condition `c6b9a253` + les deux fichiers désignés est exactement satisfaite dans `733c0eb507aff00b165edb1a2a7e0db15001f4df` ; reçu APPROVED avec base/blobs vérifiés. La recette physique Galaxy demeure hors visa. Signature/livraison à exécuter par la chaîne Preview historique, sans nouveau chantier.
- Les 25 captures de `9adf4af` sont natives et vérifiées, mais précèdent R1–R4 ; certaines montrent encore une préparation asynchrone Santé/figure. Pas de dessin ni de lecture complète déduits de ces images. Les captures ciblées de la nouvelle source sont distinctes. IGN/terrain, OLED, GPU, vrai Gemma, Samsung/Watch, voix et accessibilité physiques restent à recevoir sur Galaxy.
- **Réserve UX non bloquante du propriétaire** : accès Outdoor et pertinence des cinq destinations à observer pendant la bêta ([note](https://github.com/paulhug/programme-sport/issues/148#issuecomment-6384192355)). Aucun nouveau chantier ou réorganisation avant la bêta.
- **Aucune APK signée ou livraison exécutée** à ce stade. Certificat/package/version historiques préservés. Les réserves pré-bêta et décisions de données ci-dessous restent tracées avec leur portée ; aucune nouvelle campagne massive.

# Candidate pré-bêta — réserves au 24 octobre 2026

Lot essentiel figé sur `5a589b5a5a060037b592fcb60c7923ebe634af5b`, reçu par [135 contrôles ciblés hôtes](https://github.com/paulhug/programme-sport/actions/runs/40086662233) (22 JVM / 113 Android-Robolectric) et [trois parcours natifs](https://github.com/paulhug/programme-sport/actions/runs/40086662230), sans échec/erreur/ignoré. Compilation debug interne acquise, aucune APK utilisateur publiée. Défauts de relecture périmée, reprise après annulations, propriétaire d’installation Assistant, marquage de contexte privé et copies Outdoor corrigés ; détail et empreintes dans HANDOFF. Aucun test métier affaibli.

- **Limite connue, sans nouveau chantier avant bêta** : première lecture de 1 095 600 points à 24,974 s sur cet émulateur, réouverture cinq ans 1,464 s, mois 200 ms. Référence 36,895 s sur un autre runner, aucune causalité iso-environnement ni garantie Galaxy. Originaux, sources, nanosecondes, ajouts et correction vérifiés.
- **Non validable ici** : poids Gemma compatibles et vraie génération, SDK Samsung officiel et sa variante, observations physiques Galaxy/GPS/GPU/voix et sélecteurs OEM. Les fixtures ne prouvent pas une communication réelle Samsung/montre ou une praticabilité terrain. Ces réserves ne retardent pas automatiquement la bêta décidée par le propriétaire.
- **PHANTOM-02 ouvert** : cause historique du verrou SQLite non démontrée ; aucun résultat vert ciblé ne le ferme, aucune nouvelle répétition générale. **SEC-O2** reste une décision propriétaire, politique inchangée.
- **Contenu** : illustrations closes, 201 identifiants inchangés. Corpus actuel conservé ; phrases/citations reportées **après la bêta et correction de ses retours**, avant sortie officielle. Aucune attente éditoriale avant bêta. N8 en pause, 2028 exclu.

Ne rouvrir le lot que pour un défaut essentiel établi. Préparer la décision de Bêta Révélation ; aucune livraison utilisateur, fusion main/Samsung, signature Preview, clé, secret, permission sensible ou sauvegarde modifiée sans autorisation correspondante.

## Historique antérieur — limites et instructions remplacées dans les points précisés ci-dessus

# Réception du 24 octobre 2026 — Outdoor natif et Santé

Les correctifs de production `767f7c7`, `162b213`, `5a13e0a` et `f8808b8` sont publiés ; chaîne native corrigée et reçue `4ebfe01`. Propriété raster par vue, reprise visible, callbacks GPS retirés et recentrage à cible inchangée corrigés. Deux lots de présentation Santé Claude intégrés sélectivement, lecteurs/caches acquis conservés. Réceptions : [45 hôtes](https://github.com/paulhug/programme-sport/actions/runs/40038244888), [31 hôtes](https://github.com/paulhug/programme-sport/actions/runs/40038917295) et [2 scénarios MapLibre Android](https://github.com/paulhug/programme-sport/actions/runs/40039065535), zéro échec/erreur/ignoré dans ces trois sélections.

Échecs délimités : le premier hôte `767f7c7` a 118/120 réussites ; deux variantes attendaient un ancien libellé pour une précision inconnue. Assertion remise en cohérence, cas sans suffixe repris dans les 31 ciblés ; aucune réception verte de l'ensemble des 120 revendiquée. Premier natif 40037567871 : compilation acquise, mais sélection Assistant codée en dur, sans preuve Outdoor. Appel corrigé `4ebfe01`, puis deux parcours Outdoor reçus avec pixels raster synthétiques et marqueur interrogé après reprise. Ce défaut CI n'est pas une cause Galaxy.

Limites maintenues : émulateur API 34 et GPU logiciel, aucune réparation physique Galaxy revendiquée ; poids Gemma et SDK Samsung officiel non reçus. PHANTOM-02 ouvert sans cause démontrée, SEC-O2 réservé. Coût initial Santé encore ouvert ; mesures et réceptions précédentes ci-dessous conservées. Aucune APK utilisateur, Release, nouvelle permission, clé, secret, sauvegarde ou politique réseau modifiés.

## États antérieurs conservés

# Réserves courantes — première construction Santé regroupée

Production `c2c42730ee5b840e04cae2bb9bc3ff3fdf0cc8b1` : pliage commun des mois manquants, douze mois maximum, exactitude et caches mensuels indépendants conservés. [67 hôtes](https://github.com/paulhug/programme-sport/actions/runs/40030562438) et [scénario million de points Android existant](https://github.com/paulhug/programme-sport/actions/runs/40030562619) réussis, zéro échec/erreur/ignoré ; aucun nouveau banc ni test supplémentaire compté.

- **Coût initial encore ouvert** : 36,895 s sur 1 095 600 points. Réouverture cinq ans 984 ms, vue mensuelle 205 ms, jour 20 ms ; après ajout 1,183 s et correction 1,885 s, original exact. Cinq pliages bornés au lieu de soixante pliages mensuels démontrés par le test existant ; aucune attribution intégrale de la baisse depuis 54,319 s au code, car le runner accélère aussi l’import indépendant (161,207 → 112,429 s). PSS final 152 609 Kio, pas une mesure de pic ni une garantie Galaxy.
- **Recherche/Progrès** : quatre commits Grok reçus sélectivement et complétés dans `739c25a`, 34 contrôles hôtes réussis (40033494347). Dernier correctif `e870f7a` : décodage hors Main à l’ouverture, cinq contrôles de résolution/navigation réussis (40034330889), zéro échec/erreur/ignoré. Claude ne dispose pas encore d’un nouveau lot publié à recevoir. Les anciens apports Assistant ne sont pas réappliqués.
- PHANTOM-02 ouvert sans cause démontrée ; SEC-O2 inchangé. Galaxy, sélecteurs OEM, vraie inférence Gemma avec poids et SDK Samsung officiel restent non reçus. Aucune APK utilisateur, Release, fusion générale, clé, secret, permission ou format de sauvegarde modifié.

## Réserves antérieures conservées

# Réserves courantes — intégrité des modèles et propositions conservées

Code `c71725e2634a4dae46dabb47ddcfe9db9487a3d3`. Intégration Grok corrigée avant réception : aucune confiance fondée sur la taille avant reçu, remplacement sûr, diagnostic de troncature, annulation propriétaire, proposition conservée dans son fil et relecture explicite en pause. Les reçus locaux existants sont compatibles ; nouvelle preuve SHA-256 après relecture unique, puis réutilisation du cache.

- Réception : 100 ciblés et deux scénarios Android réussis sur `b63c21b` ; 67 contrôles Santé réussis sur `a5309ff`. Dernier code `c71725e` : [39 hôtes](https://github.com/paulhug/programme-sport/actions/runs/40025030541) et [deux scénarios Android](https://github.com/paulhug/programme-sport/actions/runs/40025030547) réussis, zéro échec/erreur/ignoré. Pas de consolidation générale déduite.
- **Premier calcul Santé non résolu** : 54,319 s sur le runner de `c71725e` pour 1 095 600 points. Aucune accélération démontrée par cette campagne ; la précédente mesure de 38,814 s vient d'un autre runner. Réouverture cinq ans 1,526 s, mois 691 ms, jour 28 ms, après ajout 1,637 s et correction 2,717 s ; original exact. Réduction des allocations sans changement d'agrégation, mais aucune instantanéité initiale ni causalité entre runners revendiquées.
- Gemma avec poids réels, mémoire/GPU sur Galaxy, sélecteurs OEM et SDK Samsung officiel non reçus. La mort du processus d'inférence est reçue séparément d'une vraie inférence ; les propositions non confirmées restent en mémoire du processus applicatif.
- PHANTOM-02 ouvert, cause non démontrée. SEC-O2 et limites de livraison conservés ; cartes, TCX et branches Claude/Grok/Samsung préservés.

## Réserves et réceptions antérieures conservées

# Réserves courantes — finalisation Santé, Assistant et fichiers

Code reçu **`723714ae6c4932e0fdc92ded0300bf95fa33deb6`**, [PR #146](https://github.com/paulhug/programme-sport/pull/146), branche `codex/studio-coach-20261020`. [51 contrôles Santé/unités/explorateur réussis](https://github.com/paulhug/programme-sport/actions/runs/40016113297), [deux scénarios Android Santé/TCX réussis](https://github.com/paulhug/programme-sport/actions/runs/40016113451). Les reprises Assistant et fichiers sont reçues séparément par [24 contrôles sur `46aa0f7`](https://github.com/paulhug/programme-sport/actions/runs/40015034315). Les deux échecs de scénario sur `acad7e7` ont été rectifiés sans modification du produit ; aucune requalification générale déduite.

- **Premier calcul Santé encore coûteux** : 38,814 s sur 1 095 600 points synthétiques. Réouverture de cinq ans 1,108 s, mois 260 ms, jour 26 ms ; après ajout 1,255 s, après correction 2,046 s. Original exact. Ces mesures d'émulateur ne garantissent ni instantanéité initiale ni performances Galaxy ; aucun pourcentage causal tiré de runners distincts.
- **Frontières non reçues** : Galaxy, sélecteurs OEM, Gemma avec poids réels et SDK Samsung officiel. Les scénarios de recréation d'Activity ne qualifient pas la perte complète du processus. Les demandes documentaires non confirmées restent en mémoire privée ; après perte du processus, reprise explicite, sans réussite supposée. Les tours Assistant enregistrés restent datés dans le journal.
- **PHANTOM-02 reste ouvert** : cause du verrou SQLite historique non démontrée. SEC-O2 inchangé. Cartographie acquise, aucune APK utilisateur, Release, fusion générale, clé, secret, permission ou format de sauvegarde modifié.

## Réserves et réceptions antérieures conservées

# Réserves courantes — trois régions réelles 12–17

[Archives et notice](regional-archives/README.md), production `da43c624a917d3e631fcf367b35384079addb048`. Réception réussie sur `da43c624a917d3e631fcf367b35384079addb048` : [40004486150](https://github.com/paulhug/programme-sport/actions/runs/40004486150), huit tests régionaux existants et un scénario Android existant couvrant les trois archives. Import/empreintes, réouverture du magasin, échec d’import préservant l’existant et refus de corruption, commandes de zoom 15→16→17, noms et libellés locaux au zoom 17, changement de fond et conservation du parcours prévu et de la trace mesurée sont reçus. Les trois captures natives ont été inspectées. Zéro demande SDK pendant le zoom et premier rendu régional nommé ; après passage au raster, demandes refusées comptées et transport toujours désactivé.

- **Placement des noms** : Les noms de voies restent ancrés sur un sommet réel proche du centre. Parmi les candidats de la fenêtre, le lecteur choisit l’occurrence la plus proche avant dédoublonnage, puis conserve la priorité des catégories et départage par distance. Cela corrige le déplacement d’un nom hors écran après recentrage sur une autre tuile du même chemin, reproduit sur Balconata Chetif à Courmayeur.
- **Dates des archives reçues** : le champ historique a été calculé avant filtrage régional. Affichage « portée non vérifiée » ; aucune date régionale ou date de snapshot n’en est déduite. Pipeline corrigé pour le snapshot PBF attesté, mais sources absentes ici : aucune régénération OSM. Queyras réindexé seulement, métadonnées et tuiles identiques ; nouvelle empreinte dans la notice.
- **Format et couverture** : un niveau de feuilles pris en charge, racine PMTiles conforme et au plus 200 000 entrées. Pas de monde détaillé ni calcul d’itinéraire hors ligne. Capacité inchangée : 64 Mio par archive, 256 Mio et vingt zones partagés avec IGN ; cache d’entrée transitoire ≤64 Mio.
- **Frontières natives** : émulateur API 34 et GPU logiciel. Le bouton et le callback OpenDocument ainsi que la lecture du fournisseur Android sont exercés ; résultat du sélecteur intercepté. Interface système/OEM, redémarrage complet du processus et Galaxy physique non qualifiés par ce scénario.
- **Grand cycle préservé** : les résultats cartographiques ne qualifient pas le cache Santé pluriannuel sur Galaxy, une inférence Gemma réelle/poids ou le SDK Samsung officiel. Les réserves correspondantes restent ouvertes.
- **PHANTOM-02** reste ouvert, cause du verrou SQLite historique non démontrée. **SEC-O2** inchangé.

## Registres antérieurs conservés — statuts historiques

# Outdoor — code publié, validation encore ouverte

[Livraison Outdoor](docs/evidence/outdoor-production-20261023/RECEPTION.md), code `fe639219`. Acquisition, fraîcheur/sélection des fix, recentrage pendant enregistrement, variantes/attributs et continuité corrigés dans le code ; compilation et exécution restent indisponibles. Run 39923304606 refusé avant toute étape sans runner ni artefact, aucune relance identique. Délais/décalage/carte figée Galaxy restent non validés physiquement. Aucun changement du rendu régional Grok. PHANTOM-02 reste ouvert.

# Défauts et validations ouvertes — cycle de fiabilité du 23 octobre 2026

[Livraison publiée, réception bloquée et limites](docs/evidence/reliability-20261023/RECEPTION.md). Les anciens 3918 tests/33 exécutions ne qualifient pas automatiquement les modifications présentes.

- **Réception du code 4697263a bloquée** : hôte 39917446742 et Android 39917446781 échouent avant toute étape, sans runner ni artefact ; cause précise inaccessible. Dépendances locales insuffisantes, réseau Corretto seulement. Dernières corrections/cache mensuel non compilés et non qualifiés. Aucun nouveau succès déduit des reçus précédents.
- **Santé, premier calcul** : lecture initiale de cinq ans/1 095 600 points mesurée à 78 779 ms, puis 44 475 ms après la première optimisation. Coûts finaux du cache mensuel, ajout quotidien, correction et réouverture persistante à recevoir ; aucune instantanéité générale annoncée. Au-delà du budget d’une projection, les sources restent lisibles intégralement et le calcul complet est repris.
- **PHANTOM-02 ouvert** : cause du verrou SQLite historique non établie ; une consolidation verte ne démontrerait pas sa cause et ne fermerait pas le diagnostic.
- **Gemma réel** : propriétés de contexte, tickets, pagination et préparation vérifiées séparément de la qualité d’une conversation. Aucun poids confirmé disponible ; protocole physique borné dans le reçu précédent, sans nouvelles tentatives identiques d’absence de poids.
- **SDK Samsung officiel indisponible** : aucun accès concret nouveau à 1.1.0 ; aucune compilation officielle, permission réelle ni liaison Watch Ultra 2 déduite.
- **Galaxy physique** : sélecteurs document/photo OEM et fournisseur distant réel, GPU/GPS, piscine, Bluetooth/appels, arrière-plan et TalkBack restent à éprouver. Provider Binder synthétique, Activity recréée et JPEG orienté ne prouvent pas ces frontières OEM.
- **Grok régional** : travail séparé sur `grok/regional-map-android-20261023`, HEAD observé `9ef0f2aa` ; aucune réception ou revue de cette nouvelle livraison dans ce cycle. La revue du précédent prototype `64e7ec3c` reste [historique](docs/evidence/experience-reception-20261023/GROK-REVIEW.md).
- **SEC-O2** : décision propriétaire ouverte ; schéma, sauvegarde, purge, tombstones, conflits et chiffrement inchangés.

## Registres antérieurs conservés

# Défauts et validations ouvertes — convergence du 20 octobre 2026

## Réserves de la convergence N1–N9

État et SHA de qualification : [réception active](docs/evidence/convergence-2027-20261020/RECEPTION.md). Les checkpoints datés ci-dessous conservent leurs faits historiques ; leurs anciens mandats ne remplacent pas la directive propriétaire et la passation courantes.

- **PHANTOM-02 reste ouvert** : verrou SQLite historique non reproduit lors du diagnostic précédent, cause non établie. La nouvelle sélection migrations/journal n’est pas une clôture de ce diagnostic.
- **Galaxy physique non qualifié par cette convergence** : usage piscine, mesures de la Galaxy Watch Ultra 2, GPS de terrain, audibilité, Bluetooth/appels, gants et verrouillage physique restent à éprouver. Les fixtures Android utilisent la variante sans SDK Samsung officiel ; aucune connexion montre n’est déduite des enregistrements de test.
- **Photos Outdoor** : copie privée et restauration chiffrée testées ; le sélecteur photo natif et son parcours sur appareil réel ne sont pas couverts par ces seules assertions.
- **Progression aquatique** : les avis d’enseignant sont rapportés par la personne, sans authentification de certification. Les mesures fournisseur ne valident pas la technique. Les capacités avancées restent encadrées ; aucun compagnon Wear OS nécessaire au parcours smartphone.

## Registre historique du 11 octobre 2026


## Checkpoint N — qualification Experience acquise, lab en cours

M source d87c11bf, run 38166999008 : compilation stricte et 33 Robolectric exécutés/verts, dont trois 360 dp / 200 %. La mention « Android à qualifier » du checkpoint M ci-dessous est désormais historique. Aucun ART, TalkBack physique ou Galaxy ajouté. [Reçu M](docs/evidence/resume-2027-20261011/M-CI-RESULTS.md).

N prépare la requalification des nouveaux candidats J/L avec les contre-épreuves Work intactes et des contrôles d'invalidation/comparaison et écritures temporaires ; aucune fermeture avant résultat. Les inspections internes renvoyées aux propriétaires sont précisément identifiées dans le registre. Les six cas natifs K échoués/non terminés et la publication des originaux K/M restent nécessaires. Terminal encore indisponible, API GitHub opérationnelle.


## Checkpoint M — état actif du 11 octobre 2026

K a exécuté neuf tests ART de bibliothèque et un lecteur après arrêt forcé, tous verts. La plateforme reste incomplète : service en échec après 120 s, trois cas individuellement verts, Santé interrompue et quatre cas non commencés à la limite commune 600 s. Work doit isoler ces cas et capturer la phase du service. Le million de points fins est fidèle sous SQLCipher natif, mais l'année froide prend 195,462 s sur émulateur ; aucune mesure Galaxy déduite. [Reçu exact dérivé](docs/evidence/resume-2027-20261011/K-NATIVE-RESULTS.md).

Claude M reporté sélectivement : 16 JUnit purs verts, compilation Android et trois contre-épreuves 200 % avec six parcours existants à qualifier. Grok 6a23db1 et Mistral 4fdfc507 corrigent les violations J/L annoncées ; elles restent en attente de requalification Work, les sections historiques ci-dessous décrivent les anciens candidats. Aucun adaptateur SPORT complet adopté.

Terminal déconnecté après sauvegarde locale M : publication via blobs API vérifiés ; comparaison du snapshot et publication des 21 originaux K à terminer quand l'accès revient. [Passation](HANDOFF.md). Aucune nouvelle preuve physique/Galaxy, aucun poids Gemma réel.


Source : **retour physique 0.46 fourni par le propriétaire dans la demande de réorganisation**. Ce registre ne prétend ni connaître les causes ni disposer de traces privées détaillées. Les corrections ultérieures exigent des contre-épreuves sur le chemin réel ; CI verte ≠ défaut physique réfuté.

| ID / constat ouvert | Garantie de résolution / prochaine preuve |
| --- | --- |
| P46-01 · Pinch Outdoor validé dans la recette Galaxy 0.46.0 | Le propriétaire confirme zoom/dézoom réels à deux doigts. Préserver cet acquis. Couverture de tous fonds/modes et non-régression après activation rotation/boussole restent à vérifier ; ne pas transformer la preuve hôte en couverture physique exhaustive. |
| P46-02 · Scroll excessivement sensible | Arbitrage scroll/pan/drag/pinch, seuils et inertie utilisables à une main ; pas de sélection accidentelle. Mesurer les surfaces touchées avant attribution à un composant. |
| P46-03 · Étapes Outdoor à modifier/supprimer/réordonner | Actions visibles et alternatives accessibles au drag ; ordre/IDs conservés, recalcul annoncé, géométrie périmée non présentée comme valide, annulation sûre. Des tests existent ; cela ne prouve pas la praticabilité du parcours physique. |
| P46-04 · Reprise Assistant après plusieurs jours | Même fil, historique et contexte pertinent, nouveau jour traité comme nouveau contexte temporel ; cold start/process death/runtime relancé sans perte ni réponses anciennes présentées comme actuelles. |
| P46-05 · Assistant encore trop sports-first | Questions ordinaires, reprise de sujet non sportif, contexte volontaire ; aucun détour automatique vers santé/entraînement ni action non demandée. Mesurer avec le modèle réel. |
| P46-06 · Durées non humaines/globalement incohérentes | Formatter commun contextualisé : `1 h 05 min`, `45 s`, allure `5:30/km`, absence explicite ; aucune altération de précision stockée ou des calculs. Correctif commun et contre-tests de la pré-candidate verts ; lisibilité physique à observer. |
| P46-07 · Portée `FLAG_SECURE` à auditer | Matrice locale sensible/ordinaire/dialogue/retour/recreation vérifiée ; vérifier capture et récents réellement sur Galaxy. Maintenir confidentialité et révocation des propriétaires de fenêtre ; ne pas bloquer tout par défaut. |
| P46-08 · Santé trop lente | Temps ouverture/filtrage/drill-down/retour, mémoire et coût recalcul sur archive réelle volumineuse ; charges synthétiques pluriannuelles et fenêtres/drill-down vertes dans le gate local ; pas de réduction d’historique ni faux total pour masquer la lenteur. |
| P46-09 · Fidélité et cohérence des univers | Le propriétaire apprécie le haut de la véritable page Today ; son premier écran était une séance active. Préserver le haut, examiner le bas et les autres univers avec Claude ; ne pas reconstruire ce qui fonctionne ni copier sa disposition partout. |
| P46-10 · Manque d’interactivité, animation, profondeur, « wow » | Prototype vivant puis comportement réel ; transitions continues, états actifs, haptique utile, réduction des animations et accessibilité. Aucun embellissement trompeur de données. |

## Reprise G — qualification native encore ouverte (11 octobre)

Run G `38156734140` : boot KVM 53,993 s, puis accès `/dev/kvm` absent avant le second
précontrôle ; aucun build, cas 3D ou ART exécuté. H réapplique l'ACL bornée de l'utilisateur
du runner entre les deux boots. [Reçus exacts](docs/evidence/resume-2027-20261011/H-KVM.md).
Le défaut de nettoyage AVD est éprouvé sur hôte ; son effet sur le fatal F reste non attribué.

[État exact G](docs/evidence/resume-2027-20261011/G-REPRISE.md). Run F récupéré : boot KVM
52,223 s, build strict vert, second lancement fatal non classifié, **zéro cas ART**.
Défaut de durée de vie AVD corrigé : arrêt de son groupe avant suppression des fichiers,
configurations privées par fixture, deux boots avant build. 25 tests Python hôte et trois contrôles
CI verts ; aucune preuve Android déduite de ces tests. Complément musculaire de Claude reporté,
NativeDrawOps/Canvas renforcé ; compilation/parcours Android à qualifier dans la campagne G.
Mistral expose SportDecisions, mais types/provenance/empreinte à éprouver ; candidat non adopté.
Les validations Galaxy, poids Gemma et SEC-O2 restent ouverts.

## Mandat renforcé — lots C à F (11 octobre)

Lot F : 20 fautes de Claude raccordées, 119 cas ciblés JVM/Robolectric verts. Diagnostic volontaire
GPS distingue attente observée/callbacks/fix de la projection/caméra/rendu. Physique toujours ouvert.
Run E : boot réel en 55,07 s puis build strict vert, mais accès KVM absent après build ; zéro cas ART.
ACL revérifiée juste avant lancement dans F. Conflit du nom Python platform.py démontré et corrigé
par ui_platform.py. Reprise ciblée à qualifier, cause de la révocation KVM non déterminée.
Banc Mistral : AndroidTest absent au candidat f12349de, passation à rectifier ; aucun faux vert natif.

Lot E : complément 3D Claude `db8c4859` raccordé, 69 cas ciblés verts ; conservation des pixels
pendant préparation, retrait au changement de guide/thème et police 200 % éprouvés sur hôte.
GPU/gestes/FPS/TalkBack Galaxy et relecture professionnelle ouverts. Premier run natif D :
compilation strict verte, émulateur mort avant boot, zéro cas ART ; cause inconnue (log supprimé
par l'ancien wrapper). Mode graphique modernisé, catégories de lancement et précontrôle ajoutés,
reprise ciblée à qualifier. Aucun faux vert ni essai TCG.

Lot D : publication tardive d'un GPX après invalidate reproduite et corrigée à la frontière
RouteController/AppModel ; cancel/nouveau fichier/callback réentrant éprouvés. 18 cas contrôleur
et 22 cas Android hôte verts. Instrumentation SQLCipher million de points et runner KVM ciblé
préparés, à qualifier distinctement. Quatre écarts des candidats Grok reproduits (provenance des
heures, locale des deux clés, arrivée nocturne), pas intégrés ; voir la revue lab dans les preuves.

Défauts démontrés et corrigés : préparation Assistant réactivée après release ; fragments/réponses
non liés au fichier demandé ; provenance du tour pouvant suivre une sélection ultérieure ; scan
des jours Santé poursuivi après annulation ; relecture brute redondante lors du seul changement
YEAR/MONTH. Reçus rouges et verts conservés dans
[la reprise](docs/evidence/resume-2027-20261011/README.md). 41 cas ciblés puis 74 régressions verts,
compilation Android/Samsung et sources instrumentation réussie, aucun gate complet.
Un million de points fins exacts au banc hôte ; première lecture complète encore 16,23 s.
Le cache accélère la revisite, pas la première lecture. SQLCipher/ART/Galaxy et poids Gemma réels
restent non éprouvés dans ce lot. GPS/tuiles/GPU, Samsung/HC réels, TalkBack et SEC-O2 restent ouverts.

## Grand cycle — clôture interne du lot B (11 octobre)

Les deux contre-épreuves tactiles du checkpoint A sont vertes. Défaut réel de transmission de
source Santé corrigé et vérifié jusqu’à l’original/retour à la période. Effacement immédiat du
diagnostic de position/rendu à la fermeture vérifié dans la fenêtre hôte protégée. Recyclage des
vignettes/thème/guide absent vert. Union de 459 cas ciblés : aucun échec/skipped restant ; dernier
passage Android Samsung 44/44 vert, compilation unit/instrumentation source réussie.
[Portée et reçus](docs/WORK-CYCLE-2027-20261011.md). **Aucune clôture physique** de GPS/tuiles/GPU,
Gemma réel, grande archive SQLCipher, TalkBack/mort OS ou SEC-O2. Aucun APK/Release nouveau.

## Grand cycle mandat 6108581566 — checkpoint A (11 octobre)

Huit relais adoptés raccordés dans Android ; compilation avec le vrai SDK Samsung et sources
instrumentation réussie, 207 tests modules verts. 103 tests hôte consolidés : 101 verts, deux
contre-épreuves tactiles à terminer (historique long et playback 3D), reçus rouges conservés.
[État et preuves](docs/WORK-CYCLE-2027-20261011.md). Aucun défaut physique fermé.

G46-MAP-02/05 : diagnostic local volontaire étendu aux témoins style/frame/transport, y compris
sans position ; âge monotone, référence, projection et caméra restent séparés. Absence de frame
ou HTTP 304 n’atteste pas un fond correct. Carte GPU/Galaxy toujours ouverte.
G46-HEALTH-02 : lecture multirésolution source réelle, compteur fin et total quotidien couvert
sans overlap ; refus si révision/annulation. Banc synthétique cinq ans 18 000 points ; SQLCipher
et coût d’archive réelle restent ouverts. Gemma réel, process death, accessibilité physique et
SEC-O2 inchangés. Aucune APK/Release/version/secret/permission nouvelle.

## État courant — convergence fonctionnelle (11 octobre)

- **Raccordé / séance réductible** : Today ne remplace plus son accueil par la séance active ;
  réduction/retour/navigation sans mutation, barre et notification sur le runtime autoritaire,
  reprise de l’édition réelle et durée non mesurée en langage humain. CW-TRAINING-005 intégré
  sélectivement. Brouillons par ID conservés lors de la navigation, supprimés à la fermeture ;
  une nouvelle séance n’hérite pas du retour carte précédent. Lisibilité et comportements
  Galaxy restent ouverts, pas de clôture physique.
- **Raccordé / recherche globale** : écran et classement SEARCH-2027 adoptés, objets réels et
  canonical IDs, périmètre personnel fermé par défaut, exclusions Santé/conversations/notes.
  Actualisation par têtes immuables du journal, y compris routes et tombstones ; sélection relue
  et travaux hors Main. « traction » retrouve une fiche dans les bancs ; clavier/TalkBack/police
  200 % et journal privé Galaxy non validés. CW-SEARCH-001 ne reste plus un adaptateur isolé.
- **Raccordé / bas Today** : modules Claude Ma semaine/Geste/Cap ; véritables activités, fiches
  et trajectoires, retour à Today. Parent programme suspendu/archivé écarté et échéance héritée
  conservée ; mutation de statut sur tête courante. CW-TODAY-002 intégré, haut préservé.
- **Raccordé / parcours enregistrés** : chargement IO annulable dans le contrôleur existant,
  réouverture explicite du même ID relisant la révision, sans variante ni remplacement de brouillon
  automatique. Cela ne valide ni position GPS, ni tuiles, ni sécurité d’un itinéraire.

[Preuves et limites du cycle](docs/evidence/functional-convergence-2027/README.md).
**Banc ART API34 non qualifié** : trois essais bornés ont atteint des erreurs de fermeture
ActivityScenario/délais sans succès du corps. Cause de lancement/idle non attribuée au produit ;
reprise utile sur runner accéléré, sans répéter les timeouts TCG. Instrumentation compilée
distincte d’une validation native, rotation et mort OS toujours ouvertes.
**Toujours ouverts** : G46-MAP-01/02/05 physiques, Gemma réel, coût Santé SQLCipher dense,
présentations Santé globales/résolutions multi-familles, vignettes/3D/pédagogie Claude,
accessibilité physique et SEC-O2 propriétaire. Les entrées « Finder fonctions seul » et « recherche
non raccordée » ci-dessous sont désormais **historiques** ; aucune autre limite n’est effacée.

## Nouvelle recette Galaxy 0.46.0 — causes et travaux Work

[Rapport technique](docs/GALAXY-0460-TECHNICAL-RECIPE.md), [matrice de fidélité](docs/GALAXY-0460-PRODUCT-FIDELITY.md),
[relais Claude](docs/GALAXY-0460-CLAUDE-HANDOFF.md). Corrections **locales, aucune nouvelle candidate** :
agrégations de métriques longues et révisions concurrentes, temps indicatif Marche après relief,
attente de préparation Assistant/états de preuve, rotation/nord/orientation, wrapping Today,
tolérance de recherche catalogue et filtres explicites. 149 cas ciblés hôte verts ; pas 149 preuves Galaxy.

**Toujours ouverts avant grosse bêta** : sélection de parcours réellement adaptés aux chemins de
montagne (G46-MAP-01), écart de position apparent non instrumenté (02), qualité native des tuiles (05),
synthèses Santé toutes métriques encore plafonnées (HEALTH-01), Gemma généraliste réellement éprouvé
sur Galaxy (AI-01), Finder transversal et arbitrages Experience. Le refus immédiat pendant préparation
est reproduit/corrigé hôte ; cela n’attribue pas automatiquement le repli du téléphone à cette cause.
Rotation/nord ne bénéficient pas de la validation physique du seul pinch. La suspension Santé conserve
les imports ; l’automatique actuel lit un aperçu HC à confirmer, sans promesse de flux instantané Samsung.

## Issue #2 — complément du deuxième checkpoint

[Lot 2 et preuves](docs/GALAXY-0460-LOT2.md) : 74 cas hôte et 3 contre-tests Python verts,
instrumentation native compilée, non exécutée. Ces comptes n’ajoutent pas les 149 historiques.

- G46-MAP-01 : natures vides corrigées en inconnues ; banc exact public IGN/OSM disponible.
  La préférence rurale ne modifie pas les géométries observées ; l’interdiction expérimentale des
  chaussées produit des absences/détours non évalués, **hors produit**. P0 praticabilité reste ouvert.
- G46-MAP-02 : diagnostic local accepté/GeoJSON/projection/caméra/référence disponible ; l’écart
  apparent proche de 200 m demeure non mesuré sur Galaxy. Rayon Android ≠ certitude de position.
- G46-MAP-05 : cache/validators/429/503 transmis au SDK, fraîcheur arbitraire native retirée,
  bitmap de validation libéré, callbacks de style périmés rejetés. Blancs et cache GPU restent ouverts.
- G46-HEALTH-01 : recherche ciblée complète dans une archive dense corrigée ; pagination streaming
  et synthèse multirésolution multi-familles préparées. La vue famille reste semaine, mois et 3 mois.
  Quand cette lecture est refusée, les séries trouvées par le résumé existant ouvrent l’historique
  déjà monté, sans synthèse partielle et sans puce année. La présentation multi-années de Claude
  n’est pas intégrée. Les refus complets restent là où le résumé lui-même ne peut pas être établi.
  Sur le banc Robolectric (SQLite framework, pas SQLCipher), cinq ans de fréquence cardiaque passent
  de 33 264 à 717 requêtes. L'ouverture froide reste à 1 784 requêtes. Le coût SQLCipher natif
  et l'année à 195,462 s sur émulateur ne sont pas rejoués.
- G46-AI-01 : race de publication des preuves et identité fichier native corrigées ; fichier/reçu
  rejetés pour empreinte conservés. Test 12 octets synthétiques, aucune preuve d’inférence Gemma réel.
  Le protocole physique, non exécuté, est `docs/cursor/RECETTE-GEMMA-GALAXY-20261012.md`.
  Le modèle déjà installé ne se retélécharge pas pour ce diagnostic.

Les causes hôte identifiées ne constituent pas l’attribution définitive des défauts physiques.
[Calendrier propriétaire](docs/RELEASE-CONSTRAINT-ISSUE-2.md) : recette et améliorations connues,
aboutissement Claude, puis capacités inédites, convergence complète et bêta tardive. Le lot technique
n’annonce pas de prochaine bêta ; aucun nouveau Run de livraison à la seule fin de ce ticket.

## Historique après lot 5 — premiers raccords (état avant convergence)

- **RACCORDÉ / recherche Santé dense** : l’écran existant utilise la synthèse streaming filtrée,
  compte exact et premières/dernières observations par producteur, zéro fourni distinct d’absence
  et exclusions, accès à l’original et pagination au-delà de 40 métriques. Corrections concurrentes
  et budgets provoquent un refus sans résultat partiel. **Toujours ouvert** : synthèses globales
  et résolutions visuelles des familles sur plusieurs années, adoption Claude et coût SQLCipher natif.
- **RACCORDÉ / actions d’objectif depuis Progrès** : modifier, suspendre/reprendre,
  archiver/réactiver par la feuille et le formulaire existants. Détail après suspension/recréation
  conservé ; mutation sur la tête courante, renommage récent préservé, tombstone non ressuscité.
  Activités réalisées et objectifs restent distincts. Preuve de recréation Activity hôte, pas mort OS.
- **PRÊT TECHNIQUEMENT / recherche transversale** : moteur unique `ObjectSearch` + adaptateur
  `AppObjectSearch` aux objets réels et résolution canonique courante, scopes fermés par défaut,
  autorisation Santé distincte. **Finder global encore fonctions seul** : classement, groupes,
  collecte des consentements et montage de la sélection attendent Claude. Le zéro « traction »
  du Finder physique n’est donc pas déclaré corrigé dans son écran actuel.

[Preuves](docs/evidence/functional-completion-2027/README.md) : 42 cas ciblés distincts hôte verts,
aucun nouveau cas natif ni Galaxy. Recherche de 20 161 observations synthétiques en 4 795 ms hôte,
pas un coût mobile ni une mesure de mémoire. Les états historiques « préparé/non raccordé »
ci-dessous restent valables pour les synthèses globales et l’écran de recherche transversale,
pas pour les deux parcours maintenant accessibles. GPS/Gemma/SEC-O2 inchangés.

## Troisième checkpoint — causes de concurrence, aucune clôture Galaxy

[Lot 3](docs/GALAXY-0460-LOT3.md) : conservation d’un fix frais malgré indisponibilité secondaire,
fournisseur fusionné actuel volontaire/cancellable, caméra protégée du retour idle périmé ;
préparation offline hors UI, cache Canvas concurrent borné. Les pannes de position/freeze/tuiles
physiques répétées après 20–30 s restent **P0 ouvertes**, distinctes et non instrumentées.

Santé : réutilisation de petits résultats complets après reçus têtes/corrections ; source/révision,
reopen et résolution protégées. Synthèse globale multirésolution encore **non raccordée** sans
adoption Claude. Assistant : un propriétaire natif et quarantaine, fermeture confinée, callbacks
Binder liés à leur tentative, cancellation par requête et préparation attendue. JNI bloqué ne
produit ni second chargement ni fausse disponibilité ; aucune inférence Gemma réelle prouvée.

Terrain : lecteur OSM explicitement référencé et banc topologique développés/testés ; géométrie,
accès, difficulté/visibilité et inconnus séparés. Aucun rapprochement IGN–OSM certifié ; aucun
verdict de sécurité, transfert de tags ou choix route/sentier automatique. Finder fonctions adopte
le matcher technique existant, mais recherche transversale, vignettes/3D, briefs et hiérarchie
Experience restent à arbitrer. [Preuves exactes et limites](docs/evidence/galaxy-recipe-lot3/README.md).
Pas de nouvelle APK, migration/purge, clé, Editorial, chantier Work 2 ni branche Claude modifiés.

## Garanties anciennes encore à confirmer physiquement

Run50 a validé physiquement inspection de points et pause/reprise ; elles sont des non-régressions, pas une validation physique globale de la 0.46. Archives privées/dates source, IPC Samsung/HC, restauration additive/Keystore/WAL, mort réelle du processus, GPS/batterie/GPU, lisibilité offline et praticabilité sur terrain restent ouverts lorsqu’aucune nouvelle observation ne les confirme. Ne pas transférer une validation de fixture à une archive privée.

Références Figma/Samsung dans `docs/design-v2` : corruption/troncature déjà constatée avant ce lot, pas réparée ici. Les chemins joints à la conversation sont absents du runtime ; aucune image nouvelle inspectée ou reconstituée. [Direction textuelle durable](docs/VISUAL-DIRECTION-2027.md), sans blocage Figma. Le défaut demeure une limite de preuves, pas une excuse pour figer la refonte.

Trois vagues Work intègrent désormais Today, Editorial, Explorer/Anatomy, Santé, Entraînement,
Programmes, Progrès, Assistant, Pédagogie et Outdoor, bornées à Claude `21cc301`. Les anciennes surfaces remplacées
ne sont plus des destinations courantes. [Première vague](docs/EXPERIENCE-CONVERGENCE-2027-1.md),
[deuxième vague et relais](docs/EXPERIENCE-CONVERGENCE-2027-2.md),
[troisième vague](docs/EXPERIENCE-CONVERGENCE-2027-3.md). Les 201 exercices sont accessibles :
196 fiches essentielles et cinq guides complets ; illustrations non relues professionnellement. WC-EXERCISE-C01 (annotations
très petites en vue entière) reste ouvert. Les mesures JVM/Skia ne ferment aucun coût GPU/Galaxy,
aucun P46 ni la confiance terrain. Les matrices lot 3 et host candidat ci-dessous sont historiques.

## Résolu ou historique

Lot host candidat, base Work `57467b9`, Claude `125f1e0` : scène/validation hors main,
Canvas Compose réel, labels complets/repli, gestes/sémantique et SavedState/lifecycle localement
éprouvés ; [mesures et limites](docs/PLATFORM-2027-EXPLORER-HOST.md). Le coût Saver.restore est
isolé du round-trip worker. Cette preuve réduit les inconnues Compose du paragraphe précédent,
sans fermeture d’un P46 ni verdict TalkBack parlé/GPU/Galaxy/mort OS de processus.
Host VALIDÉ TECHNIQUEMENT — DÉCISION PRODUIT OUVERTE ; SelectTarget reste candidat,
aucune adoption ou intégration forcée par les tests verts ou le coût investi.

Workflow Claude `37846584822`, SHA `125f1e0`, terminé rouge : 73 attentes initiales de tests
cherchent l'ancien titre Today, plus audit historique bloqué sur le ZIP de références illisible.
Helper de compatibilité préparé et neuf cas ciblés verts contre Today exact, sans fusion ;
suite complète, verdict final Lint/assemblage toujours non établis. Aucun contournement d'audit.
[Diagnostic et frontières](docs/PLATFORM-2027-CLAUDE-PAUSE.md).

**SUPERSEDED** comme blocages actuels : transfert APK Run57, licence SDK déjà autorisée, ancien quota Free, incidents Run53/55/56 corrigés pour Run57. Les preuves restent dans [l’archive intégrale](docs/archive/pre-experience-2027/KNOWN_ISSUES.md) et `docs/evidence/`. Le checkpoint plateforme contient des correctifs et tests applicatifs locaux ciblés, [avec leurs limites](docs/PLATFORM-2027-VALIDATION.md) ; il ne ferme aucun défaut physique P46. Aucune nouvelle APK ni gate CI, aucune modification de version/signature.


## Audit sécurité Work — 9 octobre 2026

[Rapport classé et preuves](docs/SECURITY-2027-AUDIT.md). Corrections limitées aux fondations :
collisions d’ID immuable/restauration d’entités tombstonées, purge de plus de 2 000 tours et
versions/FTS, injection TCX par extensions/doublons de métriques, troncatures de noms TCX/GPX, overflow de lecture et scan ZIP.
Les nouvelles contre-épreuves échouent sur le code Work antérieur. Les deux credential-literal
supplémentaires étaient des fixtures synthétiques : FAUX POSITIF, exceptions exactes relues.

- **RÉSOLU LOCAL — SEC-O1 / WC-ASSISTANT-C03** : politique Claude `AssistantDraftPolicy` intégrée ;
  brouillon dans le ViewModel, jamais le Bundle, contre-test SavedState. Survie chiffrée à la mort
  du processus optionnelle (CW-ASSISTANT-004), non construite.
- **RÉSOLUS LOCAL — WC-ASSISTANT-C04 / CW-ASSISTANT-006** : une frontière de tickets Experience/repository
  commune interdit la réponse tardive après purge ; consentement refusé prive préface, préchauffage,
  notes, récupération et rejeu automatique des valeurs Santé. Texte volontaire et données hors Santé
  conservés par provenance typée ; historique modèle ancien sans provenance traité prudemment.
  [Contrats, contre-tests et limites](docs/EXPERIENCE-CONVERGENCE-2027-2.md).
- **HAUTE — propriété/arbitrage ouverts, SEC-O2** : restauration complète confirmée peut
  réintroduire un fil purgé sans trace ou un reset depuis un ancien export. Clarifier les garanties
  contradictoires avant de concevoir une rétention ; aucun produit/architecture imposés.
- **OBSERVATION — À VALIDER GALAXY / SQLCIPHER/KEYSTORE NATIF** : captures/verrou, véritable
  mort OS, logs/caches/JNI/GPU, consentement OEM, WAL, migration, clés et effacement physique.
  Réouverture Framework SQLite locale ne ferme aucune de ces validations ni aucun P46.
- **FAIBLE — OBSERVATION supply-chain** : tags Actions mutables. Graphes runtime et build/Lint
  interrogés via OSV ; hashes runtime disponibles vérifiés, pas tous les binaires/SDK Samsung.
- **Historique ZIP** : blob/path/SHA-256 exacts documentés, copie au HEAD retirée et exception
  strictement historique éprouvée. Historique local incomplet (`8fd0a2d…` manquant) : audit complet
  encore bloquant ; futur gate sur checkout complet obligatoire. Aucun historique réécrit.

## CI / supply-chain Work — 9 octobre 2026

[Checkpoint détaillé](docs/CI-SUPPLY-CHAIN-2027.md). Point « tags Actions mutables » ci-dessus
**SUPERSEDED / CORRIGÉ** : 23 références pinnées sur cinq commits officiels. Injection shell
source_ref et six voies de faux historique complet reproduites/corrigées ; deux futurs gates
complets avant Gradle/secrets et provenance d’artefact durcie. 83 tests locaux ciblés verts.
Aucun gate/CI/APK, aucune sécurité physique validée. **Full-history distant réel encore à prouver** :
checkout local sélectif incomplet ; prochaine CI doit inspecter toutes les refs/blobs récupérés.
Bancs llama.cpp/PyPI/JAR et images/JDK/SDK variables restent des risques/observations explicites,
hors chaîne APK signée ; migrations de major non imposées. Aucune surface Claude modifiée.


## Recette Galaxy — lot 4 Work — 10 octobre 2026

[Correctifs et niveaux de preuve](docs/GALAXY-0460-LOT4.md). **P0 physiques non clos** : position
Galaxy éloignée, gel/tuiles/qualité de fond restent à mesurer. Quatre nouveaux cas natifs réussis
sur émulateur logiciel API34 établissent reprise du service après mort, appel JNI sans poids,
raster/caméra et position injectée avec lifecycle ; ce ne sont pas des tests Galaxy.

- **CORRIGÉ / IPC, preuves hôte et native** : génération de demandes en file après libération,
  balayage d'erreur pouvant toucher la reprise ; diagnostic de refus de liaison et texte JNI occupé.
- **CORRIGÉ / copies CPU MapLibre** : préparation initiale en double sur main retirée, bitmaps
  temporaires libérées après copie/échec/cancellation ; aucun FPS matériel annoncé.
- **OUVERT / archive dense SQLCipher** : campagne 20 161 observations au-delà de 600 s, aucune
  mesure finale ou validation de synthèse/source/correction native. Instrumenter les phases avant
  attribution de coût, viser un runner accéléré. Base synthétique zéro octet après crash initial :
  refus conservé ; isoler la création interrompue sans effacer/recréer une archive utilisateur.
- **OUVERT / Gemma réel** : aucun poids disponible ; JNI callable/reprise IPC ne prouvent pas
  chargement/inférence/généraliste/multitours. Aucune demande de retéléchargement.
- **EN ATTENTE CLAUDE** : résolutions/synthèses globales Santé, axes terrain, recherche
  transversale, vignettes/3D, bas Today et accueil avec séance. Aucun relais adopté dans ce lot.

Bancs hôte/Android et refus/timeout conservés ; wrapper arrête uniquement ses fixtures après
expiration et rejette les cas de sélection différente. Aucun schéma, sauvegarde, Preview ou
SEC-O2 modifié, aucune APK utilisateur. Les preuves historiques natives restent historiques.

## Reprise I après interruption

H `38157176267` : deux boots KVM réussis, 73 cas JVM/Robolectric dont un échec d’identité VectorPath, zéro ART. Fixture corrigée par comparaison exacte des pixels ; preuve attendue, aucun rendu produit changé. [Reçus H](docs/evidence/resume-2027-20261011/I-RECOVERY-AND-H.md). PR lab #3/#4 restent candidates ; [registre des défauts et responsables](docs/WORK-INTEGRATION-REGISTER-20261011.md). Le checkout moderne et le banc non publié en mémoire n’ont pas été récupérés.

J : 23 violations du banc SPORT reproduites contre `76ff971` (digest, dates/latéralité, protection, phase répétée, stagnation). 19 JUnit candidats passent mais ne couvrent pas ces défauts. Grok `898250b` : CE1–4 corrigés et 6 JUnit solaires verts ; index/manifeste Android en examen, non adopté. [Détails](docs/evidence/resume-2027-20261011/J-LAB-REVIEW.md).

K : WORK-H-01 fermé au niveau Robolectric (I, 40 scènes exactes). WORK-NATIVE-01 reste ouvert : I échoue avant ART faute de disque. Nettoyage limité aux caches/intermédiaires CI et précontrôle 6 Gio, 30 Python verts ; natif encore à qualifier. [Preuves](docs/evidence/resume-2027-20261011/K-DISK-AND-I.md).

L : Grok 241a983, 15 JUnit stockage distincts qualifiés mais trois violations synthétiques :
schéma de manifeste invalide, entrée défectueuse masque les packs sains, chemin de rollback hors racine
à partir d’un manifeste altéré. Magasin non adopté ; correction interne à Grok, confinement et santé
dégradée à garantir. [Preuves L](docs/evidence/resume-2027-20261011/L-PLACE-REVIEW.md).
Mistral c38bbfb : blobs des 23 violations J inchangés ; sérialisation ajoutée ne les corrige pas.
Claude 3154a335 : CW-A11Y-001 disponible, compilation/convergence à effectuer.

## N/O — candidats et récupération

Grok6a23db1 :24 JUnit+4 anciens invariants verts,2 écritures temporaires hors répertoire rouges, responsable Grok. SPORT N : zéro test exécuté, prérequis BrickPrograms absent pour MultisportContractTest ; banc Work recentré dans O, candidats intacts. Les28 originaux K/M/N sont archivés Git avec empreintes ZIP vérifiées. Terminal revenu sur environnement réinitialisé, aucun code moderne non publié retrouvé. [Preuves N](docs/evidence/resume-2027-20261011/N-CI-RESULTS.md).

## P — frontière Android, candidats encore bloqués

O réellement exécuté : SPORT19 JUnit dont1 échec,27+11 invariants dont10 violations ; responsable moteur Mistral, aucun adaptateur accepté. HEAD82e4312 apporte ensuite un correctif douleur, non testé dans O. Grok64aaee4 conserve les2 écritures temporaires hors répertoire ; 24 JUnit/4 anciens invariants acquis. Retour Grok6113121401. Claudeff7987e ajoute les graphes Santé grand texte, report suivant.

Work corrige l'acquittement du second START d'un service déjà foreground, ajoute des phases typées et une campagne six cas K restants.15 tests hôte et3 gardes CI verts ; la compilation/ART attendent les reçus P. Données/notifications/permissions inchangées. OriginalO archivé avec SHA256 ; K/M/N également. Voir O-CI-RESULTS et P-NATIVE-PLAN.

## Reprise Q/R —12 octobre2026

P38171253209 rouge avant compilation au secondDISK_CHECK ; aucun Robolectric/ART P. Q donne un chemin AVD explicite et mesures du nettoyage, deux preflights passés dans38181370533, service/build encore à qualifier. R rapporte Claude023b590 (graphes/états/profondeur), validation ciblée attendue ; identité explorateur et détail objectif inactif conservés. Aucune fermeture Galaxy/Gemma/TalkBack/GPU.

## Résultats Q/R/S —12 octobre2026

Q : service sousART fermé àce niveau ; JNI sanspoids, recréation/app-ui lecteur aprèsforce-stop etSanté dense verts. Deuxcartes rouges, correctifT en qualification. FroidSanté38,567s, cachevalidé0,872s, corrigé41,082s : exactitudequalifiée maisdetteperformance conservée. R :25Robolectric verts (21méthodes), CW-STATES-001/A11Y compléments raccordés. S :38anciensSPORT verts et23JUnit verts,2nouveauxdigests rouges (Mistral) ;GEO24JUnit/4invariants/2temporaires verts, créationextérieure par.lock rouge(Grok). Candidats toujoursbloqués. [PreuvesQ](docs/evidence/resume-2027-20261011/Q-NATIVE-RESULTS.md), [R](docs/evidence/resume-2027-20261011/R-CI-RESULTS.md), [S](docs/evidence/resume-2027-20261011/S-CI-RESULTS.md). Aucune fermetureGalaxy/TalkBack/Gemma/GPU.

## U — fermeture ciblée sous ART

Les deux cartes rouges Q sont qualifiées U sur source cb3cb912 : raster46,217s, position/reprise39,106s.
Transport de révocation corrigé et pixels réels synthétiques observés ; fixes des trois fournisseurs Android
de test cohérents, pas GPS satellite. Les six frontières Q/U sont maintenant acquises au niveau émulateur ;
ne pas annoncer un gate unique ni fermer le GPS/GPU Galaxy, les tuiles IGN réelles ou le routage métier.
[Reçus U](docs/evidence/resume-2027-20261011/U-CI-RESULTS.md).

Disque : userdata d'origine800Mio mesurée,2Gio configurés, boots réussis ; variation résiduelle d'espace après
nettoyage ART non attribuée. Les tests complets réussis restent acquis ; pas de répétition sans nouveau défaut.
SPORT-S-01/02 etGEO-S-01 restent ouverts, retours6115140265/6115140375 publiés.

</details>
