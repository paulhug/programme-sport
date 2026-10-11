# HANDOFF — MISTRAL VIBE · SPORT INTELLIGENCE 2027
**Reprise opérationnelle — préparée par la coordination le 11/10/2026.** État fondé sur GitHub **distant** ; la coordination n'a pas inspecté le workspace local Mistral. **À mettre à jour par Mistral après chaque grand cycle.**

## Identité et règle de reprise
- Repo : `paulhug/programme-sport-lab` ; **branche exclusive d'écriture `mistral/sport-2027`**. PR #4 vers `main` du LAB, en brouillon, jamais fusionnée automatiquement.
- Dernier commit **fonctionnel** vérifié lors de cette passation : `3ee3d122ca709b598ec5fd657d200bec83fda705` (cycles C-D Sport Intelligence, pack 1.7.0). Plusieurs commits documentaires peuvent suivre : **ne jamais faire de reset vers ce SHA**. Vérifier branche/HEAD/upstream/état local/remotes ; sauvegarder les modifications non publiées avant de synchroniser avec GitHub.
- Lire `AGENTS.md`, `MISSION.md`, `ACCEPTANCE.md`, **ce HANDOFF**, puis vrais contrats/code. `mandates/MANDAT-MISTRAL-SPORT-2027.md`, `README.md` et documents de lancement = provenance historique ; états « non connectés » sont caducs. Se conformer aux lois et frontières produit dans `docs/source`, aux contrats Claude de `docs/contracts` (snapshots datés).
- Work et Claude peuvent avancer pendant le travail. Lire leurs derniers HEAD/raccords via accès autorisé, ne pas prétendre que le snapshot du lab est le dernier produit.

## Acquis SPORT du LAB à conserver
- Moteurs de course, force, grip, objectifs, historiques du snapshot + `HyroxPrograms`, `GripPrograms`, règles de progression et exposition, raccord multi-objectifs `Coach.build`. `CoachRecovery`, `Progression.advise`, `Engine.replay` restent source commune, pas de deuxième Coach.
- `MultisportContract`, `BrickPrograms`, intégration de premiers enchaînements au Coach ; phases/identités/transition, charge et allure avec convention, décisions prudentes. Pack `content` 1.7.0 : `swim_freestyle` **en piscine surveillée**, pas preuve natation eau libre. TRIATHLON swim→bike→run, swimrun S,R,S,R, composition libre sur fondation SPORT ; contrats géométrie vers Grok et persistance vers Work.
- Cycles C-D dernier SHA code `3ee3d122` : scénarios 550 jours (natation, vélo, course, arrêt 9 semaines), test natation absent → pas d'allure inventée ; prescriptions/mesures par phase, corrections et import tardif, notion de journal sans dette.
- Derniers niveaux déclarés par Mistral : `engine-core` **1 091 tests** (dont 60 nouveaux par rapport au snapshot initial 1 031), **17 tests Robolectric exécutés**, **4 tests Android instrumentés compilés mais NON exécutés** faute de KVM. Les résultats réels du Galaxy/Work sont absents. Garder les preuves dans `docs/evidence/mistral-sport/`.
- `Activity.targets` doit conserver la prescription originale afin qu'une exposition soit complète/comparable ; doc `CONTRATS-INTEGRATION-WORK.md`, `CONTRAT-MULTISPORT-GROK-WORK.md`, `CHECKPOINT-9-ANDROID-PROBE.md` et checkpoints 10–12.

## Journal des checkpoints (mis à jour par Mistral à chaque grand cycle)

### Checkpoint 39 — d340c13 : levée des blocages Work O prouvée + livraison finale familles 1-5 (ENCHAÎNÉ)

- HEAD réel : d340c13 sur mistral/sport-2027.
- Revérification blocages Work O sur HEAD : (a) test rouge « seance multisport » reproduit sur le candidat 4fdfc50 via worktree — le rouge venait du périmètre du banc Work (MultisportContractTest sans candidat BrickPrograms, corrigé par Work en O) ; vert sur HEAD et couvert en permanence. (b) 10 violations O : fermées cp33, désormais prouvées par un MIROIR JUNIT EXACT du banc Work (WorkCounterexamplesMirrorTest, fixtures identiques au blob e680d0c7) : 26/26 verts — 15 digest, 4 baseline/evidence, 2 cause/douleur, 1 multisport, 3 progression + test rouge O. (c) 2 controles O ajoutés (annulation = aucune exposition ; repos cible = fait de prescription modifié).
- Statut exact : corrections candidates livrées et prouvées côté lab ; qualification formelle par Work (banc rejoué sur son checkout) reste à Work — je ne déclare pas « accepté par Work ».
- Livraison finale : docs/evidence/mistral-sport/LIVRAISON-FINALE-FAMILLES-1-5.md — états par famille, procédure de requalification Work (38 cases attendues vertes + suites), points d'entrée Android, fixtures, dépendances P3 (niveaux HYROX = habillage Claude ; sandbag = décision pack ; barèmes = source officielle requise), limitations honnêtes (natation sans protocole = comportement correct ; cotes = GEO ; instrumentés compilés non exécutés).
- Non-régression : 1 245 tests engine-core, 0 échec | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).
- Conclusion : SPORT FAMILLES 1-5 TERMINÉ CÔTÉ MISTRAL — EN ATTENTE DE QUALIFICATION WORK (conclusion B).

### Checkpoint 38 — 19a2306 : WeightedPullups — tractions lestées P3 (ENCHAÎNÉ)

- HEAD réel : 19a2306 sur mistral/sport-2027.
- Code : WeightedPullups (famille 3, P3 « lesté dédié ») — passage au lest uniquement après 2 expositions au POIDS DU CORPS réussies (cible atteinte, RIR >= 2, technique confirmée, contexte normal, écart < 7 jours, dernière < 7 jours) ; palier = plus petite valeur > 0 du matériel CONFIRMÉ (jamais de valeur par défaut) ; convention BODYWEIGHT_PLUS « poids du corps + N kg » ; aucune extrapolation poids du corps -> lest.
- Contre-tests : 5 verts (réussites -> palier minimal déclaré ; sans matériel -> null ; cible manquée/technique/écart -> refus ; déterminisme).
- Non-régression : 1 219 tests engine-core, 0 échec | Robolectric 17 verts.
- P3 restants : niveaux HYROX nommés (habillage Claude), sandbag pack (aucun équipement — à décider côté contenu), barèmes institutionnels (source externe), côtes (donnée GEO Grok). Aucun de ces restants n'est réalisable sans décision externe ou données manquantes — documentés, pas abandonnés.
- Prochain cycle si session continue : revue finale MISSION/ACCEPTANCE ; sinon reprise exacte ici.
- Contrôle de branche (incident coordination du 11/10) : ls-remote confirme origin/mistral/sport-2027 = 0e9a64f (HEAD réel, identique à la PR #4) ; la branche contient les 77 commits SPORT au-dessus de la base 334b444 du coordinateur ; aucun travail Grok touché ; les 18 modules moteur + docs/evidence + sport-android-probe sont bien dans l'arbre livré.

### Checkpoint 37 — 50a9dd1 : AthleteProfile + matrice resynchronisée (ENCHAÎNÉ)

- HEAD réel : 50a9dd1 sur mistral/sport-2027.
- Constat : la matrice familles 1-5 datait du HEAD 4fdfc50 et déclarait absents des modules déjà livrés (RunSessions, RunTrainingZones, ScenarioSimulation, conversions km/h). Vérification ligne à ligne contre le code avant tout nouveau développement — aucune refonte inutile.
- Code : AthleteProfile (famille 1, P2 « profil sportif ») — déclarations par discipline (niveau, séances/semaine visées), âge transporté jamais interprété (aucune formule physiologique), inconnu reste inconnu (jamais « débutant » deviné), niveau = formulation jamais intensité, voulu ≠ dette (declaredVsObserved = constat seul, « aucune séance de rattrapage »), valeurs invalides refusées avec raison (âge négatif, 0 séance, discipline inconnue, doublon), annulées/futures exclues.
- Matrice : lignes P0/P1/P2 marquées résolues avec références réelles (RunSessions/RunTrainingZones cp antérieurs, ScenarioSimulation cp30, StructuredAvailability cp32, PlateauResponse cp34/36, LongDistanceCalibration cp34/35, AthleteProfile cp37).
- Contre-tests : 5 verts. Non-régression : 1 214 tests engine-core, 0 échec | Robolectric 17 verts.
- P3 restants (résumé) : lesté dédié, niveaux HYROX nommés, sandbag pack, barèmes institutionnels (source externe requise), côtes (donnée GEO Grok).
- Prochain cycle (commencé immédiatement) : P3 réalisables — générateur tractions lestées (BODYWEIGHT_PLUS).

### Checkpoint 36 — 3db102a : substitution par douleur exposée dans Coach (ENCHAÎNÉ)

- HEAD réel : 3db102a sur mistral/sport-2027.
- Code : Coach.build expose désormais les substitutions PlateauResponse des étapes MAIN douloureuses des plans proposés (course/hybride/préhension) en notices nommées. Constat honnête documenté dans le code : la seule paire substituable du pack actuel est pullup→low_row (douleur poignet + cable confirmé) et aucun template Coach ne contient pullup en MAIN — le raccord est donc silencieux tant que le pack n'évolue pas, ce qui est le comportement correct (aucune fabrication, aucune notice d'absence inventée).
- Non-régression : 1 209 tests engine-core, 0 échec | Robolectric 17 verts.
- Prochain cycle (commencé immédiatement) : revue de la matrice familles 1-5 pour la prochaine lacune réalisable.

