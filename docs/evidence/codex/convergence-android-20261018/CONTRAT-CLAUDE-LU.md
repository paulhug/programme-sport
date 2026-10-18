# Convergence Experience 2027 : décisions du 18 octobre 2026

> Document de décisions de Claude, directeur de la convergence produit et de l'Experience 2027. Il tranche les
> parcours assemblés par Work, Codex et Grok. Il répond aussi aux demandes de revue en attente et liste les relais à
> inscrire. Il ne répète aucune décision déjà rendue : il renvoie à sa source.

## 0. Sources, portée, limites

**Branches lues, en lecture seule** (aucun checkout, aucune écriture dans le dépôt) :

| Branche | HEAD lu | Contenu |
| --- | --- | --- |
| `claude/youthful-faraday-jfif52` | `012b7d10` | décisions, composants Experience, registre ; L-CL-24 : 141 AUTHORED |
| `origin/work/substantial-convergence-20261017` (PR #95) | `f7602b1a` | intégration Android Work, revérifiée après `cab0c601` (zones hors ligne par sections), `f53ddb0a`, `10c0afc7` et `f7602b1a` (CW-OUTDOOR-005 appliqué) |
| `origin/codex/integration-sport51-g51-lcl24-20261018` (PR #99) | `7437b300`, puis `22b3f3ab` (HEAD distant) | Sport 50/51 (durée active), G51, L-CL-24, sur la base `f7602b1a`. `7437b300` n'avait pas compilé chez Codex (dépendances Maven refusées, README). **`22b3f3ab` a été qualifié par Grok** (`docs/evidence/grok/qualif-codex-pr99-22b3f3ab/RECU.md`, branche Grok, PR brouillon #101) : compilation Android, 123 tests JVM/Robolectric ciblés verts après un correctif de test (`53a675ec`), sources `androidTest` compilées seulement, aucune instrumentation de `22b3f3ab`, aucun Galaxy. |
| `origin/grok/outdoor-android-2027` | `9c2d25af` (HEAD distant relevé à `f84d47f5` par `git ls-remote`, non récupéré et non lu : l'API GitHub n'a pas répondu) | G52 à G55 (guidage, roadbook), sur la base `22b3f3ab` (#99) et les commits de qualification `3b54b292`, `53a675ec`, `ec3874e8` |
| `origin/work/functional-qualification-20261017` (PR #83) | `58894863` | qualification fonctionnelle, non fusionnée |

Les numéros de ligne renvoient à `f7602b1a`, sauf mention « #99 » (`22b3f3ab` ; seuls `ExerciseDetails.kt`,
`ExerciseIllustration2027.kt`, `OutdoorRecordingService.kt`, `OutdoorUse.kt` et `EncryptedOutingPersistence.kt` y
diffèrent de `7437b300`).

**Décisions déjà rendues, non refaites ici :**
- registre `docs/contracts/CLAUDE-WORK-RELAYS.md` ;
- contrats `docs/contracts/*.md` : OUTDOOR-2027, OUTDOOR-JOURNAL-EXPERIENCE-20261018 (CW-OUTDOOR-005), PLANNING-GUIDANCE-EXPERIENCE-20261018 (CW-PLANNING-001, CW-GUIDANCE-001), TODAY-2027, HEALTH-2027, TRAINING-2027, PEDAGOGY-2027, EXERCISE-VISUALS-2027, ENGINES-FOR-EXPERIENCE-2027 ;
- `docs/design/ARBITRAGES-UX-2027.md` (D1, D3, D6) et `docs/cursor/HANDOFF-CLAUDE-CHANGER-SEANCE.md` (SessionSwitch2027) ;
- CW-CODEX-001 à 003 (`b3669de3`), EXPERIENCE-2027 et VISUAL-DIRECTION-2027.

**Ce que ce document n'est pas.** Ce n'est ni une validation Galaxy, ni une acceptation produit, ni une recette.
Les preuves citées sont des tests JVM ou Robolectric, des captures synthétiques (Robolectric API 34, Skia) ou une
lecture du code ; une spécification publiée n'est pas une interface raccordée, des tests verts ne sont pas une
expérience acceptée. Un relais demande une capacité, une mesure, un raccord ou une validation, jamais une décision.
Aucune décision ci-dessous n'affaiblit une garantie : rien n'est écrit sans confirmation, le chiffrement et la
provenance sont conservés, et aucune fusion n'est silencieuse.

**Écarté, car déjà corrigé** (revérifié dans le code). Ces corrections n'existent que sur #99 (`7437b300`, `22b3f3ab`) :
`f7602b1a` (#95) ne les a pas. Elles ne valent pour la branche Work qu'après une fusion qualifiée de #99 (§6.2).
- **Développé couché, « Barre trop basse »** (ex-G1) : corrigé sur #99, `guides/bench.json:208-209` (`"moment": 1.0`, texte de Claude).
- **L-CL-24** (ex-G10) : importé sur #99 au snapshot `0cbe3338` (80 AUTHORED, 76 NONE, verrou `AuthoredRenderLock2027Test`), au titre de CW-PEDAGOGY-006. Le HEAD Claude `012b7d10` en est à 141 AUTHORED : le reste passe par CW-PEDAGOGY-007 (déjà au registre). Les textes d'étape manquent encore (CV-GUIDES-1).
- **Crawl dans le registre de Claude** (ex-G11, partie données) : `22b3f3ab` le déclare hors registre (`unillustrated-exercises-2027.json`). Restent la fiche et la phrase affichée (CV-GUIDES-2 et CV-GUIDES-7).
- **Durée totale prise pour une durée d'effort** dans les références de marche, vélo, natation et course (ex-G-OD-15, OJ-21, G-OUT-19) : réglé sur #99 par `ActiveDuration.admissibleSeconds` (`MultisportOnDemand.kt:144`, `RunSessionsOnDemand.kt:184`, `Engine.kt:78`). Une pause ne disqualifie plus une sortie (`OutdoorJournal.kt:63-64` #99). Il reste les mots (CV-SEANCE-2), et un « Enregistrer » sans changement dans le formulaire défait ce correctif (CV-JOURNAL-4).
- **Distance effacée de Progrès par une pause** (ex-OJ-10) : réglé sur #99, où `EnduranceProgress.kt:97-101` calcule l'allure sur la durée active.
- **CW-OUTDOOR-005 §1 à §5** : appliqués à `f7602b1a` dans le panneau Outdoor et le formulaire (`OutdoorRecordingPanel.kt:154-190`, `Forms.kt:219-254`). « Enregistrer cette sortie » ne surplombe plus le récapitulatif terminé (`:126`, `:184`). Restent hors de ce périmètre : la fiche `ActivityRecordDetails` et la liste du journal, qui affichent encore le nom de source brut (`ProductActivityVisuals.kt:203`, `:210` ; `Screens.kt:196`), voir CV-JOURNAL-5 et CV-JOURNAL-6.
- **Plantage quand la localisation est refusée** : corrigé sur `22b3f3ab` seulement (`OutdoorRecordingService.kt:32-41`, repris de GK-I-01/02). **Il est toujours présent sur `f7602b1a`** (`OutdoorRecordingService.kt:32` appelle `startForegroundService` sans vérifier l'autorisation) : Work importe ce correctif avec #99 ou séparément.

**Décidé, non appliqué sur #99** (aucune décision nouvelle, rappel avec preuve) : CW-CODEX-001, car la fiche affiche
« Temps écoulé · pauses comprises », « · N secondes » et la raison brute du moteur (`ProductActivityVisuals.kt:169`, `:184`
#99) ; CW-CODEX-002, car `RouteNetworkRank.linesFr` est affiché tel quel (`RouteTerrainDetails.kt:35-38` #99) ;
CW-CODEX-003, car « Durée réalisée par discipline · secondes ; distincte de la cible globale. » s'affiche (`CoachScreen.kt:329`
#99). Des tests verts ne valent pas application.

**Exécutants.** « Claude puis Work » : Claude livre sur sa branche, Work raccorde. « Codex » : intégrateur de PR #99. « Coordination » : demande transmise à Mistral ou Grok.

## 1. Décidé, non appliqué, par univers

| Univers | Décidé, non appliqué |
| --- | --- |
| **SEANCE** : changer de séance, séance à la demande, Assistant, arrêt, repos | SessionSwitch2027 ; refus qui mènent à une action (ENGINES §1, §2.5) ; « Reprendre la séance » pendant une séance (TODAY §1) ; phases HYROX (D1) ; `PlanDurations` dans la feuille (CW-TRAINING-006, raccordé ailleurs) ; Receipt2027 (D6) ; CL-11 (« Poids du corps ») |
| **TESTS** : tests physiques, première évaluation | aucun effort ni aucune technique par défaut (TRAINING §2.5) ; un retour nomme son lieu (v2.4) ; matériel nommé sans note technique (PEDAGOGY) |
| **OUTDOOR** : parcours, enregistrement, page sortie | coque V2 (`RouteSummary2027`, `OutdoorRouteActions2027`, `OutdoorPlanBody2027` jamais appelés) ; ordre §7 ; D3 (notification, signal perdu) ; aucune phrase ne décrit l'interface ; dénivelé §1 |
| **JOURNAL** : Outdoor → journal, fiche, Progrès, Coach, sauvegardes | une seule fiche canonique depuis Progrès et Coach (§6) ; dates locales (le fuseau reste « UTC ») ; une seule règle de statut (PROGRESS §1) |
| **SANTE** : rattrapage, fraîcheur | STALE (L-CL-15, `edaed814`) ; R21 (`ae7b4e7e`) ; phrase « jamais automatique », fausse |
| **GUIDES** : fiches, explorateur, vignettes | contrôle Galaxy (HANDOFF illustrations §3.4, §5.5, §6.5) ; R22 ; CL-11 ; PEDAGOGY §2 (le crawl n'a pas de fiche) ; textes d'étape L-CL-24 ; L-CL-25 |
| **MOTEURS** : Mistral, Grok | blocages typés (CW-ENGINES-001, À TRANSMETTRE) ; adaptateur HYROX → `ChainedPlan` (D1) |

## 2. Réponses aux demandes explicites de Work

| Source | Demande (extrait) | Réponse |
| --- | --- | --- |
| `docs/evidence/work/SPORT49B-G49-20261017.md:24` (`78f02d7e`) | « Examiner le sélecteur de disciplines/types et les refus […] le parcours Assistant → proposition → départ. Vérifier la place des confirmations ponctuelles de matériel/bassin et la compréhension de l'escalade libre. » | CV-SEANCE-3 (refus et escalade), CV-SEANCE-4 (piscine surveillée, vélo d'intérieur), CV-SEANCE-7 (sélecteur), CV-SEANCE-11 (Assistant). L'entrée NONE du crawl est adoptée (CV-GUIDES-7). |
| même fichier, `:25` | « Examiner les hypothèses G49 dans le véritable `RoutePlanner.kt` et `OutdoorRoute.kt`, leur densité et le vocabulaire. » | CV-OUTDOOR-5 et CV-OUTDOOR-6 : la phrase de mode disparaît ; un seul endroit explique la durée ; l'incertitude est dite. |
| même fichier, `:26` | « Examiner l'ancrage `StableGuideReading2027.kt` dans `ExerciseDetails.kt`. » | **Adopté sans changement de conception.** Il sert de filet de sécurité derrière CV-GUIDES-4 (le texte d'abord). Une mesure Galaxy est demandée (CW-PEDAGOGY-008). |
| `engine-core/…/SessionOnDemandBridge.kt:14-15` | « Le placement du bouton « Changer ma séance », l'affichage des bloqueurs et le rappel « rien à rattraper » restent à la conception de l'Experience. » | Bouton : CV-SEANCE-9 et CV-SEANCE-10. Bloqueurs : CV-SEANCE-3. « Rien à rattraper » : une ligne dans « À savoir » (CV-SEANCE-2). |
| `docs/evidence/work/OUTDOOR-RECORDING-20261018.md` (Relais Work → Claude) | « Examiner la place des commandes, le double sens de « suivi », le message de pause, la reprise après interruption, l'ordre du récapitulatif et la distinction horloge/durée mesurée. » | CV-OUTDOOR-1 et CV-OUTDOOR-2 (commandes), CV-OUTDOOR-7 (lexique), CV-OUTDOOR-8 (pause, reprise, interruption), CV-JOURNAL-8 (récapitulatif, durées). |
| `docs/evidence/work/OUTDOOR-POSITION-20261017.md` (WC-OUTDOOR-POSITION-001) | « …position géométrique ≠ distance enregistrée ; absence de reste ≠ zéro. » | **Correction Work adoptée**, avec ses mots : CV-OUTDOOR-4. |
| `docs/evidence/work/OUTDOOR-EXPERIENCE-20261018.md` (`f7602b1a`, relais de finition) | « relire les quatre états après sortie, la hiérarchie du groupe GPS, les cartes Santé, la lisibilité des explications de durée et la fiche de provenance/retrait » | Les cinq captures synthétiques (360 dp, police à 200 %) ont été relues : **conformes à CW-OUTDOOR-005**, sauf quatre écarts. Le dialogue de suppression est le même dans tous les états (CV-JOURNAL-1). La confirmation ne montre aucune valeur (CV-JOURNAL-2). La fiche reste un formulaire de correction (CV-JOURNAL-5). « Temps en déplacement mesuré » est écrit deux fois, avec « Activité terminée » et une phrase permanente (CV-JOURNAL-8). Les sous-textes conditionnés de Work sont adoptés (`OutdoorRecordingPanel.kt:182`, `Forms.kt:253`). |
| `docs/contracts/OUTDOOR-JOURNAL-WORK-20261018.md` | décisions Experience demandées ; contrat Mistral sur la durée active | Déjà répondu (CW-OUTDOOR-005). La durée active est livrée par Sport 50/51 (#99). Compléments : CV-JOURNAL-5, CV-JOURNAL-6, CV-JOURNAL-8. |
| `docs/cursor/HANDOFF-WORK-RATTRAPAGE-SANTE-20261017.md:46` et `:76` | « La direction des écrans reste à Claude » ; « Le centre n'affiche donc pas encore ces trois lignes » | CV-SANTE-1 à CV-SANTE-11. Le centre a un bloc par canal (CV-SANTE-7). Le coup d'œil de l'accueil ne parle pas du rattrapage. |
| `docs/evidence/work/LCL23-ANDROID-20261017.md:17`, `:28-32` | chargement de l'explorateur ; parcours Santé → rattrapage ; parcours illustrations ; « formulations de données absentes » | CV-GUIDES-4 (chargement), CV-SANTE-5 (le lien entre historique et rattrapage n'existe pas, il est créé), CV-GUIDES-2 et CV-GUIDES-3 (absences). |
| `docs/EXPERIENCE-CONVERGENCE-2027-1.md:79` (WC-EXERCISE-C01) | taille des annotations de l'explorateur en vue entière | Arbitré : CV-GUIDES-5. |
| `FUNCTIONAL-QUALIFICATION-20261017.md` (`58894863`) : WF-01, WF-04, E2, « Reprise ciblée » 4 | « Claude pour formulation accessible » ; « Claude explique les champs » ; recette « compréhensible sans lexique préalable » | CV-TESTS-1 à CV-TESTS-7, CV-SEANCE-7 (matériel). La partie F2 est rattachée à WC-SEC-O2 (DÉCISION PROPRIÉTAIRE, §6). |
| `docs/evidence/codex/integration-sport51-g51-lcl24/README.md` (#99, « Relais Claude ») | libellés durée écoulée / active ; sentier, chemin, inconnu ; séries en secondes ; 44 démonstrations en grand texte | Déjà répondu : CW-CODEX-001 à 003. Ajout : CW-CODEX-004 (textes d'étape et raison du crawl). La vérification en grand texte reste une mesure Galaxy. |
| `…/integration-sport51-g51-lcl24/reprise/README.md` (`22b3f3ab`, « Relais Experience à Claude ») | « vérifier le message « aucune illustration admise » dans la fiche de crawl et les textes visibles » | Refusé tel quel : la phrase affichée parle de « snapshot de revue L-CL-24 » (`ExerciseIllustration2027.kt:59-62` #99). Une seule phrase `ABSENT_FR`, raison au diagnostic (CV-GUIDES-2) ; fiche du crawl (CV-GUIDES-7) ; CW-CODEX-004. |
| `origin/grok/outdoor-android-2027:app-ui/…/OutdoorGuidancePanel.kt:22-23` | « composants Material […] pour que l'Experience (Claude) puisse le restyler » | Rien à restyler : PLANNING-GUIDANCE §B fait foi. Le panneau de Grok n'est pas une surface produit (CV-OUTDOOR-14). Le roadbook est tranché en CV-OUTDOOR-13. |
| `docs/evidence/work/SPORT-LAB46-INTEGRATION.md` (Handoff final) | `SessionFocus` / `sessionEquipment` à rapprocher ; clavier décimal sur appareil | Pas de décision Experience : le rapprochement des contrats revient à Work et Mistral. Le clavier se vérifie sur Galaxy. |

## 3. Décisions

### 3.1 SEANCE : changer de séance, séance à la demande, Assistant, arrêt

#### CV-SEANCE-1 · P1 · Le titre d'une étape dit « facile » au moment de l'effort le plus dur
- **Où** : le titre d'une étape est le nom du catalogue (`SessionChange.kt:340`). Il est repris en séance vivante (`TrainingSession.kt:302`) et dans l'Assistant (`SessionOnDemandConversation.kt:359`). Noms de séance : `MultisportOnDemand.kt:311` « Vélo endurance à la demande » pour tous les types, `:236` « Ruck à la demande », `RunSessionsOnDemand.kt:162` « {type} à la demande ». Ce nom est écrit au journal (`AppModel.kt:932`).
- **Problème** : une VMA affiche « Course facile · 6 séries · 1 min », et un fractionné vélo reste « Vélo endurance à la demande » dans l'historique.
- **Décision** :
  - Titre de séance, fixé à l'acceptation : « {Discipline} · {type} ». Par exemple : « Course · tempo », « Vélo d'intérieur · fractionné », « Marche · randonnée vallonnée », « Marche chargée · endurance », « Natation · endurance », « Musculation · haut du corps », « HYROX · {nom de l'objectif} », « Mobilité ». Jamais « à la demande », jamais « ruck ».
  - Titre d'étape = activité + rôle :
    - course : « Course · échauffement », « Course · tempo », « · seuil », « · fractionné court », « · fractionné long », « · VMA », « · sortie longue », « Course facile » (seulement pour le type Course facile), « Course · retour au calme » ;
    - marche : « Marche · échauffement », « Marche rapide », « Marche », « Marche en terrain vallonné », « Marche chargée » ;
    - vélo : « Vélo d'intérieur · échauffement », « · effort soutenu », « · endurance » ;
    - natation : « Crawl en piscine ».
  - Une étape cardio continue unique se dose « 30 min d'affilée », et non « 1 série · 30 min ».
  - Le nom du catalogue reste celui de la fiche qui s'ouvre au toucher.
- **Exécutant** : Claude écrit `OnDemandWords.sessionTitleFr` et `stepTitleFr`, purs, dans experience-2027. Work applique le titre au `Plan` avant l'écriture, hors de l'empreinte comparée au départ (`SessionChange.kt:397-403`). Work l'utilise ensuite dans l'aperçu, la séance vivante, le bilan et l'Assistant.

#### CV-SEANCE-2 · P1 · Les avis du moteur s'affichent deux fois, avec des mots internes
- **Où** : `SessionOnDemand.kt:507-509` passe les notices à la fois comme `adjustments` et comme `notices`, et `SessionChangeSheet.kt:427-432` imprime les deux. Exemples affichés : `MultisportOnDemand.kt:153-155` « …dernier walk démontré (40 min × 1.25)… », `:170` « Poids porté INCONNU… sac à dos comfortable… », `:341` « …(règle du pack) », `SessionOnDemand.kt:277` « Matériel de la séance : pool… », `:249` « …écartée(s) aujourd'hui : run », `SessionChangeSheet.kt:399` « Budget demandé… estimée par le moteur. »
- **Problème** : l'aperçu ressemble à un journal technique, et la seule information utile (pourquoi 30 min) s'y perd.
- **Décision** : un bloc « À savoir » de trois lignes au plus, écrit par l'Experience à partir des faits.
  1. Base du volume : « 30 min : une durée prudente pour commencer, sans marche enregistrée. » ou « 50 min : un quart de plus que votre dernière marche (40 min, le 12 oct.). »
  2. Écart avec la durée choisie, seulement s'il existe : « Plus courte que vos 45 min : la séance s'arrête à ce que votre historique justifie. » ou « Vous aviez 45 min : environ 3 min de plus. »
  3. Portée d'une confirmation : « Piscine surveillée confirmée pour cette séance seulement ; votre matériel enregistré ne change pas. »
  - Séance prévue remplacée : « « Haut du corps » reste prévue : rien à rattraper. »
  - Sac de marche : « Poids du sac inconnu : commencez léger, au plus 20 % de votre poids, et notez le poids réel à la fin. » ou « Sac : 8 kg, comme votre dernière marche chargée. Notez le poids réel à la fin. »
  - Les noms viennent du catalogue, jamais d'un identifiant. « Démontré » est réservé à une vraie preuve ; sinon : « d'après votre dernière marche enregistrée ».
  - Une phrase inconnue s'affiche une seule fois, en petit : « Le moteur indique : « … » » (ENGINES §2.5, décidé). Le détail du calcul n'apparaît que si `developerDiagnosticsEnabled` est actif.
- **Exécutant** : Claude écrit `OnDemandWords.lines(report)`. Work affiche une seule liste, ce qui supprime le doublon, et remplace les `joinToString` (`:380-385`, `:427-432`) et `:397-402`.

#### CV-SEANCE-3 · P1 · Un refus connu mène à une action (ENGINES §1 et §2.5 : décidé, non appliqué)
- **Où** : `SessionChangeSheet.kt:381-386` empile les refus sans titre ni action. Escalade : toujours refusée (`SessionOnDemand.kt:323-329`) alors que sa puce est active. HYROX : `HyroxPrograms.kt:78`. Types de course sans test : `RunTrainingZones.kt:102`, `RunSessionsOnDemand.kt:100` et `SessionOnDemand.kt:336` disent deux fois la même chose. Durée : `SessionOnDemand.kt:419`. Sortie longue : `RunSessionsOnDemand.kt:223-236`. Séance en cours : `SessionOnDemand.kt:228` (« …la demande à la demande est suspendue… »).
- **Problème** : la solution est écrite mais jamais proposée, et certaines impasses n'apparaissent qu'une fois tout rempli.
- **Décision** : un bloc titré « Pas de séance guidée pour l'instant », avec une phrase et une action. Un refus prévisible se dit dès le choix, sans durée ni « Voir la séance ».

  | Cas | Phrase | Action |
  | --- | --- | --- |
  | Escalade, dès la puce | « L'application n'a pas encore de séances guidées d'escalade. Vous pouvez noter votre séance après l'avoir faite. » | « Noter une séance d'escalade » : formulaire d'activité existant, Escalade présélectionnée, champs vides, rien d'écrit avant « Enregistrer » |
  | Natation, Fractionné | le type n'est pas proposé ; ligne « Fractionné en natation : pas encore proposé. » | — |
  | HYROX sans objectif | « Les séances HYROX suivent votre objectif HYROX. » | « Créer un objectif HYROX » |
  | HYROX sans allure facile | « Il manque votre allure facile actuelle. » | « Renseigner mon allure » |
  | Tempo, seuil, fractionnés, VMA sans test | « Ces séances se calculent avec un test Luc Léger de moins de 28 jours. » Si un Cooper existe, ajouter : « Votre test Cooper reste dans votre historique, mais il ne sert pas encore à calculer des allures. » | « Faire le test Luc Léger » · « Voir une course facile » (change le type et recalcule) |
  | Sortie longue | sous la puce, tant que la condition manque : « après une course de 40 min sans arrêt ». Refus : « La sortie longue s'ouvre après une course d'au moins 40 minutes sans arrêt, confirmée, dans les 28 derniers jours. Votre plus longue course confirmée : 32 min. » | « Voir une course facile » |
  | Durée trop courte | « Cette séance demande au moins 28 min. » | « Voir la séance en 28 min » |
  | Séance déjà en cours | « Une séance est déjà en cours. Terminez-la ou arrêtez-la avant d'en commencer une autre. » | « Reprendre la séance » |
  | Refus inconnu | « Aucune séance compatible pour l'instant : rien n'est inventé, rien n'est à rattraper. » (ENGINES §2.5), puis « Le moteur indique : « … » » en petit (ENGINES §2.5) | — |

  Le moteur reste seul juge : l'Experience associe un refus connu à son action, sans plus. Sur #99, une sortie Outdoor sans pause peut désormais ouvrir la sortie longue. Une course importée de Santé ne le peut toujours pas : la question « couru sans arrêt » est posée à Mistral (CV-MOTEURS-1).
- **Exécutant** : Claude écrit `OnDemandWords.refusal` et la scène SessionSwitch. Work raccorde les actions (formulaire d'activité, Tests physiques, objectif, allure) et précalcule les refus prévisibles par un appel pur, sans écriture.

#### CV-SEANCE-4 · P1 · La piscine surveillée n'est jamais demandée ; le vélo dehors est refusé sans explication
- **Où** : `SessionChangeSheet.kt:283-306` (puce « Accès à un bassin de natation » cachée sous « Choisir le matériel sur place ») ; refus `MultisportOnDemand.kt:322` et `:249` ; `SessionOnDemand.kt:465` ; dans l'Assistant, seuls les mots exacts « piscine surveillée » confirment le bassin (`SessionOnDemandConversation.kt:158-159`).
- **Problème** : la condition de sécurité arrive après coup (« Piscine surveillée obligatoire (règle du pack) ») ; « je vais nager à la piscine » est refusé.
- **Décision** : la confirmation ponctuelle se place juste après le sport, avant la durée.
  - Natation : case « Je nage aujourd'hui dans une piscine surveillée », non cochée par défaut, demandée à chaque séance, même si un bassin est enregistré. Tant qu'elle n'est pas cochée, « Voir la séance » reste désactivé, avec « Cochez la piscine surveillée pour voir la séance. »
  - Vélo : la puce devient « Vélo d'intérieur ». Case « J'ai un vélo d'appartement ou un home-trainer sous la main », précochée seulement si le vélo stationnaire est confirmé dans le matériel. Lien « Pour une sortie dehors : Outdoor », qui ouvre le planificateur en Vélo.
  - Ces confirmations valent pour la séance seulement et n'écrivent rien dans le profil (garantie 47B conservée). « À savoir » les rappelle.
  - Assistant : sans confirmation, la natation devient une question et non un refus : « Nages-tu aujourd'hui dans une piscine surveillée ? ». Un « oui » vaut pour cette conversation seulement.
- **Exécutant** : Claude écrit la scène (étape CONFIRM de CV-SEANCE-7), puis Work la raccorde.

#### CV-SEANCE-5 · P1 · Marche chargée : « poids du corps », puis une saisie qui n'existe pas
- **Où** : l'étape est en charge BODYWEIGHT (`MultisportOnDemand.kt:198-222`), d'où « Charge : poids du corps » (`SessionChange.kt:326`). L'Assistant ajoute « Aucune charge additionnelle présumée » (`SessionOnDemandConversation.kt:377`). La consigne « …saisissez le poids réellement porté à la validation » (`:167-171`) renvoie à une saisie qui n'existe que dans le formulaire d'activité (`Forms.kt:266-268`).
- **Problème** : le poids n'est jamais noté ; la marche chargée suivante repart « inconnue » et Progrès ne peut rien comparer.
- **Décision** :
  - Aperçu : « Charge portée : inconnue, vous la noterez à la fin », ou « Charge portée : 8 kg, votre dernière marche chargée ». Jamais « poids du corps ».
  - À la fin d'une « Marche chargée », dans la confirmation de fin : champ « Poids porté, sac compris (kg) », vide par défaut. « Je ne sais pas » le laisse vide. La valeur va dans `carriedKg` seulement au toucher de « Terminer ».
- **Exécutant** : Work (saisie et écriture dans le champ existant) ; les mots sont ceux ci-dessus.

#### CV-SEANCE-6 · P1 · « Annuler sans enregistrer », puis la séance apparaît dans l'historique
- **Où** : `experience-2027/…/training/TrainingSession.kt:126-133` et `:201-211`, fichier Experience modifié par Work (`8225d4e9`). L'écriture passe par `SessionReducer.kt:287-288` et `:303-331` (ABANDONED), puis `LocalStore.kt:1600-1625`. L'historique affiche « Abandonnée · aucune série faite sur N » (`TrainingHome.kt:94-103`).
- **Problème** : la promesse affichée est fausse, et la personne voit une trace qu'on lui disait ne pas créer.
- **Décision** : la trace reste, car c'est la garantie et l'issue « abandon » est décidée (ActivityOutcome). Seuls les mots changent. On ne passe pas à un autre état (CANCELLED) : cela changerait le sens des données.
  - Bouton d'entrée : toujours « Arrêter la séance ».
  - Sans série validée : titre « Arrêter sans aucune série ? » ; texte « Rien ne sera compté comme réalisé : ni performance, ni fatigue. La séance restera dans l'historique comme « abandonnée » ; vous pourrez l'y supprimer. » ; action « Arrêter sans rien compter ».
  - Avec des séries : TRAINING-2027 §2.6 inchangé ; action « Arrêter et garder les N séries ».
- **Exécutant** : Claude reprend sur sa branche la version Work de `TrainingSession.kt` (`FinishChoice`, `entryFr`) et y applique ces mots. Work importe ensuite cette version sans divergence.

#### CV-SEANCE-7 · P2 · Une seule interface : SessionSwitch2027, étendue (décidé, non appliqué)
- **Où** : `SessionChangeSheet.kt:136-376` est un formulaire de six sections. On y trouve deux rangées « Type » (`:173-204`) et « Séance proposée par le moteur » avant tout calcul (`:186`, `SessionChange.kt:28`). « Autre activité » est désactivée avec un texte sur le moteur (`:165-172`, `SessionChange.kt:24-25`). Le bloc matériel s'affiche pour toutes les disciplines (`:258-316`), et « Avec mon matériel » est proposé sans aucun inventaire (`:268`, `:313`). Les noms sont bruts (`:301`, « Kettlebell · masse d'un objet »). « Garder la séance prévue » dépend de la proposition affichée (`shown`, `:330`), pas de l'existence d'une séance prévue (`:367`).
- **Problème** : la décision HANDOFF-CLAUDE-CHANGER-SEANCE (une question par écran) n'est pas suivie, et chaque nouveau type alourdit le formulaire.
- **Décision** : une question par écran, avec tuiles, fil des réponses et « Garder … » à chaque étape (décidé). Étapes :
  1. Sport : Musculation, Course, Marche, Marche chargée, Vélo d'intérieur, Natation, HYROX, Mobilité, Escalade. « Autre activité » quitte cette feuille.
  2. Pratique, pour la musculation seulement : Musculation · Calisthenics.
  3. Type : course, 7 types ; marche et marche chargée : Endurance, Fractionné, Randonnée vallonnée ; vélo : Endurance, Fractionné ; natation : pas d'étape (endurance seule) ; musculation : Full Body, Haut du corps…
  4. Confirmation ponctuelle, pour la natation et le vélo d'intérieur (CV-SEANCE-4).
  5. Durée : tuiles 20, 30, 45, 60, 90 et « Autre durée ».
  6. Matériel, pour la musculation, la calisthenics et HYROX seulement. Trois tuiles exclusives :
     - « Sans matériel » ;
     - « Mon matériel enregistré » : désactivée, avec la raison « Aucun matériel enregistré », si rien n'est confirmé ;
     - « Choisir sur place » : une liste à cocher sous « Cochez ce que vous avez sous la main pour cette séance. Votre matériel enregistré ne change pas. ». Les noms y sont sans note technique (« Kettlebell »).
  7. Proposition (CV-SEANCE-8).
  - Phrase de tête : « Rien n'est enregistré avant « Commencer ». Votre programme et vos objectifs ne changent pas. »
  - Fermer : « Garder « Haut du corps » » quand une séance est prévue, sinon « Fermer sans commencer ».
- **Exécutant** : Claude étend `SessionSwitch` (étapes PRACTICE, CONFIRM et EQUIPMENT, refus de CV-SEANCE-3) et `SessionSwitch2027`. Work remplace `SessionChangeSheetContent` aux trois entrées (Aujourd'hui, Entraînement, Assistant). Il garde `SessionChangeController`, `guardedWrite`, la revalidation au départ, le jeton et l'empreinte. Cette décision répond aussi à WF-04.

#### CV-SEANCE-8 · P2 · La proposition a son propre aperçu, sa propre durée et ses propres mots
- **Où** : le bloc de proposition (`SessionChangeSheet.kt:379-433`) diffère de l'aperçu `PlanPreview.kt:51-56`. Sa durée vient de `Coach.estimateMinutes` (`:392-399`), alors que l'accueil et Aujourd'hui utilisent `PlanDurations` (`TrainingHome.kt:121`, `TodayComposer.kt:75`). Il affiche « RIR cible : 2 », « Tempo : 3111 » et « Objectif non indiqué » (`SessionChange.kt:323-343`). Il affiche aussi « Charge : Charge inconnue · équipement lat_machine · à saisir après réalisation » (`Model.kt:81`, via `SessionChange.kt:326`), comme `LiveSessionEditor.kt:609`, `MainActivity.kt:1244` et `SessionOnDemandConversation.kt:379`.
- **Problème** : une même séance se lit de deux façons, avec deux durées, et l'aperçu affiche un identifiant technique.
- **Décision** :
  - Carte résumée : titre (CV-SEANCE-1) ; « ≈ 48 min » (`PlanDurations`, décidé en CW-TRAINING-006) ; ligne d'écart (CV-SEANCE-2) ; trois exercices marquants (`Prescriptions.lineFr`) ; « À savoir » ; « Voir la séance complète » (`TrainingPreview2027`, avec partition et « Pourquoi cette séance ? ») ; « Commencer ».
  - Charge inconnue typée, partout : « Charge à choisir sur place (Paire d'haltères) ». En grand : « À choisir » et « sur place · notez la charge utilisée ». Jamais d'identifiant, jamais « inconnue » dans une prescription. La garantie ne change pas : aucun kilo inventé, saisie exigée avant validation.
  - HYROX : les phases D1 viendront avec l'adaptateur de Mistral ; d'ici là, aucune transition n'est dessinée (D1, décidé).
- **Exécutant** : Claude écrit `Prescriptions.loadFr` et `loadParts` pour la charge inconnue typée, avec le nom du matériel, après convergence de domain-model. Claude fait aussi recevoir « À savoir » à `PlanPreviews`. Work remplace le bloc de proposition, puis remplace `Load.label()` par `Prescriptions` aux quatre endroits.

#### CV-SEANCE-9 · P2 · Pendant une séance ouverte, le bouton propose d'en démarrer une autre
- **Où** : `Today2027.kt:472-474` et `TrainingHome2027.kt:103-108` affichent le bouton sans condition.
- **Décision** : appliquer TODAY-2027 §1 : le bouton est masqué et le héros affiche « Reprendre la séance ». Si la feuille est quand même atteinte, depuis l'Assistant, le refus est celui de CV-SEANCE-3.
- **Exécutant** : Work.

#### CV-SEANCE-10 · P2 · Trois boutons, deux feuilles et un même titre
- **Où** : le bouton « Changer ma séance » (`Today2027.kt:473`) ouvre une feuille du même titre (`SessionChangeSheet.kt:137`). La feuille d'appui long porte elle aussi ce titre et renvoie au bouton (`Today2027.kt:355-357`). Entraînement affiche « Choisir une autre séance », suivi d'une phrase qui décrit la feuille (`TrainingHome2027.kt:104-108`). Le repos s'appelle « Pas aujourd'hui » (`SessionChangeSheet.kt:375`) d'un côté, « Me reposer aujourd'hui » (`TodayComposer.kt:254`) de l'autre. Dans le Coach, « Pas aujourd'hui » écarte une proposition (`CoachScreen.kt:157`). « Faire un autre sport » ouvre le formulaire d'activité faite (`TodayInteraction.kt:130`).
- **Problème** : on ne sait plus quel bouton choisit une séance, lequel règle la journée et lequel note une activité.
- **Décision** :
  - Bouton d'ouverture, sur Aujourd'hui et Entraînement : « Changer ma séance » quand une séance est prévue (déjà décidé), « Choisir une séance » sinon. Le titre de la feuille reprend le bouton. La phrase de `TrainingHome2027.kt:108` est retirée.
  - Feuille d'appui long : titre « Réglages d'aujourd'hui », sans phrase de renvoi.
  - Repos : « Me reposer aujourd'hui » et, pour revenir, « Revoir les propositions », partout.
  - Coach : « Écarter pour aujourd'hui ».
  - « Faire un autre sport » devient « Noter une activité déjà faite ». C'est le seul libellé de TODAY §2 qui change.
- **Exécutant** : Claude modifie `TodayComposer.kt`, `Today2027.kt` et `TrainingHome2027.kt` sur sa branche. Work reporte les mots dans `CoachScreen`, et dans la feuille tant que CV-SEANCE-7 n'est pas raccordé.

#### CV-SEANCE-11 · P2 · Assistant : une boucle sur un refus, une arrivée dans Coach, « tu » et « vous » mêlés
- **Où** : `AssistantOnDemand.kt:27`, `:36` et `:40` ; `SessionOnDemandConversation.kt:240`, `:346` et `:398-401` ; `AssistantScreen.kt:347` (`navigate("coach")`).
- **Décision** :
  - Boutons : pour une proposition, « Voir la séance » ; pour une question (discipline ou durée manquante), « Choisir dans la liste », qui ouvre la feuille préremplie ; pour un refus, l'action de CV-SEANCE-3, ou aucun bouton.
  - Texte, au tutoiement de bout en bout : « Je te propose « Course · tempo » : 38 min. Rien n'est enregistré tant que tu n'as pas touché « Commencer ». » Viennent ensuite les lignes « À savoir », sans le mot « moteur ».
  - Après « Commencer », la séance vivante s'ouvre ; « Retour » ramène à la conversation, intacte.
- **Exécutant** : Claude écrit les phrases (`OnDemandWords`, au tutoiement). Work remplace l'action unique « Voir et préparer cette séance » (`AssistantOnDemand.kt:27`, servie aux trois cas) par une action par cas, et `navigate("coach")` (`AssistantScreen.kt:347`) par l'ouverture de la séance vivante.

#### CV-SEANCE-12 · P2 · Erreurs techniques ou trompeuses au départ
- **Où** : `SessionChange.kt:226` (message d'exception brut) ; `:218`, `:380` et `:392` (« Consultez à nouveau ») ; `AppModel.kt:865`, `:892` et `:935` (« Séance enregistrée ; service de fond indisponible. ») ; proposition retirée sans phrase (`SessionChangeSheet.kt:122-127`).
- **Décision** :
  - Calcul en échec : « Le calcul de la séance n'a pas abouti. Rien n'est enregistré. » et « Réessayer ».
  - Données changées : « Vos données ont changé depuis l'affichage (douleur, matériel ou séance en cours). Rien n'est enregistré. » et « Recalculer la séance ». Cette phrase remplace aussi une proposition retirée.
  - Départ sans service : « Séance commencée. La notification de séance n'a pas pu s'afficher : le chrono continue dans l'application. »
  - Le détail technique reste au diagnostic.
- **Exécutant** : Work.

### 3.2 TESTS : tests physiques et première évaluation

#### CV-TESTS-1 · P1 · Programmes → « Passer le test » mène à une impasse (WF-02 corrigé à moitié)
- **Où** : `BenchmarkScreens.kt:32-36` ouvre le protocole, mais la première évaluation n'apparaît que dans la liste (`:57-65`). Le protocole affiche « Dose spécifique inconnue… » (`:175-177`) et le refus de `BenchmarkEngine.kt:53-54`, avec « Commencer la préparation » désactivé. La liste dit « …accessibles depuis Aujourd'hui. » (`:72-74`).
- **Décision** :
  - Sans repère (`planning.reference == null`), le formulaire du protocole est masqué. À sa place : titre « D'abord, un repère facile » ; texte « Ce test se prépare à partir d'une prise de repères de moins de 7 jours : deux séries faciles, sans aller à l'échec. » ; bouton principal « Faire ma première prise de repères ». Ce bouton ouvre sur place `FirstPullupAssessment`, déplié et réutilisé, pas recopié.
  - Test sans première évaluation guidée : « Aucune prise de repères guidée n'existe encore pour ce test. Une séance facile qui contient cet exercice, avec deux séries complètes et une technique confirmée, en tient lieu. »
  - La liste dit : « Les tests maximaux sont espacés et se préparent à partir d'un repère facile récent. »
  - La carte « Première évaluation » disparaît dès qu'un repère valide ou un résultat `pullup_max` existe.
  - Les gardes ne changent pas.
- **Exécutant** : Work, avec un test Robolectric : Programmes → Tractions → Passer le test → bouton actif.

#### CV-TESTS-2 · P1 · La consigne exige des centimètres (WF-01, toujours présent)
- **Où** : `content/…/base-fr.json:14641` : « Décrire la barre et la largeur de prise en cm. Aucun lest dans ce profil. » C'est l'aide du champ obligatoire « Conditions à reproduire » (`BenchmarkScreens.kt:147-152`). Le même écran dit pourtant « sans mesure obligatoire en centimètres » (`FirstPullupAssessment.kt:22`).
- **Décision** :
  - Nouvelle aide : « Décrivez la barre et votre prise : rapprochée, largeur d'épaules ou plus large que les épaules. Les centimètres sont facultatifs. Sans lest. »
  - Le champ est prérempli avec la prise de la dernière prise de repères (« Prise : plus large que les épaules »). La personne peut la modifier et c'est elle qui valide.
- **Exécutant** : Work, qui importe aussi le contre-test `pullupInstructionsMustNotRequireCentimetresForOrdinaryGripDescription` de `58894863`. Coordination : la copie du catalogue au Lab Mistral.

#### CV-TESTS-3 · P1 · Rien ne dit si la prise de repères ouvre le test
- **Où** : `FirstAssessment.kt:163` (« …le test standardisé (pullup_max) devient abordable… ») promet un déblocage. Le verrou réel est ailleurs (`BenchmarkEngine.kt:7-19`, `WorkReference.kt:39-44` : repos réel ≤ 120 s, technique confirmée sur chaque série). `StrictTestGate` (`:189-225`) n'est appelé par aucun écran.
- **Décision** : le bilan de la prise de repères affiche une ligne.
  - Repère retenu : « Repère retenu : vous pouvez préparer le test de tractions jusqu'au 25 octobre. »
  - Repère non retenu : « Repère non retenu : repos plus long que prévu. Refaites la prise de repères pour préparer le test. » La raison vient du moteur.
  - Jamais d'identifiant de protocole à l'écran.
- **Exécutant** : Claude ajoute la ligne au bilan (`TrainingReport`). Work y branche `BenchmarkPlanning.reference`, abandonne la promesse fondée sur `StrictTestGate` et ajoute un test du chaînage, JVM et Robolectric.

#### CV-TESTS-4 · P1 · Une exécution « non stricte » est écrite sans avoir été déclarée
- **Où** : `FirstPullupAssessment.kt:17` (`strict = false` par défaut), `:31`, `:37` et `:47`, puis `FirstAssessment.kt:65-66`, écrit au journal par `AppModel.kt:883-891`.
- **Problème** : c'est une faute de provenance, contraire à TRAINING §2.5.
- **Décision** :
  - Deux choix exclusifs, sans choix par défaut, sous « Votre exécution » : « Stricte, sans élan » et « Avec de l'élan ».
  - « Commencer la prise de repères » n'apparaît qu'une fois choisies la barre, la prise et l'exécution.
  - Le texte écrit dit « Technique prévue : stricte » ou « Technique prévue : avec élan ».
- **Exécutant** : Work ; texte du moteur : CV-MOTEURS-1.

#### CV-TESTS-5 · P2 · La carte de première évaluation répète tout
- **Où** : `FirstPullupAssessment.kt:41-45` affiche deux fois la charge et le repos (« · poids du corps · repos 2 min · poids du corps · repos 120 s »). Elle reprend aussi les majuscules du moteur, « (pullup_max) » et les raisons en double.
- **Décision** :
  - Titre « Première évaluation de tractions », puis « Une prise de repères facile, pas un test au maximum. »
  - Les trois choix (barre, prise, exécution), puis « Voir la séance ». Ce bouton ouvre `TrainingPreview2027` : prescriptions par `Prescriptions.of`, raisons une seule fois sous « Pourquoi cette séance ? », et « Commencer la prise de repères ».
  - « Validez seulement les répétitions faites. » reste.
- **Exécutant** : Work. Coordination : Mistral écrit « Ce n'est pas un test maximal : arrêtez chaque série dès que la technique change. »

#### CV-TESTS-6 · P2 · Le retour ne ramène pas à Programmes
- **Où** : `BenchmarkScreens.kt:54-56`.
- **Décision** : quand l'écran a été ouvert par une demande, l'action du haut est « Retour à Programmes », et « Tous les tests » devient un lien secondaire sous le titre du protocole.
- **Exécutant** : Work.

#### CV-TESTS-7 · P2 · Ni garde de non-régression, ni recette sur le chemin naturel
- **Où** : les tests `WorkFunctionalQualificationTest`, `WorkFunctionalPersistenceTest` et `WorkGoalChoiceJourneyTest` sont absents de la branche Work (`58894863` seulement). La recette 0.48 suit un autre chemin, et son §6 est faux depuis l'enregistrement Outdoor (`RECETTE-CONVERGENCE-PREVIEW.md`).
- **Décision** :
  - Work importe le contre-test WF-01 et `WorkFunctionalPersistenceTest`, plus les tests de CV-TESTS-1 et CV-TESTS-3. `WorkGoalChoiceJourneyTest` est abandonné, car déjà couvert.
  - Recette de la prochaine bêta autorisée : « Programmes → Tractions → Passer le test : la première prise de repères est proposée sur place ; aucune mesure en centimètres n'est demandée » ; « Faire la prise de repères, revenir au test : le bilan dit si le repère est retenu » ; « Arrêter une séance sans série : l'historique la montre abandonnée, comme annoncé ». Réécrire le §6.
- **Exécutant** : Work. Pas de CI complète ni d'APK pour ce lot.

### 3.3 OUTDOOR : parcours, enregistrement, page sortie

#### CV-OUTDOOR-1 · P1 · Une seule entrée : « Commencer »
- **Où** : la carte d'enregistrement occupe la tête du volet « Tracer un parcours » (`RoutePlanner.kt:368-369`, `:996`, `:1003`), avec « Enregistrer cette sortie » (`OutdoorRecordingPanel.kt:133`). « Suivre ce parcours » se trouve plus bas, suivi de « Aucun recalcul ou enregistrement GPS automatique. » (`RoutePlanner.kt:491-493`). La coque V2 n'est jamais appelée (`OutdoorShell2027.kt:235`, `:273` ; `OutdoorMap2027.kt:487`). Le hors ligne apparaît deux fois (`RoutePlanner.kt:457` et `:964`).
- **Problème** : suivre le tracé n'enregistre rien et la page sortie ne propose pas d'enregistrer. On peut parcourir 10 km et ne rien retrouver.
- **Décision** :
  - Parcours choisi : `RouteSummary2027` en tête, puis l'ordre de §7, puis la barre fixe `OutdoorRouteActions2027`, visible même panneau réduit : « Télécharger » (secondaire) et « Commencer » (principal). Pendant une sortie, « Commencer » devient « Revenir à la sortie ».
  - Sans parcours : « Démarrer une sortie », à côté de « Tracer un parcours ».
  - Les deux ouvrent la même feuille, « Commencer la sortie » :
    1. Type : Marche · Randonnée · Course · Trail · Vélo · VTT · Vélo longue distance, présélectionné d'après le mode du parcours ;
    2. le texte de consentement de CV-OUTDOOR-7 ;
    3. « Annuler » · « Suivre sans enregistrer » (seulement avec un parcours) · « Enregistrer » (principal).
  - « Enregistrer » enchaîne le consentement, les autorisations Android, le démarrage du service, puis ouvre la page sortie.
  - Composition d'un parcours : `OutdoorPlanBody2027` avec « Calculer le parcours ». Le hors ligne n'apparaît qu'une fois. La carte d'enregistrement quitte les volets, et la phrase de `RoutePlanner.kt:330` est supprimée.
- **Exécutant** : Claude écrit la feuille « Commencer la sortie » ; Work fait le raccord.

#### CV-OUTDOOR-2 · P1 · La page sortie ne dit pas qu'on enregistre et se vide à la fin
- **Où** : toute la carte d'enregistrement est insérée après le profil (`RoutePlanner.kt:352-354`, `OutdoorRoute2027.kt:424`). Le bouton plein dit « Quitter le guidage », pour un guidage qui n'existe pas (`:426`). La page affiche « Position projetée sur le tracé ; distance parcourue non mesurée. » au-dessus de « Distance mesurée » (`OutdoorOuting.kt:56`). L'emplacement est vide à FINISHED (`RoutePlanner.kt:352`), donc « Ajouter au journal sportif » disparaît de la page. Une sortie sans parcours n'a pas de page (`:73-75`). Que « Pause » se retrouve sous le pli est déduit du code ; une capture à 360 dp doit le confirmer.
- **Décision** :
  - La scène reçoit `recording: OutingRecordingLine?`. Sous le titre, une ligne d'état : « Enregistrement · 2,4 km mesurés · 18 min écoulées », « En pause · rien n'est mesuré » ou « Enregistrement interrompu · dernière mesure à 10:42 ».
  - Une barre fixe, hors du défilement : en cours, « Pause » (principal) · « Terminer » ; en pause ou interrompu, « Reprendre » (principal) · « Terminer ».
  - Dans le défilement : « Voir le parcours » (décidé en §6) et « Ne plus suivre le tracé », avec « L'enregistrement continue. ». Ce bouton remplace « Quitter le guidage ». Sans enregistrement, « Arrêter le suivi » reste. « Arrêter le guidage » est réservé à G53 (PLANNING-GUIDANCE §B.3).
  - Pendant un enregistrement, la phrase « distance parcourue non mesurée » disparaît. Sans enregistrement, la page dit « Cette sortie n'est pas enregistrée. » et propose « Enregistrer ».
  - À FINISHED, la page garde « Après la sortie » (CW-OUTDOOR-005 §1.2) jusqu'à ce qu'on la quitte. Si on la quitte sans ajouter, le planificateur rouvre ce bloc en tête avec « Pas encore dans votre journal sportif. »
  - Sortie sans parcours : même page, surtitre « Marche libre », titre « 2,4 km mesurés », sans profil ni barre de position.
  - Le titre de carte, le sous-titre, la note de sauvegarde et l'historique ne sont plus insérés dans la page.
- **Exécutant** : Claude reprend `OutdoorRoute2027.kt` depuis la version Work. Il fusionne les deux signatures (`recordingControls` côté Work ; `guidance` et `returnToStart` côté Claude, D3) et ajoute la scène. Work raccorde ensuite l'état du runtime.

#### CV-OUTDOOR-3 · P1 · Hors d'Outdoor, rien ne signale une sortie en cours, en pause ou interrompue
- **Où** : `MainActivity.kt:605-613` (barre de reprise réservée aux séances) ; la notification ouvre `MainActivity` sans destination (`OutdoorRecordingService.kt:135`) ; un arrêt par le système passe sans avis (`:145-149`).
- **Décision** :
  - La barre de reprise couvre aussi les sorties : « Sortie en cours · 2,4 km · 18 min », « Sortie en pause · touchez pour reprendre », « Sortie interrompue · dernière mesure à 10:42 · reprendre ou terminer ». Un toucher ouvre la page sortie.
  - Sur la carte Outdoor : `OutdoorNotice2027`, « Sortie en cours · 2,4 km », avec « Ouvrir ».
  - Le toucher de la notification ouvre la page sortie.
  - Après un arrêt non propre, un avis non permanent : « Enregistrement arrêté par le téléphone », suivi de « Dernière mesure à 10:42. Ouvrez pour reprendre ou terminer. ».
- **Exécutant** : Claude étend `LiveSessionBar2027.kt` ; Work fait le raccord. Work mesure aussi le coût en batterie de la mise à jour.

#### CV-OUTDOOR-4 · P1 · Côté Claude, une position sur le tracé passe pour une distance faite
- **Où** : branche Claude, `experience-2027/…/outdoor/OutdoorRoute.kt:165` (« Fait … · reste ${km(remainingM ?: 0.0)} ») et `OutdoorOuting.kt:45-46` (« Fait », « Avancement »). Work l'a corrigé dans sa copie (`OutdoorRoute.kt:171-173`, `OutdoorOuting.kt:45-56`).
- **Décision** : la correction de Work est adoptée.
  - Ligne de suivi : « Au km 2,1 du tracé · reste 4,3 km ». Reste inconnu : « Au km 2,1 du tracé · reste inconnu (tracé interrompu plus loin) ».
  - Page sortie : le titre « Reste 4,3 km » ne change pas. La mesure devient « Repère · km 2,1 du tracé ». « Position relative » est supprimée, la barre la porte déjà (TalkBack : « Position dans le tracé, 33 % »).
  - Détail sans enregistrement : « Votre position sur le tracé. Cette sortie n'est pas enregistrée. ». Avec enregistrement, pas de phrase (CV-OUTDOOR-2).
  - OUTDOOR-2027 §1 et §6 sont réécrits : « Fait » est réservé à une distance mesurée par un enregistrement. WC-OUTDOOR-POSITION-001 est inscrit comme répondu.
- **Exécutant** : Claude.

#### CV-OUTDOOR-5 · P1 · « Avant de partir » donne une heure limite sur une durée incertaine
- **Où** : `experience-2027/…/outdoor/OutdoorPreparation.kt:97` et `:124-141`, sur les deux branches. `PrepInputs` est construit sans `planReading` (`RoutePlanner.kt:510`). Les gardes de durée (`RouteDuration.kt:41-53`) renvoient une durée nulle même quand l'allure est saisie.
- **Problème** : la personne lit « renseignez votre allure » alors qu'elle l'a déjà fait. Une durée « hors relief » donne aussi une heure de départ limite, coche verte comprise : c'est un sujet de sécurité.
- **Décision** : le composant lumière reçoit la valeur de durée avec sa nature et sa cause.
  - Durée justifiée : texte actuel, avec « ≈ ».
  - Durée incertaine : état ATTENTION, « Durée approximative (≈ 8 h, sans la montée) : impossible de dire à quelle heure vous finirez. Coucher du soleil à 18:52. ». Jamais « partez avant ».
  - Durée non calculable, selon la cause :
    - allure absente : texte actuel, avec « Renseigner l'allure » ;
    - montée trop forte : « Durée non estimée : la montée compte trop pour une allure de plat. », avec « Estimer en marche », qui passe en Marche et recalcule ;
    - relief inconnu ou tracé discontinu : « Durée non estimée : relief inconnu sur ce tracé. », sans action.
- **Exécutant** : Claude modifie `OutdoorPreparation`. Work passe `planReading` dans `PrepInputs`.

#### CV-OUTDOOR-6 · P1 · Les faits du parcours effacent l'incertitude et parlent comme un laboratoire
- **Où** : `experience-2027/…/outdoor/OutdoorRoute.kt:106-112`, dans la copie Work. La distance ignore sa nature (`:108`). Le dénivelé de G49 remplace `ascentFact` dès qu'il existe (`:109`), avec des notes comme « Hystérésis de 3 m… » (`OutingFigures.kt:102`) ou « Somme des cordes reçues… » (`:80`). La durée est affichée sans « ≈ » et à la seconde (`:110-112`). La phrase de mode reste en permanence sous les puces (`RoutePlanner.kt:393-394`, `OutdoorUse.kt:118-129`), et les notes « Durée indicative… » sont répétées (`RoutePlanner.kt:530`).
- **Problème** : une distance tracée en ligne droite s'affiche comme mesurée, et la même durée est expliquée trois fois en jargon.
- **Décision** : `RouteFigures.figureFr(figure, cause)` donne une valeur et une note, utilisées par les faits, « Avant de partir », les tronçons du roadbook et l'heure d'arrivée.
  - Distance mesurée : « 12,4 km ». Incertaine : « ≈ 12,4 km » et « une portion est tracée en ligne droite : la distance réelle peut être plus longue ».
  - Dénivelé : OUTDOOR-2027 §1 fait foi. Avec profil, on garde `ascentFact` (« au moins 210 m · relief connu sur 77 % »). La valeur de G49 ne sert que sans profil : « 245 m · estimé par la source, sans profil détaillé ».
  - Durée justifiée : « ≈ 3 h 10 » et « marche : 4 km/h et 1 min par 10 m de montée, pauses non comprises ». Incertaine : « ≈ 1 h 05 » et « d'après votre allure, sans la montée ». Non calculable : « non estimée » et la cause de CV-OUTDOOR-5. Les durées sont arrondies à 5 min, jamais en secondes.
  - Ne s'affichent jamais : « hystérésis », « corde », « levé », « bannit », « géométrie trop lâche ».
  - La phrase de mode sous les puces est supprimée (aucune phrase ne décrit l'interface). Les notes de route « Durée indicative… » et « Repère… » passent au diagnostic.
- **Exécutant** : Claude écrit `RouteFigures.kt` et adapte `OutdoorRoute.kt` à partir de la version Work. Work raccorde `planReading`.

#### CV-OUTDOOR-7 · P2 · Un lexique pour savoir ce qui est gardé
- **Où** : `OutdoorRecordingPanel.kt:259` (« journal privé chiffré », « Le suivi peut continuer écran fermé ») ; `:117` (« Journal illisible ») ; `:194` (« journal conservé ») ; `:256` (« journal source ») ; `:127` (« Activité libre ») ; `:137` (« Activité terminée ») ; `:255` (« Terminer cette activité ? ») ; `OutdoorRecordingRuntime.kt:148` ; `RoutePlanner.kt:1143`.
- **Problème** : « suivi » désigne deux choses (voir sa position, enregistrer), et « journal » aussi (stockage GPS, journal sportif). La personne ne sait pas ce qui reste.
- **Décision** : le lexique est inscrit dans OUTDOOR-2027.
  - « Enregistrer » : mesurer et garder la trace. « Suivre le tracé » : voir sa position, rien n'est gardé. « Guidage » : réservé à G53.
  - « Journal » : le journal sportif seulement. « Tracé » désigne le prévu, « trace » le réalisé.
  - Dans Outdoor, l'objet est une « sortie » et sa « trace GPS ». Elle ne devient une « activité » qu'au journal.

  Textes :
  - Consentement : « Enregistrer cette sortie ? », puis « Vos positions sont gardées dans la trace de cette sortie, chiffrée sur ce téléphone. L'enregistrement continue écran éteint, avec une notification. Android peut l'arrêter : ce qui manque n'est jamais inventé. Pause et fin à tout moment. », boutons « Annuler » · « Enregistrer ».
  - Fin : « Terminer la sortie ? », « Ce qui a été mesuré est gardé. Une sortie terminée ne peut plus être reprise. Ensuite, vous pourrez l'ajouter à votre journal sportif. », boutons « Continuer » · « Terminer ».
  - « Sortie libre » remplace « Activité libre », et « Sortie terminée » remplace « Activité terminée ».
  - « Traces illisibles : rien n'a été remplacé ni effacé. » ; « Terminez la sortie avant de supprimer sa trace. ».
  - À la ligne 1143, deux lignes : « Ma position : seulement écran Outdoor ouvert. » et « Enregistrement d'une sortie : continue écran éteint, avec une notification. ».
  - « Confirmer » n'est plus jamais un bouton : le bouton porte le verbe de l'action.
- **Exécutant** : Claude met OUTDOOR-2027 à jour ; Work reporte les textes.

#### CV-OUTDOOR-8 · P2 · Pause, reprise et interruption : messages exacts mais techniques
- **Où** : `OutdoorRecordingPanel.kt:137` ; la reprise réutilise le titre de départ (`:151`, `:255`) ; `:120`, `:58` ; `OutdoorRecordingService.kt:49`, `:60`, `:72` et `:112-113`. En pause, la page sortie affiche « En attente d'une position… » (`RoutePlanner.kt:65`, `OutdoorRoute.kt:166`).
- **Décision** :
  - Pause : « En pause · rien n'est mesuré », puis « La position n'est plus lue. À la reprise, la trace repart d'où vous serez, sans ligne droite. ». La page sortie est titrée « En pause ».
  - Reprise : « Reprendre l'enregistrement ? », « Les positions seront de nouveau gardées dans la trace de cette sortie. », boutons « Annuler » · « Reprendre ».
  - Interruption : « Enregistrement interrompu · dernière mesure à 10:42 », puis « Le téléphone a arrêté l'enregistrement. Ce qui a été mesuré est gardé ; la période sans mesure restera un trou. », boutons « Reprendre » · « Terminer la sortie ».
  - Signal perdu : « Signal GPS perdu · dernière position il y a 1 min » (même ligne que PLANNING-GUIDANCE §B.2), puis « Rien n'est mesuré tant qu'il ne revient pas. ».
  - Localisation coupée : « Localisation désactivée sur le téléphone : réactivez-la pour continuer. » et « Réglages de localisation ».
  - Recherche : « Recherche du signal GPS… ».
  - Écriture impossible : « Écriture impossible : l'enregistrement s'est arrêté. Ce qui était déjà gardé est conservé. ».
  - Démarrage refusé : « Android a refusé de lancer l'enregistrement. Gardez l'application ouverte et touchez Reprendre. ».
  - Sans réponse : « Pas de réponse de l'enregistrement : vérifiez l'état ci-dessus avant de réessayer. ».
- **Exécutant** : Work, avec les mots ci-dessus.

#### CV-OUTDOOR-9 · P2 · Notification d'écran verrouillé (D3 : décidé, non appliqué)
- **Où** : `OutdoorRecordingService.kt:134-141`. Le titre est « Enregistrement Outdoor en cours », le texte « Mesures conservées sur cet appareil ». « Terminer » agit sans confirmation, et la notification ne propose ni « Reprendre » ni « Ouvrir ».
- **Décision** : appliquer D3 §4 et §5.
  - En cours : « Sortie en cours », « 2,4 km mesurés · départ 07:42 », actions « Pause » et « Ouvrir ».
  - En pause : « Sortie en pause », « Ouvrez l'application pour reprendre. », action « Ouvrir ». Écart assumé à D3 §5 (« Reprendre ») pour l'enregistrement seulement : une reprise passe par le consentement visible (`OutdoorRecordingService.kt:31`, garantie Work) ; le guidage G53 le garde.
  - « Terminer » quitte la notification : la fin se fait dans l'application, avec confirmation.
  - Signal perdu depuis plus de 60 s : une vibration douce, une seule fois (D3 §4), et « Signal GPS perdu : la trace aura un trou ».
- **Exécutant** : Work (D3 déjà relayé à Cursor en CW-DESIGN-008/009 : le raccord du service d'enregistrement revient à Work). Mesure : fréquence de mise à jour, au plus toutes les 30 s, et coût en batterie.

#### CV-OUTDOOR-10 · P2 · Autorisations refusées ou approximatives
- **Où** : `OutdoorRecordingPanel.kt:61-74`, `:64` (refus sans aucune action) ; `OutdoorRecordingService.kt:24-25` (la position approximative suffit à démarrer). Sur #99, deux textes de plus : « Localisation non autorisée : aucun démarrage. » et « Android a refusé le service de localisation. Reprenez depuis l'application visible. » (`OutdoorRecordingService.kt:38`, `:40` #99) : mêmes remplacements (ci-dessous et CV-OUTDOOR-8).
- **Décision** :
  - Refus : « Localisation refusée : aucun enregistrement n'a démarré. » et « Ouvrir les réglages ».
  - Position approximative, avant le démarrage : « Position approximative : la trace sera trop imprécise pour mesurer la distance. », boutons « Autoriser la position exacte » · « Enregistrer quand même ».
  - Notification refusée : « Notifications refusées : l'enregistrement continue, mais n'apparaîtra pas sur l'écran verrouillé. ».
- **Exécutant** : Work.

#### CV-OUTDOOR-11 · P1 · La trace mesurée n'est jamais dessinée ; « Consulter la trace source » ouvre une carte nue
- **Où** : `MainActivity.kt:1060-1062` (`inspect` puis `showRoutes(null)`) ; `Forms.kt:247` ; `RoutePlanner.kt:296-302` (seul le tracé prévu est dessiné) ; le retour ramène à l'onglet d'origine (`MainActivity.kt:329-335`).
- **Décision** :
  - Le lien, renommé « Consulter la trace GPS » (CV-JOURNAL-7), ouvre Outdoor sur cette sortie : panneau à moitié, titre « Marche du sam. 18 oct. », récapitulatif de CV-JOURNAL-8.
  - La carte dessine la trace mesurée : segments jamais reliés entre pauses et pertes de signal, positions écartées absentes, cadrage sur la trace. Si le tracé prévu est visible aussi, une légende distingue « Trace mesurée » et « Tracé prévu ».
  - Les fonds en ligne restent en pause, comme pendant un enregistrement. « Retour » ramène à la fiche.
  - Pendant une sortie, la trace en cours se dessine de la même façon.
- **Exécutant** : Work. Mesure : GPU MapLibre sur Galaxy.

#### CV-OUTDOOR-12 · P2 · Export GPX vide possible ; un même nom pour tous les fichiers
- **Où** : `OutdoorRecordingPanel.kt:179` (« programme-sport-trace-enregistree.gpx », proposé même sans position) et `:83` (« ruptures conservées ») ; `RecordedGpx.kt:20-24` (aucun `<name>`) ; `:210` (« programme-sport-trace.psoutdoor »).
- **Décision** :
  - Le bouton n'apparaît qu'avec au moins un segment. Sinon : « Aucune position retenue : rien à exporter. ».
  - Noms de fichiers : « programme-sport-trace-2026-10-18-0742-marche.gpx » et « … .psoutdoor », sans lieu ni nom de parcours.
  - Balise `<name>` : « Marche · 18 oct. 2026 ».
  - Message : « Trace GPX exportée. Pauses et pertes de signal y restent des coupures. ».
- **Exécutant** : Work.

#### CV-OUTDOOR-13 · P2 · Le roadbook (G54, branche Grok) n'a aucune décision Experience
- **Où** : `origin/grok/outdoor-android-2027`, fichier `OutdoorGuidancePanel.kt:67-106` (« Roadbook », heures d'arrivée chaînées même sur un temps incertain, `Roadbook.kt:266-267`, `:360-362`).
- **Décision** :
  - Le mot « Roadbook » n'apparaît pas. Avant la sortie, la section s'appelle « Étapes et pauses » et se trouve dans « Avant de partir ». Chaque étape donne un nom, « à 12,4 km », puis « ≈ 14:30 » seulement si tous les temps jusqu'à ce point sont justifiés ; sinon « heure non estimée ». Les tronçons se disent par `RouteFigures` (CV-OUTDOOR-6).
  - Pendant la sortie, seule la ligne « Ensuite : étape Fontaine » du bandeau haut (PLANNING-GUIDANCE §B.1).
  - « Ajouter une pause ici » et « Ajouter un ravitaillement ici » se trouvent dans les commandes en pause, avec un reçu « Pause ajoutée » et « Annuler » (D6).
  - L'effacement s'appelle « Effacer les étapes de ce parcours », avec sa confirmation actuelle.
- **Exécutant** : Claude écrit `OutdoorStages2027`. Codex (CW-GUIDANCE-001) raccorde le runtime de Grok.

#### CV-OUTDOOR-14 · P1 · Une seule surface de guidage
- **Où** : `origin/grok/outdoor-android-2027`, `OutdoorGuidancePanel.kt:35-64` : panneau sous la carte, manœuvre recomposée (`:108-129`), arrivée à la seconde (`:52`), arrêt sans confirmation (`:59-60`).
- **Décision** : PLANNING-GUIDANCE §B fait foi, sans rien ajouter. `OutdoorGuidancePanel` reste un banc de test et n'est pas monté dans le produit. Le runtime de Grok est gardé comme capacité (synthèse vocale, retour haptique, stockage chiffré, reprise) et alimente `GuidanceInput2027`.
- **Exécutant** : Codex (CW-GUIDANCE-001). La coordination prévient Grok.

#### CV-OUTDOOR-15 · P2 · Zones hors ligne d'un long parcours : jargon, et « trace » pour le tracé
- **Où** : `OfflineMapPanel.kt:25`, `:35-36` (« extraits », « sections », « Échantillon de 20 objets par couche et section », « Mio »), `:62`, `:63` (« Trace : incluse »), `:66-67` (« Ouvrir la trace du paquet ») ; refus `OfflineMapGeometry.kt:68` (« 128 sections maximum »). Couverture par sections assemblée en `cab0c601`, sans décision Experience.
- **Problème** : on ne sait pas ce qui restera visible sans réseau, et « trace » y désigne le tracé prévu, contre le lexique de CV-OUTDOOR-7.
- **Décision** :
  - Couverture : « Carte gardée sur {marge} de chaque côté du tracé. Plus loin, la carte peut manquer sans réseau. » La bordure dessinée reste la preuve de couverture (règle Work).
  - Estimation : « Environ 38 Mo à télécharger, 24 Mo gardés sur ce téléphone. » Le détail par couche reste derrière « Voir les couches ». Jamais à l'écran : « extraits », « échantillon », « section », « paquet », « Mio ».
  - « Tracé du parcours : inclus » ; « Ouvrir le tracé de cette zone ».
  - Refus : « Parcours trop long pour une seule zone hors ligne : rien n'a été téléchargé. Préparez-le en plusieurs parcours. »
- **Exécutant** : Work, avec ces mots ; Claude inscrit la ligne au lexique d'OUTDOOR-2027 (CV-OUTDOOR-7).

### 3.4 JOURNAL : Outdoor → journal sportif, fiche, Progrès, Coach, sauvegardes

#### CV-JOURNAL-1 · P1 · Supprimer une sortie jamais ajoutée efface tout, sans le dire
- **Où** : le sous-texte du groupe « Trace GPS » est conditionné, ce qui est conforme (`OutdoorRecordingPanel.kt:182`). Mais le dialogue est le même dans tous les états (`:255-258` : « Cette suppression retire définitivement les échantillons et événements GPS sur cet appareil. Le journal sportif n'est pas modifié. Toute activité liée indiquera une trace indisponible. »), avec le bouton « Confirmer » (`:265`). La suppression efface le fichier entier (`OutingStore.kt:106`). Le contrat de Claude (CW-OUTDOOR-005 §2) a le même défaut.
- **Problème** : pour une sortie hors du journal, distance, durée et trace disparaissent sans qu'aucun texte le dise.
- **Décision** : trois variantes, selon l'état du journal.
  - **Pas au journal** : bouton « Supprimer la sortie ». Dialogue « Supprimer cette sortie ? » : « Elle n'est pas dans votre journal sportif : distance, durée et trace GPS seront effacées de ce téléphone. Seul un fichier de sauvegarde de cette trace permettrait de la restaurer. » (pas de « définitivement » : CV-COMMUN-2), boutons « Annuler » · « Supprimer la sortie ». Dessous, le lien « Ajouter d'abord au journal sportif ».
  - **Au journal** : « Supprimer la trace GPS », avec le sous-texte de `:182`. Dialogue « Supprimer la trace GPS ? » : « Seuls les points GPS sont effacés de ce téléphone. Votre activité reste au journal ; sa fiche dira « Trace GPS absente de cet appareil ». », boutons « Annuler » · « Supprimer la trace ».
  - **Retirée du journal** : « Supprimer la trace GPS ». Texte : « Cette sortie n'est plus dans votre journal : supprimer la trace efface tout ce qu'il en reste sur ce téléphone. »
- **Exécutant** : Claude corrige OUTDOOR-JOURNAL-EXPERIENCE §2 ; Work choisit la variante d'après `journalReceipt`.

#### CV-JOURNAL-2 · P1 · On confirme l'ajout sans voir ce qui sera écrit ; « Marche » devient « hike »
- **Où** :
  - le dialogue ne montre aucune valeur (`OutdoorRecordingPanel.kt:237`) ;
  - un parcours Marche devient HIKE (`:55`), et les disciplines sont cachées en « Sortie préparée » (`:127-128`) ;
  - « hike » est écrit au journal (`OutdoorJournal.kt:63`, #99 `:70`), alors que la table `MainActivity.kt:42-53` ne connaît pas ce mot : le journal (`Screens.kt:159`, `:171`), la fiche, le champ « Discipline » (`Forms.kt:256`) et Aujourd'hui (`Today2027.kt:191`) affichent donc « hike » ;
  - un candidat doit avoir le même sport (`OutdoorJournal.kt:98`) ;
  - le Coach ne connaît pas `hike` (`Engine.kt:75`).
- **Problème** : on confirme une écriture qu'on ne voit pas, et la marche de Samsung du même moment n'est pas proposée au rapprochement : un doublon arrive dans Progrès.
- **Décision** :
  - En tête du dialogue : « Sera ajouté : Marche · sam. 18 oct., 07:42 · 5,2 km · durée totale 1 h 12 min ». Une valeur absente se dit : « distance non mesurée ».
  - Correspondance : Marche → Marche, Course → Course, Vélo → Vélo. En « Sortie préparée », les puces de discipline restent visibles et présélectionnées (CV-OUTDOOR-1).
  - Une seule table de noms (CV-COMMUN-4) : « Randonnée » pour hike.
  - Un candidat de la même famille (marche et randonnée, course et trail, vélo et VTT) à ±10 min apparaît avec « Discipline différente : corrigez l'une des deux pour les rapprocher ». Aucune fusion n'est faite.
  - La randonnée au Coach : CV-MOTEURS-1.
- **Exécutant** : Work ; Claude fournit la table.

#### CV-JOURNAL-3 · P1 · L'heure d'une sortie est fausse : le fuseau est « UTC »
- **Où** : `OutdoorJournal.kt:66` (#99 `:73`) : `Activity(…, "UTC", …)`. L'affichage passe par `ProgressUniverse.kt:95`, `Screens.kt:163` et `ProductActivityVisuals.kt:166` (« Habituel · UTC »). Le formulaire affiche aussi l'identifiant du fuseau (`Forms.kt:258`, « Fuseau : Europe/Paris »).
- **Problème** : une sortie partie à 07:42 à Paris s'affiche 05:42. Près de minuit, elle tombe un autre jour que dans le calendrier.
- **Décision** :
  - Le fuseau relevé au départ est gardé avec la sortie ; jamais « UTC » par défaut.
  - Les sorties déjà liées s'affichent dans le fuseau de l'appareil, sans réécrire la source.
  - Aucun identifiant de fuseau à l'écran : rien si c'est le fuseau courant, sinon « heure de Paris ».
  - Test : une sortie à 23:30, heure de Paris, tombe le même jour dans le journal, la fiche et le calendrier.
- **Exécutant** : Work (règle d'affichage ou migration non destructive, testée avec une restauration).

#### CV-JOURNAL-4 · P1 · Ouvrir puis « Enregistrer » sans rien changer réécrit la provenance et, sur #99, efface la durée active
- **Où** : `Forms.kt:209` et `:211` (valeurs arrondies), `:314-319` (« correction manuelle » ajoutée à chaque fois), `:326` (`corrected = old != null`), `:328-335` (comparaison après arrondi), `:309` (fuseau réécrit). Sur #99, `Forms.kt:304-338` (inchangé) reconstruit l'activité sans `activeDuration` ni `effortContinuity` (`Model.kt:436-445` #99), et `LocalStore.kt:741` #99 ajoute cette version telle quelle.
- **Problème** : 8 432,7 m mesurés deviennent 8 430 m attribués à « Arbitrage utilisateur ». Sur #99, la durée active mesurée disparaît, la sortie retombe en « continuité non documentée » : le temps écoulé, pauses comprises, redevient la référence (`ActiveDuration.kt:153-162` #99) et une course continue perd l'ouverture de la sortie longue. C'est une perte de donnée mesurée, silencieuse.
- **Décision** :
  - Le formulaire part de l'activité existante (`old.copy(…)`) et ne remplace que les champs modifiés ; aucun champ qu'il n'affiche n'est perdu.
  - Un champ ne devient « Arbitrage utilisateur » que si son texte a été modifié.
  - Formulaire inchangé : rien n'est écrit, et « Enregistrer » est inactif avec la raison « Aucune modification » (`ExplainedAction`).
  - `corrected` et la source « correction manuelle » ne s'ajoutent que si un champ change.
  - L'aller-retour par le formulaire n'arrondit jamais une valeur source.
  - Tests : ouvrir puis enregistrer une sortie Outdoor sans changement n'écrit rien ; changer la note garde `activeDuration`, `effortContinuity` et leurs sources.
- **Exécutant** : Codex sur #99, avant toute fusion (CW-CODEX-004) ; Work pour la règle de provenance, qui vaut pour toute activité, avec une revue de non-régression.

#### CV-JOURNAL-5 · P1 · Deux fiches pour une même sortie ; « Voir l'activité » ouvre un formulaire de correction
- **Où** :
  - le reçu ouvre `ActivityForm` (« Corriger cette activité », seul bouton plein « Enregistrer ») : `MainActivity.kt:655`, `Forms.kt:218` ;
  - Progrès et le journal ouvrent `ActivityRecordDetails`, sans lien vers la trace : `ProductActivityVisuals.kt:156-215`, `EnduranceProgressScreen.kt:72`, `ExerciseProgressScreen.kt:360`, `CapacitiesScreen.kt:144` ;
  - le retrait passe par `deleteWorkout`, qui dit « Entraînement retiré des calculs… » (`AppModel.kt:414`) ;
  - la liste du journal garde « Supprimer cette activité ? » (`Screens.kt:238`, `:253`).
- **Décision** :
  - La fiche canonique est `ActivityRecordDetails`, en lecture, pour toute ouverture « voir » (reçu, Aujourd'hui, Progrès, recherche, journal).
  - Pour une sortie Outdoor, dans l'ordre : titre « Sortie et sources » ; sport et date locale ; état (CV-JOURNAL-6) ; puces de provenance (décidé en §4 ; on déplace celles déjà raccordées dans le formulaire) ; « Distance mesurée » ; durées (CW-CODEX-001) ; ligne de trace (CV-JOURNAL-7) ; actions « Corriger les informations » (qui ouvre `ActivityForm`) et « Retirer du journal sportif ».
  - Dans `ActivityForm`, le bloc Outdoor se réduit à « Corriger ici ne modifie pas la trace GPS. »
  - Retrait d'une activité liée à une trace, dans la fiche comme dans la liste : « Retirer cette sortie du journal sportif ? », « Elle ne comptera plus dans Progrès ni pour le Coach. La trace GPS reste sur l'appareil, mais cette sortie ne pourra plus être ajoutée de nouveau au journal. », boutons « Annuler » · « Retirer ». Message : « Sortie retirée du journal sportif. La trace GPS est conservée. »
- **Exécutant** : Claude (scène de `ActivityRecordDetails`), puis Work (points d'entrée, `OutdoorJournalUiTest.kt:68`).

#### CV-JOURNAL-6 · P2 · Une sortie non retenue : dire pourquoi, sans alerte permanente
- **Où** : sur #99, une pause ne disqualifie plus. Restent trois causes : interruption ou trous, précision inconnue, distance non mesurée (`OutdoorJournal.kt:58-64` #99). Tout est ramené au seul « À relire » (`OutdoorPresentation.kt:27`), le mot que le journal emploie aussi pour un conflit de sources (`Screens.kt:183`), et compté dans l'alerte et le panneau « Conflits à arbitrer » de l'Assistant, qui demande « Choisissez la mesure à conserver » (`AssistantScreen.kt:256-269`, `:902-904`). Le statut se calcule de deux façons selon l'univers (`Today2027.kt:191`, `ProgressRhythm.kt:73` contre `ProgressUniverse.kt:104`). La qualification lit aussi le nom de source affiché (`OutdoorJournal.kt:25`, `:59` ; `ActivityFacts.kt:34`), et ce nom brut reste affiché (`Screens.kt:196`). Le Coach peut dire « Interruption de N jours » alors que des sorties incomplètes existent (`CoachRecovery.kt:20` #99).
- **Décision** : révise CW-OUTDOOR-005 §2, §3 et §6 au titre de sa réserve §7 (conflit avec le « à relire » des conflits de sources).
  - « Trace incomplète · hors comparaison », avec la seule phrase `DATA_GAPS` d'`ActivityDurations` (« Données interrompues : cette sortie ne sert pas de référence. », CW-CODEX-001).
  - « Mesure GPS insuffisante · hors comparaison » : « Positions trop imprécises pour mesurer la distance : la sortie reste dans votre journal, sans servir de repère. »
  - « À relire » est réservé aux valeurs en conflit avec une autre source, avec l'action d'arbitrage existante.
  - Les deux mentions ne sont jamais des alertes : ni badge, ni « Conflits à arbitrer ».
  - Une seule fonction de statut pour Aujourd'hui, le journal, la fiche, le calendrier, Progrès et l'Assistant.
  - Source en clair : CW-CODEX-001 (« Trace GPS »). La qualification se lit d'un champ typé, jamais du nom affiché ; un test vérifie que renommer l'affichage ne requalifie aucune sortie.
  - Coach, quand de telles sorties existent sur 28 jours, sous « Reprise après interruption » : « Sorties Outdoor incomplètes : visibles dans votre journal, non comptées par le Coach. »
- **Exécutant** : Claude écrit les mots et la fonction de statut (experience-2027). Work persiste les raisons de non-qualification avec l'association et les expose, sans changer la règle. Coordination : occurrence et dose (CV-MOTEURS-1).

#### CV-JOURNAL-7 · P2 · Trace absente : « supprimée » est faux sur un nouveau téléphone
- **Où** : `Forms.kt:248` affiche « Trace GPS supprimée de cet appareil » dès que les métadonnées manquent, y compris après une restauration du seul journal.
- **Décision** :
  - Trace présente : « Consulter la trace GPS ».
  - Trace absente : « Trace GPS absente de cet appareil », puis « Supprimée, ou pas encore restaurée depuis son fichier de sauvegarde. L'activité reste dans votre journal. », avec l'action « Restaurer une trace ».
  - Erreur de lecture : « Trace illisible sur cet appareil : rien n'a été modifié. »
  - Ces libellés remplacent ceux de CW-OUTDOOR-005 §1.4 (« Consulter la trace source », « Trace GPS supprimée de cet appareil »), le second étant faux après une restauration du seul journal.
- **Exécutant** : Claude met le contrat à jour ; Work reporte les mots.

#### CV-JOURNAL-8 · P2 · Récapitulatif de fin : ordre, doublon, jargon
- **Où** :
  - `OutdoorRecordingPanel.kt:124` : phrase permanente ;
  - `:137` : « Activité terminée » ;
  - `:140-141` : « Temps en déplacement mesuré » écrit deux fois (capture 01) ;
  - `:148` : « N échantillons exclus du calcul » (« 1 échantillons ») ;
  - `:146` : parcours prévu.
- **Décision** : dans cet ordre.
  1. « Marche · terminée sam. 18 oct., 08:54 ».
  2. « Distance mesurée », ou « Distance non mesurée : pas assez de positions précises. ».
  3. « Durée totale », avec « du départ à l'arrêt, pauses comprises » (décidé).
  4. « Temps en déplacement mesuré », avec en sous-texte seulement « intervalles GPS retenus ; ce n'est pas une durée d'effort continu » (décidé ; le libellé n'est pas répété). Après la fusion de #99, ce même nombre (`report.movingMs`) est la durée active de la fiche (`OutdoorJournal.kt:56` #99). Il prend alors le libellé « Durée active » et la phrase d'`ActivityDurations.lines` pour le cas du verdict (CW-CODEX-001) : un seul mot et une seule phrase dans Outdoor et dans le journal, ce qui aligne CW-OUTDOOR-005 §2 sur CW-CODEX-001.
  5. Qualité : « Trace complète », ou la mention de CV-JOURNAL-6, puis « 12 positions écartées (imprécises ou incohérentes) », avec le bon accord au singulier.
  6. « Parcours prévu : 15,0 km, pour comparaison ; ce n'est pas une mesure ».
  7. « Après la sortie ».
  - La phrase de `:124` est supprimée : le consentement la dit déjà.
- **Exécutant** : Work, avec les mots ci-dessus.

#### CV-JOURNAL-9 · P2 · L'historique des sorties ne permet pas de les distinguer
- **Où** : `OutdoorRecordingPanel.kt:192-196`. Le titre est « Activités enregistrées », chaque ligne « {titre} · {date} », et un toucher recharge la sortie en haut de la carte sans y amener l'écran.
- **Décision** :
  - Titre : « Mes sorties enregistrées sur cet appareil ».
  - Ligne : « Marche · sam. 18 oct., 07:42 · 5,2 km », avec une pastille « Au journal », « Pas au journal » ou « Retirée du journal ». Le nom du parcours vient en deuxième ligne s'il diffère de « Sortie libre ».
  - Un toucher ouvre la sortie dans « Après la sortie » et y amène l'écran. « Retour » ramène à la liste.
- **Exécutant** : Work, avec une lecture groupée du statut d'association, jamais un flux par ligne.

#### CV-JOURNAL-10 · P2 · Sauvegarde et restauration d'une trace : messages précis, chemin depuis le Profil
- **Où** : `OutdoorRecordingPanel.kt:256` (« Limite : 20 000 événements et 4 Mio de journal source… ») ; `:213` (message de fin unique, faux si la trace est déjà reliée) ; `:215` (une seule erreur pour quatre causes) ; `:187` (bouton hors de l'encart). Profil › Sauvegardes ne propose aucun chemin (`Screens.kt:492-497`).
- **Décision** :
  - Texte de la sauvegarde : « Les positions et horaires de cette seule trace sont écrits dans un fichier protégé par votre mot de passe. Une trace très longue peut dépasser la taille permise : rien n'est alors écrit et vous êtes prévenu. »
  - « Restaurer une trace » se place dans l'encart « Sauvegardes », sous la ligne « Traces GPS ». Profil › Sauvegardes ajoute « Traces GPS : restaurez chaque fichier .psoutdoor depuis Outdoor. » et un bouton « Restaurer une trace GPS ».
  - Fin, selon le cas :
    - trace reliée : « Trace restaurée sur cet appareil et de nouveau reliée à son activité du journal sportif. », avec « Voir l'activité » ;
    - activité retirée : « Trace restaurée. Son activité avait été retirée du journal sportif ; elle n'y revient pas. » ;
    - sans association : phrase actuelle ;
    - déjà présente : « Cette trace est déjà sur cet appareil : rien n'a été ajouté. ».
  - Erreurs :
    - « Mot de passe incorrect ou fichier endommagé : rien n'a été restauré. » ;
    - « Ce fichier n'est pas une sauvegarde de trace Programme Sport. » ;
    - « Une autre version de cette trace est déjà liée à votre journal : rien n'a été remplacé. » ;
    - « Trace trop longue pour une sauvegarde : rien n'a été écrit. ».
  - La trace restaurée s'ouvre dans « Après la sortie ».
- **Exécutant** : Work, avec un résultat typé de `restoreTrace`. La sélection de plusieurs fichiers peut attendre (§6).

#### CV-JOURNAL-11 · P2 · « Check failed. » s'affiche à la confirmation
- **Où** : `OutdoorRecordingPanel.kt:225` et `:228` (`hint = it.message`).
- **Décision** :
  - Empreinte changée : « La sortie a changé depuis l'ouverture de la confirmation : rien n'a été ajouté. Rouvrez « Ajouter au journal sportif ». »
  - Autre erreur : « Ajout non effectué : rien n'a été écrit dans le journal. Réessayez. »
  - Les messages `require` en français de `LocalStore.kt:706-733` restent.
- **Exécutant** : Work.

#### CV-JOURNAL-12 · P2 · Le titre de la sortie devient « Votre note »
- **Où** : `OutdoorJournal.kt:69` (#99 `:76`, `notes = meta.title`), affiché sous « Votre note » (`ProductActivityVisuals.kt:181`) et prérempli dans le formulaire (`Forms.kt:281`).
- **Décision** :
  - Outdoor n'écrit aucune note.
  - Une sortie préparée affiche « Parcours prévu : <nom>, ce n'est pas une mesure », lu depuis l'association.
  - Pour les activités existantes, une note identique au titre et sans provenance manuelle est masquée, pas effacée.
- **Exécutant** : Work.

#### CV-JOURNAL-13 · P2 · Une révision Santé retenue fait refuser toute l'importation
- **Où** : `LocalStore.kt:1384`.
- **Décision** :
  - Détecter le cas dans la revue, avant la confirmation : « Samsung Santé a modifié la discipline ou l'état de votre sortie du sam. 18 oct., 07:42 (trace GPS). Cette révision n'est pas appliquée automatiquement. », avec « Ignorer cette révision ».
  - Si le refus survient quand même : « Rien n'a été importé : la sortie du sam. 18 oct., 07:42 a changé dans Samsung Santé. Ignorez cette révision pour importer le reste. ».
  - La garantie ne change pas.
- **Exécutant** : Work.

### 3.5 SANTE : rattrapage de l'historique et fraîcheur

#### CV-SANTE-1 · P1 · Aujourd'hui n'est plus relu après la première ouverture ; une période en échec bloque tout
- **Où** : `experience-2027/…/health/HealthSync.kt:641-659` : la fenêtre récente compte comme couverte dès que la lecture confirmée va jusqu'à demain, et le plan passe alors à une période ancienne ou s'arrête. Une période en attente passe avant la fenêtre récente (`:614-637`). Les écrans d'import ne lisent qu'une période (`HealthConnectDataEntry.kt:205-207`, `SamsungHealthDataEntry.kt:189-191`). Phrases : `:726`, `:728`, `:731`.
- **Problème** : les pas et le sommeil arrivés après 9 h n'entrent que le lendemain, alors que la phrase dit « déjà lu ».
- **Décision** :
  - Ordre fixe à chaque ouverture, hors délai de 15 min : 1) la fenêtre récente (avant-hier → aujourd'hui), 2) une période ancienne.
  - Aujourd'hui n'est jamais compté comme lu au-delà de l'heure de lecture : « Lu et conservé : du 21 août au 17 octobre 2026, et aujourd'hui jusqu'à 09:12. »
  - Fin du rattrapage : « Historique choisi rattrapé. Les derniers jours sont relus à chaque ouverture. »
  - Après deux échecs de suite sur la même période : « Le rattrapage s'est arrêté au 21 août 2026 : Samsung Health n'a pas renvoyé la période du 24 juillet au 20 août (deux essais). Vos données récentes continuent d'être lues. » Deux boutons : « Réessayer cette période » et « Arrêter le rattrapage au 21 août ». Le second change la date de départ choisie : la période n'est jamais marquée lue.
- **Exécutant** : Work, qui tient le compteur d'échecs dans le curseur. Tests : deux ouvertures à 16 min d'écart donnent deux lectures récentes ; un échec répété n'empêche jamais la lecture récente.

#### CV-SANTE-2 · P1 · Une lecture manuelle complète n'est pas comptée
- **Où** : `HealthBackfillHost.kt:58-65` et `HealthSync.kt:563-565` (refus au-delà de 28 jours) ; phrase `:732-734`.
- **Problème** : juste après l'import complet de 2024 à aujourd'hui, l'écran dit « Aucune période n'est encore confirmée comme lue » et relit ensuite 36 périodes.
- **Décision** :
  - Une lecture manuelle complète, non partielle, confirmée pour la même sélection (familles, fuseau, GPS), inscrit sa plage comme lue.
  - Mots : « Lu et conservé : du 1 janvier 2024 au 18 octobre 2026 (import du 18 octobre). Rien d'autre à rattraper. »
- **Exécutant** : Work (confirmation de plage longue, appelée seulement si la lecture n'est pas partielle et la sélection identique ; test Robolectric).

#### CV-SANTE-3 · P1 · Après un mois sans ouvrir l'écran, le curseur oublie tout ce qui a été lu
- **Où** : `HealthSync.kt:625-629`. Le test `HealthSyncTest.kt:558-570` fige ce défaut.
- **Décision** :
  - Le curseur garde deux plages, l'ancienne et la récente, qui fusionnent quand le trou est comblé.
  - « Reste à relire » ne nomme que le trou : « Trou depuis votre dernière lecture : du 15 juillet au 20 septembre 2026. »
  - Le format v2 relit le v1, et une mise à jour ne vide jamais un curseur.
- **Exécutant** : Work (réécrire le test `:558-570`).

#### CV-SANTE-4 · P1 · La page promet « jamais automatique », alors que deux canaux confirment seuls
- **Où** : `HealthSync.kt:246` et `:277`, affichés par `SyncHubScreen.kt:108`, au-dessus de « Samsung Health direct » et « Health Connect · archive multi-sources » (`:130-131`). Ces deux écrans confirment seuls à l'ouverture (`HealthConnectDataEntry.kt:183-191`, `SamsungHealthDataEntry.kt:167-175`). Leurs cases ne disent ni jusqu'où ni sans aperçu (`:313`, `:483`). L'onglet « Mes données » affirme « Cette vue ne relance aucun import. » (`SamsungHealthDataEntry.kt:319`) pendant une lecture (`:261-266`).
- **Problème** : une garantie affichée est fausse. Le comportement, lui, est conforme à PROJECT-LAWS (l. 60 : la synchronisation automatique conserve le périmètre explicitement autorisé) : seuls les mots sont faux. HEALTH-2027 §14 (« jamais automatique », « pas de confirmation automatique après consentement ») est dépassé par cette loi.
- **Décision** : rien n'est affaibli ; on dit le vrai.
  - Étape « Votre confirmation » : « demandée à chaque aperçu, sauf pour la synchronisation à l'ouverture que vous avez autorisée ».
  - Ligne « jamais » : « Rien n'entre dans votre journal sans votre accord : un aperçu à confirmer, ou la synchronisation à l'ouverture autorisée pour une sélection précise. Une lecture incomplète attend toujours votre vérification. »
  - Cases : « Après cette confirmation, lire à chaque ouverture de cet écran (au plus toutes les 15 min) ces familles, du 1 janvier 2024 jusqu'à aujourd'hui, et les conserver sans nouvel aperçu. Une lecture incomplète attendra votre vérification. »
  - Quand la synchronisation à l'ouverture est active, les boutons du centre disent « Samsung Health direct · synchronisation à l'ouverture activée » et « Health Connect · imports et synchronisation à l'ouverture ».
  - « Mes données » : « Vos données conservées. À l'ouverture, la synchronisation que vous avez autorisée lit les derniers jours (dernière lecture : aujourd'hui à 09:12). »
  - Bouton de rattrapage, sous-texte : « Entre dans votre journal sans nouvel aperçu, comme la synchronisation que vous avez autorisée. »
- **Exécutant** : Claude publie un `HealthSync.kt` réconcilié à partir de la version Work et réécrit HEALTH-2027 §14 avec ces mots. Work reporte les cases et les onglets.

#### CV-SANTE-5 · P1 · L'historique dit « aucune mesure » pour une période pas encore relue
- **Où** : `HealthHistory.kt:257` (« … : aucune mesure de cette source ») ; `HealthHistoryHost2027.kt:94-96`. Aucun lien ne mène de l'historique au rattrapage, alors que `LCL23-ANDROID-20261017.md:28` annonce ce parcours.
- **Décision** :
  - `HistoryInputs.unread` reçoit des plages typées « en attente » ou « non autorisée », par canal. Leur colonne a un contour pointillé, sans tiret.
  - Textes : « Août 2026 : pas encore relu depuis Samsung Health direct (rattrapage en cours) » ; « Avant le 18 septembre 2026 : non lisible sans l'autorisation d'historique Health Connect ».
  - Couverture : « Mesures sur 41 mois des 60 · 3 mois pas encore relus ».
  - Une action « Rattraper cette période » ouvre « Sources et imports » sur le bloc du canal.
- **Exécutant** : Claude écrit la scène ; Work fournit les plages tirées du plan de rattrapage et la correspondance entre source et canal.

#### CV-SANTE-6 · P1 · Neuf jours sans lecture s'affichent en vert ; « Santé non connectée » coiffe des données Samsung
- **Où** : `HealthSync.kt:177-178` (STALE seulement si une catégorie est retirée) ; `Health2027.kt:637-639` ; `HealthSync.kt:321` et `:190`, calculés sur Health Connect seul (`SyncHubScreen.kt:378-411`).
- **Décision** :
  - Reporter la règle STALE de L-CL-15 (décidée en `edaed814`) : avec les lectures automatiques actives et plus de 36 h sans réussite, la carte dit « Aucune lecture réussie depuis 9 jours. », prend la teinte problème, se déplie et propose « Relire maintenant ». Les apports de Work restent : « Lecture aboutie », `confirmedAt`, « non indiqué ».
  - Le titre nomme le canal : « Health Connect non connecté ». Cette carte n'apparaît pas sur l'accueil si Samsung Health direct a des données ou une synchronisation active.
- **Exécutant** : Claude écrit le `HealthSync.kt` réconcilié. Work fournit le fait « canal Samsung actif ».

#### CV-SANTE-7 · P2 · Le rattrapage est un paragraphe technique, à la mauvaise place
- **Où** : `HealthSync.kt:715-739`, cinq phrases en petit au-dessus de l'état (`HealthConnectDataEntry.kt:265`, `SamsungHealthDataEntry.kt:308`) : « curseur », « tranche », « Rattrapage refusé » (`:352`). Un même bouton sert à toutes les lectures (`:336-339`, `:508-511`). Rien n'apparaît dans le centre (`SyncHubScreen.kt:378-411`).
- **Décision** :
  - `HealthCatchUp2027` : titre « Rattrapage de l'historique · Samsung Health direct », trois faits (« Lu et conservé », « Reste à relire », « Non lisible »), une action, au plus une note. Il se place sous l'état de lecture.
  - Les mots « curseur » et « tranche » sont bannis (on dit « période »). « Rattrapage refusé » devient « Non lisible ».
  - « Peut être vide » n'est dit qu'après une lecture vide : « Du 24 juillet au 20 août : lu, aucune mesure dans Samsung Health pour cette période. »
  - Nouvelle sélection : « Nouvelle sélection (pas, sommeil, poids) : rien n'est encore relu pour elle. »
  - Bouton selon le plan : « Lire les derniers jours », « Rattraper du 21 août au 17 septembre 2026 » ou « Reprendre du 21 août au 17 septembre 2026 ».
  - Résultat : « Du 21 août au 17 septembre 2026 : 3 nouveaux, 0 mise à jour, 412 déjà connus. Reste à relire : du 24 juillet au 20 août. »
  - Dans « Mes données », une seule ligne quand un trou reste : « Rattrapage en cours : du 15 juillet au 20 septembre 2026 reste à relire › Sources et imports ».
  - Dans « Données et sources », un bloc en lecture seule par canal actif, avec « Ouvrir ». Les trois champs `backfill*` de `SyncFacts` sont retirés au profit d'un fait par canal. Le coup d'œil de l'accueil ne parle pas du rattrapage.
- **Exécutant** : Claude écrit le composant et la scène ; Work les raccorde (`prepareBackfill` avec `launch=false` pour le centre).

#### CV-SANTE-8 · P2 · Plusieurs années demandent une quarantaine d'appuis
- **Où** : `HealthConnectDataEntry.kt:198-214` et `SamsungHealthDataEntry.kt:182-197` : une seule période par ouverture.
- **Décision** :
  - Quand il reste plus de trois périodes, proposer aussi « Lire toute la période restante (du 1 janvier 2024 au 20 septembre 2026) ».
  - Ce bouton réutilise « Lire toute la période » : pages enchaînées, aperçu, puis une seule confirmation « Importer et conserver ». La plage est ensuite inscrite (CV-SANTE-2).
  - Jamais de lectures enchaînées sans aperçu.
- **Exécutant** : Claude ajoute le bouton à `HealthCatchUp2027` ; Work le branche sur le parcours de « Lire toute la période » (`HealthConnectDataEntry.kt:322`, et son pendant Samsung) avec la plage restante. Mesure Galaxy : temps de lecture par année.

#### CV-SANTE-9 · P2 · La limite d'historique de Health Connect est dite, sans moyen de la lever
- **Où** : `HealthSync.kt:703` ; seule voie : `HealthConnectDataEntry.kt:312-321`.
- **Décision** :
  - Fait : « Non lisible : avant le 18 septembre 2026. Health Connect ne donne l'historique ancien qu'avec une autorisation distincte. », avec le bouton « Autoriser l'historique ancien », quand `FEATURE_READ_HEALTH_DATA_HISTORY` est disponible.
  - Sinon : « Cette version de Health Connect ne permet pas de lire avant le 18 septembre 2026. », sans bouton.
- **Exécutant** : Claude écrit le fait. Work fournit l'état de la fonction (`HealthConnectDataEntry.kt:318`) et branche le bouton sur la demande d'autorisation existante (`:317-320`).

#### CV-SANTE-10 · P2 · Import partiel en attente : on ne sait pas qui doit agir
- **Où** : `HealthConnectDataEntry.kt:192-195` et `:204` ; `HealthSync.kt:726` ; même schéma chez Samsung (`:165`, `:186-188`).
- **Décision** : si l'import en attente porte sur la période en cours de rattrapage : « Du 21 août au 17 septembre : lu en partie, en attente de votre vérification ci-dessus. Confirmer conserve ce qui a été lu ; la période sera relue en entier ensuite. Annuler la relit à la prochaine ouverture. »
- **Exécutant** : Claude puis Work (fait « import en attente = période en cours »).

#### CV-SANTE-11 · P2 · Une panne de lecture est présentée comme « l'archive a changé »
- **Où** : `HealthHistoryHost2027.kt:91-92` → `HealthHistory.kt:194-195`.
- **Décision** : nouvel état `HistoryRead.Failed` : « Lecture impossible : l'archive locale n'a pas pu être lue. Rien n'a été effacé. », avec « Réessayer ». `Refused` est réservé au changement d'empreinte.
- **Exécutant** : Claude ajoute `HistoryRead.Failed` ; Work l'affecte à la place de `Refused` dans le `catch` de `HealthHistoryHost2027.kt:92`.

### 3.6 GUIDES : fiches d'exercice, explorateur, vignettes

#### CV-GUIDES-1 · P1 · Les textes d'étape contredisent le matériel
- **Où** : #99 n'a pas importé `CatalogueSketches.kt` (`:357`, `:458`, `:1849`, `:1910`, `:1913`). Le fichier est pourtant dans le snapshot admis `0cbe3338` (`:363-365`, `:462`, `:1991-1995`). Exemples : kb_deadlift « Barre près des tibias » sous une fiche qui dit « kettlebell entre les pieds » ; db_front_squat « Barre soutenue par les épaules » ; db_snatch « Prise large au sol », « stabiliser la barre » ; split_jerk « appuis séparés en largeur ».
- **Problème** : deux consignes contraires s'affichent sur le même écran.
- **Décision** : importer `CatalogueSketches.kt` à l'identique depuis le HEAD Claude livré pour CW-PEDAGOGY-007 (`012b7d10` : `0cbe3338`, qui contient déjà `db01183c` et `ada9a76c`, plus `ec68cde4`, textes du burpee sur caisse), en gardant le filtre `illustration.isNotBlank()` (#99 `:2805`, `:2812`). Les mots sont ceux de Claude, par exemple « Haltères posés sur l'avant des épaules ; coudes devant. », « Kettlebell au sol entre les pieds, dos stable, bras allongés. » et « Recevoir en fente avant-arrière, bras allongés, pieds à largeur de hanches. »
- **Exécutant** : Codex (CW-CODEX-004), sinon Work.

#### CV-GUIDES-2 · P2 · Un exercice sans démonstration garde un lecteur vide et trois phrases différentes
- **Où** :
  - `ExerciseDetails.kt:479-524` : titre « Les étapes du mouvement », puces « 1 · Départ », légende « 1/3 » et barre, sans image ;
  - « Démonstration retirée… » (`ExerciseIllustration2027.kt:58`) et « Aucune illustration admise… » (`ExerciseDetails.kt:115`) ;
  - sur `22b3f3ab` (`ExerciseIllustration2027.kt:59-62`), le crawl affiche « …absent du snapshot de revue L-CL-24… » ;
  - « illustrations » est dit pour une fiche qui n'en a pas (`:125`, `:134`).
- **Problème** : la personne lit le vocabulaire de la revue (« admise », « snapshot ») et croit à une panne. Il faut aussi trois touchers pour lire trois phrases.
- **Décision** : la règle L-CL-22 ne change pas : ni image, ni animation, ni ancienne planche.
  - Pour un exercice NONE : ni puces, ni légende, ni barre, ni titre. À la place, un bloc compact : « Pas de démonstration dessinée pour cet exercice. », puis « Suivez « Le geste, pas à pas » ci-dessous : c'est la référence. », avec le bouton « Lire le geste pas à pas », qui fait défiler jusqu'aux étapes.
  - Une seule constante, `ABSENT_FR`, sur tous les chemins, y compris le crawl. La raison du registre ne s'affiche jamais : elle reste au diagnostic.
  - Hors ligne : « Les consignes de cette fiche restent disponibles hors ligne. »
  - Pied de fiche : « Fiche <version> · consignes Programme Sport. Adaptez l'amplitude à votre contrôle et à votre confort. »
- **Exécutant** : Claude reprend `ExerciseDetails.kt` (SketchCard) et `ExerciseIllustration2027.kt` depuis la version Work. Work ou Codex réécrit les tests de présentation (`ExerciseIllustration2027JourneyTest.kt:108-122`, `:152-177` ; `Multisport49JourneyTest.kt:62-67`) sans toucher aux assertions de non-affichage.

#### CV-GUIDES-3 · P2 · TalkBack lit quatre formes de vignette, dont une phrase longue avant le nom
- **Où** : `ExerciseDetails.kt:557`, `:567`, `:582` ; `FigureScene2027.kt:56` ; `GuideThumbnail2027.kt:67`.
- **Décision** :
  - Une seule forme : « <nom>, <étape montrée> » (rédigée : « <nom>, geste » ; ancienne planche : « <nom>, départ »).
  - La vignette NONE devient décorative, sans description.
  - La phrase d'honnêteté reste sur la figure de la fiche seulement.
- **Exécutant** : Claude puis Work (`ExerciseIllustration2027JourneyTest.kt:122` ; TalkBack sur Galaxy).

#### CV-GUIDES-4 · P2 · Chargement et échec de la figure d'un guide (réponse à LCL23:17 et SPORT49B:26)
- **Où** : attente au format 4:3 (`ExerciseExplorer2027.kt:123`) au lieu du cadre du guide (`:181`) ; tout le texte arrive d'un coup (`:233-283`) ; échec affiché en couleur d'erreur, sans relance (`:231`) ; un échec de préparation affiche « Démonstration retirée » (`ExerciseDetails.kt:111`, `:479`, `:522`).
- **Décision** :
  - Le texte d'abord. Dès l'ouverture, la fiche montre, depuis `Guides.of(id)` : nom, consigne de l'étape, frise, erreurs, sécurité et variantes.
  - Seule la figure attend, au ratio définitif (une table de cinq valeurs, vérifiée contre `prepareFrame`), avec « Préparation de la figure… ». « Lire », les couches et les pastilles restent désactivées jusque-là.
  - Échec : `Unavailable2027`, « La figure n'a pas pu être préparée. Les consignes du guide restent ci-dessous. », avec « Réessayer ». Jamais « Démonstration retirée ».
  - `StableGuideReading2027` reste en filet de sécurité.
- **Exécutant** : Claude reprend `ExerciseExplorer2027.kt` depuis la version Work (préparation hors du fil principal, `FlowRow`, animations coupées). Work mesure le décalage sur Galaxy, à 100 % et 200 %.

#### CV-GUIDES-5 · P2 · Annotations illisibles en vue entière (WC-EXERCISE-C01)
- **Où** : `ExerciseExplorer2027.kt:403-424` : annotations de 3 à 5 dp à l'écran.
- **Décision** :
  - En vue entière, la figure ne dessine que les pastilles numérotées, avec un chiffre d'au moins 11 dp.
  - L'amplitude et le trajet passent dans une ligne sous la figure, par exemple « Amplitude : genou 72° · Trajet : barre au-dessus du milieu du pied ».
  - Les libellés dessinés n'apparaissent qu'à partir du zoom × 2.
- **Exécutant** : Claude écrit l'option de scène et la ligne. Work applique le plancher en pixels selon la densité réelle et le mesure sur Galaxy (CW-EXERCISE-002).

#### CV-GUIDES-6 · P2 · La page d'un guide montre deux fois les erreurs et les étapes
- **Où** : `ExerciseExplorer2027.kt:357` puis `ExerciseSheet2027.kt:44` ; `ExerciseSheets.kt:35-36`, `:58-66`.
- **Décision** :
  - Au niveau FULL, la fiche ne produit ni « Erreurs fréquentes » ni « Le geste, pas à pas » : l'explorateur fait référence. La fiche garde « Préparer », « Respiration et rythme », « Quand s'arrêter » et « Adapter ».
  - Sa provenance devient la note du guide.
- **Exécutant** : Claude (`ExerciseSheets.kt` et son test) ; Work rejoue `ExerciseSheet2027JourneyTest`.

#### CV-GUIDES-7 · P2 · Le crawl est prescrit sans fiche essentielle (PEDAGOGY §2)
- **Où** : prescrit par `MultisportOnDemand.kt:347` ; il n'existe pas de `pedagogy/swim_freestyle.json` ; affiché « Fiche du catalogue : repères généraux… » (`ExerciseSheets.kt:37`).
- **Décision** :
  - Claude rédige la fiche : but ; installation en piscine surveillée, couloir libre ; geste ; respiration sur le côté ; erreurs avec leur correction (tête levée, jambes qui coulent, genoux pliés) ; « Quand s'arrêter » ; version plus facile (planche, pull-buoy) et plus difficile. Aucune dose, rien sur l'eau libre.
  - Claude adopte l'absence de démonstration, avec la raison interne « Pas de démonstration dessinée pour le crawl : la figure de profil au sol ne montre pas la nage. »
- **Exécutant** : Claude. Work étend le test de couverture pédagogique aux exercices prescrits par MultisportOnDemand.

#### CV-GUIDES-8 · P2 · « Le geste du jour » et « Prendre des repères » montrent un cadre vide
- **Où** : `TodayComposer.kt:218-229` choisit sans regarder l'illustration ; `TodayModules2027.kt:169-180` ; `CalibrationScreen.kt:61` (180 dp gris).
- **Décision** :
  - Le geste du jour est choisi dans cet ordre : guide, puis démonstration rédigée, puis ancienne planche, puis le reste. Sans exercice illustré, la carte s'affiche sans cadre de croquis.
  - Dans « Prendre des repères », un exercice NONE n'a pas de grand cadre ; la puce « Voir l'exercice en détail » reste.
- **Exécutant** : Claude (`TodayComposer` et variante « grande » de la vignette), puis Work.

#### CV-GUIDES-9 · P2 · Les couleurs des muscles n'ont pas de légende (R22 décidé, non appliqué)
- **Où** : `ExerciseDetails.kt:529` ; `FigureScene2027.kt:57` ; `Pedagogy2027.kt:73`, sans R22.
- **Décision** :
  - Sous une figure rédigée, une rangée « ● Principal ● Secondaire ● Stabilisateur ◌ Départ (en clair) », aux couleurs exactes du thème. On réutilise la légende de `MuscleMap2027`, et la phrase actuelle disparaît.
  - Work porte R22 (relayé à Cursor en CW-DESIGN-009 : raccord réaffecté à Work).
- **Exécutant** : Claude puis Work.

### 3.7 COMMUN : règles qui traversent les univers

#### CV-COMMUN-1 · P2 · Les écritures réversibles n'ont pas d'« Annuler » (D6 : décidé, non appliqué)
- **Où** : `Receipt2027` est absent de Work (`States2027.kt:41-65` ; chez Claude, `:84`). Aucun reçu après le repos du jour (`AppModel.kt:421-432`), une proposition écartée (`:779-786`), un objectif mis en pause ou archivé (`EntityLifecycle.kt:156-171`) ou le choix des objectifs suivis (`CoachScreen.kt:113`).
- **Décision** : `Receipt2027`, toujours à la même place, avec « Annuler » pendant 10 s. Textes : « Repos noté pour aujourd'hui. Vos objectifs ne changent pas. » ; « Proposition écartée pour aujourd'hui » ; « <objectif> en pause » ; « <objectif> archivé » ; « Objectifs suivis : <liste> ». « Annuler » écrit une correction, jamais un effacement. Une suppression garde sa confirmation préalable et n'a pas d'« Annuler » (D6.3).
- **Exécutant** : Work importe `States2027.kt` (Receipt2027) depuis Claude ; le composant avait été relayé à Cursor (CW-DESIGN-009), son raccord revient à Work.

#### CV-COMMUN-2 · P2 · Une seule grammaire pour supprimer
- **Où** : `EntityLifecycle.kt:172` et `:181` (« Supprimer définitivement ») ; `AppModel.kt:408` ; `TrainingPages2027.kt:270-273`.
- **Décision** :
  - Titre « Supprimer <nom> ? ». Texte : « <L'objectif | L'entraînement | Le programme> disparaît de vos listes et des calculs. Vos séances, mesures et autres objectifs restent. »
  - Bouton « Supprimer ». Ensuite, un reçu sans annulation : « <nom> supprimé ». Pour un programme, ajouter : « Ses objectifs restent, désormais indépendants. »
  - Jamais « définitivement » tant que WC-SEC-O2 n'est pas tranché (§6). Les sorties Outdoor suivent CV-JOURNAL-1 et CV-JOURNAL-5.
- **Exécutant** : Work.

#### CV-COMMUN-3 · P2 · « Le moteur » sert de sujet à des phrases d'interface
- **Où** : `SessionChange.kt:25` (« Le moteur de séance à la demande ne propose pas cette discipline. ») et `:28` (« Séance proposée par le moteur ») ; `SessionChangeSheet.kt:312`, `:313` et `:399` ; `SessionOnDemandConversation.kt:346` (« Séance calculée par le moteur »).
- **Décision** : le mot « moteur » ne reste à l'écran que dans la citation décidée « Le moteur indique : « … » » (ENGINES §2.5, `TrajectoryExplainer.kt:113`, inchangée) et au diagnostic. Les phrases de Work perdent leur sujet : « Pas de séance proposée pour cette activité. Vous pouvez l'enregistrer dans le journal. » ; « Séance calculée : … » ; la rangée « Séance proposée par le moteur » et les phrases de `:312-313`, `:399` disparaissent avec CV-SEANCE-7 et CV-SEANCE-8.
- **Exécutant** : Work.

#### CV-COMMUN-4 · P1 · Une seule table des noms de sport
- **Où** : `MainActivity.kt:42-53` (sans hike) ; `OutdoorPresentation.kt:13` (avec hike) ; `SessionOnDemand.kt:159` et `:163` (« Marche / randonnée », « Marche avec charge (ruck) ») ; `ProgressRhythm.kt:64` (« Marche lestée ») ; `MultisportOnDemand.kt:153` (« sortie walk »).
- **Problème** : un même sport porte trois noms selon l'univers, et « hike » s'affiche brut.
- **Décision** : `SportNames`, utilisée par le journal, « Changer ma séance », Outdoor, Progrès et l'Assistant :

  | Identifiant | Nom affiché |
  | --- | --- |
  | run | Course |
  | trail | Trail |
  | walk | Marche |
  | hike | Randonnée |
  | ruck | Marche chargée |
  | bike | Vélo |
  | mtb | VTT |
  | swim | Natation |
  | hyrox | HYROX |
  | climb | Escalade |
  | mobility | Mobilité |
  | strength | Musculation |
  | other | Autre activité |
  | inconnu | Activité sportive (jamais l'identifiant) |

  Le type de séance s'appelle « Marche », pas « Marche / randonnée », tant que le moteur ne compte pas la randonnée comme référence de marche.
- **Exécutant** : Claude (`experience-2027/…/journal/SportNames.kt`), puis Work et Codex.

### 3.8 MOTEURS : demandes de capacité, par la coordination

#### CV-MOTEURS-1 · P2 · Ce que l'Experience a besoin de lire en données typées
- **Problème** : sans causes typées, l'Experience reconnaît des phrases, et cette lecture casse à chaque checkpoint (47, 49B, 51, 53).
- **Décision** : ce sont des demandes de capacité, sans choix d'algorithme. Elles complètent CW-ENGINES-001, toujours à transmettre.
  - **Mistral** :
    1. Refus et avis de `SessionOnDemand`, `MultisportOnDemand`, `HyroxPrograms` et `RunSessionsOnDemand` en énumérations, avec leurs nombres (minutes, facteur, date et identifiant de la référence, poids porté).
    2. Un rôle ou une intensité typés par étape (CV-SEANCE-1).
    3. Dire si une randonnée compte comme référence de marche et pour le Coach, sinon pourquoi.
    4. Un adaptateur `HyroxPrograms.Report` → `ChainedPlan` (D1).
    5. Dire si une séance HYROX à la demande peut exister sans objectif HYROX.
    6. Calculer le budget avec la même formule que `PlanDurations` (CW-TRAINING-006).
    7. Dire si une continuité déclarée par la personne (« couru sans arrêt », provenance manuelle) peut ouvrir la sortie longue.
    8. Pour une sortie incomplète, distinguer l'occurrence (pratiquée) de la dose (non comptée) dans `CoachRecovery`.
    9. Corriger les textes source (« comfortable », « non strictes déclarées » → « Technique prévue : … », consigne de prise en centimètres).
  - **Grok** :
    1. La cause d'une valeur absente ou incertaine, en énumération (allure absente, relief inconnu, montée trop forte, géométrie trop lâche, relief exclu), y compris sur les tronçons du roadbook.
- **Exécutant** : la coordination. Work et Codex ne raccordent qu'une fois la capacité exposée.

## 4. Relais à inscrire au registre

Lignes prêtes à coller dans `docs/contracts/CLAUDE-WORK-RELAYS.md` §2. Aucun de ces identifiants n'existe au registre
(HEAD Claude `012b7d10`) ni sur `f7602b1a`, `22b3f3ab` et `9c2d25af`, sauf WC-OUTDOOR-POSITION-001 et WC-EXERCISE-C01,
identifiants donnés par Work et repris tels quels.

| ID | Sujet | Sens | Urgence | Bloquant | Statut |
| --- | --- | --- | --- | --- | --- |
| CW-TRAINING-007 | Changer ma séance et séance à la demande : `SessionSwitch2027` étendu (pratique, confirmation ponctuelle piscine surveillée / vélo d'intérieur, matériel), refus avec action, « À savoir » sans doublon, titres d'étape et de séance, aperçu et durée uniques (`PlanDurations`, `Prescriptions`), Assistant, erreurs ([CONVERGENCE-EXPERIENCE-20261018](CONVERGENCE-EXPERIENCE-20261018.md) CV-SEANCE-1 à 4, 7, 8, 11, 12) | C → W | P1 | non | À LIVRER PAR CLAUDE, puis À FAIRE PAR WORK |
| CW-TRAINING-008 | Arrêt d'une séance sans série : mots alignés sur l'historique « abandonnée » ; poids porté noté à la fin d'une marche chargée (`carriedKg`) (CV-SEANCE-5, 6) | C → W | P1 | non | À LIVRER PAR CLAUDE (mots, `TrainingSession.kt`), puis À FAIRE PAR WORK |
| CW-TODAY-003 | Actions du jour : un nom par action (« Changer ma séance » / « Choisir une séance », « Réglages d'aujourd'hui », « Me reposer aujourd'hui », « Noter une activité déjà faite », « Écarter pour aujourd'hui ») ; pendant une séance, « Reprendre la séance » seulement (CV-SEANCE-9, 10) | C → W | P2 | non | À LIVRER PAR CLAUDE, puis À FAIRE PAR WORK |
| CW-PROGRAMS-002 | Tests physiques : première prise de repères proposée sur place, consigne de prise sans centimètres, ligne « Repère retenu / non retenu », exécution sans valeur par défaut, carte réduite, « Retour à Programmes », contre-test WF-01 et recette (CV-TESTS-1 à 7 ; WF-01, WF-02) | C → W | P1 | non | À FAIRE PAR WORK (ligne de bilan : À LIVRER PAR CLAUDE) |
| CW-OUTDOOR-006 | Compléments à CW-OUTDOOR-005 : suppression selon l'état du journal, confirmation qui montre ce qui sera écrit, Marche ≠ « hike », fuseau local, ouverture sans réécriture de provenance (`Forms.kt`), fiche canonique et retrait, statut d'une sortie non retenue (raisons typées), trace absente, récapitulatif, historique, sauvegarde et restauration, erreurs (CV-JOURNAL-1 à 13) | C → W | P1 | non | À FAIRE PAR WORK (contrat OUTDOOR-JOURNAL-EXPERIENCE §1.4 et §2 corrigé par Claude) |
| CW-OUTDOOR-007 | Enregistrement : une seule entrée « Commencer » et coque V2, page sortie avec état et barre fixe (signatures fusionnées avec D3), sortie en cours visible hors d'Outdoor, lexique, pause / reprise / interruption, notification d'enregistrement (D3, déjà relayé à Cursor en CW-DESIGN-008/009 : raccord réaffecté à Work), autorisations (CV-OUTDOOR-1 à 3, 7 à 10) | C → W | P1 | oui (Galaxy : écran éteint, arrêt par le système Samsung, pouce, soleil) | À LIVRER PAR CLAUDE (feuille « Commencer la sortie », scène, barre de reprise), puis À FAIRE PAR WORK |
| CW-OUTDOOR-008 | Faits du parcours et « Avant de partir » : `RouteFigures` (incertitude dite, jargon retiré, durées à 5 min), heure limite seulement sur une durée justifiée, phrase de mode retirée ; `planReading` dans `PrepInputs` ; zones hors ligne sans jargon (CV-OUTDOOR-5, 6, 15) | C → W | P1 | non | `RouteFigures` LIVRÉ PAR CLAUDE (`9f16d8d3`) ; `OutdoorPreparation` À LIVRER PAR CLAUDE ; puis À FAIRE PAR WORK |
| CW-OUTDOOR-009 | Trace mesurée dessinée sur la carte, ouverte depuis la fiche, retour à la fiche ; export GPX et noms de fichiers (CV-OUTDOOR-11, 12) | C → W | P1 | oui (MapLibre / GPU Galaxy) | À FAIRE PAR WORK |
| CW-OUTDOOR-010 | Une seule surface de guidage (`OutdoorGuidance2027`, PLANNING-GUIDANCE §B ; `OutdoorGuidancePanel` de Grok reste un banc de test) ; « Étapes et pauses » du roadbook G54 (CV-OUTDOOR-13, 14) | C → Codex / coordination Grok | P2 | non | `OutdoorStages2027`, voix indisponible, reprise et raccord du runtime Grok LIVRÉS PAR CLAUDE (`9f16d8d3`), puis À RACCORDER PAR CODEX (CW-GUIDANCE-001) |
| CW-HEALTH-010 | Rattrapage Santé, règles : fenêtre récente relue à chaque ouverture, arrêt après deux échecs, lecture manuelle complète inscrite, curseur à deux plages (format v2 qui relit v1) (CV-SANTE-1 à 3) | C → W | P1 | non | À FAIRE PAR WORK |
| CW-HEALTH-011 | Rattrapage Santé, présentation : garantie dite vraie (cases, onglet « Mes données »), historique « pas encore relu », STALE reporté et canal nommé, `HealthCatchUp2027` et bloc par canal, lecture de toute la période restante, autorisation d'historique, import partiel, `HistoryRead.Failed` ; R21 (`ae7b4e7e`) à reporter (CV-SANTE-4 à 11) | C → W | P1 | oui (Galaxy : temps de lecture par année, batterie, SQLCipher réel) | À LIVRER PAR CLAUDE, puis À FAIRE PAR WORK |
| CW-PEDAGOGY-008 | Fiche d'exercice : absence de démonstration en une phrase, vignettes pour TalkBack, texte d'abord et échec relançable, annotations en vue entière (réponse WC-EXERCISE-C01), doublons des guides, fiche du crawl, geste du jour illustré, légende des muscles et R22 (CW-DESIGN-009, réaffecté à Work ; CV-GUIDES-2 à 9) | C → W | P2 | oui (Galaxy : TalkBack, police 200 %, défilement pendant le chargement) | À LIVRER PAR CLAUDE, puis À FAIRE PAR WORK |
| CW-CODEX-004 | PR #99 : le formulaire d'activité garde `activeDuration` et `effortContinuity` (aujourd'hui effacés par un « Enregistrer » sans changement), à corriger avant fusion ; importer les textes d'étape de `CatalogueSketches.kt` depuis le HEAD Claude (≥ `0cbe3338`, filtre conservé) ; ne jamais afficher la raison du registre (« snapshot de revue L-CL-24 », `22b3f3ab`) (CV-JOURNAL-4, CV-GUIDES-1, 2) | C → Codex | P1 | non | À FAIRE PAR CODEX |
| CW-STATES-002 | `Receipt2027` (composant relayé à Cursor en CW-DESIGN-009, raccord réaffecté à Work) sur les écritures réversibles (repos, proposition écartée, pause et archivage d'objectif, objectifs suivis) ; une grammaire de suppression, sans « définitivement » tant que WC-SEC-O2 est ouvert (CV-COMMUN-1, 2) | C → W | P2 | non | À FAIRE PAR WORK |
| CW-GEN-003 | Vocabulaire commun : table unique `SportNames` ; « moteur » seulement dans la citation d'ENGINES §2.5 et au diagnostic (CV-COMMUN-3, 4) | C → W / Codex | P1 | non | `SportNames` LIVRÉ PAR CLAUDE (`b05530ae`), puis À FAIRE PAR WORK ET CODEX |
| CW-ENGINES-002 | Causes typées et règles demandées à Mistral et Grok : refus et avis en énumérations, rôle par étape, randonnée, HYROX → `ChainedPlan`, HYROX sans objectif, budget `PlanDurations`, continuité déclarée, occurrence et dose au Coach, textes source ; cause d'une durée absente (CV-MOTEURS-1, complète CW-ENGINES-001) | C → coordination | P2 | non | À TRANSMETTRE |
| WC-SPORT49B-01 | Revue Experience Sport49B / G49 : sélecteur, refus, Assistant, confirmations, escalade ; hypothèses G49 ; ancrage du guide (`SPORT49B-G49-20261017.md:20-26`, `78f02d7e`) | W → C | P2 | — | RÉPONDU : CONVERGENCE-EXPERIENCE-20261018 (CV-SEANCE-3, 4, 7, 11 ; CV-OUTDOOR-5, 6 ; `StableGuideReading2027` adopté) |
| WC-OUTDOOR-REC-01 | Revue de l'enregistrement Outdoor : place des commandes, « suivi », pause, interruption, récapitulatif, horloge / durée (`OUTDOOR-RECORDING-20261018.md`) | W → C | P2 | — | RÉPONDU : CV-OUTDOOR-1, 2, 7, 8 ; CV-JOURNAL-8 |
| WC-OUTDOOR-POSITION-001 | Formulation de la position sur le tracé : position ≠ distance enregistrée ; reste absent ≠ zéro (`OUTDOOR-POSITION-20261017.md`) | W → C | P1 | — | ADOPTÉ PAR CLAUDE (CV-OUTDOOR-4 ; OUTDOOR-2027 §1 et §6 réécrits) |
| WC-OUTDOOR-EXP-01 | Finition « Après la sortie » assemblée, 5 captures synthétiques 360 dp / 200 % (`OUTDOOR-EXPERIENCE-20261018.md`, `f7602b1a`) | W → C | P2 | — | RÉPONDU : conforme à CW-OUTDOOR-005, sauf CV-JOURNAL-1, 2, 5, 8 ; sous-textes conditionnés adoptés |
| WC-HEALTH-BACKFILL-01 | Direction des écrans du rattrapage Santé (`HANDOFF-WORK-RATTRAPAGE-SANTE-20261017.md:46`, `:76`) | W → C | P1 | — | RÉPONDU : CV-SANTE-1 à 11 |
| WC-LCL23-01 | Examen des parcours assemblés L-CL-23 : chargement de l'explorateur, Santé → rattrapage, illustrations, données absentes (`LCL23-ANDROID-20261017.md:17`, `:28-32`) | W → C | P2 | — | RÉPONDU : CV-SANTE-5 ; CV-GUIDES-2 à 4 |
| WC-EXERCISE-C01 | Taille des annotations de l'explorateur en vue entière (`EXPERIENCE-CONVERGENCE-2027-1.md:79`) | W → C | P2 | — | ARBITRÉ PAR CLAUDE (CV-GUIDES-5) — mesure Galaxy dans CW-EXERCISE-002 |
| WC-QUAL-01 | Qualification fonctionnelle indépendante (`58894863`, PR #83) : WF-01 à WF-04, recette sans lexique | W → C | P1 | — | RÉPONDU : CV-TESTS-1 à 7, CV-SEANCE-7 ; F2 rattaché à WC-SEC-O2 (DÉCISION PROPRIÉTAIRE) |

Ligne à ajouter au journal d'alignement (`CLAUDE-WORK-ALIGNMENT.md`) : 0.48 (`ac7ff70f`, Run92) est un jalon technique
interne, non installé, non accepté. Les parcours A à F n'y sont pas qualifiés, et WF-01 y est présent. Ses 3144 tests
JVM/Robolectric ne valent ni validation Galaxy ni acceptation.

## 5. Ce que Claude corrige lui-même (branche Claude)

**Livré depuis la rédaction** : `SportNames` (CV-COMMUN-4, `b05530ae`) ; `RouteFigures` (CV-OUTDOOR-6, `9f16d8d3`) ;
`OutdoorStages` et `OutdoorStages2027` (CV-OUTDOOR-13), voix indisponible et reprise après interruption dans
`GuidanceSession2027`, raccord du runtime Grok décrit en tête de `OutdoorGuidanceSession.kt` (CV-OUTDOOR-14, `9f16d8d3`).
Le reste du tableau ci-dessous est à livrer, P1 d'abord.

Règle : quand Work a modifié un fichier Experience, Claude repart de la version Work, sans fusion automatique. C'est le
cas de `TrainingSession.kt`, `OutdoorRoute.kt`, `OutdoorOuting.kt`, `HealthSync.kt`, `ExerciseDetails.kt`,
`ExerciseExplorer2027.kt` et `OutdoorRoute2027.kt`.

| Fichier | Décision |
| --- | --- |
| `experience-2027/…/training/OnDemandWords.kt` (nouveau) | CV-SEANCE-1, 2, 3 |
| `experience-2027/…/training/SessionSwitch.kt` et `app-ui/…/SessionSwitch2027.kt` | CV-SEANCE-4, 7, 8 |
| `experience-2027/…/training/TrainingSession.kt` (depuis Work) | CV-SEANCE-6 |
| `experience-2027/…/training/TrainingPrescription.kt` | CV-SEANCE-8 |
| `experience-2027/…/training/PlanPreview.kt` | CV-SEANCE-8 |
| `experience-2027/…/today/TodayComposer.kt`, `app-ui/…/Today2027.kt`, `app-ui/…/TrainingHome2027.kt` | CV-SEANCE-10, CV-GUIDES-8 |
| `experience-2027/…/journal/SportNames.kt` (nouveau) | CV-COMMUN-4 |
| `experience-2027/…/journal/` (scène de `ActivityRecordDetails`, fonction de statut) | CV-JOURNAL-5, 6 |
| `experience-2027/…/outdoor/OutdoorRoute.kt`, `OutdoorOuting.kt` (depuis Work) | CV-OUTDOOR-2, 4, 6 |
| `experience-2027/…/outdoor/RouteFigures.kt` (nouveau) | CV-OUTDOOR-6 |
| `experience-2027/…/outdoor/OutdoorPreparation.kt` | CV-OUTDOOR-5 |
| `app-ui/…/OutdoorRoute2027.kt` (depuis Work) | CV-OUTDOOR-2 |
| `app-ui/…/LiveSessionBar2027.kt` | CV-OUTDOOR-3 |
| feuille « Commencer la sortie » ; `OutdoorStages2027` (nouveaux) | CV-OUTDOOR-1, 13 |
| `experience-2027/…/health/HealthSync.kt` (depuis Work) | CV-SANTE-1, 4, 6, 7 |
| `experience-2027/…/health/HealthHistory.kt` | CV-SANTE-5, 11 |
| `HealthCatchUp2027` (nouveau, app-ui) et scène | CV-SANTE-7 à 10 |
| `app-ui/…/ExerciseDetails.kt`, `ExerciseIllustration2027.kt` (depuis Work) | CV-GUIDES-2, 3, 9 |
| `app-ui/…/ExerciseExplorer2027.kt` (depuis Work) | CV-GUIDES-4, 5 |
| `experience-2027/…/pedagogy/ExerciseSheets.kt` ; `pedagogy/swim_freestyle.json` (nouveau) ; registre (entrée NONE du crawl) | CV-GUIDES-6, 7 |
| `docs/contracts/OUTDOOR-2027.md` | CV-OUTDOOR-4, 7 |
| `docs/contracts/OUTDOOR-JOURNAL-EXPERIENCE-20261018.md` | CV-JOURNAL-1, 6, 7, 8 |
| `docs/contracts/HEALTH-2027.md` | CV-SANTE-4 |
| `docs/contracts/CLAUDE-WORK-RELAYS.md`, `CLAUDE-WORK-ALIGNMENT.md` | §4 |

## 6. Dépendances bloquantes et ce qui peut attendre

**Bloquant avant tout raccord :**
1. **Fichiers Experience modifiés des deux côtés** (§5) : Claude les livre d'abord réconciliés ; un report à l'identique écraserait une garantie Android ou une décision.
2. **PR #99 qualifiée par tests hôte seulement** (`22b3f3ab`, reçu Grok : 123 tests, `androidTest` compilés, ni instrumentation ni Galaxy) **et non fusionnée dans Work.** CV-JOURNAL-8 (« Durée active »), CV-JOURNAL-6 (causes restantes) et CW-CODEX-001 à 004 ne valent pour Work qu'après une fusion qualifiée, qui attend la correction du formulaire (CV-JOURNAL-4) : sans elle, la fusion introduit une perte silencieuse de la durée active.
3. **`States2027.kt` / `Receipt2027`** à converger avant CV-COMMUN-1 et les reçus de CV-OUTDOOR-13.
4. **Curseur Santé v2** qui relit le v1, avant CV-SANTE-2 et CV-SANTE-3 : sinon, la mise à jour relit des années.
5. **Trois intégrations parallèles** sur `f7602b1a` : Work (#95), Codex (#99) et Grok (`9c2d25af` lu ; HEAD distant `f84d47f5` non lu). La surface de guidage (CV-OUTDOOR-14) et la signature de la page sortie (CV-OUTDOOR-2) sont à tenir avant toute fusion.
6. **Garde de qualification fondée sur un texte d'affichage** (`ActivityFacts.kt:34`) : passer à un champ typé avant de changer le libellé de source (CV-JOURNAL-6).

**Décision propriétaire, que ni Claude ni Work ne tranchent :**
- WC-SEC-O2. La question est soumise telle quelle : « Après une suppression, la restauration d'une sauvegarde plus ancienne doit-elle laisser supprimé ce que vous avez supprimé depuis ? » Dans les deux cas, l'écran de restauration le dira avant confirmation : « Cette sauvegarde date du <date>. <n> éléments supprimés depuis resteront supprimés. » D'ici là, aucun « définitivement » (CV-COMMUN-2).
- Gouvernance de L-GK-18 : des gardes de durée en montagne sont portées par Work (`2d33ecf5`) sans verdict d'audit. C'est à la coordination de trancher, pas à l'Experience.
- Toute validation Galaxy demande une bêta autorisée explicitement par le propriétaire.

**Fragile tant que les moteurs n'exposent pas de causes typées** (CW-ENGINES-001 et 002) : CV-SEANCE-2, CV-SEANCE-3, CV-OUTDOOR-5 et CV-OUTDOOR-6 reconnaissent des phrases. C'est acceptable provisoirement, si chaque reconnaissance est couverte par un test et si une phrase inconnue retombe sur « Le moteur indique : « … » » (ENGINES §2.5).

**Mesures physiques (Work, Galaxy)** : celles de la colonne « Bloquant » du §4, plus le clavier décimal et les conventions de charge (Lab 46).

**Peut attendre** :
- sélection de plusieurs fichiers à la restauration ;
- roadbook (CV-OUTDOOR-13), tant que G54 n'est pas exposé dans le produit ;
- recette de CV-TESTS-7, jusqu'à la prochaine bêta autorisée ;
- port de CL-11 (`1118c20d`, ex-G16) dans la fiche et l'aperçu à la demande, natation comprise ;
