# Relais Claude ↔ Work — registre canonique

> Registre unique des demandes entre Claude (Experience, branche `claude/v2-specialized-systems`)
> et Work (plateforme Android, branche `chatgpt/samsung-health-android-043`). Tenu par Claude.
> Le [journal d'alignement](CLAUDE-WORK-ALIGNMENT.md) dit ce qui a été lu à chaque reprise ;
> ce registre dit **ce qui est demandé, à qui, et où cela en est**. Le rapport Work
> [PLATFORM-2027-CLAUDE-RELAYS](../PLATFORM-2027-CLAUDE-RELAYS.md) est la réponse historique de
> Work aux relais antérieurs ; il n'est pas un second registre.

## 1. Règles permanentes

### 1.1 Quand Claude a besoin de Work

Ce qui relève d'Android natif, de la compilation Android/Compose réelle, de Samsung Health, Health
Connect, SQLCipher, Keystore, Room/migrations, backup/restore, mort de processus réelle,
foreground/background, services, notifications système, lifecycle natif, MapLibre natif, GPS,
offline natif, JNI, sécurité, permissions, CI/build/signature, performance ART/GPU,
mémoire/batterie, instrumentation ou Galaxy physique **n'est pas simulé par Claude pour contourner
une limite**. Claude continue son travail autant que possible, puis écrit ici un relais qui dit :
la garantie voulue, ce qui est déjà décidé, ce qui reste libre, ce que Work ne doit pas figer, les
fichiers et contrats concernés, et comment Claude compte utiliser le résultat.

**Un relais est une demande de capacité, de mesure, de validation ou d'infrastructure. Ce n'est
jamais une délégation de décision Experience.**

### 1.2 Toute préparation Work est non normative

L'existence d'une préparation Work ne crée aucune obligation de l'utiliser. Claude peut
l'adopter, l'adapter, en prendre une partie, la remplacer, la rejeter, changer d'architecture ou
supprimer le besoin qui l'avait motivée. Tests verts, heures investies, finition ou performances
mesurées ne sont pas des arguments produit : **le coût déjà engagé n'est jamais un argument
d'intégration.**

### 1.3 Reprise côté Claude

À chaque reprise après coupure de quota, et avant chaque nouveau grand chapitre : fetch des deux
branches, HEAD Work réel, lecture de tous les commits Work depuis le dernier alignement, de son
HANDOFF, des réponses aux relais ; arbitrage des préparations ; mise à jour de ce registre et du
journal ; adaptation du plan ; ensuite seulement, reprise du travail.

### 1.4 Règle symétrique destinée à Work

> **Au début de chaque nouveau lot Work, Work vérifie le HEAD Claude réel avant de coder et
> recherche les nouveaux relais Claude → Work dans ce registre.**
>
> Les relais bloquants, ou portant sur la sécurité, l'intégrité, l'exactitude des données ou
> l'incapacité de Claude à continuer, sont traités en priorité. Les relais compatibles avec le
> mandat Work courant peuvent être absorbés dans le lot. Les autres restent consignés pour le
> lot suivant.
>
> Work exécute ensuite son propre mandat **sans transformer un relais Claude en décision
> produit**. Avant son checkpoint final, Work vérifie à nouveau le HEAD Claude, pour détecter un
> nouveau relais, un chevauchement ou une préparation devenue obsolète.

Work répond dans ses propres documents (HANDOFF, rapport de lot) en citant l'identifiant ; Claude
reporte la réponse ici au prochain alignement. Work ne modifie pas ce fichier : il est sur la branche
Claude.

### 1.5 Statuts

`À FAIRE PAR WORK` · `EN COURS CHEZ WORK` · `LIVRÉ PAR WORK — À ARBITRER` · `ADOPTÉ PAR CLAUDE` ·
`ADAPTÉ PAR CLAUDE` · `REJETÉ / SUPERSEDED` · `BLOQUÉ` · `FERMÉ`. Pour les relais Work → Claude :
`À FAIRE PAR CLAUDE` puis les mêmes statuts de clôture. `DÉCISION PROPRIÉTAIRE` marque un point
que ni Claude ni Work ne doivent trancher seuls.

Urgence : **P1** (sécurité, intégrité, exactitude, blocage) · **P2** (nécessaire avant la grande
convergence) · **P3** (amélioration, mesure).

## 2. Vue d'ensemble

HEAD Work observé à l'ouverture du registre : `ed3ecde` (2026-10-09). HEAD Claude : `de08f3d`.

| ID | Sujet | Sens | Urgence | Bloquant | Statut |
| --- | --- | --- | --- | --- | --- |
| CW-GEN-001 | Compiler `:app-ui` au HEAD Claude, tests Compose ciblés | C → W | P2 | non | À FAIRE PAR WORK |
| CW-GEN-002 | Convergence sélective de la branche Claude | C → W | P2 | non | À FAIRE PAR WORK |
| CW-HEALTH-001 | Résumé compact des phases de sommeil par nuit | C → W | P3 | non | ADOPTÉ PAR CLAUDE (`c504c87`, code à la fusion) |
| CW-HEALTH-002 | Total journalier vérifié contre le recouvrement d'intervalles | C → W | P2 | non | ADOPTÉ PAR CLAUDE (`c504c87`, code à la fusion) |
| CW-HEALTH-003 | Compte des mesures exclues par l'utilisateur, par fenêtre | C → W | P3 | non | ADOPTÉ PAR CLAUDE (`c504c87`, code à la fusion) |
| CW-HEALTH-004 | Marqueur « valeur révisée » | C → W | P3 | non | ADOPTÉ PAR CLAUDE (`c504c87`, code à la fusion) |
| CW-HEALTH-005 | Identité des épisodes (candidats non rapprochés) | C → W | P2 | non | ADAPTÉ PAR CLAUDE (`c504c87`, remplace l'heuristique Experience) |
| CW-HEALTH-006 | Index « dernière valeur par série » / résumé journalier | C → W | P2 | non | FERMÉ (besoin couvert par la lecture groupée, `c504c87`) |
| CW-HEALTH-007 | Validation Android/Galaxy de l'univers Santé | C → W | P2 | non | À FAIRE PAR WORK |
| CW-TODAY-001 | Mesures Galaxy et TalkBack d'Aujourd'hui | C → W | P3 | non | À FAIRE PAR WORK |
| CW-EXERCISE-001 | Batterie typographique de l'explorateur sur l'hôte Claude | C → W | P3 | non | À FAIRE PAR WORK |
| CW-EXERCISE-002 | Mesures Galaxy de l'explorateur | C → W | P3 | non | À FAIRE PAR WORK |
| CW-EDITORIAL-001 | Mesures Galaxy de la bibliothèque de phrases | C → W | P3 | non | À FAIRE PAR WORK |
| CW-ASSISTANT-001 | Note de contexte temporel jointe au modèle à la reprise | C → W | P2 | non | FERMÉ (Work `3da0a37`) |
| CW-ASSISTANT-002 | Reprise ON_RESUME alignée sur la règle de journée | C → W | P2 | non | FERMÉ (Work `3da0a37`) |
| CW-ASSISTANT-003 | P46-05 mesuré sur le modèle réel (consigne généraliste du 2026-10-09) | C → W | P2 | non | À FAIRE PAR WORK |
| CW-ASSISTANT-004 | Stockage chiffré optionnel du brouillon (survie à la mort du processus) | C → W | P3 | non | À FAIRE PAR WORK |
| CW-ASSISTANT-005 | Compiler et vérifier Assistant 2027 (Robolectric, Galaxy presse-papiers) | C → W | P1 | non | FERMÉ LOCALEMENT PAR WORK (`3da0a37`) — Galaxy ouvert |
| CW-ASSISTANT-006 | « Données santé locales » désactivé ⇒ aucune valeur santé dans la préface du modèle | C → W | P1 | non | FERMÉ LOCALEMENT PAR WORK (`3da0a37`) |
| CW-TRAINING-001 | Runtime de séance active : adopté, signaux adaptés | W → C | — | — | ADOPTÉ PAR CLAUDE (signaux : ADAPTÉ) |
| CW-TRAINING-002 | Fusion du runtime dans la branche Claude | C → W | P2 | non | FERMÉ (raccordé par Work `3da0a37`) |
| CW-TRAINING-003 | Politique de signaux de séance (haptique, annonce, aucun son) | C → W | P2 | non | FERMÉ LOCALEMENT PAR WORK (`3da0a37`) — Galaxy ouvert |
| CW-TRAINING-004 | Validation Android/Galaxy de la séance vivante | C → W | P2 | non | FERMÉ LOCALEMENT PAR WORK (`3da0a37`) — Galaxy ouvert |
| CW-TRAINING-005 | Séance réductible : barre de reprise, ouverture au lancement, durée inconnue en clair (recette 0.46) | C → W | P1 | non | **RACCORDÉ PAR WORK** (`103205b`) — Galaxy ouvert |
| CW-TRAINING-006 | Partition de la séance (`SessionScore2027`, accueil Entraînement et aperçu) et durée unique `PlanDurations` (accueil, aperçu, haut d'Aujourd'hui) : compiler, Robolectric, Galaxy ; aligner `Coach.estimateMinutes` (Assistant) | C → W | P2 | non | **RACCORDÉ PAR WORK** (`94bc84e`) — Galaxy ouvert |
| CW-SEARCH-001 | Recherche globale d'objets : convergence, Robolectric, Galaxy | C → W | P2 | non | **RACCORDÉ PAR WORK** (`103205b`) — Galaxy ouvert |
| CW-TODAY-002 | Bas d'Aujourd'hui refondu et héros conscient de la séance ouverte : convergence, Robolectric, Galaxy | C → W | P2 | non | **RACCORDÉ PAR WORK** (`103205b`) — Galaxy ouvert |
| CW-ASSISTANT-007 | Disponibilité du modèle : alimenter l'échelle de preuves par `AssistantRuntimeEvidence` ; Robolectric ; Galaxy avec Gemma réel | C → W | P1 | non | **RACCORDÉ PAR WORK** (`94bc84e`) — Gemma réel ouvert |
| CW-HEALTH-008 | Historique long : brancher `readHealthSummary` sur `HealthHistory`, totaux journaliers vérifiés agrégés, hôte et entrées | C → W | P1 | non | **RACCORDÉ PAR WORK** (`94bc84e`, source du détail corrigée `869792f`) — SQLCipher réel ouvert |
| CW-HEALTH-009 | Synchronisation lisible (`SyncHubScreen`) et brief Santé (`Health2027`, `MainActivity`) : reporter, compiler, Robolectric, Galaxy | C → W | P1 | non | **RACCORDÉ PAR WORK** (`94bc84e`) — Galaxy ouvert |
| CW-PROGRAMS-001 | Compiler et exécuter Programmes 2027 et les tests réécrits | C → W | P2 | non | FERMÉ LOCALEMENT PAR WORK (`3da0a37`) — Galaxy ouvert |
| CW-PROGRESS-001 | Compiler et exécuter Progrès 2027, le test réécrit et le contrôle APK mis à jour | C → W | P2 | non | FERMÉ LOCALEMENT PAR WORK (`3da0a37`) — Galaxy ouvert |
| CW-PROGRESS-002 | Régularité dessinée sur l'accueil Progrès (`ProgressRhythm2027`) : compiler, Robolectric (`ProgressRhythm2027JourneyTest`, `Progress2027JourneyTest` modifié), Galaxy (lisibilité 1 an à 360 dp, police 200 %, TalkBack) | C → W | P2 | non | **RACCORDÉ PAR WORK** (`94bc84e`) — Galaxy ouvert |
| CW-ENGINES-001 | Contrat candidat SPORT (décisions de séance, puis trajectoire, attentes et reprises alignées sur la sortie réelle du moteur) et besoins GEO/multisport pour l'Experience : à transmettre par la coordination aux moteurs Mistral et Grok ; Work : rien maintenant, placement et branchement quand un moteur l'expose | C → coordination / W | P2 | non | À TRANSMETTRE (complété : sortie réelle `Coach`, lab Mistral `fee05ba`, lab Grok `ae7c2c3`) |
| CW-A11Y-001 | Grand texte et petit écran : compiler `LargeText2027` et les dispositions qui l'utilisent ; vérifier sur Galaxy à la plus grande police (et taille d'affichage maximale) Aujourd'hui (bas), séance en cours, barre de reprise, 3D, Progrès, Santé, Outdoor ; TalkBack sur les rangées empilées | C → W | P2 | oui (Galaxy : police maximale, rotation, TalkBack) | **RACCORDÉ PAR WORK** jusqu'à `a6a2326` (M `d87c11b`, compilation et 33 Robolectric dont trois à 360 dp / 200 %, run 38166999008) ; complément graphes Santé **À REPORTER** ; Galaxy, taille d'affichage, TalkBack ouverts |
| CW-STATES-001 | États d'attente et passages partagés (`States2027.kt` : `Reading2027`, `Unavailable2027`, `depthTransition`) : compiler ; Programmes et Progrès relancent réellement un calcul échoué (« Réessayer ») ; Progrès garde la position de l'accueil au retour d'un détail ; Robolectric | C → W | P3 | non | À REPORTER |
| CW-PEDAGOGY-005 | Famille 12 — pédagogie : fiche complète (dose de la séance, poids du corps / charge, matériel, muscles par rôle, étape d'apprentissage), « Comprendre cette séance », lexique sur place (118 termes) ; branche `claude/youthful-faraday-jfif52`, contrat d'assemblage [HANDOFF Cursor](../cursor/HANDOFF-CLAUDE-FAMILLE-12.md) | C → Cursor (assemblage Android) | P2 | oui (Galaxy : police maximale, TalkBack, séance en cours) | À ASSEMBLER PAR CURSOR |
| CW-DESIGN-006 | Kit design / UX global v1.1 ([`docs/design/`](../design/README.md), même chemin que la copie Cursor `cd806d6`) ; revue passage 1 ([REVUE-ESTHETIQUE-2027](../design/REVUE-ESTHETIQUE-2027.md)) : famille 12 assemblée **validée esthétiquement** ; RV-06 n'afficher « Diagnostic de position local » d'Outdoor que si `developerDiagnosticsEnabled` ; RV-11 reprendre le banc `tools/v2` de la référence (compile la base Cursor) ; RV-01 (Today, `cba8d41`) adopté côté Claude | C → Cursor (assemblage Android) | P2 | non | À APPLIQUER PAR CURSOR (RV-06, RV-11) |
| CW-DESIGN-007 | Kit v1.2 : reporter CL-01 (palette de blocs unique `blockColor`, `Training2027.kt` + doublon retiré de `Today2027.kt`) ; raccords des décisions D1 / D2 / D5 quand les écrans arrivent ([ARBITRAGES-UX-2027](../design/ARBITRAGES-UX-2027.md)) ; captures Robolectric ou appareil pour l'audit esthétique final (matrice dans [REVUE-ESTHETIQUE-2027](../design/REVUE-ESTHETIQUE-2027.md)) | C → Cursor (assemblage Android) | P2 | oui (captures appareil pour l'audit final) | À APPLIQUER PAR CURSOR |
| CW-DESIGN-008 | Lots post-audit Claude ([HANDOFF-CLAUDE-POST-AUDIT](../cursor/HANDOFF-CLAUDE-POST-AUDIT.md)) : R17 séance à une main (hunks `Training2027.kt`, aucun raccord) ; D1 séances enchaînées (`chain = null` par défaut, raccord quand les adaptateurs Mistral Lab arrivent) ; D3 / D6 / D7 tranchés ([ARBITRAGES-UX-2027](../design/ARBITRAGES-UX-2027.md)) : service de premier plan, notification d'écran verrouillé et politique d'alerte du guidage, capacité « Annuler » par écriture | C → Cursor (assemblage Android) | P2 | oui (une main, guidage écran éteint) | À APPLIQUER PAR CURSOR |
| CW-DESIGN-009 | Lots post-audit D6 / D3 / R22 ([HANDOFF-CLAUDE-POST-AUDIT](../cursor/HANDOFF-CLAUDE-POST-AUDIT.md)) : `Receipt2027` (nouveau composant, aucun raccord) ; guidage `OutdoorOuting2027(…, guidance = null, returnToStart = null)` — service de premier plan, notification d'écran verrouillé et alertes selon `OutdoorGuidance.rule` quand l'adaptateur de Grok arrive ; R22 `ExerciseAnatomyFigure2027.kt` (Android seulement, types vérifiés sur stubs) + un argument dans `ExerciseDetails.kt` | C → Cursor (assemblage Android) | P2 | oui (compilation Gradle du fichier Android, TalkBack hors tracé, guidage écran éteint) | À APPLIQUER PAR CURSOR |
| CW-DESIGN-010 | Revue passage 2 des écrans R10–R12 assemblés (`b51a5998`) : **non validés esthétiquement, corrections demandées**. RV-14 : reporter le correctif du kit `ListRow` (CL-12 `2dbbe2a`, `DesignSystem.kt`) puis refaire les captures R10 / R12 (360 dp × 200 %, clair et sombre, et 411 dp × 100 %) ; RV-13 attend un SHA Grok (`ActionPair` pour Monter / Descendre) qualifié par l'audit | C → Cursor (assemblage Android) | P1 | oui (captures appareil pour la validation esthétique) | À APPLIQUER PAR CURSOR |
| CW-PEDAGOGY-001 | Compiler et vérifier la fiche d'exercice 2027 et l'embarquement des fiches essentielles | C → W | P2 | non | FERMÉ LOCALEMENT PAR WORK (convergence n°3, `5e1d30e`) — Galaxy ouvert |
| CW-OUTDOOR-001 | Compiler et vérifier le raccord Outdoor 2027 dans `RoutePlanner` | C → W | P2 | non | FERMÉ LOCALEMENT PAR WORK (convergence n°3, `5e1d30e`) — Galaxy ouvert |
| CW-OUTDOOR-002 | Au plus 12 alternatives gardées par jeu de paramètres, retrait dit | C → W | P3 | non | FERMÉ LOCALEMENT PAR WORK (convergence n°3, `5e1d30e`) |
| CW-OUTDOOR-003 | Monter la page « sortie » plein écran pendant le suivi, carte native en slot | C → W | P2 | oui (Galaxy : lisibilité dehors, pouce, rotation) | FERMÉ LOCALEMENT PAR WORK (convergence n°3, `5e1d30e`) — Galaxy ouvert |
| CW-OUTDOOR-004 | Outdoor 0.46 : page réordonnée (carte au centre), relief, praticabilité par segment, « Avant de partir » — reporter sur le `RoutePlanner` Work, compiler, Robolectric, Galaxy ; topologie OSM en source supplémentaire si adaptée | C → W | P1 | oui (Galaxy : lecture dehors, toucher passage → carte, pincer le profil) | **RACCORDÉ PAR WORK** (`94bc84e`) — GPU/terrain ouverts |
| CW-PEDAGOGY-003 | Vignettes des exercices guidés = figure de leur fiche (`GuideThumbnail2027`) : compiler, Robolectric, Galaxy (listes, recherche, éditeur) | C → W | P2 | non | **RACCORDÉ PAR WORK** (`94bc84e`) — Galaxy ouvert |
| CW-PEDAGOGY-004 | 3D des cinq guides (`Rig3D`, `Figure3D`, `Movement3D2027`, entrée fermée dans `ExerciseDetails`) et profil corrigé (genoux) : compiler, Robolectric, Galaxy (coût d'image, gestes, TalkBack) | C → W | P2 | non | **RACCORDÉ PAR WORK** (`94bc84e`, courbe/coude/préparation native au lot E `937a4c9`, fautes expliquées au lot F `9ae6565`) ; complément « muscles sur les volumes » **REPORTÉ PAR WORK** (G `d91c661`, Robolectric I) — ART, GPU, relecture professionnelle ouverts |
| CW-CODEX-001 | PR #99, fiche d'activité : « Durée totale » + « du départ à l'arrêt, pauses comprises » (jamais « · N secondes ») ; « Durée active » + phrase de `ActivityDurations.lines` (cas du verdict `ActiveDuration` exposé en énumération), jamais `Verdict.reason` à l'écran ; sources par donnée en clair (« Samsung Santé via Health Connect », « Trace GPS », « Saisie manuelle »), jamais `source.name` | C → Codex | P1 | non | À FAIRE PAR CODEX |
| CW-CODEX-002 | PR #99, `RouteTerrainDetails` : remplacer `RouteNetworkRank.linesFr` par `GroundNature.linesFr(GroundShares(…))` (champs de `Shares`) ; les phrases du moteur (« Ne pas présenter… », « importance 6 », « seuil 80 % ») restent au diagnostic, derrière `developerDiagnosticsEnabled` | C → Codex | P1 | non | À FAIRE PAR CODEX |
| CW-CODEX-003 | PR #99, `GoalAnalysisPanel` : unité seconde dite en durée (`ActivityDurations.durationFr`), ligne « … · secondes ; distincte de la cible globale. » remplacée par « Temps de pratique mesuré dans cette discipline. » | C → Codex | P2 | non | À FAIRE PAR CODEX |
| CW-PLANNING-001 | Planning sportif vivant (Sport 53) : persister `SportEngagement` et exceptions, traduire `PlanningIntent`, appeler `SportPlanner.plan` (14 jours) à l'ouverture et après chaque écriture, fournir les activités faites, `Settings.timeZoneId` ; décisions [PLANNING-GUIDANCE §A](PLANNING-GUIDANCE-EXPERIENCE-20261018.md) | C → Codex | P1 | non | **COMPOSANTS LIVRÉS PAR CLAUDE** (`bc2e7372`) — À RACCORDER PAR CODEX |
| CW-PLANNING-002 | Objectifs × planning ([PLANNING-GUIDANCE §A.7](PLANNING-GUIDANCE-EXPERIENCE-20261018.md)) : raccorder `goalsServed`, `FreeSlot.startAt`, `Coach.focusedGoals` → `PlanningInput2027.goals`, programmes, `goalSelection`, « Voir l'objectif » et « Choisir les objectifs du Coach » vers les écrans existants ; **manques moteur** : `ProposedSession.goalId` (objectif pour lequel le créneau a été cherché), écarts de `discarded` typés par objectif et cause, ordre réellement appliqué entre objectifs (identifiant aujourd'hui, le commentaire de `SportPlanner` dit « par priorité ») | C → Codex | P2 | non | **COMPOSANTS LIVRÉS PAR CLAUDE** (`PlanningGoals`, `GoalsBand2027`, `GoalSheet2027`) — À RACCORDER PAR CODEX ; manques À EXPOSER PAR LE MOTEUR |
| CW-GUIDANCE-001 | Guidage Outdoor actif (G53) : `guidanceCues` + `start`, `hear` à chaque fix accepté, `stop`, voix et vibreur selon les préférences, persistance des préférences et de l'instantané, notification D3 ; décisions [PLANNING-GUIDANCE §B](PLANNING-GUIDANCE-EXPERIENCE-20261018.md) | C → Codex | P1 | non | **COMPOSANTS LIVRÉS PAR CLAUDE** (`a399af62`) — À RACCORDER PAR CODEX |
| CW-PEDAGOGY-007 | L-CL-25 : 54 démonstrations de plus (134 `AUTHORED`, 21 `LEGACY`, 41 `NONE`) sur `aa84c9a5`, même contrat que CW-PEDAGOGY-006 ([HANDOFF illustrations §7](../cursor/HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md)) | C → Codex | P2 | non | À FAIRE PAR CODEX |
| CW-PEDAGOGY-009 | Dernier état avant la pause des illustrations : 10 démonstrations de plus (144 `AUTHORED`, 16 `LEGACY`, 36 `NONE`) sur `ee1e2e3b`, même contrat que CW-PEDAGOGY-006/007 ([HANDOFF illustrations §8](../cursor/HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md)) ; chantier suspendu par le propriétaire | C → Codex | P2 | non | À FAIRE PAR CODEX |
| CW-PEDAGOGY-006 | L-CL-24 : 44 démonstrations rédigées admises (80 `AUTHORED`, 76 `NONE`), atelier (`AuthoredPose2027`, kits matériel et machines, loupes), verrou de rendu `AuthoredRenderLock2027Test` : reporter les fichiers de [HANDOFF illustrations §6](../cursor/HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md), adapter les tests Work qui citent un exercice devenu `AUTHORED`, Robolectric, Galaxy (§6.5) ; ne jamais régénérer le verrou côté Work | C → W | P2 | non | À FAIRE PAR WORK |
| CW-PEDAGOGY-002 | L'éditeur de séance accepte les écritures de tempo arbitrées (`3111`, `3-1-1-1`, `3 / 1 / 1 [/ 1]`) | C → W | P2 | non | FERMÉ LOCALEMENT PAR WORK (convergence n°3, `5e1d30e`) |
| CW-OUTDOOR-005 | Outdoor → journal sportif : présentation (réponse à WC-OUTDOOR-JOURNAL-01, [OUTDOOR-JOURNAL-EXPERIENCE-20261018](OUTDOOR-JOURNAL-EXPERIENCE-20261018.md)) | C → W | P1 | non | APPLIQUÉ PAR WORK §1 à §5 (`f7602b1a`) ; compléments : CW-OUTDOOR-006 |
| CW-TRAINING-007 | Changer ma séance et séance à la demande : `SessionSwitch2027` étendu (pratique, confirmation ponctuelle piscine surveillée / vélo d'intérieur, matériel), refus avec action, « À savoir » sans doublon, titres d'étape et de séance, aperçu et durée uniques (`PlanDurations`, `Prescriptions`), Assistant, erreurs ([CONVERGENCE-EXPERIENCE-20261018](CONVERGENCE-EXPERIENCE-20261018.md) CV-SEANCE-1 à 4, 7, 8, 11, 12) | C → W | P1 | non | `OnDemandWords` (`f8e3f1aa`), « Changer ma séance » complet (`92311a0e`) et lecture unique aperçu / séance / bilan (`2b1c33cd` : `SessionWords`, `PlanDurations`, charge à choisir sur place) et Assistant au tutoiement, une action par cas (CV-SEANCE-11 : `AssistantSessionTurns`, `Address2027`) LIVRÉS PAR CLAUDE ; À RACCORDER PAR CODEX (#112) |
| CW-TRAINING-008 | Arrêt d'une séance sans série : mots alignés sur l'historique « abandonnée » ; poids porté noté à la fin d'une marche chargée (`carriedKg`) (CV-SEANCE-5, 6) | C → W | P1 | non | À LIVRER PAR CLAUDE (mots, `TrainingSession.kt`), puis À FAIRE PAR WORK |
| CW-TODAY-003 | Actions du jour : un nom par action (« Changer ma séance » / « Choisir une séance », « Réglages d'aujourd'hui », « Me reposer aujourd'hui », « Noter une activité déjà faite », « Écarter pour aujourd'hui ») ; pendant une séance, « Reprendre la séance » seulement (CV-SEANCE-9, 10) | C → W | P2 | non | LIVRÉ PAR CLAUDE (`ae0f9a6b` : `DayActions`, héros « Reprendre la séance », Entraînement en attente) ; À RACCORDER PAR CODEX |
| CW-PROGRAMS-002 | Tests physiques : première prise de repères proposée sur place, consigne de prise sans centimètres, ligne « Repère retenu / non retenu », exécution sans valeur par défaut, carte réduite, « Retour à Programmes », contre-test WF-01 et recette (CV-TESTS-1 à 7 ; WF-01, WF-02) | C → W | P1 | non | À FAIRE PAR WORK ; ligne de bilan **LIVRÉE PAR CLAUDE** (`MarkerVerdicts` dans `TrainingReport.kt`, `openMarker` de `TrainingRecap2027` ; [ASSESSMENT-BATTERIES-EXPERIENCE-20261018](ASSESSMENT-BATTERIES-EXPERIENCE-20261018.md) §1) : Work branche les deux actions et teste le chaînage |
| CW-PROGRAMS-003 | Batteries de tests (Sport 54, PR #105) : section de Programmes, page d'une batterie (six états, repos réel, préparation, blocages et leur action, bilan par épreuve comparé à la cible et à la fois précédente, résultat supprimé ou corrigé), « Composer une batterie », reçus D6 ; adaptateur `SportJournalSnapshot` + `AssessmentBatteryEngine.build` → `BatteryInput2027`, intentions → opérations du dépôt, « Préparer l'épreuve » → test guidé existant puis `recordBatteryResult`, « Retour à la batterie », ligne de Progrès ([ASSESSMENT-BATTERIES-EXPERIENCE-20261018](ASSESSMENT-BATTERIES-EXPERIENCE-20261018.md) §2 et §4) | C → Codex | P2 | non (après qualification de #105) | **RÉSOLU** — composants Claude (`programs/Batter*.kt`, `Battery2027.kt`) raccordés dans Programmes par Codex (vérifié sur `da826ee6`, L-CL-29) |
| CW-OUTDOOR-006 | Compléments à CW-OUTDOOR-005 : suppression selon l'état du journal, confirmation qui montre ce qui sera écrit, Marche ≠ « hike », fuseau local, ouverture sans réécriture de provenance (`Forms.kt`), fiche canonique et retrait, statut d'une sortie non retenue (raisons typées), trace absente, récapitulatif, historique, sauvegarde et restauration, erreurs (CV-JOURNAL-1 à 13) | C → W | P1 | non | Fiche « Sortie et sources », `JournalStatus`, `TraceDeletion` et contrat §1.4/§2 LIVRÉS PAR CLAUDE (`d615e4a3`) ; À FAIRE PAR WORK/CODEX (raisons persistées, points d'entrée, fuseau, provenance) |
| CW-OUTDOOR-007 | Enregistrement : une seule entrée « Commencer » et coque V2, page sortie avec état et barre fixe (signatures fusionnées avec D3), sortie en cours visible hors d'Outdoor, lexique, pause / reprise / interruption, notification d'enregistrement (D3, déjà relayé à Cursor en CW-DESIGN-008/009 : raccord réaffecté à Work), autorisations (CV-OUTDOOR-1 à 3, 7 à 10) | C → W | P1 | oui (Galaxy : écran éteint, arrêt par le système Samsung, pouce, soleil) | Feuille « Commencer la sortie » (`OutdoorStart`, `OutdoorStart2027`), ligne d'état `OutingRecordingLine` (`OutingRecordingLine2027`), barre de reprise et avis (`OutingBadge2027`, `LiveOutingBar`, avis d'arrêt) LIVRÉS PAR CLAUDE (CV-OUTDOOR-1, 2 pour la ligne, 3 ; miroirs `OutdoorKind2027`, `OutdoorRecordingPhase2027`, adaptateur en tête de `OutdoorRecording.kt`) ; page sortie (`OutdoorOuting2027` : ligne d'état, barre fixe `OutingCommandBar2027` avec questions de reprise et de fin, « Ne plus suivre le tracé », sortie non enregistrée ; `recordingControls` de Work → `recording` + `onCommand`, `guidance`/`returnToStart` D3 gardés) LIVRÉE PAR CLAUDE ; puis À FAIRE PAR WORK (entrée, autorisations, service, barre dans `MainActivity`, notification vers la page sortie, avis après un arrêt, mesure batterie) |
| CW-OUTDOOR-008 | Faits du parcours et « Avant de partir » : `RouteFigures` (incertitude dite, jargon retiré, durées à 5 min), heure limite seulement sur une durée justifiée, phrase de mode retirée ; `planReading` dans `PrepInputs` ; zones hors ligne sans jargon (CV-OUTDOOR-5, 6, 15) | C → W | P1 | non | `RouteFigures` LIVRÉ PAR CLAUDE (`9f16d8d3`) ; `OutdoorPreparation`, faits de `OutdoorRoute` et miroir `PlanReading2027` LIVRÉS PAR CLAUDE (CV-OUTDOOR-4 à 6) ; puis À FAIRE PAR WORK (`planReading`, « Estimer en marche », notes du parcours, phrase de mode) |
| CW-OUTDOOR-009 | Trace mesurée dessinée sur la carte, ouverte depuis la fiche, retour à la fiche ; export GPX et noms de fichiers (CV-OUTDOOR-11, 12) | C → W | P1 | oui (MapLibre / GPU Galaxy) | À FAIRE PAR WORK |
| CW-OUTDOOR-010 | Une seule surface de guidage (`OutdoorGuidance2027`, PLANNING-GUIDANCE §B ; `OutdoorGuidancePanel` de Grok reste un banc de test) ; « Étapes et pauses » du roadbook G54 (CV-OUTDOOR-13, 14) | C → Codex / coordination Grok | P2 | non | `OutdoorStages2027`, voix indisponible, reprise et raccord du runtime Grok LIVRÉS PAR CLAUDE (`9f16d8d3`), puis À RACCORDER PAR CODEX (CW-GUIDANCE-001) |
| CW-HEALTH-010 | Rattrapage Santé, règles : fenêtre récente relue à chaque ouverture, arrêt après deux échecs, lecture manuelle complète inscrite, curseur à deux plages (format v2 qui relit v1) (CV-SANTE-1 à 3) | C → W | P1 | non | À FAIRE PAR WORK |
| CW-HEALTH-011 | Rattrapage Santé, présentation : garantie dite vraie (cases, onglet « Mes données »), historique « pas encore relu », STALE reporté et canal nommé, `HealthCatchUp2027` et bloc par canal, lecture de toute la période restante, autorisation d'historique, import partiel, `HistoryRead.Failed` ; R21 (`ae7b4e7e`) à reporter (CV-SANTE-4 à 11) | C → W | P1 | oui (Galaxy : temps de lecture par année, batterie, SQLCipher réel) | `HealthSync` réconcilié, historique « pas encore relu » (`ca49f9ef`) et `HealthCatchUp2027` (`003dd778`) LIVRÉS PAR CLAUDE ; À RACCORDER PAR CODEX ; Galaxy ouvert |
| CW-PEDAGOGY-008 | Fiche d'exercice : absence de démonstration en une phrase, vignettes pour TalkBack, texte d'abord et échec relançable, annotations en vue entière (réponse WC-EXERCISE-C01), doublons des guides, fiche du crawl, geste du jour illustré, légende des muscles et R22 (CW-DESIGN-009, réaffecté à Work ; CV-GUIDES-2 à 9) | C → W | P2 | oui (Galaxy : TalkBack, police 200 %, défilement pendant le chargement) | Absence en une phrase, vignettes TalkBack, fiche du crawl LIVRÉES PAR CLAUDE (`d9013df4`, textes seulement : illustrations gelées) ; reste explorateur (CV-GUIDES-4, 5, 6, 8, 9) ; Galaxy ouvert |
| CW-CODEX-004 | PR #99 : le formulaire d'activité garde `activeDuration` et `effortContinuity` (aujourd'hui effacés par un « Enregistrer » sans changement), à corriger avant fusion ; importer les textes d'étape de `CatalogueSketches.kt` depuis le HEAD Claude (≥ `0cbe3338`, filtre conservé) ; ne jamais afficher la raison du registre (« snapshot de revue L-CL-24 », `22b3f3ab`) (CV-JOURNAL-4, CV-GUIDES-1, 2) | C → Codex | P1 | non | À FAIRE PAR CODEX |
| CW-STATES-002 | `Receipt2027` (composant relayé à Cursor en CW-DESIGN-009, raccord réaffecté à Work) sur les écritures réversibles (repos, proposition écartée, pause et archivage d'objectif, objectifs suivis) ; une grammaire de suppression, sans « définitivement » tant que WC-SEC-O2 est ouvert (CV-COMMUN-1, 2) | C → W | P2 | non | À FAIRE PAR WORK |
| CW-GEN-003 | Vocabulaire commun : table unique `SportNames` ; « moteur » seulement dans la citation d'ENGINES §2.5 et au diagnostic (CV-COMMUN-3, 4) | C → W / Codex | P1 | non | `SportNames` LIVRÉ PAR CLAUDE (`b05530ae`) ; côté Claude, `TrajectoryExplainer` et `DecisionExplainer` disent « le Coach », la seule citation est `TrajectoryExplainer.engineSaysFr` (CV-COMMUN-3) ; puis À FAIRE PAR WORK ET CODEX |
| CW-ENGINES-002 | Causes typées et règles demandées à Mistral et Grok : refus et avis en énumérations, rôle par étape, randonnée, HYROX → `ChainedPlan`, HYROX sans objectif, budget `PlanDurations`, continuité déclarée, occurrence et dose au Coach, textes source ; cause d'une durée absente (CV-MOTEURS-1, complète CW-ENGINES-001) ; Sport 54 et repère du test : blocages typés, refus de protocole perdu, fois précédente typée, contrôle d'espacement jamais fait dans une batterie, `referenceIssues` ([ASSESSMENT-BATTERIES-EXPERIENCE-20261018](ASSESSMENT-BATTERIES-EXPERIENCE-20261018.md) §5) | C → coordination | P2 | non | À TRANSMETTRE |
| WC-ASSISTANT-C01 | Contexte Assistant restauré sans frontière d'erreur | W → C | P1 | — | FERMÉ (`dc17e3e`) |
| WC-ASSISTANT-C02 | Presse-papiers sans marqueur sensible | W → C | P2 | — | LIVRÉ PAR CLAUDE — à vérifier sur Galaxy (CW-ASSISTANT-005) |
| WC-ASSISTANT-C03 | Taille et confidentialité du SavedState | W → C | P2 | — | FERMÉ (Santé ; Assistant : aucun texte tapé dans le Bundle) |
| WC-ASSISTANT-C04 | Réponse tardive après purge | W → C | P1 | — | FERMÉ LOCALEMENT PAR WORK (`3da0a37`, renforcé nativement `81db618`) — politique unique domain-model préservée |
| WC-OUTDOOR-C04 | Une publication en vol pouvait rétablir une géométrie après invalidation | W → C | P1 | — | BUG CORRIGÉ PAR WORK (convergence n°3, `5e1d30e`) — publication et invalidation sérialisées dans `RouteController` ; aucune décision Experience requise, rien à reporter côté Claude |
| WC-SEC-O1 | Brouillon Assistant en Bundle | W → C | P2 | — | ARBITRÉ ET LIVRÉ PAR CLAUDE (politique `AssistantDraftPolicy`) |
| WC-SEC-O2 | Restauration d'un ancien export après purge sans trace | W → C | P1 | — | DÉCISION PROPRIÉTAIRE |
| WC-TRAINING-C01 | Origine de minuteur inconnue sans retour à la cible | W → C | P2 | — | ADOPTÉ PAR CLAUDE (version Work fait foi) |
| WC-PROGRESS-C01 | IDs source des lignes d'objectif après tri récent → ancien | W → C | P2 | — | ADOPTÉ PAR CLAUDE (reporté dans la branche Claude) |
| WC-PROGRAMS-C01 | Retour contextualisé, démarrage réel, roadmaps hors Main | W → C | P2 | — | ADOPTÉ PAR CLAUDE (version Work fait foi) |
| WC-ASSISTANT-C05 | « Revenir à ma lecture » sans recouvrir la pagination ; mouvement réduit | W → C | P2 | — | ADOPTÉ PAR CLAUDE (version Work fait foi) |
| WC-PEDAGOGY-C01 | Alias partagés (CrossFit…) et `assisted_pullup` hors catalogue | W → C | P2 | — | ARBITRÉ (PEDAGOGY-2027 §5) |
| WC-PEDAGOGY-C02 | Écritures de tempo incompatibles entre lecteurs | W → C | P2 | — | ARBITRÉ (§4) ; lecteurs Claude alignés ; éditeur : CW-PEDAGOGY-002 |
| WC-OUTDOOR-C01 | Modules V2 Outdoor candidats | W → C | P2 | — | ARBITRÉ (OUTDOOR-2027 §3) : `map-v2`, `navigation-v2`, `route-export-v2` candidats ; **`route-safety-v2` raccordé à l'Experience** depuis la recette 0.46 (§7, CW-OUTDOOR-004) |
| WC-OUTDOOR-C02 | Persistance des signalements | W → C | P2 | — | FERMÉ : aucun signalement exposé |
| WC-OUTDOOR-C03 | Cardinalité des alternatives, JSON natif | W → C | P2 | — | ARBITRÉ : 12 alternatives, retrait dit (CW-OUTDOOR-002) ; JSON/imbrication à Work |
| WC-PEDAGOGY-C03 | 71 écarts anatomie ↔ zones de restriction | W → C | P2 | — | REÇU — aucune zone ajoutée par Claude ; examen séparé ouvert |
| WC-G46-TODAY/TRAINING/HEALTH/SYNC/MAP/AI/SEARCH/PED-01 | Recette 0.46 : bas de Today, reprise de séance, brief Santé, historique long, synchronisation, carte, états de l'Assistant, recherche globale, vignettes pédagogiques | W → C | P2 | — | REÇU (`cba8d41`, [relais Work](../GALAXY-0460-CLAUDE-HANDOFF.md)) — arbitrages Experience à prendre au prochain lot Experience ; rien adopté ni fusionné pendant le lot Éditorial |
| WC-G46-TRAINING-01 | Retrouver Today sans terminer la séance ; durée inconnue et noms techniques | W → C | P1 | — | **LIVRÉ PAR CLAUDE** (CW-TRAINING-005) — convergence et Galaxy ouverts |
| WC-G46-SEARCH-01 | « traction » doit retrouver des contenus, pas seulement des destinations | W → C | P2 | — | **LIVRÉ PAR CLAUDE** ([SEARCH-2027](SEARCH-2027.md), CW-SEARCH-001) ; `ObjectSearch` Work (`e52f2f0`) ADAPTÉ : classement et présentation Claude |
| WC-G46-TODAY-01 | Bas de Today plat/vide | W → C | P2 | — | **LIVRÉ PAR CLAUDE** ([TODAY-2027 §1](TODAY-2027.md), CW-TODAY-002) — haut inchangé |
| WC-G46-AI-01 | Fichier installé ≠ inférence opérationnelle ; états et conversation libre | W → C | P1 | — | **LIVRÉ PAR CLAUDE** ([ASSISTANT-2027 §6 bis](ASSISTANT-2027.md), CW-ASSISTANT-007) — preuves runtime à brancher par Work |
| WC-G46-HEALTH-02 | Plusieurs années à différentes résolutions, sans faux zéro | W → C | P1 | — | **CONÇU ET CODÉ PAR CLAUDE** ([HEALTH-2027 §13](HEALTH-2027.md)) — branchement de la synthèse par Work (CW-HEALTH-008) |
| WC-G46-SYNC-01 | Activer, forcer, suspendre, reprendre sans perdre l'historique ; lecture → aperçu → confirmation compréhensibles | W → C | P1 | — | **CONÇU ET CODÉ PAR CLAUDE** ([HEALTH-2027 §14](HEALTH-2027.md), CW-HEALTH-009) — pause / déconnexion / effacement distingués ; aucune confirmation automatique adoptée |
| WC-G46-HEALTH-01 | Brief Santé écrit, daté, ajusté à l'heure ; éventuelle synthèse discrète Today | W → C | P2 | — | **CONÇU ET CODÉ PAR CLAUDE** ([HEALTH-2027 §15](HEALTH-2027.md), CW-HEALTH-009) — accueil Santé seulement ; Today inchangé (ses signaux restent la synthèse discrète) |
| WC-G46-PED-01 | Vignette ≠ fiche ; vraie 3D manipulable à terme | W → C | P2 | — | **VIGNETTES CONÇUES ET CODÉES PAR CLAUDE** ([EXERCISE-VISUALS-2027 §11](EXERCISE-VISUALS-2027.md), CW-PEDAGOGY-003) ; **3D : P0 codé et testé sur JVM, P1/P2 codés en prototype fermé par défaut** (§12.1–12.5, CW-PEDAGOGY-004) — non relu par un professionnel, non validé sur Galaxy |
| WC-G46-MAP-01 | Carte centrale ; présentation de la confiance ; inclinaison/relief ; ni voie auto banalisée ni passage alpin « sentier » | W → C | P1 | — | **CONÇU ET CODÉ PAR CLAUDE** ([OUTDOOR-2027 §7](OUTDOOR-2027.md)) — décisions inclinaison/relief et hiérarchie du risque prises ; intégration par Work (CW-OUTDOOR-004) ; `OsmTopologyEvidence` ADAPTABLE comme source supplémentaire, non branchée |
| WC-SPORT49B-01 | Revue Experience Sport49B / G49 : sélecteur, refus, Assistant, confirmations, escalade ; hypothèses G49 ; ancrage du guide (`SPORT49B-G49-20261017.md:20-26`, `78f02d7e`) | W → C | P2 | — | RÉPONDU : CONVERGENCE-EXPERIENCE-20261018 (CV-SEANCE-3, 4, 7, 11 ; CV-OUTDOOR-5, 6 ; `StableGuideReading2027` adopté) |
| WC-OUTDOOR-REC-01 | Revue de l'enregistrement Outdoor : place des commandes, « suivi », pause, interruption, récapitulatif, horloge / durée (`OUTDOOR-RECORDING-20261018.md`) | W → C | P2 | — | RÉPONDU : CV-OUTDOOR-1, 2, 7, 8 ; CV-JOURNAL-8 |
| WC-OUTDOOR-POSITION-001 | Formulation de la position sur le tracé : position ≠ distance enregistrée ; reste absent ≠ zéro (`OUTDOOR-POSITION-20261017.md`) | W → C | P1 | — | ADOPTÉ PAR CLAUDE (CV-OUTDOOR-4 ; OUTDOOR-2027 §1 et §6 réécrits) |
| WC-OUTDOOR-EXP-01 | Finition « Après la sortie » assemblée, 5 captures synthétiques 360 dp / 200 % (`OUTDOOR-EXPERIENCE-20261018.md`, `f7602b1a`) | W → C | P2 | — | RÉPONDU : conforme à CW-OUTDOOR-005, sauf CV-JOURNAL-1, 2, 5, 8 ; sous-textes conditionnés adoptés |
| WC-HEALTH-BACKFILL-01 | Direction des écrans du rattrapage Santé (`HANDOFF-WORK-RATTRAPAGE-SANTE-20261017.md:46`, `:76`) | W → C | P1 | — | RÉPONDU : CV-SANTE-1 à 11 |
| WC-LCL23-01 | Examen des parcours assemblés L-CL-23 : chargement de l'explorateur, Santé → rattrapage, illustrations, données absentes (`LCL23-ANDROID-20261017.md:17`, `:28-32`) | W → C | P2 | — | RÉPONDU : CV-SANTE-5 ; CV-GUIDES-2 à 4 |
| WC-EXERCISE-C01 | Taille des annotations de l'explorateur en vue entière (`EXPERIENCE-CONVERGENCE-2027-1.md:79`) | W → C | P2 | — | ARBITRÉ PAR CLAUDE (CV-GUIDES-5) — mesure Galaxy dans CW-EXERCISE-002 |
| WC-QUAL-01 | Qualification fonctionnelle indépendante (`58894863`, PR #83) : WF-01 à WF-04, recette sans lexique | W → C | P1 | — | RÉPONDU : CV-TESTS-1 à 7, CV-SEANCE-7 ; F2 rattaché à WC-SEC-O2 (DÉCISION PROPRIÉTAIRE) |

Les validations physiques déjà inscrites par Work (P46-01 à P46-10, SEC-O3 à SEC-O5) restent dans
[KNOWN_ISSUES](../../KNOWN_ISSUES.md) côté Work ; elles ne sont pas dupliquées ici.

## 3. Relais Claude → Work

### CW-GEN-001 — Compiler `:app-ui` au HEAD Claude

- **Date / HEAD** : 2026-10-09 · Claude `de08f3d` · Work `ed3ecde`.
- **Besoin** : compilation Android réelle (BOM 2026.09) des écrans Compose Claude et exécution des
  tests ciblés : `Health2027JourneyTest` (15), `ExerciseExplorer2027Test`, `ProductChartGapsTest`,
  parcours Aujourd'hui, `AssistantLifecyclePlatformTest`, `PrivacySurfaceLifecycleTest`,
  `AssistantContextRestoreTest`.
- **Raison** : Claude vérifie les types contre Compose Multiplatform desktop 1.7.3 et rejoue les
  parcours sur un banc desktop 1.5.12 ; ce n'est pas une compilation Android.
- **Garantie attendue** : liste exacte des écarts de compilation ou d'exécution, sans correction
  silencieuse de l'Experience.
- **Décidé** : les écrans et leurs balises de test. **Libre** : la façon de corriger une API
  Android manquante (Work propose, Claude reprend). **Ne pas figer** : aucun écran ni texte.
- **Utilisation** : Claude corrige à la reprise suivante.

### CW-GEN-002 — Convergence sélective

- **Date / HEAD** : 2026-10-09 · Claude `de08f3d` · Work `ed3ecde`.
- **Besoin** : quand Work le décide, fusion sélective relue de la branche Claude dans Work.
- **État connu** : seul `MainActivity.kt` est modifié des deux côtés depuis la base `5f28f61`
  (hunks Work : imports, `onCreate`, `LiveScreen` ; hunks Claude : `SportApp`, onglet Santé,
  `Today`). Les modules purs Claude n'ont aucune dépendance réseau ni donnée personnelle.
- **Ne pas figer** : l'ancienne UI que l'Experience remplace (Santé, Aujourd'hui, et à venir
  Entraînement) ne doit pas être conservée par défaut à la fusion.

### CW-HEALTH-001 à 006 — Primitives Santé

Détail, raisons et usage prévu : [HEALTH-2027 §10](HEALTH-2027.md). Tous non bloquants : l'écran
fonctionne aujourd'hui avec les lecteurs existants et dit honnêtement ce qu'il ne sait pas.

| ID | Garantie attendue | Décidé côté Claude | Libre pour Work |
| --- | --- | --- | --- |
| CW-HEALTH-001 | totaux par stade + chronologie compressée par nuit, sans lecture détaillée | l'écran lit ≤ 7 nuits détaillées à la fois | format, stockage, calcul à l'import ou à la lecture |
| CW-HEALTH-002 | indicateur « recouvrement possible » par jour, ou total vérifié | l'écran additionne les intervalles reçus et ne prétend pas les avoir dédupliqués | méthode de vérification ; seuils |
| CW-HEALTH-003 | nombre de points exclus par l'utilisateur, par fenêtre | phrase « n mesures exclues par vous » | où le compte est maintenu |
| CW-HEALTH-004 | marqueur « valeur révisée » sur `HealthDashboardValue` | grammaire « révisé » dans l'écran | représentation de la révision |
| CW-HEALTH-005 | candidats d'identité d'épisode non rapprochés | l'écran rapproche à ≥ 50 % de recouvrement et le dit | règle de rapprochement ; Claude s'aligne si `identityCandidates` suffit |
| CW-HEALTH-006 | dernière valeur par série / résumé journalier indexé | l'accueil relit 35 jours à l'ouverture | index, migration, invalidation |

### Arbitrage des primitives Santé livrées par Work (`c504c87`, 2026-10-09)

Lu : contrat `docs/contracts/HEALTH-PLATFORM-FACTS-2027.md` et rapport
`docs/HEALTH-PLATFORM-FACTS-2027.md` (branche Work), diff de `HealthDashboardReading.kt` : la
signature de `readDashboard` est inchangée, les nouveaux champs ont des valeurs par défaut — les
écrans Santé 2027 compilent sans modification. **Intégration de code à la prochaine fusion** : la
fusion de Work dans la branche Claude a été refusée par l'environnement Claude ; aucune adaptation
écrite contre des types absents de la branche.

| ID | Primitive | Arbitrage | Usage Experience prévu |
| --- | --- | --- | --- |
| 001 | `DashboardRead.sleepSummaries`, `HealthSleepSummaries.episode` | **ADOPTÉ** | durées et régularité des nuits sans lecture détaillée ; l'hypnogramme d'une nuit reste lu en détail. La chronologie compressée n'est plus demandée. |
| 002 | `HealthIntervalTotals`, `DashboardRead.quantityDay` (`verifiedTotal`, `complete`, issues) | **ADOPTÉ** | total du jour affiché seulement s'il est vérifié ; sinon « intervalles reçus qui se recouvrent : total non vérifié » + somme reçue dite comme telle ; jour hors fenêtre lue = pas de total. |
| 003 | `HealthExclusionCounts`, `readHealthExclusions` | **ADOPTÉ** | « n mesures exclues par vous » sur la métrique et le jour ; comptage inconnu → aucune phrase (jamais zéro) ; portée en-têtes / mesures fines dite. |
| 004 | `HealthRevisionInfo` | **ADOPTÉ** | « révisé par la source » à l'inspection d'une valeur ; `null` → rien (jamais « non révisé »). |
| 005 | `HealthEpisode.identityReference` (`EventIdentityKind`) | **ADAPTÉ** | l'heuristique Experience « ≥ 50 % de recouvrement » est retirée au profit des statuts du moteur (confirmé, forte concordance, probable non rapproché, ambigu, distinct), dits en langage produit ; une candidate n'est jamais comptée comme fusion. |
| 006 | lecture groupée + index physique de fin d'intervalle | **FERMÉ** | aucun index « latest » nécessaire ; gain automatique à la fusion (P46-08 reste à mesurer sur Galaxy). |

### CW-HEALTH-007 — Validation Android/Galaxy de Santé

Liste complète : [HEALTH-2027 §11](HEALTH-2027.md). FLAG_SECURE sur tous les lieux, TalkBack sur
les graphes, grand texte, mouvement réduit, gestes d'un graphe dans une page qui défile, toucher sur
« Durées »/« Régularité », performances sur SQLCipher avec plusieurs années d'archive.

### CW-TODAY-001, CW-EXERCISE-001/002, CW-EDITORIAL-001 — Mesures et accessibilité

Détail : [INTEGRATION-REPORT-EXPERIENCE-2027 §4](INTEGRATION-REPORT-EXPERIENCE-2027.md) points 3,
4 et 6. Mesures Galaxy (préparation d'image de l'explorateur, `prepareFrame`, chargement éditorial
avec long historique, index de recherche « Mes phrases »), TalkBack physique (explorateur,
frises, légende), batterie typographique de Work rejouée sur `ExerciseExplorer2027.kt`. Aucune
promesse de fluidité n'est faite tant que ces mesures n'existent pas.

### CW-ASSISTANT-001 à 003 — Reprise de l'Assistant

Détail : [ASSISTANT-RESUME-2027 § Suite](ASSISTANT-RESUME-2027.md).
- **001** : joindre `AssistantResume.Plan.contextNoteFr` au contexte du modèle à la reprise.
- **002** : la reprise ON_RESUME à l'intérieur de l'écran garde la fenêtre technique de 6 h ;
  l'aligner sur la règle de journée.
- **003** : mesurer P46-05 (questions ordinaires non ramenées au sport) avec le modèle réel.
- Le point « Revenir à ma lecture » (entrée de défilement dans le fil) **n'est plus demandé à
  Work** : livré par Claude le 2026-10-09 (`ChatThread(returnToReading)`, ASSISTANT-2027 §6).
- **003** porte désormais sur la consigne généraliste ([ASSISTANT-2027 §1](ASSISTANT-2027.md)) :
  questions ordinaires, reprise d'un sujet non sportif, contexte volontaire ; la moitié
  déterministe est prouvée côté Claude, la moitié modèle reste à mesurer.

### CW-ASSISTANT-004 à 006 — Assistant 2027

- **Date / HEAD** : 2026-10-09 · Claude (checkpoint Assistant) · Work `c504c87`.
- **004 (optionnel)** : si la plateforme veut que le brouillon survive à la mort du processus, un
  stockage **chiffré** (jamais le Bundle ni une préférence en clair), effacé selon
  `AssistantDraftPolicy`. Sans lui, la perte du brouillon à la mort du processus est acceptée.
- **005** : compiler `AppModel.kt` (`assistantDraft`, `eraseAssistant`, ticket/verrou d'écriture),
  `AssistantSession.kt` (`commit`, `AssistantReply.discarded`), `AssistantScreen.kt`,
  `AssistantContextPicker.kt`, `SensitiveClipboard.kt` ; rejouer les tests Robolectric Assistant
  (`AssistantLifecyclePlatformTest`, `AssistantThreadPlatformTest`, `AssistantContextV2JourneyTest`,
  `PrivacySurfaceLifecycleTest`, `RecetteGalaxyRegressionTest`, `Run52ProductShellTest`,
  `ColdRepositoryRecoveryTest`, `AssistantSessionTest`) ; ajouter un test « réponse en vol puis
  suppression du fil / de la catégorie / réinitialisation ⇒ aucun tour écrit ». Galaxy : aperçu
  du presse-papiers masqué après « Copier ».
- **006** : sémantique décidée par Claude — « Données santé locales » désactivé ⇒ aucune valeur de
  santé n'atteint le modèle : la préface (`AssistantConversationPrompt.preface` →
  `AthleteContext`, tranches « Récupération disponible » et mesures de santé de « Dernières
  mesures ») et les notes d'un tour excluent alors sommeil, FC au repos, VFC, pas et toute mesure
  importée d'une source Santé. Le test `le profil envoye au modele est lisible` vaut pour l'accès
  activé ; ajouter son pendant désactivé. **Libre pour Work** : où filtrer, comment reconnaître une
  source Santé.
- **Contrat** : [ASSISTANT-2027](ASSISTANT-2027.md).
- **Ne pas figer** : aucun seuil de reprise, aucun texte, aucune politique de rétention.

### CW-TRAINING-002 — Fusion du runtime de séance dans la branche Claude

- **Date / HEAD** : 2026-10-09 · Claude `de08f3d` · Work `ed3ecde`.
- **Besoin** : les écrans Entraînement 2027 doivent être écrits contre `Session.timing`,
  `SessionTime`, `SessionCommand` et `ActiveSessionRuntime`. La branche Claude s'arrête à la base
  `5f28f61` ; la fusion à l'essai de `ed3ecde` n'a pas été possible dans l'environnement Claude.
- **Garantie attendue** : à la convergence, les écrans Claude utilisent le runtime Work tel quel ;
  d'ici là, le moteur Experience lit la séance par une interface (`TrainingClock`) que le runtime
  alimentera sans changement d'écran.
- **Ne pas figer** : le raccord `LiveScreen` de Work dans `MainActivity` est un exercice de la
  capacité, pas l'écran final.

### CW-TRAINING-002 — précisions (écrans livrés le 2026-10-09)

Point d'entrée unique : `Training2027Host.send` (`app-ui/…/Training2027Host.kt`). À la convergence :
`ActiveSessionRuntime.command(runtime.action(s, kind, result, target), owner)` à la place de
`vm.action` ; `TimerReader` = `SessionTime.remaining(t, clock.now()).millis` (`null` = origine
inconnue, l'écran l'affiche) ; bilan `DurationView.Measured(SessionTime.reading(s, …).exactMillis)`,
`Unknown` si l'horloge est incertaine ; restrictions = `SessionActionSafety`. Aucun écran à changer.
Contrat : [TRAINING-2027 §7](TRAINING-2027.md).

### CW-TRAINING-003 — Politique de signaux de séance

- **Livré** : `experience-2027/…/training/TrainingCues.kt` (2026-10-09).
- **Besoin** : l'adaptateur
  Android consomme `SessionCue` selon cette politique (quel `ActionKind` vibre, sonne, s'annonce ;
  respect du réglage haptique, du mouvement réduit et de TalkBack ; aucun rejeu après reprise).
- **Décidé par Work et adopté** : signal volatil, `claim` unique, aucune file rejouée.
- **Décidé par Claude** : le contenu de la politique. **Libre pour Work** : l'API Android
  (vibrator, audio focus, canal de notification).

### CW-TRAINING-004 — Validation de la séance vivante

- **Date / HEAD** : 2026-10-09 · Claude (checkpoint Entraînement) · Work `ed3ecde`.
- **Besoin** : compiler `:app-ui` avec `Training2027.kt`, `TrainingPages2027.kt`,
  `Training2027Host.kt` et les points d'entrée de `SportApp` ; exécuter `Training2027JourneyTest`
  (6) sous Robolectric, et les tests de présentation de Work réécrits pour le nouvel écran
  (liste exacte : [TRAINING-2027 §7](TRAINING-2027.md)), qui n'ont pas pu être exécutés hors Robolectric. Galaxy : portée du pouce, TalkBack (réglages − / +, anneau, rail),
  vibrations, rotation pendant le réglage d'une série, police 200 %, thème sombre.
- **Ne pas figer** : textes, mise en page, ordre des outils.

### CW-TRAINING-005 — Séance réductible (réponse à WC-G46-TRAINING-01)

- **Date / HEAD** : 2026-10-10 · Claude (lot Experience « reprise ») · Work `9372081`.
- **Livré par Claude** : la séance n'est plus rendue dans l'onglet Aujourd'hui ; surface ouverte
  par `liveOpen` (démarrage, barre de reprise, accueil Entraînement), réduite par le chevron, le
  retour système ou tout changement d'onglet ; `LiveSessionBar` au-dessus de la navigation ;
  `LivePresence.openOnLaunch` (séance utilisée dans l'heure et demie) ; noms humains et
  `SessionClockWording` (aucun code d'anomalie à l'écran) ; outils secondaires groupés.
- **Besoin Work** : convergence de `MainActivity` (hunks Claude : état `liveOpen`, surface avant
  `coachOpen`, branche `state.live` retirée de l'onglet 0, barre dans `bottomBar`, `resumeLive`,
  démarrage) avec les hunks Work (permission de notification, `routeOutingVisible`) ; la
  notification de séance doit ouvrir la surface ; lecture du repos par le runtime ; libellé de
  durée inconnue (`SessionClockWording.liveFr`). Exécuter les tests listés en
  [TRAINING-2027 §7](TRAINING-2027.md).
- **Ne pas figer** : textes, forme de la barre, seuils (20 min, 3 h, 1 h 30).

### CW-TRAINING-006 — Partition de la séance et durée unique (TRAINING-2027 §9)

- **Livré par Claude** : `SessionScore.kt` (experience-2027, moteur pur, `SessionScoreTest`) ;
  `StepRhythm` et `PlanDurations` dans `TrainingPrescription.kt` (même formule qu'avant pour l'aperçu) ;
  `TrainingHome.meta` et `TodayComposer` (durée du haut d'Aujourd'hui) lisent `PlanDurations` ;
  `SessionScore2027.kt` (app-ui) ; `TrainingHome2027` (partition compacte, repli sur la frise) ;
  `TrainingPages2027` (partition et légende des blocs en tête de l'aperçu).
- **Besoin Work** : reporter et compiler ; Robolectric (`SessionScore2027JourneyTest`, parcours
  Entraînement et Aujourd'hui : la durée affichée peut changer de quelques minutes, c'est voulu) ;
  Galaxy : glisser la partition sans voler le défilement, lisibilité des séries courtes à 360 dp, police
  200 %, TalkBack ; **moteur** : `Coach.estimateMinutes` (texte de l'Assistant, « environ N min ») diffère
  de `PlanDurations` (tempo ou 3,5 s par répétition + installation) — l'aligner, ou faire lire à
  l'Assistant la même durée ; Claude ne modifie pas `engine-core`.
- **Ne pas figer** : hauteur, couleurs, libellés des boutons.

### CW-SEARCH-001 — Recherche globale d'objets

- **Date / HEAD** : 2026-10-10 · Claude (lot Experience « reprise ») · Work `e52f2f0`.
- **Livré par Claude** : [SEARCH-2027](SEARCH-2027.md) — moteur `GlobalSearch`, écran
  `GlobalSearch2027`, hôte `GlobalSearchHost` (objets du `Snapshot`), routage de la branche
  `"navigate"` de `SportApp` vers l'objet canonique ; `RoutePlannerScreen(openSavedRouteId)` ouvre un
  parcours enregistré par la même recette que « Mes parcours prévus » (fonction `showSavedRoute`).
  `FeatureFinder` est remplacé (le champ garde le libellé « Que cherchez-vous ? » et les titres des
  fonctions : `ProductNavigation.openProductDestination` et `FeatureDiscoveryJourneyTest` inchangés).
- **Besoin Work** : convergence (`MainActivity`, `RoutePlanner` : même bloc de parcours enregistrés
  des deux côtés) ; exécuter `GlobalSearch2027JourneyTest`, `FeatureDiscoveryJourneyTest`,
  `NavigationRoutesTest` et les parcours qui passent par `find-feature` sous Robolectric ; Galaxy :
  clavier ouvert, TalkBack (résumé annoncé), police 200 %, temps de réponse sur le journal réel.
- **Libre pour Work** : brancher `AppObjectSearch` comme fournisseur d'objets (mêmes exclusions).
- **Ne pas figer** : poids du classement, suggestions, textes.

### CW-TODAY-002 — Bas d'Aujourd'hui refondu

- **Date / HEAD** : 2026-10-10 · Claude (lot Experience « reprise ») · Work `e52f2f0`.
- **Livré par Claude** : [TODAY-2027 §1](TODAY-2027.md) — modules Ma semaine, Geste du jour, Cap
  (`TodayModules2027.kt`, vérifié sur le banc) ; hôte `Today2027.kt` : `todayGestureFacts` lu hors
  du fil principal (`Guides` / `EssentialGuides`), objectifs actifs datés, note de séance ouverte
  (`LivePresence`), nouveaux rappels `openExercise`, `openGoal`, `resumeLive` (paramètres par
  défaut ; `SportApp` les fournit). `RhythmBand` reste un alias pour les sondes Work.
- **Besoin Work** : compiler `Today2027.kt` (non compilable sur le banc Claude : dépend d'`AppModel`)
  et ses hunks `MainActivity` ; exécuter les parcours Aujourd'hui (`Run52ProductShellTest`,
  `ClaudeTodayRelayTest`, `TodayInteraction*`) ; Galaxy : lecture du graphique empilé et de sa
  légende (daltonisme, grand texte), coût du geste du jour au premier affichage, TalkBack.
- **Ne pas figer** : couleurs de familles, nombre d'objectifs montrés, seuil « bientôt » (14 jours).

### CW-ASSISTANT-007 — Disponibilité du modèle

- **Date / HEAD** : 2026-10-11 · Claude (lot Experience « reprise ») · Work `e52f2f0`.
- **Livré par Claude** : `AssistantReadiness` (phases, échelle de preuves, origine des réponses,
  testé), `ReadinessBanner` / `ReadinessSheet` / `TurnOrigin` (vérifiés sur le banc), raccord dans
  `AssistantScreen` (`assistantReadiness`, ligne d'état touchable ; `LocalModelBanner` et
  `assistantStatus` remplacés ; balises `assistant-model-banner`, `assistant-configure`,
  `assistant-status` conservées ; `RecetteGalaxyRegressionTest` adapté au libellé de phase).
- **Besoin Work** : à la convergence, remplir `ReadinessFacts.installationVerified`,
  `engineAvailable`, `modelLoaded`, `inferenceOperational` et `failure` depuis
  `AssistantRuntimeEvidence` (aujourd'hui « ? » sur la branche Claude, faute de cette source) ;
  garder la règle « preuve du processus courant seulement » ; compiler `AssistantScreen.kt` ; exécuter
  les parcours Assistant (Robolectric) ; Galaxy : conversation généraliste réelle avec Gemma (film,
  voyage, histoire), passage préparation → opérationnel, échec thermique ou mémoire visible.
- **Ne pas figer** : libellés, ordre des étapes.

### CW-HEALTH-009 — Synchronisation lisible et brief (réponse à WC-G46-SYNC-01 et WC-G46-HEALTH-01)

- **Livré par Claude** : moteurs `HealthSync` et `HealthBrief` (experience-2027, nouveaux fichiers : rien
  de modifié dans `HealthHome` ni les moteurs que Work a fait évoluer) ; écrans `HealthSync2027.kt`,
  `HealthBrief2027.kt` ; raccords : `SyncHubScreen` (faits depuis `vm.health.state`,
  `vm.healthAuto.preferences.state`, `access`, `error` ; actions : lire maintenant, reprendre,
  `disable()`, `disable()` + `health.disconnect()`, sinon l'écran Health Connect), `Health2027(…,
  training, openMobility)` et son appel dans `MainActivity` (trois dernières séances guidées terminées ;
  séance type `mobility`).
- **Besoin Work** : `SyncHubScreen` et `HealthConnectScreen` sont identiques sur les deux branches (report
  direct) ; `Health2027.kt` et `MainActivity.kt` ont divergé : reporter les deux paramètres et le bloc du
  brief sous le titre de l'accueil. Vérifier sous Robolectric que `readNow()` hors visibilité ne laisse
  pas un bouton sans effet (sinon griser l'action ou appeler `onVisible`), que la déconnexion depuis le
  centre efface bien l'aperçu comme depuis Health Connect, et exécuter `HealthSync2027JourneyTest`.
  Galaxy : lecture de la frise et du sélecteur d'arrêt en police 200 %, TalkBack.
- **Ne pas figer** : libellés, seuils d'heure du brief (4 h, 12 h, 18 h), fenêtre de 36 h des séances.

### CW-HEALTH-008 — Historique long (réponse à WC-G46-HEALTH-02)

- **Date / HEAD** : 2026-10-11 · Claude (lot Experience « reprise ») · Work `103205b`.
- **Livré par Claude** : moteur `HealthHistory` (échelles, colonnes, vides, sources, couverture,
  résumé, fil d'Ariane), écran `HealthHistory2027`, entrées dans `Health2027`
  (`openHistory: ((SeriesKey) -> Unit)?`, bouton de la page d'une mesure et état « trop dense »).
- **Besoin Work** (la synthèse n'existe que sur la branche Work) : un hôte qui tient
  `Crumb` courant, source et focus, et alimente `HistoryInputs.read` :
  `readHealthSummary(data, range, zone, resolution, progress = { scanned -> Reading(scanned) })` →
  `Ready(buckets.map { HistoryBucket(SeriesKey(it.series…), sourceFr, it.from, it.through, it.count,
  it.sum, it.minimum.value, it.maximum.value, it.latest.value, it.latest.at) })` ; `limited` →
  `Refused` ; lecture annulée à chaque changement de période ou d'échelle ; un jour ouvert →
  `HealthNav.Place.Metric(key, DAY, through = jour)`. Pour les quantités par intervalle, fournir
  **par case** la somme des totaux journaliers vérifiés (`HealthIntervalTotals`) et le nombre de
  jours couverts (`verifiedTotal`, `verifiedDays`) ; à défaut, l'écran dit « total non vérifié ».
  Exécuter `HealthHistory2027JourneyTest` sous Robolectric ; Galaxy : 5 ans de FC et de pas réels,
  temps de lecture par échelle, pincer/double toucher, TalkBack.
- **Ne pas figer** : seuils d'échelle (62 jours, 36 mois, 120 colonnes), textes.

### CW-TRAINING-008, CW-PLANNING-003, CW-OUTDOOR-010, CW-PROGRAMS-003, CW-ENGINES-003 — L-CL-29 (2026-10-19)

Destinataire : Codex (#112, HEAD vérifiés `3ce4791d`, puis `6a7994da` et `da826ee6`). Contrat :
[L-CL-29-RECEPTION](L-CL-29-RECEPTION.md). Demandes de capacité ou de réception, aucune décision Experience déléguée :
- **CW-TRAINING-008** : le parcours unique est déjà reçu par Codex (`SessionSwitchHost.kt`, `6309bdf7`) ; l'ancien correctif
  `session-switch-reception-3ce4791d.patch` est retiré. Reste à appliquer
  `docs/convergence/l-cl-29/session-switch-host-findings-6a7994da.patch` (trois constats ciblés, contrat §1), vérifié
  par `git apply --check` sur `6a7994da` et `da826ee6`.
- **CW-PLANNING-003** : `refusals`, `placedForGoalId` et l'ordre `examinedGoalIds` de #127 vers `PlanningInput2027`,
  champ à champ ; recevoir `PlanningRefusals.kt` et `PlanningGoals.kt` (absents de `da826ee6`).
- **CW-OUTDOOR-010** : recevoir `OutdoorRecording.kt` (L-CL-26) et passer `notice` depuis `OutdoorRecordingRuntime.notice`
  (#126).
- **CW-PROGRAMS-003** : **résolu** — Programmes utilise `Battery2027` et `BatteriesSection2027` (contrat §4).
- **CW-ENGINES-003** (moteur, non Experience) : `BUDGET_TOO_SHORT` en mobilité annonce une durée qui reste refusée
  (`firstFeasibleBudget` ≠ contrôle). L'écran ne boucle plus (garde `withoutRepeatedDuration`), mais l'annonce reste fausse.

Statut : **ouvert** (sauf CW-PROGRAMS-003, résolu).

### CW-PROGRAMS-001 — Programmes 2027

- **Besoin** : compiler `Programs2027.kt`, `Programs2027Host.kt` et le point d'entrée de `SportApp` ;
  exécuter `RecetteGalaxyRegressionTest` (assertion réécrite) et `AssistantSavedObjectsJourneyTest`
  (balise `program-<id>` conservée). Mesurer sur Galaxy le calcul des analyses et feuilles de route
  à l'ouverture (fait hors fil principal, une fois par changement du journal).
- **Erreur corrigée** : en `7c7a11f`, l'appel `ProgramsHost(…, createGoal = …) { entry -> … }` de
  `MainActivity` ne compilait pas (lambda final attribué à `createGoal`). Corrigé en plaçant
  `navigate` en dernier ; le banc vérifie désormais les points d'appel des hôtes recopiés de
  `MainActivity`/`ExerciseProgressScreen` (`hoststubs/CallSites.kt`). Toujours à confirmer par la
  compilation Android : `BenchmarkHub(request, consumed)` et la surcharge `ExerciseGoalForm(old, seed, …)`,
  hors banc.
- **Contrat** : [PROGRAMS-2027](PROGRAMS-2027.md).

### CW-PROGRESS-001 — Progrès 2027

- **Date / HEAD** : 2026-10-09 · Claude (checkpoint Progrès) · Work `c504c87`.
- **Besoin** : compiler `Progress2027.kt`, `Progress2027Host` (dans `Programs2027Host.kt`) et la
  branche « summary » d'`ExerciseProgressScreen.kt` (`ProgressRhythm`) ; exécuter sous Robolectric
  `Progress2027JourneyTest` (5, déjà verts sur le banc desktop) et les tests de Work réécrits ou
  dépendants : `EnduranceReviewV2JourneyTest` (réécrit sur `Progress2027Host`), puis tous ceux qui
  touchent l'accueil Progrès par ses balises conservées (`endurance-progress`, `exercise-progress`,
  `capacities-progress`, `quality-progress`, `progress-history`, `progress-consistency`,
  `progress-volume-review`, `progress-latest-activity-time`). Mesurer sur Galaxy l'ouverture de
  Progrès avec un long journal (accueil et détails calculés hors fil principal).
- **Contrôle d'intégrité mis à jour, pas désactivé** : `tools/check_samsung_recipe_apk.py` exige
  désormais `Progress2027Kt` à la place de `ProgressHomeScreenKt` (fichier supprimé, remplacé).
- **Supprimés** : `ProgressHomeScreen.kt`, `ProgramsHubScreen.kt`, `TrainingHomeScreen` (dans
  `ProductHomeScreens.kt`). `docs/PLATFORM-2027-SCROLL-AUDIT.md` (Work) nomme encore
  `ProgressHomeScreen` : la ligne Progrès vise désormais `Progress2027`/`ProgressDetail2027`
  (glisser horizontal sur le graphe-instrument, défilement vertical par `Page`).
- **Contrat** : [PROGRESS-2027](PROGRESS-2027.md).

### CW-PROGRESS-002 — Régularité dessinée (PROGRESS-2027 §7)

- **Date / HEAD** : 2026-10-11 · Claude (lot Experience « univers ») · Work `103205b`.
- **Livré par Claude** : `ProgressRhythm.kt` (experience-2027, moteur pur, `ProgressRhythmTest`) ;
  `ProgressHomeScene.rhythm` (champ optionnel, `null` sans activité réalisée) rempli par
  `ProgressUniverse.home` ; `ProgressRhythm2027.kt` (app-ui) placé sous les faits de `Progress2027`.
  Aucune donnée nouvelle : la grille lit les mêmes activités que les faits de la période.
- **Besoin Work** : reporter et compiler ; Robolectric : `ProgressRhythm2027JourneyTest` (2) et
  `Progress2027JourneyTest` (le parcours « graphe-instrument » ouvre la ligne Course par son action
  `OnClick` à cause d'un survol synthétique propre au banc desktop — vérifier qu'il passe aussi avec
  le toucher sous Robolectric et le dire) ; balises conservées de l'accueil inchangées. Galaxy :
  période « 1 an » (53 colonnes, cases d'environ 5 dp à 360 dp — dire si le toucher d'une case reste
  praticable ; les boutons « Jour actif précédent/Suivant » restent la voie sûre), police 200 %,
  TalkBack (état lu, actions personnalisées), coût de calcul avec un long journal (le calcul suit
  `ProgressUniverse.home`, déjà hors fil principal).
- **Ne pas figer** : taille des cases, couleurs des natures, libellés des boutons.

### CW-ENGINES-001 — Ce que l'Experience attend des moteurs SPORT et GEO

- **Date / HEAD** : 2026-10-11 · Claude · Work `9ae6565`.
- **Livré par Claude** : [ENGINES-FOR-EXPERIENCE-2027](ENGINES-FOR-EXPERIENCE-2027.md) ; `experience-2027/…/engines/`
  `SportDecisions.kt` (contrat candidat), `DecisionExplainer` (français de l'Experience), `LegacyDecisions`
  (adaptateur depuis `Plan`/`PrescriptionAdjustment`) ; trois fixtures synthétiques ; `DecisionExplainerTest` (3).
- **Pour la coordination** : transmettre §2 au moteur SPORT (Mistral) et §3 au moteur GEO (Grok Bot) ; ce sont des
  besoins d'exposition, pas des choix d'algorithme ; les moteurs restent libres de leurs règles.
- **Pour Work, plus tard** : si un moteur adopte le contrat, décider où vivent les types partagés (domain-model ?)
  sans changer leur sens ; brancher l'adaptateur dans `AppModel` (décision calculée hors fil principal, empreinte des
  entrées) ; aucune donnée Santé hors périmètre consenti. Rien n'est demandé tant qu'aucun moteur ne l'expose.
- **Ne pas figer** : les phrases (l'Experience les réécrit), l'ordre d'affichage.
- **Complément (même jour, aligné sur la sortie réelle)** : lu le contrat d'intégration de Mistral (lab
  `programme-sport-lab`, `docs/evidence/mistral-sport/CONTRATS-INTEGRATION-WORK.md`) et le code du moteur présent sur
  la branche Claude (`Coach`, `CoachRecovery`, `RunningPrograms`). Ajoutés : `SportTrajectory.kt` (priorité de
  programmation ≠ effort, stabilité du créneau ≠ réservation, séance de repères, objectifs servis et phase, objectifs
  **en attente** avec blocages typés, reprises), `TrajectoryExplainer` et l'adaptateur `CoachDecisions` (chaînes connues
  → causes ; autres chaînes gardées comme **les mots du moteur**) ; `TrajectoryExplainerTest` (3) sur la sortie réelle
  de `Coach.build` et `RunningPrograms.build` (données synthétiques). Demandes au moteur SPORT (§2.5) : énumérations
  pour effort, stabilité, étape de reprise, blocages et signalements ; nombre d'expositions nécessaires ; même
  typologie pour Hyrox et préhension. Lus aussi, sans intégration : multisport Mistral (`fee05ba`, §2.7) et lieux /
  hors ligne Grok (`ae7c2c3`, §3.3) — besoins d'exposition notés. **Work : toujours rien à faire maintenant.**
- **Lu chez Work (J `4868afe`, `WORK-TRANSFER-PROPOSAL-20261011`)** : le candidat `SportDecisions` de Mistral
  (lab `76ff971`) compile mais reproduit 23 violations au banc Work (empreinte, dates et latéralité des références,
  protection décrite sans mécanisme appliqué, phase répétée, stagnation) ; types encore incompatibles avec ce
  contrat (identité de Step, nombres de charge/RIR, confiance, retour et déclencheurs typés). Répartition proposée :
  Mistral pour les faits, Claude pour la présentation, Work pour l'adaptateur une fois les faits complets. Côté
  Claude, cohérent : `LegacyDecisions` ne décrit que l'ajustement réellement appliqué (`kind`), une preuve sans date
  reste sans date (jamais 0), et l'aperçu ne date une référence de reprise que par son activité d'ancrage (celle dont
  la dose devient la référence), sinon « la dernière référence ».

### CW-A11Y-001 — Grand texte et petit écran

- **Date / HEAD** : 2026-10-11 · Claude · Work `9ae6565`.
- **Constat (banc de bureau, pas Galaxy)** : à 360 dp et police 200 %, étiquettes réduites à une colonne de lettres,
  titres coupés au milieu d'un mot, seconde action d'une paire effondrée, séance en cours sans place pour la série.
- **Livré par Claude** : `app-ui/…/LargeText2027.kt` (`largeText()`, `LabelAndTrailing`, `ActionPair`, `FitText`) ;
  `SectionHeader` et `Page` les utilisent ; séance (`Training2027` : en-tête et rail dans le défilement au-delà de
  130 %, rail élargi, actions sur plusieurs lignes), `LiveSessionBar2027`, `Movement3D2027`, `ProgressRhythm2027`,
  `Progress2027` (axes mesurés), `Health2027`/`HealthBrief2027`/`HealthHistory2027`, `OutdoorRoute2027`/
  `OutdoorReadings2027`, `TrainingPages2027`/`TrainingHome2027`, `TodayModules2027` (le haut d'Aujourd'hui n'est pas
  touché), `AssistantReadiness2027` (bannière et étapes), `GlobalSearch2027` (titre, compte), `HealthSync2027` (faits),
  `HealthHistory2027` (périodes, axe du temps dessiné sans chevauchement). Règles : [VISUAL-DIRECTION-2027](../VISUAL-DIRECTION-2027.md#grand-texte-et-petit-écran-banc-360-dp-police-200-).
- **Pour Work** : compiler avec le reste du lot de frontière ; vérifier sur Galaxy à la police et à la taille
  d'affichage maximales, portrait et paysage ; TalkBack (ordre de lecture identique empilé ou côte à côte). Une
  `SubcomposeLayout` (`BoxWithConstraints`, listes paresseuses) ne doit pas être placée dans `LabelAndTrailing`
  (mesures intrinsèques).
- **Ne pas figer** : le seuil de 130 %, les parts de largeur ; ils se règlent sur ce que montrera le Galaxy.
- **Lu chez Work** (`658f284`) : raccord sélectif M `d87c11b` des sources Claude jusqu'à `a6a2326` ; compilation
  Android stricte et 33 cas Robolectric verts (run 38166999008, rapports seulement, ni ART ni Galaxy). Reçu Work,
  non rejoué par Claude.
- **Complément (à reporter)** — après `a6a2326`, constat du banc à 200 % : la dernière valeur d'un graphe Santé
  touchait la date posée dessous ; l'hypnogramme recouvrait ses phases de leur nom ; la régularité coupait ses
  heures ; le mouvement d'une métrique (avant → après) serrait son libellé. `HealthCharts2027.kt` : marges haute
  et basse mesurées sur les étiquettes (`chartPx(style, measurer)`, le graphe grandit de `extra`, nul à 100 %),
  dates qui se chevaucheraient omises (`drawXLabel`), couloirs et marge de l'hypnogramme mesurés, marge et hauteur
  de la régularité mesurées ; `Health2027.kt` (`SanteMove`) ; `OutdoorRoute2027.kt` (pied du profil mesuré,
  altitudes gardées dans le graphe, montées « +161 m » insécables). À 100 %, seuls les rendus de la régularité changent
  (marge haute de 8 dp). **Robolectric** : les parcours Santé existants ; **Galaxy** : police maximale sur Cardio,
  Sommeil et une nuit.

### CW-STATES-001 — États d'attente partagés

- **Date / HEAD** : 2026-10-11 · Claude · Work `e680d0c`.
- **Constat** : chaque univers attendait à sa manière (cercle muet au centre de l'explorateur et de la bibliothèque,
  barre seule ailleurs) ; un calcul de Programmes ou de Progrès qui échouait affichait une phrase invitant à
  « revenir dans cette vue », sans moyen de relancer.
- **Livré par Claude** : `States2027.kt` ; `Programs2027Host.kt` (une clé `attempt` relance le calcul, aucune autre
  donnée touchée), `Health2027.kt` (`SanteLoading` y passe, sans annonce à chaque pas d'avancement),
  `ExerciseExplorer2027.kt` (place de la figure réservée), `EditorialLibrary2027.kt`. Règle :
  [VISUAL-DIRECTION-2027](../VISUAL-DIRECTION-2027.md#états-dattente-une-grammaire-pour-tous-les-univers).
- **Passages** : `depthTransition` (même définition pour Santé et Progrès) ; Progrès passe de l'accueil au détail par
  la profondeur et l'accueil retrouve sa position de défilement au retour (`rememberSaveableStateHolder`, comme Santé).
- **Pour Work** : compiler (l'explorateur et la bibliothèque ne compilent pas au banc de bureau) ; Robolectric des
  parcours Programmes, Progrès, Santé, explorateur ; TalkBack : la phrase d'attente est lue une fois ;
  Progrès : ouvrir un détail depuis le bas de l'accueil puis revenir garde la position (contre-épreuve Robolectric).

## 4. Arbitrages des préparations Work

### CW-TRAINING-001 — Runtime de séance active (`ed3ecde`)

Lu : contrat `docs/contracts/ACTIVE-SESSION-RUNTIME-2027.md` et rapport `docs/ACTIVE-SESSION-RUNTIME-2027.md` (branche Work), code
`ActiveSessionRuntime.kt`, `SessionCommands.kt`, `SessionTime.kt`, `SessionTiming.kt`,
`SessionActionSafety.kt`, diff de `SessionReducer.kt`/`Model.kt`, notification de
`AndroidSessionRuntime.kt`.

| Élément | Arbitrage | Raison |
| --- | --- | --- |
| `Session.timing`, `SessionTime`, durées en ms, `SessionClockIssue` | **ADOPTÉ** | garantie de données : durée mesurée sur horloge monotone, incertitude explicite, aucune heure civile substituée. L'Experience affiche « durée inconnue » au lieu d'une estimation. |
| `ActiveSessionRuntime` (état, owners, `command`, révision, statuts `STALE`/`REPLAY`/`CLOSED`) | **ADOPTÉ** | un seul writer (`Repository.act` → `SessionReducer`) ; l'écran envoie des `SessionCommand` et traduit chaque statut en langage produit. |
| `SessionActionSafety` | **ADOPTÉ** | les restrictions de douleur sont des garanties ; l'écran affiche le refus tel quel et propose « passer l'étape » ou « terminer ». |
| `SessionCue` + `claim` | **ADAPTÉ** | primitive gardée ; la politique (quoi vibre, sonne ou s'annonce) est définie par l'Experience (CW-TRAINING-003). |
| Service `specialUse`, notification privée Ouvrir/Pause/Reprendre | **ADOPTÉ comme plateforme** | confidentialité (version publique générique, aucun nom d'exercice) et cycle de vie sont des garanties Work. Les libellés restent révisables par Claude dans ces limites. |
| Raccord `LiveScreen` dans `MainActivity` | **NON RETENU comme écran** | l'écran de séance est reconstruit par l'Experience ; le raccord au runtime est conservé. |

### Convergence Work n°2 (`3da0a37`) et kits `f5895b8` (Pédagogie) / `0292901` (Outdoor)

Lus : rapport `docs/EXPERIENCE-CONVERGENCE-2027-2.md`, `docs/PEDAGOGY-2027-WORK-PREPARATION.md`, résumé et
matrice générés, diffs des fichiers Experience. Work a intégré la branche Claude jusqu'à `15d9cd4`.

| Élément | Arbitrage | Raison |
| --- | --- | --- |
| Raccords Entraînement / Programmes / Progrès / Assistant sur le runtime réel | **ADOPTÉ** | aucune politique Experience modifiée ; la version Work fait foi pour les hôtes. |
| `AssistantCommitGate` déplacé dans domain-model, porté par `AssistantCommitBoundary` sous transaction | **ADOPTÉ** | même règle, frontière plus sûre (verrou commun avec les transactions) ; la copie Experience est remplacée à la prochaine convergence. |
| Frontière de consentement Santé (préface, rejeu, bibliothèque, notes), provenance `healthContextUsed` | **ADOPTÉ** | met en œuvre la sémantique décidée (ASSISTANT-2027 §2) sans heuristique de fournisseur. |
| WC-TRAINING-C01, WC-PROGRAMS-C01, WC-ASSISTANT-C05 | **ADOPTÉ** | corrections justes, dans des hôtes déjà raccordés côté Work ; aucun report utile dans la branche Claude. |
| WC-PROGRESS-C01 | **ADOPTÉ et reporté** | correction de la scène pure (`ProgressUniverse.goalDetail`) et son test, appliqués ici. |
| Kit Pédagogie (graphe d'usages, identités, matériel, outils) | **ADOPTÉ comme données d'entrée** | ordre du lot 2 = sorties réelles du moteur (P2) ; les catégories P1–P4 restent des faits, la méthode de priorité reste celle de PEDAGOGY-2027. |
| WC-PEDAGOGY-C01/C02/C03 | **ARBITRÉS** | voir PEDAGOGY-2027 §4, §5 et §3. |
| Kit Outdoor | **ARBITRÉ** | voir OUTDOOR-2027 §3 (C01 candidats non raccordés, C02 fermé, C03 décidé). |

### CW-OUTDOOR-001 et 002

- **001** : compiler `OutdoorRoute2027.kt` et le raccord de `RoutePlannerScreen` (scène via
  `computed` + `remember`, curseur = `inspectedRoutePoint`, couverture hors ligne déduite
  d'`OfflineRouteState`) ; rejouer `OutdoorRoute2027JourneyTest`, `SecurityAudit027IntegrationTest`
  (libellé « Exporter le tracé GPX » conservé), parcours Outdoor existants. `ElevationChart` n'est plus
  utilisé par le planificateur (remplacé par `RouteProfile2027`) : retirer avec `RouteProfileInspectionTest`
  à la convergence, ou le garder s'il sert ailleurs. Galaxy : P46-01/02/03 inchangés.
- **002** : `RouteController` garde au plus 12 alternatives par jeu de paramètres ; au-delà, retire les
  plus anciennes et l'écran le dit.
- **003** : quand `trackingRoute` est vrai dans `RoutePlannerScreen`, afficher `OutdoorOuting2027` en
  plein écran : scène `OutdoorOuting.scene(inputs, profile)` (mêmes entrées que la scène du parcours ;
  profil déjà calculé hors du fil principal) ; `map` = la carte native existante **sans recréer sa vue**
  (même instance, caméra et gestes conservés) ; `onStop` arrête le suivi ; `onShowRoute` revient au
  planificateur sans arrêter le suivi. Retour système = « Voir le parcours ». Galaxy : lisibilité en
  plein soleil, pouce, rotation, police 200 %.
- **Contrat** : [OUTDOOR-2027](OUTDOOR-2027.md) §6.

### CW-OUTDOOR-004 — Outdoor 0.46 : carte au centre, relief, praticabilité, préparation (réponse à WC-G46-MAP-01)

- **Date / HEAD** : 2026-10-11 · Claude (lot Experience « reprise ») · Work `103205b`.
- **Livré par Claude** : moteurs `OutdoorRelief`, `OutdoorConfidence` (sur `route-safety-v2`),
  `OutdoorPreparation` + `SolarDay` (experience-2027, qui dépend désormais de `route-safety-v2` en
  `api` et de `map-v2` en `implementation`) ; `route-safety-v2` : pente située
  (`steepIntervals`, `SegmentRules.hardGradePct`) ; écrans `RouteProfile2027` (ruban, montées,
  portion agrandie, pincer), `OutdoorReadings2027.kt` (`RouteConfidence2027`, `RoutePreparation2027`,
  `ToneLegend`) ; `OutdoorRoute2027(…, confidence, relief, preparation, onPrepare, onShowAt)` et
  `OutdoorOuting2027(…, confidence, map)` (paramètre inséré **avant** `map` : le lambda final reste la
  carte).
- **Besoin Work** : `RoutePlanner.kt` a divergé sur la branche Work (`retainedMap`, sortie montée,
  `coverage2027`) : **reporter, ne pas fusionner** le diff Claude — (1) ordre de la page : en-tête →
  `Panel("Carte")` (avec `retainedMap`) → parcours proposés → bloc du parcours choisi → ancre « Préparer
  un parcours » → étapes, départ, quelle sortie, terrain, statut, calcul → mes parcours → note GPX,
  capacités sans réseau, ancre + `OfflineMapPanel` ; (2) ancres `planY`/`offlineY`
  (`onGloballyPositioned` + `positionInParent`) et défilements : recherche d'étape/départ → `planY`,
  pose sur la carte → 0, nouveau parcours choisi → 0 ; (3) `computed(selected, profil)` pour
  `OutdoorRelief.scene` et `OutdoorConfidence.scene(route, profil.totalM)` ; `OutdoorPreparation.scene`
  sur les entrées Outdoor déjà calculées (couverture hors ligne Work) ; `onPrepare` : carte hors ligne →
  `offlineY`, recalculer/allure → `planY`, GPX → export protégé existant ; `onShowAt` →
  `OutdoorConfidence.pointAt` → `inspectedRoutePoint` ; (4) sortie : passer la même `confidence` à
  `OutdoorOuting2027`. Si `OsmTopologyEvidence` est adoptée : la convertir en
  `EvidenceSources.Placed(source = OSM, positional = vrai seulement si chaque intervalle est situé par
  référence explicite)` et la passer en `extra` — jamais une proximité hors ligne présentée comme
  identité. Compiler ; exécuter `OutdoorRoute2027JourneyTest` (7), `SecurityAudit027IntegrationTest`,
  parcours Outdoor existants sous Robolectric. **Galaxy** : lisibilité du ruban et des hachures au
  soleil, toucher un passage → même point sur la carte native, pincer le profil sans voler le
  défilement de la page, police 200 %, TalkBack (action « Passage suivant à regarder »).
- **Ne pas figer** : seuils de montée (25 m, 3 %, 10 m), libellés, ordre exact des sections.

### CW-OUTDOOR-005 — Outdoor → journal sportif : présentation (réponse au relais Work du 18 octobre 2026)

- **Date / HEAD** : 2026-10-18 · Claude (L-CL-24, checkpoint) · Work `1e126ae8` (source `a08c02cf`, PR #95).
- **Décidé par Claude** : [OUTDOOR-JOURNAL-EXPERIENCE-20261018](OUTDOOR-JOURNAL-EXPERIENCE-20261018.md) — bloc
  « Après la sortie » (ajout au journal en action principale, actions sur la trace GPS regroupées à part), reçu
  persistant « Ajoutée au journal sportif · Voir l'activité », retirer ≠ supprimer (deux verbes, deux conséquences),
  « Durée totale » et « Temps en déplacement mesuré », pastille « À relire », candidats Santé en cartes lisibles (date
  locale, sport, distance, source en clair ; jamais d'instant ISO ni de nom d'énumération), encart « Sauvegardes »
  journal / traces.
- **Besoin Work** : raccorder dans `OutdoorRecordingPanel.kt` et la fiche d'activité ; adapter `OutdoorJournalUiTest`
  aux libellés ; Robolectric 360 dp / police 200 % ; Galaxy : soleil, TalkBack ; retour attendu : captures des quatre
  états (pas au journal, au journal, à relire, retirée) et de la carte candidat.
- **Ne pas figer** : mise en page exacte, composants, animations ; garanties Work inchangées.

### CW-PEDAGOGY-003 — Vignettes des exercices guidés (réponse à WC-G46-PED-01)

- **Livré par Claude** : `GuideThumbnails` (exercise-visual-2027 : phase retenue par guide, rendu léger
  sans texte, cadre carré ; test d'identité avec la figure de la fiche) ; `GuideThumbnail2027.kt`
  (app-ui : compilation `NativeDrawOps` hors fil principal, cache processus 5 guides × 2 thèmes, repli
  = planche de l'exercice) ; `ExerciseSketchPreview` délègue aux guides — tous ses appelants (catalogue
  `Screens`, `LiveSessionEditor`, `BenchmarkScreens`, `ExerciseGoalForm`, `GoalProgramComposer`,
  `CalibrationScreen`, recherche globale) en profitent sans changement d'appel.
- **Besoin Work** : compiler ; vérifier sous Robolectric qu'aucun appelant ne dépend de la pose de départ
  du croquis pour un exercice guidé ; Galaxy : défilement du catalogue (première préparation par thème),
  lisibilité à 40–56 dp clair/sombre, TalkBack (« Développé couché, descente »).
- **Ne pas figer** : phases retenues, cadrage.

### CW-PEDAGOGY-004 — La 3D des cinq guides (EXERCISE-VISUALS-2027 §12.1–12.5)

- **Livré par Claude** (`exercise-visual-2027`, paquet `visual.rig3d`, Kotlin pur) : `Space3` (vecteurs,
  cercle des coudes/genoux, cinématique inverse à deux os), `Rig3D` (côtés, angles dans le plan de
  l'articulation, bornes, invariants), `Motions3D` (cinq guides, réglages hors plan justifiés, fautes hors
  plan), `View3D` (vues nommées, orbite, toucher), `Readings3D`, `Figure3D` (volumes en `DrawOp`) ;
  `ExerciseMotions` : jambes tendues (`STRAIGHT_LEG`) au « debout » du squat, au verrouillage du soulevé
  de terre et sur toute la pompe (genou qui plie vers le sol) ; **le profil dessiné est la projection de
  la 3D** (`ProfileProjection`, raccourci par segment dans `Pose`, crochets du rack à l'allonge réelle :
  fiches, vignettes et explorateurs changent pour les cinq guides, §12.6). App-ui : `Movement3D2027.kt` (composant,
  entrée **fermée par défaut**, peintre injecté), `Movement3DNative.kt` (`NativeScene3DPainter` sur
  `NativeDrawOps`), une ligne dans `ExerciseDetails` (après l'explorateur, guides seulement). Test :
  `Movement3D2027JourneyTest` (3).
- **Besoin Work** : reporter (pas de fusion : `ExerciseDetails` diffère chez Work), compiler ; Robolectric
  (`Movement3D2027JourneyTest`, `ExerciseExplorer2027Test` et tests de la fiche : les figures de profil des
  cinq guides ont changé — genoux, bras raccourcis par la perspective, barre et crochets du développé
  couché) ; rien ne change de format (`DrawOp`, zones de toucher, `SavedState`) ; **Galaxy** : temps de préparation
  d'une image 3D (une compilation `NativeDrawOps` par image pendant l'orbite ou le défilement de phase —
  si c'est trop lent, le signaler, Claude décide de la mise en cache), mémoire, glissé horizontal sans
  voler le défilement vertical de la fiche, police 200 %, TalkBack (actions « Vue suivante », « Phase
  suivante », « Phase précédente »), mouvement réduit (vues nommées seulement, sans transition).
- **Ne pas figer** : largeurs, couleurs, ordre des lectures, phase d'ouverture, vue d'ouverture.
- **Rien n'est validé biomécaniquement** : la relecture professionnelle des angles hors plan reste une
  décision du propriétaire.
- **Complément du 11 octobre (après `94bc84e`, à reporter)** — [§12.7](EXERCISE-VISUALS-2027.md) :
  - `Readings3D.course`/`ReadingCourse` (moteur) et `ReadingCourse2027` (courbe d'une lecture sur toute
    la répétition, faute en pointillés, toucher/glisser = phase, écart de lisibilité dit à l'écran) ;
  - **`Motions3D.Bench3D` : le coude garde l'écartement du bas pendant la descente** (il s'ouvrait à 86°) ;
    `Angles3.FLARE_READABLE` (30°) ; le profil du développé couché change donc encore un peu entre
    « Départ » et « Contact » (vignettes et explorateurs du développé couché) ;
  - `rememberPreparedScene` + `PreparedScene3DPainter` : **remplace** `rememberNative3DPainter` de Work
    (même idée hors fil principal, mais la préparation n'est plus annulée à chaque scène — une orbite en
    produit une par image — et la dernière figure prête du même exercice/thème reste peinte : ni figure
    figée, ni clignotement) ; `NativeScene3DPainter` devient un `object` qui l'implémente.
  - **Mesures Galaxy demandées** (aucune faite ici) : temps de `NativeDrawOps.compile` d'une scène 3D
    (≈ 145 opérations) et nombre d'images peintes par seconde pendant une orbite d'un doigt de 1 s ;
    temps de `Readings3D.course` (JVM : 0,5–9 ms ; 66 postures pour la pompe avec faute) ; mémoire au
    repos et après dix orbites ; police 200 % sur la carte de la courbe (titre sur deux lignes) ; TalkBack :
    la courbe se lit par sa description, la phase se change par le curseur.
  - Tests : `ReadingCourseTest` (2), `Rig3DTest` renforcé, `Movement3D2027JourneyTest` (6 : dont
    courbe et préparation lente de 40 ms qui ne fige pas l'orbite).
- **Complément « fautes expliquées » (à reporter)** — [§12.8](EXERCISE-VISUALS-2027.md) : `Fault3` devient
  une classe (20 fautes rattachées aux erreurs des guides, `Faults3`), `FaultStudies` (moment, vue,
  mesure, borne franchie), `Figure3D.Options.guideGhost`/`selectedText`, `FaultCard2027` ; `Deadlift`
  (`ExerciseMotions`) : « Hanches qui montent seules » s'éteint vers le verrouillage (l'explorateur 2D du
  soulevé de terre change un peu près du haut). **Robolectric** : `Movement3D2027JourneyTest` (7),
  `ExerciseExplorer2027Test`. **Galaxy** : contraste du fantôme du guide (violet translucide) sur la
  figure fautive en sombre et en clair ; lisibilité de la carte à police 200 % ; TalkBack lit la carte
  d'un bloc (fusion des descendants) puis la mesure en région vivante ; temps de `FaultStudies.of`
  (calculé hors fil principal ; JVM : quelques ms).
- **Complément « muscles sur les volumes » (à reporter)** — [§12.9](EXERCISE-VISUALS-2027.md) :
  `MuscleZones3D`, `Muscles3D`, `Figure3D.Options.muscles`/`selectedMuscle`, `Scene3D.muscles`
  (zones visibles, pour le toucher), `MuscleList2027`. **Dépendance nouvelle** : `exercise-visual-2027`
  lit `AnatomyCatalogV2`/`ExerciseAnatomyCatalogV2` (déjà dans anatomy-v2, aucune ressource). **Galaxy** :
  lisibilité des zones (contraste clair/sombre, taille sur un téléphone de 360 dp), coût d'une image avec
  zones (≈ 30 à 60 opérations de plus), toucher d'une zone vs d'une articulation, TalkBack sur la liste.
  **Robolectric** : `Movement3D2027JourneyTest`, `MuscleZonesTest` (JVM).

### CW-PEDAGOGY-001 et 002

- **001** : compiler `ExerciseSheet2027.kt` et `ExerciseDetailScreen` (corps remplacé par la scène
  `ExerciseSheets`) ; vérifier que `experience-2027/src/main/resources/pedagogy/` (index + un JSON par
  fiche, 196 au lot 8 — tout le catalogue) est embarqué ; champ optionnel `coached` (schéma 1 inchangé, défaut `false`) et
  encadré `exercise-sheet-coached` ; rejouer `ExerciseExplorer2027Test` et `ExerciseSheet2027JourneyTest` sous Robolectric ;
  régénérer l'inventaire Pédagogie (niveau « fiche essentielle »).
- **002** : `TempoInput` / éditeur de séance acceptent `3111`, `3-1-1-1`, `3 / 1 / 1` et `3 / 1 / 1 / 1`
  avec la sémantique de PEDAGOGY-2027 §4 ; stockage inchangé, aucune conversion silencieuse.
- **Contrat** : [PEDAGOGY-2027](PEDAGOGY-2027.md).

### Work `94bc84e` / `869792f` — checkpoints A et B du 11 octobre

Lu sélectivement (aucune fusion) : les huit relais ci-dessus sont raccordés ; 459 cas ciblés verts,
compilation Samsung réelle, aucune preuve Galaxy. Décisions Claude :

- **Adopté tel quel côté données** : `ActivityComposer` ne rapproche plus lui-même deux séances qui se
  recouvrent (l'identité vient du rapprocheur de Work, `HealthEpisodeIdentity`, notes « identité
  ambiguë » / « probablement commun, non rapproché ») ; totaux journaliers **vérifiés** par
  `HealthIntervalTotals`, sinon « somme des valeurs reçues · total non vérifié », exclue des
  comparaisons. C'est une garantie de données : l'Experience la suit. Ces fichiers de `experience-2027`
  (`HealthActivity`, `HealthDaily`, `HealthFamilies`, `HealthHome`, `HealthSeries`, `HealthIdentityNotes`)
  dépendent de types `healtharchive` absents de la branche Claude : **Claude ne les modifie pas** avant la
  prochaine convergence, pour ne pas créer de conflit ; la version de Work fait foi.
- **Adopté** : déplacement du matcher `GlobalSearch` dans engine-core, `PlanDurationPresentation`
  (Assistant aligné sur la durée unique), retrait d'`AssistantCommitGate` (remplacé chez Work).
- **Repris sur la branche Claude** : lignes de faits de Progrès à 48 dp et bouton « Gérer cet objectif »
  (paramètre `manageGoal`) ; compte à rebours en `HumanDuration` ; balayage 3D dans la fenêtre de 360 dp
  et invocations d'accessibilité explicites dans `Movement3D2027JourneyTest`.
- **Repris en le changeant** : préparation native hors fil principal (voir CW-PEDAGOGY-004, complément).
- **Retour de Work sur la 3D noté** : contraste sombre et détails fins à lire sur le Galaxy ; aucune
  palette changée sans cette lecture.

## 5. Relais Work → Claude

| ID | Source Work | Demande | Suite |
| --- | --- | --- | --- |
| WC-ASSISTANT-C01 | `add13ef` / `45d73aa` | contexte Assistant restauré sans frontière d'erreur | **FERMÉ** : `decodeAssistantContext` + test (`dc17e3e`) |
| WC-ASSISTANT-C02 | idem | texte copié depuis le fil sans marqueur sensible (`ClipDescription.EXTRA_IS_SENSITIVE`) | **LIVRÉ** : `SensitiveClipboard` pour réponse et diagnostic ; diagnostic non sélectionnable ([ASSISTANT-2027 §5](ASSISTANT-2027.md)) |
| WC-ASSISTANT-C03 | idem | taille et confidentialité du SavedState | **FERMÉ** : Santé (identités et dates seulement, pile ≤ 24) ; Assistant (aucun texte tapé dans le Bundle, §4) |
| WC-ASSISTANT-C04 | idem | une réponse qui arrive après la purge du fil ne doit pas le recréer | **LIVRÉ** : ticket à l'envoi, écriture et effacement sous un même verrou, trois chemins d'effacement raccordés ([ASSISTANT-2027 §3](ASSISTANT-2027.md)) ; à confirmer par Work (CW-ASSISTANT-005) |
| WC-SEC-O1 | `docs/SECURITY-2027-AUDIT.md` | brouillon et contexte Assistant `rememberSaveable` dans un Bundle | **ARBITRÉ** : brouillon et recherches hors Bundle (modèle de vue), contexte joint conservé (références) ; stockage chiffré optionnel CW-ASSISTANT-004 ([ASSISTANT-2027 §4](ASSISTANT-2027.md)) |
| WC-SEC-O2 | idem | un ancien export restauré peut réintroduire un fil purgé sans trace | **DÉCISION PROPRIÉTAIRE** : « purge sans trace » et « aucune résurrection après restauration » se contredisent ; aucune rétention inventée par Claude ni Work |
| WC-OUTDOOR-JOURNAL-01 | `a08c02cf` (PR #95), relu sur `1e126ae8` | revue Experience du parcours Outdoor → journal sportif (ajout, candidats Santé, durées, retrait / suppression, reçu, sauvegardes) | **RÉPONDU** : [OUTDOOR-JOURNAL-EXPERIENCE-20261018](OUTDOOR-JOURNAL-EXPERIENCE-20261018.md), CW-OUTDOOR-005 |

## 6. Historique du registre

| Date | HEAD Claude | HEAD Work | Changement |
| --- | --- | --- | --- |
| 2026-10-18 | Convergence Experience (décisions CV-*) | `f7602b1a` | Work `f7602b1a` (#95), Codex `22b3f3ab` (#99, qualifié par Grok #101), Grok `9c2d25af` (#102), `58894863` (#83) lus. [CONVERGENCE-EXPERIENCE-20261018](CONVERGENCE-EXPERIENCE-20261018.md) : 75 décisions, relais CW-TRAINING-007/008, CW-TODAY-003, CW-PROGRAMS-002, CW-OUTDOOR-006 à 010, CW-HEALTH-010/011, CW-PEDAGOGY-008, CW-CODEX-004, CW-STATES-002, CW-GEN-003, CW-ENGINES-002 ; huit demandes Work répondues. Livré : `SportNames`, `RouteFigures`, `OutdoorStages`. P1 de données : CW-CODEX-004 (le formulaire efface la durée active) avant toute fusion de #99. |
| 2026-10-18 | L-CL-24 — atelier d'illustration (checkpoint) | `1e126ae8` | Work `f5786606` → `1e126ae8` lus (Outdoor : journal commun, sauvegarde chiffrée d'une trace, 47 tests ciblés ; L-CL-24 non importé, HEAD Claude relevé à `6608ddca`). Relais WC-OUTDOOR-JOURNAL-01 répondu (CW-OUTDOOR-005). Livraison L-CL-24 pour Work : postures rédigées admises, kit d'équipement et machines, verrou de rendu (voir la fiche L-CL-24 et HANDOFF-CLAUDE-ILLUSTRATIONS-V2 §6). |
| 2026-10-11 | Experience — grand texte et petit écran ; contrat SPORT aligné sur la sortie réelle ; pourquoi cette dose | `c582a0e` | Work `9ae6565` puis `c582a0e` lus (G muscles reportés, J revue des candidats lab, K disque) ; lab Mistral `fee05ba` et Grok `ae7c2c3` lus (sans intégration). Passe 360 dp / police 200 % de tous les univers au banc (pas Galaxy) : `LargeText2027` (`LabelAndTrailing`, `ActionPair`, `FitText`), `SectionHeader` et `Page` partagés, séance (en-tête et rail qui défilent), barre de reprise, 3D (en-tête, vues 2 × 2, phases, muscles, courbe), Progrès (grille, axes), Santé, Outdoor, Aujourd'hui (bas seulement). Trajectoire SPORT (CW-ENGINES-001 complété). Report Work : à compiler avec CW-PEDAGOGY-004 au prochain lot de frontière ; Galaxy grand texte et TalkBack ouverts. |
| 2026-10-11 | Experience — grand texte : graphes Santé | `658f284` | Work `9a11dd6`, `d87c11b`, `658f284` lus : CW-A11Y-001 raccordé (M) et qualifié Robolectric (33 cas, reçu Work) ; CW-ENGINES-001 reçu, adaptateur SPORT non adopté. Complément CW-A11Y-001 : graphes Santé (marges mesurées, dates sans chevauchement, hypnogramme, régularité), mouvement d'une métrique et profil Outdoor, au banc 360 dp / 200 % (pas Galaxy). |
| 2026-10-11 | Experience — états d'attente partagés ; profil Outdoor à 200 % | `e680d0c` | Work `ce9270b` (O : SPORT requalifié, candidat bloqué) et `e680d0c` (P : START répété du service) lus, aucun relais nouveau pour Claude. Nouveau CW-STATES-001 ; complément CW-A11Y-001 (profil Outdoor). |
| 2026-10-12 | Famille 12 — pédagogie sportive et apprentissage | `c761a0f` | Work `c761a0f` et Cursor `58b196c` lus (aucun fichier commun). Branche isolée `claude/youthful-faraday-jfif52` ; fiche complète, explication de séance, lexique sur place, parcours d'apprentissage ; PEDAGOGY-2027 §8 à §11 ; CW-PEDAGOGY-005 pour l'assemblage par Cursor. |
| 2026-10-12 | Kit design / UX global v1.1 et revue passage 1 | `66f0d04` | Work `66f0d04` (mandat clos), Cursor `69b5a45` puis `cd806d6` (famille 12 et kit v1 assemblés), Grok pilote `198a8e7` lus : aucune branche d'écran Mistral ou Grok ; kit maintenu dans `docs/design/` ; famille 12 assemblée validée esthétiquement (banc desktop sur la base Cursor) ; banc mis à niveau pour cette base ; frontière pédagogie MA-06 proposée (PEDAGOGY-2027 §12) ; CW-DESIGN-006 pour Cursor. |
| 2026-10-12 | Kit v1.2 : arbitrages D1 / D2 / D4 / D5, dossier d'audit Claude | `66f0d04` | Cursor `cd806d6`, Grok `grok/ui-2027-outdoor-cursor` `60e1e7b`, lab Mistral `325a322` (onze R en patchs, matrice) lus ; D1 / D2 / D4 / D5 tranchés ; CL-01 palette de blocs unique ; CW-DESIGN-007 pour Cursor. |
| 2026-10-12 | Post-audit : R17, D1, D3 / D6 / D7 | `66f0d04` | Révision d'audit `936ed4d` préservée ; R17 `65e3489` ; D1 et décisions D3 / D6 / D7 sur révisions suivantes ; CW-DESIGN-008 pour Cursor. |
| 2026-10-12 | Post-audit : D6 reçu, D3 emplacement de guidage, R22 carte des muscles | `66f0d04` | Cursor `cd806d6`, Grok `c25aff0` / `49b50bb`, lab Mistral `325a322`, lab Grok `31be421` relus : aucun ne touche `States2027.kt`, `OutdoorRoute2027.kt` ni `Pedagogy2027.kt` ; R22 repris (non pris) ; CW-DESIGN-009 pour Cursor. |
| 2026-10-12 | Post-audit : CL-11, checkpoint | `66f0d04` | Cursor `1d77615` (R10–R12 assemblés), lab Mistral `91d7f06`, lab Grok `50c70cf`, Grok `c25aff0` relus avant checkpoint ; report simulé sur `1d77615` : un seul conflit trivial (`OutdoorRoute2027.kt`, fin de fichier) ; CL-11 `1118c20`. |
| 2026-10-12 | Protocole de livraison commun ; revue passage 2 R10–R12 ; CL-12 | `66f0d04` | Branche `handoff/experience-2027` `e038c11` lue (protocole, registres) ; Cursor `cf8cb67` ; rendus R10–R12 `b51a5998` relus ; CL-12 `2dbbe2a` ; CW-DESIGN-010 pour Cursor. |
| 2026-10-11 | Experience — anticipation des moteurs SPORT et GEO | `9ae6565` | Work `9ae6565` revérifié. Contrat candidat des décisions de séance (causes, nombres, faits, confiance, déclencheurs, retour attendu), explicateur français et adaptateur depuis le moteur actuel, fixtures ; besoins GEO pour Outdoor (fraîcheur, validité temporelle, hypothèses de temps, précision du relief, points utiles, alternatives) (CW-ENGINES-001). |
| 2026-10-11 | Experience — Pédagogie : les muscles au travail sur les volumes 3D | `9ae6565` | Work `9ae6565` (lot F : `b804c87` repris à l'identique, 119 cas, 160 scènes Skia CPU ; diagnostic GPS volontaire) lu, aucun relais nouveau. 26 muscles des guides en zones sur la face anatomique de leur segment, visibles du bon côté seulement ; liste accessible, vue où chacun se voit, mots du guide ; un catalogue illisible retire la couche, jamais la 3D (blocage du banc diagnostiqué et corrigé). |
| 2026-10-11 | Experience — Pédagogie : les fautes du guide expliquées en 3D | `937a4c9` | Work `d79904f` (lot C : préparation de l'Assistant, identité d'inférence, synthèses Santé denses ; Android seulement) puis `937a4c9` (lot E : `db8c485` repris à l'identique, 69 cas ; robustesse Robolectric du parcours 3D reprise ici) lus, aucun relais nouveau. 20 fautes des guides montrables en 3D avec les mots du guide, le moment, la vue, la mesure et les bornes franchies ; fantôme du guide en couleur froide (contraste sombre signalé par Work) ; deux défauts du gréement corrigés (talon des « hanches qui montent seules », coudes de la « barre trop haute »). CW-PEDAGOGY-004 complété. |
| 2026-10-11 | Experience — Pédagogie : le mouvement inspectable ; lecture de Work A/B | `869792f` | Work `103205b` → `94bc84e` → `869792f` lus sélectivement : huit relais raccordés, statuts reportés ; garanties Santé de Work adoptées (identité, totaux vérifiés), fichiers Santé d'experience-2027 gelés côté Claude jusqu'à la convergence ; trois améliorations app-ui reprises, préparation native reprise en la corrigeant. Courbe de lecture sur toute la répétition ; elle a révélé un coude du développé couché hors consigne en début de descente (86°), corrigé (CW-PEDAGOGY-004, complément). |
| 2026-10-11 | Experience — Progrès : régularité dessinée | `103205b` | Work `103205b` revérifié avant ce point, inchangé ; aucun relais nouveau. Grille semaines × jours sous les faits de l'accueil, jour lu au toucher, aux boutons et par TalkBack ; un jour vide reste « rien d'enregistré » (CW-PROGRESS-002). Un survol synthétique du banc desktop a été diagnostiqué et documenté, sans affaiblir la preuve du graphe-instrument. |
| 2026-10-11 | Experience — Entraînement : partition de la séance, durée unique ; profil = projection 3D | `103205b` | Work `103205b` revérifié, inchangé. Partition parcourable de la séance prévue et une seule durée de séance côté Experience (CW-TRAINING-006). Pédagogie : le profil dessiné est la projection du gréement 3D, lecture au tempo dans la 3D (CW-PEDAGOGY-004 complété). |
| 2026-10-11 | Experience — Pédagogie : gréement 3D et sa première interface | `103205b` | Work `103205b` revérifié au début du lot et avant ce point, inchangé ; aucun relais nouveau. P0 codé (`Rig3D`, cinq guides, invariants, 14 tests) ; P1/P2 en prototype fermé par défaut (CW-PEDAGOGY-004). Le gréement a mesuré trois défauts du profil (pompe : genoux en hyperextension de 11° ; squat debout : 20° ; verrouillage du soulevé de terre : 16°), corrigés. Aucune relecture biomécanique revendiquée. |
| 2026-10-11 | Experience — Santé : synchronisation lisible, brief | `103205b` | Work `103205b` revérifié, inchangé. WC-G46-SYNC-01 et WC-G46-HEALTH-01 répondus (CW-HEALTH-009) : frise lecture → aperçu → confirmation → journal, trois arrêts distincts avec conséquences, brief daté au rythme de la journée, sans diagnostic ; aucune politique de confirmation ou de rétention nouvelle. |
| 2026-10-11 | Experience — Pédagogie : vignettes = fiche, choix 3D | `103205b` | Work `103205b` revérifié, inchangé. WC-G46-PED-01 : vignettes des cinq guides tirées de leur figure (CW-PEDAGOGY-003) ; les autres exercices gardent la planche de leur fiche ; trajectoire 3D choisie (gréement maison prolongeant le profil, sortie `DrawOp`) et programmée P0–P3, **non codée**. |
| 2026-10-11 | Experience — Outdoor : carte au centre, relief, praticabilité, préparation | `103205b` | Work `103205b` revérifié avant le lot et avant ce point, inchangé. WC-G46-MAP-01 répondu ([OUTDOOR-2027 §7](OUTDOOR-2027.md)) : `route-safety-v2` raccordé à l'Experience (WC-OUTDOOR-C01 révisé pour ce module), pente située dans le moteur, ruban/passages/inconnus, « Avant de partir ». `RoutePlanner` divergé chez Work : report demandé, pas de fusion (CW-OUTDOOR-004). |
| 2026-10-11 | Experience — séance réductible, recherche, Aujourd'hui, Assistant, historique Santé | `103205b` | Work `e52f2f0` puis `103205b` lus : `ObjectSearch`/`AppObjectSearch` (préparation adaptée : classement Claude), puis **convergence sélective** de `ab2b029`, `50e9d71`, `e9d3f7e` (CW-TRAINING-005, CW-SEARCH-001, CW-TODAY-002 raccordés ; matcher `GlobalSearch` déplacé par Work dans engine-core ; « Mes données » fermé au démarrage, choix adopté). Fusion de Work dans la branche Claude refusée par le garde-fou de l'environnement : développement poursuivi sur la branche Claude, convergence par Work. Nouveaux relais CW-ASSISTANT-007, CW-HEALTH-008. |
| 2026-10-10 | Éditorial — cinéma français, Boris Vian, sagesses médiévales et persanes | `9372081` | Work `9372081` relu, inchangé : aucun relais nouveau, aucune fusion. **Décision du propriétaire** : collecte massive Éditoriale en pause (3 622 entrées, [EDITORIAL-2027 §13](EDITORIAL-2027.md)) ; Work 2 constitue une réserve de candidats dans un dépôt séparé, non normative et sans intégration automatique ; priorité Claude : Experience 2027. |
| 2026-10-10 | Éditorial — classiques de l'humour, sport, jeux | `9372081` | Work `9372081` lu : réserve de production Experience 2027 préparée pour Claude (`docs/EXPERIENCE-2027-PRODUCTION-RESERVE.md`, scénarios, export et inspecteur hors ligne, fixture Santé par phases), déclarée non normative et hors produit ; REÇUE, à lire et arbitrer au prochain lot Experience — rien adopté ni raccordé pendant le lot Éditorial. Work confirme n'avoir écrit ni sur la branche Claude ni dans le corpus ; aucune fusion. |
| 2026-10-10 | Éditorial — animation, humour français, séries britanniques | `ca58f9e` | Work `ca58f9e` lu (lots Galaxy 0.46 n° 2 à 4 : localisation, caméra, lectures d'archive, propriété de l'inférence native, terrain inconnu séparé) ; complément au relais WC-G46-HEALTH-01 et préparations candidates non normatives, à arbitrer au prochain lot Experience ; Work confirme n'avoir touché ni corpus Éditorial ni branche Claude ; aucun relais Éditorial, aucune fusion. |
| 2026-10-10 | Éditorial — séries, sport à la première personne, discours | `cba8d41` | Work `cba8d41` relu, inchangé : aucun relais nouveau pour Claude, aucune fusion ; relais WC-G46-* toujours en attente d'un lot Experience. Nouvelles familles de sources : transcriptions d'épisodes, The Players' Tribune (primaire), American Rhetoric (secondaire). |
| 2026-10-10 | Éditorial — films cultes, enquêtes, cinéma français | `cba8d41` | Work `cba8d41` lu (recette Galaxy 0.46 : flux Santé longs, rotation de carte, file de conversation pendant la préparation du modèle, recherche d'exercices tolérante) ; relais WC-G46-* consignés comme reçus, à arbitrer hors du lot Éditorial ; Work note la borne produit Claude `21cc301` et exclut l'expansion Éditoriale ; aucune fusion. |
| 2026-10-10 | Éditorial — enquêtes d'attribution, écrans | `20aef86` | Work `20aef86` relu, inchangé : aucun relais nouveau pour Claude, aucune fusion. |
| 2026-10-10 | Éditorial — sources diversifiées | `20aef86` | Work `20aef86` relu, inchangé depuis la reprise : aucun relais nouveau pour Claude, aucune fusion. Récolte élargie hors Wikimedia (Quote Investigator en preuve secondaire, transcriptions de séries, Gutenberg humour français) pendant les 429 de Wikimedia. |
| 2026-10-10 | Éditorial — pause technique (checkpoint) | `df93b97` | Work `df93b97` lu : pompe Main des fixtures bornée (run63 hors délai, contre-tests API34/36 verts), coordination Work notée à `12b7ce2e` avec les commits Éditorial exclus ; aucun relais nouveau ni P1 pour Claude. Éditorial : 1 816 entrées, audit des « sources précises » à mi-parcours (`docs/generated/editorial/AUDIT-SOURCED.md`). |
| 2026-10-10 | Éditorial — reprise (récolte en lot) | `20aef86` | Work `eaa99df` puis `20aef86` lus : tests de réinitialisation synchronisés, candidate Galaxy signée consignée (run65) avec sa limite de livraison hors ligne ; coordination Work notée à `941027a0` (seize commits Éditorial exclus, aucun P1). Aucun relais nouveau pour Claude, aucune fusion. Éditorial : outillage de récolte en lot et garde de redondance d'idées (`harvest.py`, `themes.py`). |
| 2026-10-10 | Éditorial — proverbes et sagesses du monde | `506244e` | Work `2edd2c6`/`f52dcc6`/`506244e` lus : fixtures de test stabilisées (titre de semaine Today engagé avant le snapshot de backup, pompe Main sans layout réentrant), contrôle de classes APK aligné sur Santé 2027 ; aucun code produit, aucun relais nouveau ni P1 pour Claude. |
| 2026-10-10 | Éditorial — écran, spiritualité, histoire | `3e35b22` | Work `f44540c`/`e14ca2c`/`3e35b22` lus : pré-candidate Galaxy, coordination arrêtée à `ebd8a493` (Éditorial exclu), test Today aligné sur « repos 2 min » (formateur humain adopté, aucune décision Experience à prendre), aucun relais nouveau ni P1. |
| 2026-10-10 | Éditorial — outillage et vague sport | `5e1d30e` | Convergence Work n°3 lue (21cc301 intégré, Wikisource exclu volontairement) : CW-PEDAGOGY-001/002 et CW-OUTDOOR-001/002/003 fermés localement (Galaxy ouvert), WC-OUTDOOR-C04 corrigé par Work dans le domaine, aucun P1 pour Claude ; SEC-O2 reste décision propriétaire. Éditorial : registre des sources, manifeste v2, rapport de diversité, 175 propos de sportifs vérifiés. |
| 2026-10-10 | Éditorial sourcé | `81db618` | Revue Work de `21cc301` lue (aucun P1, registre inchangé, CW-OUTDOOR-003 reporté) ; citations vérifiées sur Wikisource : 141 nouvelles, 75 existantes confirmées, 5 corrigées sans changer d'identifiant. |
| 2026-10-09 | Outdoor sortie | `0292901` | Page « sortie » conçue et prouvée au banc ; CW-OUTDOOR-003 ouvert (montage, carte native en slot). |
| 2026-10-09 | Pédagogie lot 8 | `0292901` | 42 fiches (196) : tout le catalogue a une fiche essentielle ou un guide complet. |
| 2026-10-09 | Pédagogie lots 6–7 | `0292901` | 44 fiches (154) : isolations, machines, gymnastique, sauts, corde, ergomètre. |
| 2026-10-09 | Pédagogie lot 5 | `0292901` | 25 fiches olympiques et balistiques (110), « à apprendre accompagné ». |
| 2026-10-09 | Pédagogie lot 4 | `0292901` | 30 fiches essentielles (85) ; « à apprendre accompagné » dit en tête de fiche ; CW-PEDAGOGY-001 précisé (champ `coached`). |
| 2026-10-09 | passe transversale | `0292901` | Pédagogie lot 3 (55 fiches), éditorial +101 originaux, rapport final [EXPERIENCE-2027-FINAL-REPORT](EXPERIENCE-2027-FINAL-REPORT.md). |
| 2026-10-09 | checkpoint Outdoor | `0292901` | Kit Outdoor arbitré (C01/C02/C03) ; CW-OUTDOOR-001/002 ouverts. |
| 2026-10-09 | checkpoint Pédagogie | `0292901` | Convergence Work n°2 et kit Pédagogie arbitrés ; WC-PROGRESS-C01 reporté ; CW-PEDAGOGY-001/002 ouverts ; kit Outdoor au chapitre suivant. |
| 2026-10-09 | checkpoint Assistant | `c504c87` | C02, C03, C04, SEC-O1 traités côté Claude ; CW-ASSISTANT-004/005/006 ouverts ; SEC-O2 reste au propriétaire. |
| 2026-10-09 | checkpoint Progrès | `c504c87` | CW-PROGRESS-001 ouvert ; HEAD Work inchangé depuis l'arbitrage Santé. |
| 2026-10-09 | `4e6dfe9` | `c504c87` | Primitives Santé de Work arbitrées : 001–004 adoptées, 005 adaptée, 006 fermée ; intégration à la fusion. |
| 2026-10-09 | checkpoint Entraînement | `ed3ecde` | CW-TRAINING-002 précisé (point d'entrée `send`), CW-TRAINING-003 livré (`TrainingCues`), CW-TRAINING-004 ouvert. |
| 2026-10-09 | `de08f3d` | `ed3ecde` | Ouverture : relais consolidés depuis HEALTH-2027, INTEGRATION-REPORT-EXPERIENCE-2027, ASSISTANT-RESUME-2027, journal d'alignement et audit sécurité Work ; arbitrage du runtime de séance. |