### Checkpoint 35 — c182eac : raccord LongDistanceCalibration à Coach.build (ENCHAÎNÉ)

- HEAD réel : c182eac sur `mistral/sport-2027`.
- Manque démontré : le calibrage longue distance (checkpoint 34) était un module isolé — la trajectoire Coach ne l'exposait pas ; un sportif avec objectif Ironman n'obtenait aucune lecture de progression par discipline.
- Code : `Coach.build` — un objectif hybride actif (qualité "hybrid") reçoit le calibrage par discipline en NOTICES NOMMÉES ("<objectif> · <discipline> : <raison>") ; les notes de prudence (eau libre jamais implicite, spécificité/pre-fatigue) sont aussi exposées. Aucune séance inventée, aucun second Coach.
- Contre-test de raccord : objectif Ironman + 3 sorties vélo réelles → notices "Ironman · bike : … un seul palier …" et "Ironman : … jamais activée implicitement".
- Non-régression : 1 209 tests engine-core, 0 échec | Robolectric 17 verts.
- Prochain cycle (commencé immédiatement) : substitution PlateauResponse dans les notices Coach pour les étapes MAIN douloureuses des plans proposés.

### Checkpoint 34 — `4a4df94` : familles 3 et 5 P2 — PlateauResponse + LongDistanceCalibration (ENCHAÎNÉ)

- HEAD réel : `4a4df94...` sur `mistral/sport-2027`.
- Manque démontré (matrice familles 1-5) : (a) famille 3 — le moteur détectait le plateau (ProgressionStates) mais ne proposait ni déchargement ni substitution d'exercice par douleur ; (b) famille 5 — BrickPrograms produisait des séances en durée de base, sans calibrage longitudinal Ironman par discipline.
- **Famille 3 — `PlateauResponse`** : déchargement sur plateau (≥ 4 échecs comparables sur les 6 dernières expositions, plateau installé ≥ 14 jours depuis le PREMIER fait du plateau, 90 % de charge proposé jamais imposé, répétitions/repos conservés) ; douleur causale active = refus de décharger (restriction ≠ plateau) ; technique non confirmée = refus. Substitution par douleur : remplaçant DIRECT pour la même qualité, SANS zone douloureuse overlappante, matériel CONFIRMÉ requis (low_row sans cable = pas de substitution), red flag = arrêt pas remplacement, aucune performance transférée, déterministe. Constat honnête du pack : le développé couché avec douleur thorax n'a AUCUN remplaçant push valide (toutes les alternatives sollicitent épaule/coude/poignet) — le moteur dit « aucune substitution », il n'invente pas.
- **Famille 5 — `LongDistanceCalibration`** : calibrage longue distance par discipline sur le journal RÉEL — volume hebdomadaire avéré (4 semaines), palier unique +10 % sur le volume avéré, sortie longue plafonnée à 110 % du fait démontré, distances uniquement si ≥ 3 expositions mesurées et plafonnées aux faits, activités annulées/futures exclues, natation sans exposition = découverte (jamais d'ambition), eau libre jamais activée implicitement, aucune prédiction physiologique, déterminisme.
- Contre-tests : 10 (PlateauResponse) + 5 (LongDistanceCalibration), verts au premier passage après implémentation ; non-régression complète.
- Preuve : JVM **1 208 tests engine-core, 0 échec** | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).
- Prochain cycle (commencé immédiatement) : revue MISSION/matrice pour la prochaine lacune — candidates : exposition de LongDistanceCalibration dans Coach.build (raccord trajectoire), substitution dans les plans Coach existants, progression Ironman par discipline vers GoalProgress.

### Checkpoint 33 — `d6b98c7` : défauts Work campagne O corrigés en priorité — digest SHA-256 complet, stagnation sur plateau réel, PAIN_PROTECTION protectrice (ENCHAÎNÉ)

