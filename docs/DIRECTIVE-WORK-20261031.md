# Directive de Claude à Work — 31 octobre 2026

Décision **D-17** du registre de [DIRECTION-CLAUDE](DIRECTION-CLAUDE.md) §0. Elle **remplace** toute consigne de répartition antérieure qui la contredit. Vérifié sur GitHub le 31/10 au matin.

## 1. Pourquoi on tourne en rond

1. **Le même travail est confié deux fois.** Le tutoiement du moteur a été fait par MiniMax (5 commits CW-UX27-019) et par Claude (`742cd356`). L'un des deux est perdu.
2. **On documente au lieu d'avancer.** GLM a produit cinq reçus « campagne CI morte en deux secondes ». Une CI qui ne démarre pas est un problème de configuration à remonter une fois, pas à documenter cinq fois.
3. **Des branches partent de bases périmées** (#247 depuis la `main` du 19/09).
4. **Les prompts sont trop légers** : ils ne disent ni la base exacte, ni les commits à prendre ou à écarter, ni le livrable, ni la preuve attendue. Chaque agent reconstitue, différemment.

## 2. Règles de Work à partir de maintenant

Tout prompt envoyé à un agent contient **ces six rubriques**, sinon il n'est pas envoyé :

| Rubrique | Contenu exigé |
| --- | --- |
| **Base** | Branche et SHA exacts de départ. Jamais `main`. |
| **À prendre / à écarter** | Liste des commits ou PR à intégrer, et ceux à ne **pas** reprendre. |
| **Livrable** | Ce que la personne verra ou pourra faire en plus, en une phrase. |
| **Fichiers** | Les fichiers que l'agent possède pour ce lot. Un fichier ne peut appartenir qu'à **un seul** agent à la fois. |
| **Preuve** | Le ou les tests nommés qui doivent passer, et rien de plus. |
| **Interdits** | Ce qu'il ne doit pas faire (ex. relancer la CI, réécrire des références « golden », toucher un fichier d'un autre agent). |

Et trois règles de conduite :
- **Un seul porteur par chantier.** Avant d'attribuer, vérifier le registre des relais : si un chantier est déjà attribué ou fait, ne pas le réattribuer.
- **Pas de reçu sans code.** Un commit qui ne contient que de la documentation de campagne ou de reçu n'est pas une avancée ; on le limite au strict nécessaire, une fois par lot.
- **CI** : un agent sans banc Android ne déclenche pas de campagne. Il livre ses tests JVM/Robolectric locaux ; **Codex** qualifie sur la convergence.

## 3. L'état réel au 31/10

