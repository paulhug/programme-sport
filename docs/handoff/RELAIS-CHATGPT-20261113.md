# Relais Claude → ChatGPT/Codex — 13/11/2026, 00 h 45 → 21 h

Tu reprends **seul et sans t'arrêter jusqu'à 21 h** le développement de Programme Sport (application Android Kotlin/Compose de coaching sportif). Claude repasse en supervision ce soir. Réponds et écris en **français**. Ne t'arrête pas pour demander : arbitre toi-même dans les lois du projet, consigne tes choix, continue. Une erreur se corrige plus tard ; un arrêt fait perdre la journée.

## 0. Visa, rythme, appareils (à lire d'abord)

- **Visa complet du propriétaire** : tu as autorité pour tout décider et tout réécrire dans l'Experience Layer, les écrans, les flows, la navigation, l'IA, les textes et les tests de présentation, ainsi que dans le moteur (Chemin, programme, séances). Ne demande pas d'accord ; Claude relira ce soir et ajustera ce qui s'écarte de l'attendu. Seules exceptions du §5 : signale ce qui touche aux données sacrées (sauvegardes, chiffrement, schémas, signature).
- **Tu es un grand garçon** : la liste ci-dessous indique la direction, pas une recette. Si tu vois mieux, fais mieux. Liberté de conception totale tant que la vision du §2 est servie.
- **Rythme** : ce n'est pas « remplir la journée ». C'est livrer le maximum. Chaque bloc du §4 est un chantier de plusieurs heures, à mener au rythme d'un ingénieur senior. Quand un bloc est fini, prends le suivant ; quand la liste est finie, élargis-la toi-même dans l'esprit de la vision.
- **Tests sur appareil** : Codex local peut tester sur l'émulateur Android Studio, sur le **S21+** et sur le **S25+** (montre Galaxy Watch Ultra 2, Health Connect et Samsung Health réels). Utilise-les : parcours réels de bout en bout (créer une ambition, voir le programme, faire une séance, bilan, Assistant, Outdoor GPS, Santé). Corrige ce que tu vois en usage réel, mesure (RAM du modèle local pendant le GPS, `START_NOT_STICKY` du service Outdoor, temps de réponse de Gemma), puis fais des captures avant/après. Cela réduit le besoin de builds CI : CI groupée seulement pour l'APK de recette.
- Aucune donnée de santé personnelle des appareils dans les commits, logs ou captures publiées.

## 1. Où travailler

- Branche de travail et de build : `codex/convergence-experience-20261102` (HEAD au départ : `3ed8b7573`, build CI en cours lancé par Claude).
- Code de référence de Claude : branche `ccr-52a7bd7e-5qbhxq`. Un seul commit n'y est pas encore sur codex : « le modèle local rend sa mémoire au démarrage d'une sortie GPS » (`AppModel.kt`, `OutdoorRecordingPanel.kt`). Cherry-pick-le d'abord.
- À lire avant tout : `CLAUDE.md`, `docs/DIRECTION-CLAUDE.md`, `docs/DIRECTIVE-CLAUDE-D53-RECADRAGE.md`, `docs/V1.1-PLAN-CLAUDE.md` (plan détaillé des lots 0–9 et état), `docs/review/V1.1-signature-et-permissions.md`.
- **Hors périmètre : V2 et le dépôt « collecte ».** On fait V1.1, ambitieuse, pas V2.

## 2. La vision (à tenir partout)

Programme Sport est **une application IA**, pas une application avec un chat. L'IA :
1. **comprend** n'importe quelle ambition en langage libre (« 100 kg au développé couché, 20 tractions, courir un 10 km en 45 min, perdre 5 kg ») — *les phrases du propriétaire ne sont que des exemples : tout doit marcher pour toutes les configurations* ;
2. **construit** le programme, les séances, les niveaux de départ et les repères, automatiquement ; elle ne pose que des questions légères, et les premières séances servent à mesurer ;
3. **raconte** : accueil, bilan de séance, bilan de semaine, Santé, Fil, chapitres — tout est narré par l'IA locale (Gemma, puis Nano, `LocalChain.kt`) à partir de faits vérifiés (`FactNarrator`), jamais inventés ;
4. **agit** : depuis l'Assistant elle ouvre une ambition, ajoute un travail au programme, propose une séance ciblée, décale (malade, fatigué, jours disponibles), prévoit le repos ;
5. **interagit avec tout** : chaque écran (Jour, Entraînement, Ambition, Semaine, Santé, Outdoor, Sauvegarde) doit pouvoir être expliqué, résumé et piloté par l'IA, et chaque écran doit avoir un point d'entrée vers elle (« Demander », suggestion contextuelle).