- HEAD réel : `d6b98c7...` sur `mistral/sport-2027`.
- Défauts signalés par Work (campagne O, candidat `4fdfc50` antérieur à mon `e8cc230` ; commentaire PR #4) : 8 nouvelles violations du contre-exemple `SportAdditionalCounterexamples.kt` + 1 ancienne (`progress.filtered_date_identity`) + point d'inspection (augmentation + douleur ≠ protection). Reproduits en 3 tests de reproduction AVANT correction (rouges vérifiés), puis corrigés à la racine :
- **Digest incomplet** (`SportDecisions.inputsDigest`) : ajoutés `Activity.state` (PLANNED/COMPLETED/CANCELLED), `Activity.rpe`, champs cibles `rest`/`tempo`/`rir`/`perSide`/`paceLow`/`paceHigh`/`hard`/`distanceM`, champs objectif `name`/`quality`/`metric`/`unit`/`baseline`/`baselineAt`/`created`/`lowerIsBetter`, et `Settings.coachMaxMinutes`.
- **Collision d'identité** (`digest.distinct_goal_identity_must_not_collide`) : `String.hashCode` possède des collisions triviales (`"Aa".hashCode() == "BB".hashCode() == 2112`) — deux objectifs distincts produisaient la MÊME empreinte. Le digest est désormais **SHA-256** (16 hex) sur la chaîne canonique ; ordre canonique inchangé, déterminisme conservé.
- **Outlier masquant le plateau** (`progress.first_distance_outlier_keeps_comparable_plateau`) : la distance dominante était calculée sur une liste `distinct()` (chaque distance comptée une fois) — un 20 km isolé pouvait l'emporter sur trois 10 km. Corrigé : fréquences sur les occurrences réelles.
- **Date de stagnation** (`progress.filtered_date_identity`) : `lastProgressAt` identifiait le dernier FAIT DE PROGRÈS ; Work attend le premier fait du PLATEAU (première exposition sans progrès). Corrigé : `comparable[lastProgressIndex + 1].at`. Test historique mis à jour en conséquence (la sémantique documentée change, pas la mécanique de détection).
- **PAIN_PROTECTION sur augmentation** (point d'inspection Work) : une augmentation (progression) avec douleur causale ne prouve pas une protection — la cause reste PROGRESSION. PAIN_PROTECTION n'est plus affirmé que pour les transformations protectrices (`decrease`/`return`/`restore`).
- Contre-tests : 3 tests de reproduction Work O (rouges avant correction, verts après) + mise à jour du test de stagnation historique (r5 = premier fait du plateau).
- Non-régression : **1 193 tests engine-core, 0 échec** | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM). Fixtures JSON resynchronisées par `FixtureGenerationTest` (digests SHA-256 nouveaux : `fcc4e632…` → SHA).
- Contre-exemple Work `SportAdditionalCounterexamples.kt` conservé dans `tools/lab-compatibility/`.
- Prochain cycle (commencé immédiatement) : P2 famille 3 — déchargement sur plateau + substitution d'exercice par douleur ; puis calibrage longue distance Ironman (famille 5).

### Checkpoint 32 — `a8e493dc4a6d5593a248cf2e843997612af0d310` : StructuredAvailability — P2 famille 1 (ENCHAÎNÉ)

- HEAD réel : `a8e493dc4a6d5593a248cf2e843997612af0d310` sur `mistral/sport-2027`.
- P2 « disponibilités structurées » : `StructuredAvailability` — budgets par jour de semaine déclarés ; jour non déclaré = INCONNU (jamais « indisponible », jamais « libre » — le mot même est évité dans les formulations) ; budget déclaré strictement positif (0 = absence inventée, refusé) ; filtrage du jour courant : séances trop longues écartées ET dites (« aucune séance n'est reportée ni rattrapée ») ; aucune semaine civile construite, aucun calendrier imposé ; interfaçable avec `ScenarioSimulation`.
- Contre-tests (5 verts) : jour inconnu → aucune séance écartée + inconnu dit ; budget dépassé → écartées et dites ; budget suffisant → rien d'écarté ; jours non déclarés listés en inconnus ; entrées invalides (jour 8, budget 0) refusées.
- Non-régression : **1 190 tests engine-core, 0 échec** | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).
- Prochain cycle (commencé immédiatement) : P2 famille 3 — déchargement sur plateau + substitution par douleur, puis calibrage Ironman (F5).

### Checkpoint 31 — `245f3cd5fd48a64c5d257f438feb92f4d567d111` : défaut Work prioritaire corrigé — PAIN_PROTECTION = transformation causée, pas refus (ENCHAÎNÉ)

- HEAD réel : `245f3cd5fd48a64c5d257f438feb92f4d567d111` sur `mistral/sport-2027`.
- Défaut signalé par Work (commentaire PR #4 sur le correctif `e8cc230`) : `appliedToThis = stepSafetyErrors(step).isNotEmpty()` puis `cause = PAIN_PROTECTION` décrivait un REFUS de sécurité d'une étape inchangée comme une protection déjà appliquée — le contraire du comportement. Valide, reproduit, corrigé à la racine :
  1. **Étape inchangée + douleur causale** : cause **UNKNOWN**, la douleur est DITE en limite (« aucune protection n'est affirmée à sa place ») ; si le moteur refuserait l'étape, le refus est dit en limite aussi — jamais une protection.
  2. **Étape transformée (ajustement) + douleur causale active sur les zones de CET exercice** : **PAIN_PROTECTION** avec preuve PAIN datée (le fait causal existe : douleur + adaptation).
  3. **Étape transformée SANS douleur causale** : la cause reste celle de l'ajustement (REDUCTION, PROGRESSION, RETURN_AFTER_GAP, RESTORE) — jamais confondue avec une protection.
- Contre-tests (2 nouveaux, `SportDecisionsTest` à 10, tous verts) : plan non transformé avec douleur → UNKNOWN + limite dite + aucune preuve PAIN ; adaptation avec douleur causale → PAIN_PROTECTION avec preuve datée.
- Note pour Work sur les JSON : le champ `violations` et les cases individuelles restent la lecture de référence (le collecteur rend toujours exit 0) ; confirmé de notre côté — la correction se vérifie dans `groups.sport.fixture.violations` du banc `SportCounterexamples.kt` (inchangé dans `tools/lab-compatibility/`).
- Non-régression : **1 185 tests engine-core, 0 échec** | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).

### Checkpoint 30 — `5d4b09b7faa026c2fdbbcb288049986047517ff4` : ScenarioSimulation — P1 famille 1 (ENCHAÎNÉ)

- HEAD réel : `5d4b09b7faa026c2fdbbcb288049986047517ff4` sur `mistral/sport-2027`.
- P1 « simulation » de la matrice : `ScenarioSimulation` — le Coach répond à « que se passerait-il si… » SANS ÉCRIRE : recalcul sur entrées hypothétiques, **diff honnête en nombres** (séances, minutes estimées, objectifs servis, notices nouvelles), scénarios **disponibilité réduite** (les séances trop longues sont écartées et dit), **changement de priorité** (l'ordre change, jamais l'intensité — les deux restent distinctes), **faisabilité d'échéance** (projection prudente reprenant GoalProgress : sans points comparables, « aucune projection » ; inconnus dits, « avis indicatif, ni promesse ni conseil médical »). Immutabilité : la trajectoire réelle n'est jamais modifiée.
- Contre-tests (5 verts) : diff cohérent avec le recalcul réel + inconnus dits ; priorité ≠ intensité ; faisabilité avec/sans échéance ; projection sans données = aucune invention ; entrées invalides refusées proprement.
- Non-régression : **1 184 tests engine-core, 0 échec** | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).
- Prochain cycle (commencé immédiatement) : P2 de la matrice — déchargement sur plateau (famille 3) et calibrage longue distance Ironman (famille 5).

### Checkpoint 29 — `4105640b16bc36edc5e5bde27e0e9011871cd269` : matrice familles 1-5 + P0 course (ENCHAÎNÉ)

- HEAD réel : `4105640b16bc36edc5e5bde27e0e9011871cd269` sur `mistral/sport-2027`.
- Référentiel lu : `INVENTAIRE-FONCTIONNEL-EXPERIENCE-2027.md` (Work `433c5db`) — matrice différentielle exhaustive publiée dans `docs/evidence/mistral-sport/MATRICE-FAMILLES-1-5.md` (✅/◐/✗/≟ par exigence, code, tests, lacunes, priorités).
- P0 traité (lacune la plus importante de la matrice) : **`RunTrainingZones`** — VMA dérivée UNIQUEMENT d'un test valide : Luc Léger (vitesse du palier complet = MESURE) ou Cooper (relation d'Astrand = ESTIMATION dite, jamais une mesure) ; sans test valide dans les 28 jours → null avec raison, aucune zone inventée ; Luc Léger complet prime sur Cooper ; fenêtres ENDURANCE/TEMPO/SEUIL/VMA en s/km ET km/h (tapis), incertitude transportée. **`RunSessions`** — les 6 types de séances manquants (seuil, tempo, fractionné court, fractionné long, VMA, sortie longue) avec TOUTE portion courue chiffrée (échauffement, intervalles, récupérations, retour au calme) depuis les zones sourcées ; **côtes refusées sans donnée de relief** (le moteur n'en connaît aucune — renvoi explicite vers Outdoor/GEO) ; restrictions/red flag/séance en cours → refus honnête ; déterminisme.
- Découverte par contre-test : la sémantique d'allure du moteur (`paceLow` = borne la PLUS RAPIDE, `paceHigh` = la plus lente, cf. `paceLow=easy / paceHigh=easy+20`) — corrigée dans mes fenêtres avant publication (un écart à cette convention cassait `Validator` avec « Allure manquante »).
- Contre-tests (13 verts) : VMA Luc Léger = vitesse de palier (mesure) ; Cooper = estimation Astrand dite ; sans/périmé test → aucune zone (raison exacte) ; ordre des fenêtres + conversions tapis cohérentes ; Luc Léger prime ; chaque type de séance chiffré de bout en bout ; 8×45 s / 4×4 min / 70 min vérifiés ; cotes refusées sans relief ; restriction course refusée ; Cooper prescrit avec incertitude dite ; déterminisme.
- Non-régression : **1 179 tests engine-core, 0 échec** | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).
- P1 suivants (commencés immédiatement) : simulation de scénarios (famille 1), calibrage longue distance Ironman (famille 5), déchargement sur plateau (famille 3).