| Branche | Contenu utile | Décision |
| --- | --- | --- |
| `codex/experience-convergence-batch-20261031` (`5ce77559`) | Convergence #243 + tous les lots Claude jusqu'au Studio | **Base de la candidate.** |
| `ccr-2063f853-zxv9rl` (`742cd356`) | Tutoiement du moteur sportif, détecteurs bilingues | **À prendre.** Absent du batch Codex. |
| `minimax/sport-loop-vertical-20261031` (`8d6b6280`) | `dd124ce0` Programmes tutoiement ; `53cc9597` carte « Faite » (D-14 §3) ; `8d6b6280` semaine sportive sans dette | **Prendre ces trois commits.** |
| même branche | `7e481bf3`, `afea54aa`, `8d170648`, `547286c1`, `d5921e58` (tutoiement du moteur, CW-UX27-019) | **Écarter.** Doublon de `742cd356`, et défaut réel : les détecteurs n'y reconnaissent plus l'ancienne forme, donc les plans déjà enregistrés ; ~20 « vous/votre/vos » restants. |
| `minimax/sport-loop-autonomous-20261030-r2` (#248) | Bilan : sauté / remis / interrompu | **Prendre avec les trois corrections** du relais CW-UX27-022. |
| #247 | Même travail depuis la `main` du 19/09 | **Fermer.** |
| `glm/data-trust-20261030` | `44242175` (la sauvegarde n'annonce un succès qu'après relecture vérifiée) ; `cbf1a4a0` (parcours de confiance de bout en bout) | **Prendre ces deux commits.** Les reçus CI : ne pas reprendre. |

## 4. Ordre des travaux

### Étape 1 — Codex : la candidate bêta 1 (une seule convergence)

Une branche `codex/candidate-beta1-20261031` depuis `5ce77559`, qui reçoit, dans l'ordre : `742cd356` ; `dd124ce0`, `53cc9597`, `8d6b6280` ; #248 avec ses trois corrections ; `44242175`, `cbf1a4a0`. Conflits attendus et règle :
- `experience-2027/.../training/OnDemandWords.kt`, `engines/TrajectoryExplainer.kt`, phrases d'`engine-core` : **la version de `742cd356` gagne**.
- `Training2027Host.kt` : MiniMax a extrait l'hôte de « Et maintenant » dans `NextAfterSessionBinding` : **garder son extraction**, à condition que `Training2027JourneyTest` et `NextAfterSessionTest` passent.
- `TrainingReport.kt` : fusion des deux changements (états de #248 + tutoiement Claude).
Preuve : suites JVM `engine-core`, `experience-2027`, Robolectric complet `app-ui`, Lint, **une** campagne native ciblée sur le parcours sportif. Rapport : la liste des échecs, rien d'autre. **Cette branche devient la seule base de tous les agents.**

### Étape 2 — en parallèle, sur la base de l'étape 1 dès qu'elle existe

- **MiniMax** : finir la boucle sportive (prompt §5.1).
- **GLM** : confiance dans les données et Assistant (prompt §5.2).
- **Claude** : relecture des écrans livrés, le Chemin C0/C1 quand ils arrivent.

### Étape 3 — décision du propriétaire

Quand l'étape 1 est verte : le propriétaire décide de la **recette physique Galaxy** (liste dans DIRECTION-CLAUDE-REPRISE-20261030 §8). Pas de signature ni de Release sans sa décision.

## 5. Prompts prêts à envoyer

### 5.1 MiniMax

> **Base** : `codex/candidate-beta1-20261031` (SHA donné par Codex à la fin de l'étape 1). Pas d'autre base.
> **Livrable** : la boucle sportive se fait de bout en bout sans accroc : ouvrir l'application → toucher l'orbe → aperçu → démarrer → séance avec une douleur déclarée et une pause en arrière-plan → bilan « Et maintenant » → retour à Jour avec la carte « Faite » et la semaine mise à jour.
> **À faire** : (1) la réserve R-01 (D-11) : en texte agrandi et en paysage court, la puce « ← Revenir à … » du Copilote reste épinglée hors de la liste ; (2) **un seul test de parcours Robolectric** qui enchaîne les sept étapes du parcours de référence (DIRECTION-CLAUDE-REPRISE-20261030 §5) ; (3) corriger ce que ce test révèle.
> **Fichiers à toi** : `Training2027*.kt`, `TrainingPages2027.kt`, `Today2027.kt`, `AssistantScreen.kt` (pour R-01 seulement), `experience-2027/.../training/*`, `experience-2027/.../today/*`.
> **Preuve** : le nouveau test de parcours + `Training2027JourneyTest` + `NextAfterSessionTest` + `SportWeek2027Test`.
> **Interdits** : ne pas retoucher les phrases du moteur (fait, `742cd356`) ; ne pas déclencher de CI ; pas de reçu documentaire au-delà d'un court résumé dans la PR.

### 5.2 GLM

> **Base** : `codex/candidate-beta1-20261031`. Ta branche `glm/data-trust-20261030` est reprise par Codex : ne la poursuis pas.
> **Livrable** : (1) Santé dit honnêtement l'absence de données : « Aucune donnée Santé pour l'instant » + un bouton « Connecter une source » (ouvre la synchronisation) ; « indisponible » reste réservé à une vraie erreur ; (2) l'accueil Santé ne montre plus la carte de charge sportive « Ton corps · 7 derniers jours » (D-16) ; (3) l'Assistant tutoie (≈120 textes d'`engine-core` : `Assistant*`, `Conversation*`, `Capability*`), **avec des détecteurs qui reconnaissent les deux formes**, comme `742cd356` l'a fait pour le moteur sportif ; (4) l'Assistant ne fige jamais l'écran : délai borné et repli vérifiés par un test.
> **Fichiers à toi** : `Health2027*.kt`, `HealthHome*`, `experience-2027/.../health/*`, `engine-core/.../Assistant*.kt`, `Conversation*.kt`, `Capability*.kt`, `AssistantScreen.kt` **sauf** le bandeau de retour (MiniMax, R-01).
> **Preuve** : les tests existants de ces fichiers + un test de l'état vide Santé + un test de délai de l'Assistant.
> **Interdits** : **ne déclenche plus aucune campagne CI** et n'écris plus de reçu de CI ; Codex qualifie. Ne réenregistre aucune référence « golden ».

### 5.3 Codex

> L'étape 1 du §4, telle qu'écrite. Puis, à chaque lot MiniMax ou GLM : une réception **par lot**, pas par commit, sur la candidate, avec la même règle des conflits.

## 6. Budget de preuve (D-18) — chiffré, non négociable

Le nombre de tests n'est pas un indicateur d'avancement. À partir de maintenant :

| Situation | Preuve **maximale** autorisée |
| --- | --- |
| Correction limitée | Le test qui reproduit le défaut + les tests de la classe touchée. Rien d'autre. |
| Fonctionnalité | Un test de parcours nouveau + les classes de test des fichiers modifiés. |
| Réception d'un lot par Codex | Les classes de test des fichiers modifiés par le lot. **Pas** de suite complète. |
| Candidate (une par bêta) | **Une** suite complète JVM + Robolectric, **une** campagne native ciblée, Lint. Une seule fois. |

Interdits :
- **Requalifier un SHA déjà qualifié.** Une preuve obtenue sur un commit reste valable tant que ses fichiers ne changent pas.
- **Relancer une campagne sans hypothèse nouvelle** (« pour être sûr » n'est pas une hypothèse).
- **Écrire un reçu de plus de 30 lignes**, ou un reçu par commit. Un reçu par lot : ce qui a été pris, ce qui a été écarté, les échecs. C'est tout.
- **Ajouter des tests qui testent des tests** (contre-épreuves de l'outillage de preuve, vérifications de reçus) sans défaut réel constaté.

Le temps gagné va aux fonctionnalités du parcours de référence.

## 7. Le chef de chantier (D-19, 31/10 au soir) — remplace la lecture stricte des §2 et §5

**Les rôles.** Claude est l'architecte : il fixe la vision et les plans, passe sur le chantier de temps en temps (quelques heures, parfois après plusieurs jours d'absence quand son quota est atteint), vérifie que les plans sont suivis et corrige le cap. **Work (ou Mistral) est le chef de chantier** : il a l'autorité sur l'équipe au quotidien et n'attend pas Claude pour avancer. Claude peut donner un ordre direct de temps en temps ; ce n'est pas la règle.

**Ce qu'on attend du chef de chantier.**
1. **Comprendre la vision au point de pouvoir la retranscrire** avec ses propres mots : [DIRECTION-CLAUDE](DIRECTION-CLAUDE.md), [LE-CHEMIN-EXPERIENCE](LE-CHEMIN-EXPERIENCE.md), [DIRECTION-CLAUDE-REPRISE-20261030](DIRECTION-CLAUDE-REPRISE-20261030.md) (parcours de référence, priorités bêta), les décisions D-01 à D-19. En cas de doute sur le sens, il tranche dans l'esprit de ces documents et consigne son choix ; Claude le relira.
2. **Composer lui-même les prompts** à partir de l'état réel : ce que les autres viennent de livrer, ce qui reste dans le parcours de référence, ce que la dernière réception a montré. Les prompts écrits par Claude (§5, §8) sont des **modèles et des intentions**, pas des textes à recopier : il les adapte à ce qui a changé depuis.
3. **Dimensionner le travail selon l'outil**, comme on choisit l'ouvrier selon la tâche :

| Ouvrier | Capacité | Lui confier |
| --- | --- | --- |
| **MiniMax, GLM** | Quota large : lots de plusieurs heures, voire dizaines d'heures | De **gros chantiers** complets : une boucle entière, un univers entier, une conversion de domaine, une fonctionnalité de bout en bout |
| **Codex** | Intégration, qualification, Android | Réception des lots dans `main`, candidates, convergences, défauts transverses |
| **Mistral Code, Grok, Grokbot, GitHub Copilot** | Petites tâches rapides | Finitions, corrections ponctuelles, textes, petits défauts relevés en relecture |

   Un outil s'utilise **parce qu'il apporte quelque chose**, pas pour l'occuper. Un agent sans tâche utile reste au repos.
4. **Ne pas vider le pot de peinture.** Le budget (temps, quota, tests) donné pour une tâche est un plafond, pas un objectif. Une pièce repeinte est finie quand elle est bien peinte : pas cinquante couches pour prouver le travail. Concrètement : pas de tests en plus de ce que D-18 demande, pas de reçus pour montrer l'effort, pas d'élargissement d'un lot hors de son but pour « remplir ». Le temps restant va au chantier suivant.
5. **Ni micro-lots, ni lots démesurés.** Un lot change visiblement ce que la personne voit ou peut faire. Une critique de cohérence se corrige en rendant le prompt cohérent, pas en le découpant en centimètres.

**Ce qui reste fixe** : la base (`main`, une branche par lot, supprimée à la réception) ; un seul porteur par fichier à la fois ; pas de CI déclenchée par un agent sans banc (Codex qualifie) ; le budget de preuve D-18 ; les données, garanties et capacités sacrées (PROJECT-LAWS). Les six rubriques du §2 restent la **trame** d'un prompt de gros chantier ; un prompt de finition peut tenir en trois lignes.

**Ce que Claude regarde à son passage** : l'avancée du parcours de référence (en écrans et en gestes, pas en nombre de commits), les doublons, les dérives de vision, et le registre des choix consignés par le chef de chantier.

## 8. Modèle de prompt pour GLM — tutoiement des écrans de données et de réglages

À adapter par le chef de chantier selon ce qui a été reçu entre-temps.

> **Base** : `main` après la réception de `glm/health-assistant-tu-20261031`.
> **Livrable** : les écrans de GLM (Santé, synchronisation, sauvegarde, Assistant et ses réglages, inventaire des données) tutoient, sans un seul « vous / votre / vos » affiché.
> **Périmètre** (≈130 textes) : `HealthSync.kt`, `Health2027.kt`, `HealthConnectScreen.kt`, `HealthConnectDataEntry.kt`, `SamsungHealthDataEntry.kt`, `HealthBackupPanel.kt`, `SyncHubScreen.kt`, `AssistantSettingsScreen.kt`, `AssistantReadiness.kt`, `DataInventory.kt` ; tests qui citent ces textes. Détecteurs bilingues. Outil : `tools/tutoiement-kotlin.py`, résultat relu.
> **Preuve** : classes de test des fichiers modifiés. **Interdits** : CI, « golden » réenregistrés, textes juridiques ou système, citations.
> Ce lot est moyen pour GLM : le chef de chantier peut l'associer à un autre chantier de son domaine plutôt que de l'envoyer seul.

## 9. Le cadre s'adapte à l'ouvrier (D-21, 31/10 au soir)

Un même cadre pour tous est soit trop lâche pour l'un, soit trop lourd pour l'autre. Le chef de chantier règle le cadre sur ce que chaque agent a **prouvé**, et le revoit quand les résultats changent.

**Cadre autonome** (aujourd'hui : **GLM**, Codex). L'agent a livré des lots complets, sur la bonne base, sans travail manquant. Il reçoit un but, un périmètre, des interdits et des preuves, puis travaille seul. On ne le met pas au repos tant qu'il y a un chantier utile : un agent fiable inoccupé, c'est du chantier perdu.

**Cadre strict** (aujourd'hui : **MiniMax**). Constat répété : longues sessions, travail livré à moitié, temps perdu sur des détails, bases périmées (#247, branche verticale, branche de récupération). Ses prompts contiennent ces règles **mot pour mot** :

1. **Base** : `main` au SHA donné. Ton premier message affiche `git log -1`. Si ce n'est pas cette base, tu t'arrêtes.
2. **Liste fermée de livrables, numérotés.** Le compte rendu reprend chaque numéro avec « fait », « pas fait » ou « bloqué : raison ». Un livrable non mentionné compte comme pas fait.
3. **Lance le test après chaque correction.** Jamais deux corrections sans relancer. Ne modifie pas un écran pour faire passer un test : si le test échoue, cherche d'abord dans le test.
4. **Temps proportionné.** Une tâche simple se règle en minutes. Si un point te bloque plus de 30 minutes, note-le « bloqué » et passe au suivant. On juge le résultat, pas la durée.
5. **Rien hors de la liste.** Ni refonte, ni rapport long, ni test ajouté pour montrer l'effort.

Ce cadre n'est pas une punition : il rend l'agent utile. Un agent passe du cadre strict au cadre autonome après **deux lots consécutifs** complets, sur la bonne base, reçus sans reprise importante. Il repasse au cadre strict s'il livre un lot à moitié.

**Pour tous** : le temps passé n'est pas une preuve de travail (§7, « ne pas vider le pot »). Un lot qui dure beaucoup plus que prévu s'arrête et rend compte de ce qui bloque.

## 10. Gel des fonctionnalités de la version finale (D-22, 31/10/2026)

**La liste ci-dessous est la version finale.** Tout ce qui n'y figure pas va en **V2**, sans exception, quelle que soit la qualité de l'idée. Après la dernière candidate, on ne corrige plus que des défauts. Seul le propriétaire peut rouvrir ce gel.

### A. L'instrument vivant (existe, à finir et à qualifier)

| Univers | Contenu final |
| --- | --- |
| **Jour** | Orbe et séance du jour, brief, carte « Faite » (D-14), semaine sportive, geste du jour, titre de la semaine sourcé |
| **Entraîner** | Séances (à la demande, planifiées, Studio), Programmes (course, HYROX, préhension, enchaînements, natation), Exercices (fiches, croquis), tests et batteries de repères ; parcours de référence complet (DIRECTION-CLAUDE-REPRISE §5) : aperçu, arène, ajustements, douleur, pause/reprise, bilan « Et maintenant », journal |
| **Corps** | Corps numérique (instrument, temps, comparaison), Progrès, Santé (archive, mesures, sources Health Connect et import Samsung Health existant), états vides honnêtes |
| **Le Fil et Chapitres** | Vie lisible, faits et projections distincts, archive Santé avant le sport (D-10) |
| **Explorer / Outdoor** | Enregistrement d'une sortie, suivi d'un itinéraire, fond de carte avec consentement, trace et export |
| **Assistant** | Modèle local, délai borné et repli, reprise de conversation, retour vers l'objet questionné (R-01), tutoiement |
| **Paramètres** | Écran unique (D-15), verrouillage, sauvegarde et restauration vérifiées, sources de données |
| **Transversal** | Tutoiement partout (D-16), 360 dp, clair et sombre, texte 200 %, TalkBack |

### B. Le Chemin (à construire : plan directeur C0–C7)

C0 ontologie et cartographie ; C1 corpus d'évaluation ; C2 comprendre et qualifier ; C3 situer ; C4 composer et vérifier ; C5 bibliothèque de méthodes v1 et fiches défi ; C6 expérience Ambition (entrée par l'orbe, dialogue en quatre temps, page Ambition, sceau de couverture, exigences dans le Corps, chemin sur le Fil) ; C7 boucle de révision. **Critère de fin** : la démonstration « cinq ambitions, une seule machine » sur S21+, hors ligne (plan directeur §8).

### C. En V2 (hors version finale)

- **Samsung Health direct**, **Strava** : dépendent d'un accord ou d'une autorisation d'un tiers, hors de notre contrôle ;
- ~~**IA dans le cloud**~~ : **retiré de la V2 par D-28 (01/11)**. Mistral et Claude font partie de la version finale, avec repli hors ligne (D-29, D-30) ;
- **variantes du widget**, **mobilité mesurée** : améliorations, pas des manques ;
- toute **nouvelle discipline, nouveau programme ou nouvel univers** non listé en A ou B (une ambition nouvelle passe par Le Chemin, pas par du code dédié).

### D. Ce qui reste permis après le gel

Corriger un défaut, compléter une fonctionnalité **listée** qui ne marche qu'à moitié, du contenu de pack (méthodes, fiches, exercices) qui ne demande aucun code moteur, et la finition visuelle et des textes.

## Règle de test et d'APK (rappel du propriétaire, 02/11)

1. **APK propriétaire seulement à une grosse étape :** un lot de corrections, de grosses nouveautés ou une avancée importante. Jamais une APK par correction, ni une par jour.
2. **Entre deux, la qualification ne passe pas par le propriétaire :** Codex utilise ses émulateurs, l'émulateur Android Studio et le S21+, qui est l'appareil de test physique.
3. **Le propriétaire fait les retours de bêta** sur les grosses versions uniquement.
4. **Chaque APK propriétaire porte un numéro de version incrémenté.**