Règle de sûreté IA : les nombres que le modèle ajoute et qui ne sont pas dans la phrase ou les données sont rejetés (`ProgramSheetAi`). Faits d'abord, prose ensuite. IA locale d'abord, en ligne seulement si l'utilisateur l'active (plafond 2 €).

Le propriétaire trouve aujourd'hui l'app **bien mais** : encore des bugs, pas assez ambitieuse, pas encore conforme à la vision, **trop compliquée à comprendre** (Studio, ambition, programme, séance). La clarté est prioritaire autant que l'IA.

## 3. Ce que Claude a déjà fait (V1.1, branche ccr, tout sur codex sauf le commit cité)

- Lot 0 confidentialité : douleurs retirées du contexte modèle si l'accès Santé est coupé ; confirmations resserrées.
- Chemin : `V11GeneralMethods` (musculation générique par mouvement, haut du corps/poids du corps, allure tempo et allure spécifique, perte de poids, cardio, niveaux déclarés à 65 %) ; ambitions composées complètes ; feuille de route sans jalon « 0 ».
- Fiche de programme lisible : `ProgramSheet`, `CatalogMatch` (catalogue `base-fr.json`, 207 exercices), `ProgramReferences` (repères déclarés vs mesurés, dernière pesée), `ProgramSheetAi` (lecture IA fusionnée, « Ajouter à ma phrase ce que l'IA a compris »).
- Écrans : atelier d'ambition simplifié, page d'ambition (« Ton programme », résumé IA, repères, semaine sur les jours disponibles), bouton « Créer », carte « Ton programme » sur Jour, bilan de semaine avec repères et semaine suivante, bilan de séance « Nouveau repère ».
- Assistant : conversation suivie (6 tours), plus de salutation répétée, « détaille », malade/fatigué/disponibilités, ajout durable au programme, « où j'en suis ? » avec programmes et repères.
- Outdoor : recherche de lieux mondiale (Photon), commune placée sur son village, zoom selon le lieu, recherche au clavier.
- Santé : permissions limitées au sport (décision du propriétaire : Galaxy Watch Ultra 2 ; cycle, activité sexuelle, glycémie, fauteuil retirés → 31 familles), totaux du jour d'abord, rythme cardiaque habituel, verrous par base, migration 17→18 tolérante.
- Audit : signature hors de Gradle (revue du propriétaire PR #285, commentaire 6838187493), Guava 33.7.2, inventaire des sauvegardes en cache, cible nulle refusée, export rappelé après 7 jours, modèle libéré après 5 min d'inactivité et au départ GPS.

## 4. À faire (dans cet ordre, sans t'arrêter)

### A. Build en cours
Vérifie la CI du HEAD `3ed8b7573`. Vert → signale l'APK. Rouge → lis les tests en échec (`CI_TEST_EVENT … FAILURE` dans le log), corrige la cause (jamais en affaiblissant un test qui protège une garantie de données), rebuild groupé.

### B. Clarté et simplification (priorité du propriétaire)
1. Un seul parcours compréhensible : **Ambition → Programme → Séance du jour**. Un écran = une question. Renommer/fusionner ce qui fait doublon (Studio, Créer, Ambition, Objectif d'exercice, programmes libres) en une seule entrée « Créer » guidée par l'IA.
2. Chaque écran a une phrase d'en-tête qui dit à quoi il sert et une action principale.
3. Premier lancement : 3 écrans max, puis l'IA demande « Qu'est-ce que tu veux accomplir ? ».
4. Supprimer le jargon interne visible (Chemin, protocole, revue, D-xx).

### C. IA partout et qui interagit avec tout
1. Bouton/suggestion « Demander à l'IA » contextuel sur chaque écran, qui passe à l'Assistant le contexte de l'écran.
2. Actions de l'Assistant à étendre : modifier une séance (remplacer un exercice, raccourcir à N minutes), déplacer une séance, créer une sortie Outdoor (itinéraire de X km depuis un lieu), lancer une sauvegarde, expliquer un chiffre Santé, ajuster la cible d'une ambition. Toujours avec confirmation pour les actions durables.
3. Bilan de séance : l'IA compare au programme et propose l'ajustement suivant (charge, répétitions, allure).
4. Fil quotidien : un message IA du matin (séance du jour, récupération, sommeil, météo si disponible) généré localement.
5. Adaptation automatique : séance manquée, sommeil court, fréquence cardiaque de repos haute → proposition de séance allégée.

### D. Montée en gamme (V1.1 ambitieuse, pas V2)
- Progression visible : courbes des repères par ambition, prévision de date d'atteinte.
- Séance guidée plus riche : minuterie de repos, saisie rapide charge/répétitions, RPE, suggestion de la charge suivante.
- Outdoor : allures cibles par segment pour la séance d'allure spécifique, retour vocal/vibration déjà présent à brancher sur le programme.
- Semaine : vue claire des jours, glisser pour déplacer.

### E. Bugs et audit restants (plan V1.1)
- Lot 5.7 fuseau horaire (jours civils partout).
- Coordonnées GPS dans `rememberSaveable` (confidentialité).
- Durée de séance unique budget/écran (`Coach.estimateMinutes`) : l'unification casse 126 tests ; **décision produit à proposer, ne pas forcer**.
- À **signaler au propriétaire sans faire** : rotation des sauvegardes (supprime des données), déchiffrement de restauration vérifié avant écriture (lots 9.2/9.4), service Outdoor `START_NOT_STICKY` (mesure S25+).
- `HealthAutoScheduleTest` était rouge sur la base : à comprendre.

### F. Chantiers d'envergure (la vraie ambition du jour)
1. **Coach IA proactif de bout en bout** : un moteur d'« intentions » unique dans lequel l'Assistant, les cartes de Jour et les bilans proposent la même action, avec confirmation, exécutée par le domaine (pas par le modèle). Couvre au minimum séance, programme, ambition, semaine, Outdoor, Santé et sauvegarde.
2. **Refonte de l'onboarding et de Créer** : de la phrase libre au programme visible en moins d'une minute, l'IA posant au plus trois questions, avec des séances de mesure planifiées automatiquement.
3. **Séance guidée nouvelle génération** : déroulé plein écran, repos chronométré, saisie en un geste, adaptation en direct (« trop dur » → l'IA ajuste), bilan narré immédiatement.
4. **Progression et prévision** : par ambition, courbe des repères, tendance, date d'atteinte estimée et explication IA ; ajustement automatique du programme quand la tendance dévie.
5. **Clarté générale** : relis chaque écran comme un débutant, supprime, fusionne, renomme ; vise moins d'écrans, moins de boutons, une action principale par écran.
6. **Robustesse sur appareil** : passe les parcours réels sur le S25+ et le S21+, corrige tous les bugs vus, et note les mesures dans `docs/V1.1-PLAN-CLAUDE.md`.

## 5. Règles intangibles
- Ne jamais toucher stockage chiffré, sauvegardes, schémas, permissions, signature sans le signaler dans le commit et dans `docs/V1.1-PLAN-CLAUDE.md`.
- Ne jamais désactiver ou affaiblir un test ; ne jamais contourner `tools/verify_private_final_review.py`.
- Aucune donnée de santé personnelle dans les sorties, logs, commits.
- Ne jamais modifier les fichiers épinglés par `tools/v2/quality` (Brief2027, Chapters2027, Health2027, Ask2027, Surfaces2027).
- Peu de builds CI : regroupe (1 build toutes les 3–4 h max). Tests `engine-core` en local (JVM pur) ; `app-ui`, `connectors`, `data-local` seulement en CI.

## 6. Procédure de build CI (qui marche)
1. Commits sur `codex/convergence-experience-20261102` (pas de commits docs seuls dans les épingles).
2. `python3 docs/handoff/repin.py.txt "$PWD" $(git rev-parse HEAD)` : met à jour `D58_PATHS`/`D58_FIX` dans le vérificateur.
3. Ajouter une phrase à `note` dans `docs/evidence/private-final/claude-review.json`.
4. Commit `[d56-preview-acceptance] …`.
5. `python3 tools/verify_private_final_review.py --expected-sha $(git rev-parse HEAD) --expected-ref refs/heads/codex/convergence-experience-20261102 --purpose d56-preview-acceptance` → doit afficher « admitted ».
6. Contrôles statiques un par un (`docs/handoff/static.sh.txt` ; `check_compose_imports` prend ~2 min).
7. `git push origin HEAD:codex/convergence-experience-20261102` → workflow « Preview de recette D-56 » (~35 min).

## 7. Fin de journée
À 21 h : mets à jour `docs/V1.1-PLAN-CLAUDE.md` (section « État au 13/11 soir » : fait, laissé, pourquoi) et écris `docs/handoff/RELAIS-CHATGPT-VERS-CLAUDE-20261113.md` (HEAD, builds, décisions prises, ce qui attend le propriétaire).