### Checkpoint 28 — `e8cc230` : correction des violations du banc de raccord Work J (clôture de mission, ENCHAÈNÉ)

- HEAD réel : `e8cc230` sur `mistral/sport-2027`.
- Manque démontré par la revue Work J (23 violations sur 27 contrôles, lues depuis le commentaire Work du 18/10 sur la PR #4, le J-LAB-REVIEW.md et SportCounterexamples.kt du dépôt Work) : cinq familles de défauts racines dans mon moteur, toutes vérifiées contre le banc de Work avant correction :
  1. **Digest incomplet** : cible/priorité d'objectif, statut/expiration/red flag des douleurs, valeurs de matériel, allure facile, disponibilités, technique/RIR/latéralité des séries, prescription d'origine (targets), contexte d'activité, validité/respect/protocole des tests — aucune ne changeait l'empreinte, une décision périmée pouvait être publiée. **Corrigé** : toutes ces entrées sont hachées dans un ordre canonique déterministe (tri par identifiant, champs fixes, séries triées).
  2. **Référence** : `perSide` de la baseline dérivé du RIR (`it.rir != null`) — latéralité inventée ; preuves datées `0` ; `baselineAt` = dernière exposition plutôt que l'activité citée. **Corrigé** : latéralité = celle de la PRESCRIPTION (step.perSide) ; dates réelles des activités citées ; baselineAt = date de la première activité citée par l'ajustement.
  3. **Protection inventée** : PAIN_PROTECTION attribué à une étape inchangée que le moteur Work REFUSE, douleurs expirées citées comme preuves. **Corrigé** : la cause PAIN_PROTECTION n'est émise QUE si le mécanisme s'applique réellement à CETTE étape (`Engine.stepSafetyErrors` consulté) ; seules les douleurs ACTIVES (non résolues, non expirées) et causales (zone/red flag) sont citées, avec leur date réelle.
  4. **Phase** : troisième dose d'un run/bike/run rattachée à « Phase 1 » (rapprochement par exercice). **Corrigé** : `stepId` ajouté à `DoseDecision` (identité stable du Step prescrit) ; `ofMultisport` rattache par `Step.id`, jamais par exercice — run/bike/run donne Phase 1, 2, 3.
  5. **Stagnation mal fondée** : un 10 km de plus en plus rapide déclaré stagnant (direction ignorée), distances différentes dites comparables, durées absentes traitées comme valeurs, dates décalées après filtrage. **Corrigé** : mesures comparables uniquement (même distance ±5 % pour un objectif course, durée présente, contexte normal) ; **direction de progrès respectée** (lowerIsBetter = durée plus courte = progrès) ; identité et date conservées dans les séquences filtrées.
- Le banc `SportCounterexamples.kt` de Work est publié tel quel dans `tools/lab-compatibility/` pour requalification par Work ; mes tests existants ont été corrigés là où ils encode l'ancienne sémantique fausse (stagnation d'un objectif chronométré : les durées croissantes sont un ralentissement, pas un progrès) — jamais pour masquer un défaut.
- Non-régression : **1 166 tests engine-core, 0 échec** ; Robolectric 17 verts ; instrumentés 4 compilés non exécutés (KVM absent, qualification exacte maintenue).
- Note CW-ENGINES-001 : les écarts de types cités par Work (Step.id ← résolu par `stepId` ; nombres de charge/RIR ← déjà typés dans `Dose`/`DoseDecision` ; confiance/retour/déclencheurs typés ← `Confidence`/`FeedbackRequest`/`ChangeTrigger` sérialisés dans `SportDecisionJson`) sont couverts par l'API sérialisable publiée au checkpoint 22 ; Work requalifiera la différence sur ses types exacts.

### Checkpoint 27 — `1072d05b5e2ca6b11674e4ca74ca0adae8cdb9a7` : fixtures physiques JSON publiées pour Work (cycle identifié au 26, ENCHAÎNÉ)

- HEAD réel : `1072d05b5e2ca6b11674e4ca74ca0adae8cdb9a7` sur `mistral/sport-2027`.
- Manque démontré (revue ACCEPTANCE question 4) : les fixtures de Claude étaient synthétiques et aucune sortie physique du moteur n'était publiée — Work n'avait rien à rejouer sans recréer le moteur.
- Code/tests : `FixtureGenerationTest` génère les **trois fixtures du contrat CW-ENGINES-001** par les MÉCANISMES RÉELS et les publie dans `docs/evidence/mistral-sport/fixtures/` (`progression.json`, `return-after-gap.json`, `pain-protection.json`) ; un **test de régression** compare le moteur aux fichiers publiés — toute divergence est explicite, jamais silencieuse. Contenu vérifié : cause PROGRESSION/percent 5/baseline datée/charge « au total, barre comprise » ; RETURN_AFTER_GAP 80 %/étape 2/3/18 jours ; PAIN_PROTECTION avec faits PAIN datés (UNKNOWN sans invention).
- Preuve : JVM **1 166 tests engine-core, 0 échec** | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).
- Pour Work : les trois fichiers sont consommables tels quels pour valider le branchement de l'Experience. Pour Claude : mêmes champs que ses fixtures synthétiques, valeurs désormais issues du moteur — son `DecisionExplainer` peut être re-testé contre elles sans modification.
- Prochain cycle choisi : revue MISSION complète — les candidates restantes (protocole natation standardisé futur, intégration Android = Work) et toute lacune encore réalisable ; sinon état de maturité LAB documenté.

### Checkpoint 26 — `94b102e` : restriction eau libre éprouvée + cycle 25-26 clos (ENCHAÎNÉS)

- HEAD réel : `94b102e` sur `mistral/sport-2027`.
- Épreuves (2 verts) : la consigne de la phase natation porte la restriction de la fiche (la FICHE reste la source : « bassin surveillé », « aucune séance en eau libre ») ; aucun équipement d'eau libre au catalogue — la piscine (`pool`) est la seule porte d'entrée de la natation prescrite, prouvé par l'absence, pas par un garde inventé. Aucun garde superfétatoire : la vérité vient du contenu, pas d'une double réglementation.
- Preuve : JVM **1 163 tests engine-core, 0 échec** | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).
- Prochain cycle choisi (commencé immédiatement) : fixtures physiques JSON publiées pour Work — trois fichiers `docs/evidence/mistral-sport/fixtures/` générés par le moteur, vérifiés par test de régression, remplaçant les fixtures synthétiques de Claude ; puis revue MISSION pour la lacune suivante.

### Checkpoint 25 — `9568160328edb921f73adc4252695a7a8e07b048` : MultisportProgress dans le flux standard GoalProgress.series (cycle identifié au 24, ENCHAÎNÉ)

- HEAD réel : `9568160328edb921f73adc4252695a7a8e07b048` sur `mistral/sport-2027`.
- Manque démontré : un objectif hybride consultait la vue Progrès standard sans jamais y voir ses disciplines — `GoalProgress.series` ne produisait rien pour la qualité hybride sans exerciseTarget ni protocole course.
- Code : `GoalProgress.series` expose désormais `discipline:<swim|bike|run>` pour les objectifs multisport (qualité hybride/aerobic sans exerciseTarget ni protocole course) — faits datés de la réalisation avec provenance `activité:phase`, tendance honnête transportée, projection « aucune conversion » ; le flux course reste strictement inchangé.
- Contre-tests (2 verts, `MultisportProgressTest` à 10) : un objectif triathlon voit ses trois disciplines dans le flux standard (faits, provenance, projection honnête) ; un objectif course ne voit AUCUNE série discipline (non-régression du flux existant).
- Preuve : JVM **1 161 tests engine-core, 0 échec** | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).
- Pour Claude : la page Progrès d'un objectif triathlon affiche désormais ses disciplines via le flux habituel (aucun adaptateur spécial nécessaire). Pour Work : ids `discipline:*` nouveaux dans le flux standard, aucun changement de schéma.
- Prochain cycle choisi (commencé immédiatement) : restriction eau libre — la fiche swim_freestyle interdit l'eau libre : épreuve qu'aucune prescription multisport ne produise d'extérieur de bassin, et fixtures physiques JSON publiées pour Work.

### Checkpoint 24 — `c281f4dc1eb28dfefd87def671077089b21cd3c7` : Coach.build sur journal multisport volumineux (cycle annoncé au checkpoint 23, ENCHAÎNÉ)

- HEAD réel : `c281f4dc1eb28dfefd87def671077089b21cd3c7` sur `mistral/sport-2027`.
- Banc : **Coach.build complet** (triathlon + course concurrents) sur **200 bricks = 600 phases** — trajectoire complète en **32 ms JVM** (5 séances produites, hors fil principal recommandé comme toujours), déterminisme structurel. Mesure JVM indicative.
- Conclusion du cycle inscrit (22-24) : les fixtures du vrai moteur pour Claude sont livrées et vérifiées en aller-retour ; la progression par discipline (400 bricks) coûte 4 ms ; la trajectoire complète (200 bricks + concurrents) 32 ms — le moteur multisport tient la charge d'un journal pluriannuel dense sans fenêtre glissante forcée.
- Preuve : JVM **1 159 tests engine-core, 0 échec** | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).
- Prochain cycle choisi : revue MISSION complète pour la prochaine lacune réalisable — candidates identifiées : (a) `MultisportProgress` exposé dans le flux `GoalProgress.series` (les séries par discipline n'entrent pas encore dans la série standard d'un objectif hybride) ; (b) restriction natation eau libre (la fiche interdit l'eau libre : le vérifier par épreuve) ; (c) fixtures physiques JSON publiées pour Work (fichiers, pas seulement l'API).

### Checkpoint 23 — `2c571ff54b8e289945ebbbf0ef6b4b1bd71e3bc1` : banc multisport volumineux (seconde moitié du cycle inscrit, ENCHAÎNÉE)

- HEAD réel : `2c571ff54b8e289945ebbbf0ef6b4b1bd71e3bc1` sur `mistral/sport-2027`.
- Manque démontré : la perf de `MultisportProgress` n'était mesurée que sur des bancs course ; aucune mesure sur un journal multisport volumineux.
- Banc : **400 bricks = 1 200 phases** avec prescriptions d'origine — progression par discipline complète en **4 ms JVM** (400 faits par discipline, aucune perte), déterminisme structurel vérifié, seuil honnête < 10 s. Mesure JVM indicative, pas une mesure appareil (niveau exact).
- Preuve : JVM **1 158 tests engine-core, 0 échec** | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).
- Prochain cycle choisi (commencé immédiatement) : `Coach.build` sur le même journal multisport volumineux (coût de la trajectoire complète avec bricks + concurrents), puis nouvelle revue MISSION pour la lacune suivante.

### Checkpoint 22 — `624a175e2ddaabad3d795c6a6c5688110c610409` : fixtures JSON issues du vrai moteur pour Claude (première moitié du cycle inscrit, ENCHAÎNÉE)

- HEAD réel : `624a175e2ddaabad3d795c6a6c5688110c610409` sur `mistral/sport-2027`.
- Manque démontré (revue ACCEPTANCE question 4) : les trois fixtures de Claude sont synthétiques ; rien ne garantissait qu'une sortie du VRAI moteur satisfasse son contrat.
- Code : `SportDecisionJson.kt` — miroirs sérialisables de `SessionDecision` (+ `phaseDiscipline`/`phaseOrder` pour les séances multisport), `ProgressionState` et `DisciplineSeries` ; encode via `Codec.json` ; aller simple documenté (le retour se fait par les types du moteur, jamais par re-parse).
- Contre-tests (7 verts) : les trois scénarios du contrat Claude produits par les MÉCANISMES RÉELS — progression (cause PROGRESSION, percent en nombre, baseline datée, charge « au total, barre comprise »), reprise après interruption (RETURN_AFTER_GAP, 80 %, étape 2/3, 18 jours), protection douleur (PAIN_PROTECTION avec faits PAIN datés, UNKNOWN sans invention) ; multisport (phases 1..3 avec disciplines, aller-retour sans perte) ; progression (semaine 4/6) ; discipline (faits tous de leur discipline) ; stabilité des champs du contrat (aucun champ fantôme).
- Preuve : JVM **1 157 tests engine-core, 0 échec** (7 nouveaux) | Robolectric 17 verts.
- Pour Claude : remplacer ses fixtures synthétiques par `SportDecisionJson.of/ofMultisport` — mêmes champs, valeurs issues du moteur. Pour Work : types `@Serializable` prêts pour le transport.
- Prochain sous-cycle (commencé immédiatement) : banc multisport volumineux (2 000 activités multisport, coût et déterminisme).

### Checkpoint 21 — `db4274ff11e244fcb6bc739908e02f572a8d58ab` : ProgressionStates — le dernier point du contrat Claude exposé (opération prioritaire de la revue ACCEPTANCE, ENCHAÎNÉE dans la même session)

- HEAD réel : `db4274ff11e244fcb6bc739908e02f572a8d58ab` sur `mistral/sport-2027`.
- Manque démontré (revue ACCEPTANCE question 6) : `ProgressionState` du contrat ENGINES-FOR-EXPERIENCE-2027 (phases de bloc, semaine N/M, stagnation) n'était pas exposé — c'était le seul point du contrat resté absent côté moteur.
- Code : `ProgressionStates.kt` — phase de bloc dérivée des MÉCANISMES RÉELS (CoachPeriodization, CoachRecovery, statut MAINTAIN) : étalonnage sans exposition, accumulation avec expositions régulières, intensification à l'approche de l'échéance, allégée (taper), test (jour J), reprise (interruption), entretien ; **semaine N sur M uniquement si échéance** (dates civiles création→échéance, N jamais > M, sinon null — aucune durée inventée) ; **stagnation uniquement sur faits comparables** (≥ 3 expositions, ≥ 14 jours depuis le dernier progrès), datée, avec ses témoins (identifiants d'activités), « aucune cause médicale » dit.
- Découverte par contre-test (documentée) : mes premiers tests sous-estimaient la sagesse de CoachRecovery — une interruption de 16 jours suivie d'UNE exposition est correctement une reprise (0 exposition confirmée) ; les tests reflètent désormais cette réalité honnête.
- Contre-tests (10 verts) : sans exposition = étalonnage ; avec échéance = semaine 4/6 exacte + intensification ; sans échéance = pas de N/M, accumulation ; taper à 5 jours, test le jour J ; reprise ; entretien ; stagnation datée avec témoins exacts et non-médicale ; pas de stagnation (moins de 3 faits ou < 14 jours) ; en progression = aucune stagnation ; N jamais > M ni < 1.
- Preuve : JVM **1 150 tests engine-core, 0 échec** (10 nouveaux) | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).
- Pour Claude : `ProgressionStates.of` par objectif = les phases de bloc, la position et les stagnations directement affichables (Progrès), avec les faits en témoins.
- Prochain cycle choisi (commencé immédiatement) : fixtures JSON issues du VRAI moteur pour Claude (remplacer ses fixtures synthétiques par des sorties réelles de SportDecisions/ProgressionStates), puis bench multisport volumineux.

### Revue ACCEPTANCE §5 — six questions de maturité (répondues honnêtement, `8870f8bc64fbadd4dc0749467c129c25bdbf6685`)

1. **Capacités encore modèles/squelettes ?** Aucun squelette vide. Restent des contrats candidats en attente de décision externe : `MultisportSession` (Work décidera du schéma persistant), `SportDecisions` (Claude branchera son DecisionExplainer), `declaredDistanceM` (Grok fournit la géométrie mesurée). Chaînes complètes démontrées : prescription→réalisation→correction par phase→journal→progression par discipline→nouvelle prescription (checkpoints 13, 17, 18) ; brick/triathlon/swrun/composition (12) ; références vélo fondées (14, 19) ; robustesse annulation/concurrence/péremption (9) ; scénario D complet (20).
2. **Lacunes réalisables non traitées ?** Oui, identifiées : (a) références natation min/100 m — réalisable dès qu'un protocole de test natation sera défini dans le pack (aujourd'hui la prescription en durée sans allure est le comportement CORRECT, pas une lacune) ; (b) `ProgressionState` du contrat Claude (phases de bloc, semaine N/M, stagnation) — non exposée, réalisable ; (c) bench perf sur journal multisport volumineux — réalisable. Ce sont les prochains cycles.
3. **Cas adverses pouvant invalider ?** Corrections rétroactives multiples (couvert checkpoint 18), import tardif avec date conservée (couvert), transition non adjacente (couvert 15), métriques invalides (couvert 15), digest insensible à une correction (TROUVÉ et corrigé checkpoint 16), activité multisport sans `targets` (couvert, ignorée honnêtement). Non couvert : échec concurrent de DEUX corrections simultanées sur la même phase (sérialisation = responsabilité Work ; documenté dans les contrats).
4. **À préparer pour Work/Claude/Grok ?** Déjà livré : CONTRATS-INTEGRATION-WORK (Activity.targets critique + contre-épreuve), CONTRAT-MULTISPORT (phases/métriques/T1..Tn), DeclaredRide (saisie vélo), SportDecisions/ofMultisport (faits pour DecisionExplainer), alignements GEO-CONTRACT (mesuré vs annoncé corrigé). Manque : fixtures JSON réutilisables par Claude (ses 3 fixtures sont synthétiques ; produire des fixtures issues du VRAI moteur est réalisable — prochain cycle possible).
5. **Pourquoi pas utilisable immédiatement dans le produit ?** Le moteur est pur et testé JVM/Robolectric ; le blocage réel est l'absence de portage Android par Work (instrumentation non exécutée : KVM absent) et de décision de schéma persistant — aucune des deux n'appartient à mon domaine. Tout ce qui dépend de moi est livré avec contre-preuves.
6. **Prochaine opération autonome prioritaire ?** Exposer `ProgressionState` du contrat Claude (phases de bloc par objectif, semaine N/M, stagnation datée avec faits) — c'est le seul point du contrat ENGINES-FOR-EXPERIENCE resté absent de mon côté, et il est réalisable ici. Commencé immédiatement.

Conclusion honnête : le périmètre LAB moteur approche la maturité pour revue Work sur les chaînes livrées ; il N'EST PAS achevé (ProgressionState, fixtures pour Claude, bench multisport restent), et aucune validation Android/Galaxy n'existe.

### Checkpoint 20 — `84c9362b90126f6d34d489dc7ac1973baa077dcf` : contre-épreuves du scénario D de la MISSION (cycle annoncé au checkpoint 19, ENCHAÎNÉ dans la même session)

- HEAD réel : `84c9362b90126f6d34d489dc7ac1973baa077dcf` sur `mistral/sport-2027`.
- Manque démontré : aucune épreuve ne traversait simultanément matériel manquant multi + douleurs multi-zones + test périmé + course après vélo dans le cadre multisport.
- Contre-tests (4 verts, `MultisportContractTest` à 33) :
  1. **matériel vélo ET piscine non confirmés + douleurs épaule et genou** : triathlon refusé avec une raison PAR manque (vélo, bassin, course) ; le Coach conserve des propositions sûres (force/mobilité) — refus ciblés, jamais global ;
  2. **test 10k périmé (40 j)** : aucun spécifique course, raison dite, endurance honnête ;
  3. **course après vélo (duathlon)** : phase course finale en endurance seule (allure chiffrée, jamais hard, aucune accélération), pré-fatigue dite si > 60 min ;
  4. **douleur genou (no_run)** : brick vélo-course refusé avec raison précise, mais **natation-vélo reste prescriptible** — le refus est ciblé sur la discipline concernée, pas global.
- Preuve : JVM **1 140 tests engine-core, 0 échec** (4 nouveaux) | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).
- Prochain cycle choisi (commencé immédiatement) : revue ACCEPTANCE §5 — les six questions de maturité répondues dans le HANDOFF avec la matrice de couverture, puis traitement du premier écart révélé.

### Checkpoint 19 — `7aa19b5034717140ae638d63b17585ee6045c905` : SportDecisions multisport + références vélo dans Coach (cycle annoncé au checkpoint 18, ENCHAÎNÉ dans la même session)

- HEAD réel : `7aa19b5034717140ae638d63b17585ee6045c905` sur `mistral/sport-2027`.
- Manque démontré : `SportDecisions.of` traitait un plan multisport comme un plan plat (aucune phase/discipline exposée à Claude) ; `Coach.build` ne transmettait pas les références vélo déclarées au brick servi dans la trajectoire (la vitesse fondée n'apparaissait que par appel direct).
- Code : **`SportDecisions.ofMultisport`** — chaque phase porte son ordre et sa discipline dans les faits limitants (cause toujours déduite des mécanismes réels, UNKNOWN sinon) ; **`Coach.build` accepte `declaredRides`** et les transmet au brick : la phase vélo du brick servi par le Coach porte la vitesse chiffrée fondée (30 km/h depuis la sortie mesurée déclarée).
- Contre-tests (3 verts) : 3 phases avec disciplines exposées, aucune cause fabriquée (UNKNOWN) ; la consigne vélo du brick Coach porte la vitesse fondée ; rétrocompatibilité (paramètre par défaut vide, tous les appels existants inchangés).
- Preuve : JVM **1 136 tests engine-core, 0 échec** (3 nouveaux) | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).
- Pour Claude : `ofMultisport` donne les phases ordonnées avec disciplines directement affichables. Pour Work : `declaredRides` est le point d'entrée unique pour les sorties vélo mesurées (déjà documenté `DeclaredRide`).
- Prochain cycle choisi (commencé immédiatement) : contre-épreuve Sports Club / indisponibilités simultanées du scénario D de la MISSION (matériel manquant, douleurs multi-zones, absence de test récent, course après vélo) — puis examen ACCEPTANCE §5 (six questions) avant toute prétention de maturité.

### Checkpoint 18 — `8138d258501dc0331439ebeb7b4adf8e739d3d74` : banc pluriannuel multisport 30 mois (cycle annoncé au checkpoint 17, ENCHAÎNÉ dans la même session)

- HEAD réel : `8138d258501dc0331439ebeb7b4adf8e739d3d74` sur `mistral/sport-2027`.
- Manque démontré : le banc longitudinal existant (18 mois) ne couvrait que la course ; aucune épreuve ne traversait à la fois triathlon + objectifs concurrents + correction de PHASE + import tardif multisport + suspension d'objectif.
- Code/tests : nouveau scénario 30 mois dans `LongitudinalRobustnessTest` — semaines triathlon (3 phases réalisées par phaseId) + sortie course + grip avec test hang ; interruption de 3 mois à mi-parcours ; **correction de la phase vélo d'un brick** (3000 s) **lisible dans la progression bike** ; **import tardif** d'un brick réalisé 100 jours plus tôt (date de réalisation conservée) ; grip suspendu les 6 derniers mois (plus aucune séance grip, objectif visible) ; reprise honnête pendant l'interruption ; déterminisme final sur le journal corrigé.
- Preuve : JVM **1 134 tests engine-core, 0 échec** (1 nouveau scénario) | Robolectric 17 verts.
- Prochain cycle choisi (commencé immédiatement) : `SportDecisions` branché sur les séances multisport (les phases doivent porter leurs causes/doses dans les faits exposés à Claude) et passe des métriques vélo fondées dans `Coach.build`.

### Checkpoint 17 — `df4837951e2fe5acd2c712e747f60a5548b0ec1a` : objectifs triathlon dédiés — progression par discipline + raccord Coach (cycle annoncé au checkpoint 16, ENCHAÎNÉ dans la même session)

- HEAD réel : `df4837951e2fe5acd2c712e747f60a5548b0ec1a` sur `mistral/sport-2027`. Règle d'enchaînement adoptée : le cycle annoncé est commencé et livré dans CETTE session.
- Manque métier démontré : un objectif « triathlon » (qualité hybride) ne recevait NI progression (GoalProgress ignore les qualités non-course sans exerciseTarget) NI enchaînement dans Coach.build (seul le brick course y était branché).
- Code : **`MultisportProgress.kt`** — progression **par discipline** (swim/bike/run) depuis les phases réalisées (par phaseId via MultisportJournal) ET les activités mono-discipline ; **aucune conversion inter-disciplines** ; discipline absente = absente (jamais zéro) ; activité sans `targets` ignorée honnêtement ; correction d'UNE phase ne touche QUE sa discipline ; tendances uniquement sur faits comparables (≥ 2 expositions, ≥ 7 jours) ; pluriannuel 30 mois avec interruption éprouvé. **Raccord `Coach.build`** : les objectifs hybride reçoivent leur TRIATHLON (kind adapté : BIKE_RUN pour course, TRIATHLON pour hybride) ; sans piscine confirmée, notice nommée, aucun triathlon fantôme.
- Contre-tests (10 verts) : une série par discipline jamais convertie ; discipline absente ≠ zéro ; aucun réalisé → séries vides ; mono-discipline participe pour sa discipline ; sans `targets` ignorée ; correction phase vélo → seule le vélo change ; 30 mois avec interruption, tendances par discipline, déterminisme ; tendance non décorative (1 fait / < 7 jours dit) ; triathlon dans la trajectoire Coach pour objectif hybride ; sans piscine notice, pas de plan fantôme.
- Preuve : JVM **1 133 tests engine-core, 0 échec** (10 nouveaux) | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).
- Pour Claude : `DisciplineSeries` = des faits par discipline directement affichables (Progrès). Pour Work : progression lisible sans schéma spécial — `MultisportProgress.byDiscipline` se calcule depuis les activités existantes.
- Prochain cycle choisi (commencé immédiatement) : banc pluriannuel multisport exigeant dans `LongitudinalRobustnessTest` (triathlon + objectifs concurrents sur 30 mois, corrections/import tardif sur phases), puis SportDecisions branché sur les séances multisport.

### Checkpoint 16 — `84422c0a9e784c3a8af878caef048d689d8269c2` : SportDecisions — faits métier structurés pour l'Experience (dépendance Claude CW-ENGINES-001)

- HEAD réel : `84422c0a9e784c3a8af878caef048d689d8269c2` sur `mistral/sport-2027`.
- Manque métier démontré (contrat Claude ENGINES-FOR-EXPERIENCE-2027 §2, lu depuis la branche Claude en lecture seule) : les raisons du moteur sont du texte libre, les nombres des ajustements noyés dans les phrases, la nature des faits non dite, l'après-séance et la péremption absents.
- Code : `SportDecisions.kt` — `SessionDecision` conforme au contrat candidat : par dose, la **cause** déduite UNIQUEMENT des mécanismes réels (adjustment→PROGRESSION/REDUCTION/RETURN_AFTER_GAP/RESTORE avec percent/step/gapDays ; calibration→CALIBRATION ; restriction→PAIN_PROTECTION avec faits de douleur datés ; sinon **UNKNOWN, jamais une cause plausible**) ; `Dose` en nombres (charge avec convention ou « poids du corps ») ; `baseline`+`baselineAt` (référence datée) ; `evidence` (faits du journal identifiés et datés) ; `confidence` limitée par des **faits** (exposition récente, technique confirmée) ; `wouldChange` (déclencheurs réels → effet) ; `feedback` (seules les questions nécessaires : RIR par série si reps+RIR cible, douleur) ; `inputsDigest` (empreinte des entrées : même empreinte = décision interchangeable ; différente = périmée).
- Défaut réel trouvé par contre-test et corrigé : le digest initial n'incluait pas la distance/durée au niveau de l'activité — une correction de footing ne périmait PAS la décision. Corrigé (sport, duration, distanceM hashés). Deuxième découverte documentée : `easy_run` est un plan calibration (cause CALIBRATION correcte, test ajusté).
- Contre-tests (8 verts) : UNKNOWN par défaut (jamais de cause plausible) ; PROGRESSION avec nombres et baseline datée ; PAIN_PROTECTION avec faits cités ; CALIBRATION + confiance limitée dite ; confiance seulement limitée par des faits ; déterminisme de l'empreinte + péremption après correction ET après nouvelle activité ; feedback uniquement les questions nécessaires ; déclencheurs structurés.
- Preuve : JVM 1 123 tests engine-core, 0 échec (8 nouveaux) | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).
- Pour Claude : ces faits alimentent son `DecisionExplainer` tel quel (il rédige, le moteur fournit les nombres et les causes) ; `EvidenceKind` réduit le « UNSPECIFIED » de son adaptateur LegacyDecisions. Pour Work : `SessionDecision` sérialisable, l'empreinte permet de rejeter une décision recalculée après correction sans re-inspection profonde.

### Checkpoint 15 — `14508ebb` : contre-épreuves d'adjacence et de bornes (cycle annoncé au HANDOFF)

- HEAD réel : `14508ebb` sur `mistral/sport-2027`.
- Manques démontrés sur HEAD avant correction : les transitions n'étaient vérifiées que sur l'existence des phases (une transition 2→1 ou 1→3 passait) ; `PhaseMetrics` n'avait AUCUNE borne (durée nulle, vitesse NaN, distance négative acceptées).
- Code : `MultisportContract` — transitions **strictement adjacentes** (ordre N→N+1 ; inversion, saut de phase, doublon, phase inexistante refusés avec message précis) ; bornes de plausibilité sur toutes les métriques (positives, finies) ; `declaredDistanceM` ajouté **distinct** de `distanceM` mesuré (alignement GEO-CONTRACT Grok : « une distance déclarée n'est pas une distance mesurée »), label distinguant « mesurés »/« annoncés ».
- Contrat Grok relu (GEO-CONTRACT-MISTRAL, branche grok en lecture seule) et rapproché : phases/ordre/disciplines/transitions-si-saisies/natation jamais sûre/jeton de publication concordants ; l'écart réel (mesuré vs annoncé) est corrigé côté SPORT.
- Contre-tests (8 verts) : inversion refusée ; saut refusé ; doublon refusé ; phase inexistante refusée ; 12 métriques invalides refusées (nulles, négatives, NaN, infini) ; mesuré vs annoncé coexistent et sont distingués ; ordre des phases conservé après correction (journal) ; inconnu/mesuré/déclaré jamais confondus.
- Preuve : JVM 1 115 tests engine-core, 0 échec (8 nouveaux), Robolectric 17 verts.

### Checkpoint 14 — `47a23eb7b8254a7ad84f54bef0c923df04de7dd0` (11/10/2026) : BikeReferences — références vélo fondées (lacune n°2)

- HEAD réel : `47a23eb7b8254a7ad84f54bef0c923df04de7dd0` sur `mistral/sport-2027`, arbre propre, push vérifié.
- Manque métier démontré : la phase vélo n'était prescrite qu'en durée (correct mais incomplet) ; les métriques km/h/watts existaient dans `PhaseMetrics` sans aucune source de vérité pour les remplir — aucune référence vélo n'existait dans le moteur.
- Code et tests : `BikeReferences.kt` — une référence vélo est une **sortie mesurée déclarée** (date de réalisation + durée + distance, toutes positives ; watts uniquement si capteur déclaré, aucune conversion vitesse→watts) ; fenêtre 28 j (même règle que le test course) ; vitesse = la mesure elle-même, bornée 3–60 km/h (hors bornes = donnée invalide) ; périmée/absente → durée seule avec **raison dite** (« aucune vitesse n'est inventée »). `BrickPrograms` accepte `declaredRides` et porte la vitesse chiffrée dans la consigne ET les métriques de session.
- Contre-tests (7 verts) : vitesse calculée de la mesure ; watts seulement si déclarés ; périmée ignorée avec raison ; la plus récente retenue ; durée/distance/puissance nulles refusées à la construction ; vitesse implausible (500 km/h) refusée ; dans le brick : consigne avec vitesse chiffrée fondée ou durée seule avec raison, métriques cohérentes.
- Preuve : JVM 1 107 tests engine-core, 0 échec (7 nouveaux, hérités rejoués) | Robolectric 17 verts | instrumentés 4 compilés non exécutés (KVM).
- Pour Work : `DeclaredRide` = le contrat de saisie d'une sortie vélo mesurée (durée+distance obligatoires, date de réalisation, watts optionnels) ; `BikeReferences.applicable` rend la référence ou la raison exacte.
- Prochain cycle choisi : contre-épreuves d'adjacence des transitions et bornes de métriques invalides (MISSION §2, lacune n°4 qualité).

### Checkpoint 13 — `ca9bc66` (11/10/2026) : MultisportJournal — boucle correction par phase (lacune n°3 du HANDOFF, scénario B de la MISSION)

- HEAD réel / branche / upstream / fichiers locaux préservés : `ca9bc66` sur `mistral/sport-2027`, arbre propre, push vérifié sur `origin HEAD:refs/heads/mistral/sport-2027`.
- Manque métier démontré + référence dans MISSION.md : le journal réel (`Activity` à `sets` plats) ne garantissait pas qu'une correction de phase ne touche QUE sa phase (scénario B : « un test vélo corrigé modifie la phase vélo et non arbitrairement la natation/course ») ; `MultisportContract.Phase.realizedOf` existait mais n'était relié ni à la correction ni au journal.
- Code et tests réellement changés : `MultisportJournal.kt` (reconstruction du réalisé par phase depuis `Activity.targets` — discipline relue depuis la prescription, jamais devinée ; `correct(phaseId)` qui préserve strictement les autres phases, la prescription d'origine, la date et l'identité ; séries orphelines signalées ; phases absentes dites, jamais zéro) + **correctif CoachRecovery** : la phase course d'un enchaînement (séries `run` MAIN normal d'une activité multi) compte désormais pour la reprise course — défaut trouvé PAR le contre-test (l'activité hyrox était ignorée de la reprise course), corrigé en fait-enregistré, pas en transfert inventé.
- Chaîne éprouvée : prescription (3 phases triathlon) → réalisation → correction phase vélo uniquement → `Engine.replay`/`ExerciseProgress` (natation garde son 1200, vélo lit 3000, une seule exposition par exercice = zéro double comptage) → `CoachRecovery` alimenté par la phase course → nouvelle prescription déterministe.
- Contre-tests (9, tous verts) : reconstruction ordre+disciplines ; phase absente ≠ zéro ; série orpheline signalée ; correction d'une phase préserve tout le reste ; déplacement de série vers une autre phase REFUSÉ ; phase inconnue refusée ; reconstruction sans `Activity.targets` refusée (aucune devinette) ; journal réel sans double comptage ; boucle complète.
- Preuve : JVM (1 100 tests engine-core, 0 échec, dont 9 nouveaux ; hérités rejoués verts) | Robolectric 17 verts | instrumentés 4 compilés NON exécutés (KVM absent — inchangé) | appareil/Galaxy : non (Work).
- Non-prétentions : la natation reste piscine surveillée uniquement ; les seuils de reprise restent heuristiques déclarées ; aucune validation médicale.
- Contrats pour Work : `MultisportJournal` = le pont exact entre sa persistance (`Activity.targets` + `SetResult.step` = phaseId) et la reconstruction par phase ; `correct` est l'opération de correction sûre à exposer ; le journal n'exige AUCUN type spécial côté stockage.
- Prochain cycle choisi autonomement : références vélo fondées (lacune n°2 — sortie mesurée déclarée → vitesse/puissance prescrites uniquement si fondées), puis contre-épreuves d'adjacence des transitions.

## Lacunes à traiter tant que faisables dans le domaine SPORT
1. **Trajectoire sportive pleinement adaptative** : objectifs concurrents endurance/tests/force/grip/HYROX/triathlon, natation et sports de club, suivi de charge et récupération prudente, absence de semaines forcées/dette. Scénarios multi-mois/pluriannuels avec changements d'échéances, matériel et épreuves.
2. **Références par discipline** : preuves de pace course, natation min/100 m (si test valide), vélo km/h/watts (si mesure comparable), charges avec conventions ou poids du corps ; tests périmés, multi-sport enchaîné, progression vérifiable, pas de conversion implicite natation↔course.
3. **Boucle réalisée et progression** : prescription par phase → événement réalisé et daté → corrections/import tardif → `Engine.replay` / `GoalProgress` / `Progression.advise` → nouveaux objectifs, sans double comptage ni disparition de prescriptions d'origine. Éprouver une correction sur **une phase** et préserver les autres.
4. **Qualité/sécurité** : détails de séance (échauffement, technique, repères, séries/charges/repos, étirements), restrictions/douleurs/red flags, absence de références, reprises longues, échéances civiles et conflits. Règles de prudence déclarées ≠ validation médicale ou coefficient physiologique prouvé.
5. **Contrat et preuve Android** : `sport-android-probe` compare vrais modules Kotlin ; ne pas renommer les 17 Robolectric en instrumentation Android. Instruments présents compilés non exécutés ; préparer les vrais tests et contrats de publication tardive/persistance/annulation que Work pourra exécuter, sans reconstruire son runtime.

Ce ne sont pas cinq microtickets finaux : chaque cycle examine le mandat entier et développe ce qui manque réellement. Interdire les jeux de tests qui déclarent la totalité réussie après un simple plan `TRIATHLON` sans réalisation/progression démontrée.

## Relations et contraintes
- **Grok** fournit les géométries multisport, distances et transitions, pas les références sportives ; vérifier régulièrement `docs/grok/GEO-CONTRACT-MISTRAL.md` si visible par la branche ou via GitHub. Documenter les correspondances et contradictions plutôt que supposer deux modèles identiques.
- **Claude** définit l'expérience et les explications ; **Work** intègre les sources/sauvegardes/Samsung/Health Connect et qualifie Android/Galaxy. Préparer entrées/sorties stables, fixtures et changements de comportement ; ne pas modifier leur code/branches.
- Les seuils d'exposition/retour et dose ont une dimension heuristique ; leur origine/validité doit être explicite. Pas de secrets, achat, permission santé nouvelle, diagnostic médical, APK, Release ou merge.
- L'ancien incident de mauvaise branche est documenté dans `docs/coordination/REPRISE-SURE-MISTRAL-SPORT-2026-10-11.md`. **Toujours contrôler branche et cible de push explicitement**, ne jamais toucher Grok.

## Modèle de mise à jour À CHAQUE CHECKPOINT
```text
HEAD réel / branche / upstream / fichiers locaux préservés :
Manque métier démontré + référence dans MISSION.md :
Code et tests réellement changés, SHA exact :
Scénario objectif→référence→prescription→réalisé→correction→progression :
Contre-tests, non-régression et distinction tests hérités/nouveaux :
Preuve : JVM | Robolectric | instrumenté réel | appareil | Galaxy | intégré :
Interdits/non-prétentions, limitations, règles heuristiques explicites :
Contrats/adaptateurs pour Work/Claude/Grok :
Lacunes encore réalisables et PROCHAIN CYCLE CHOISI AUTONOMEMENT :
En cas d'interruption : sauvegardes et reprise exacte :
```
**Terminer une liste locale ou une session n'est pas terminer Sport Intelligence.** Une clôture de programme répond aux six questions d'`ACCEPTANCE.md` ; aucun « PR prête à fusionner » sans revue Work.
