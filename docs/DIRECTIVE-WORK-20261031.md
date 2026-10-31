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

## 7. Amendement du 31/10 (soir) — base, ampleur des prompts, pas d'initiative

**Base mise à jour.** La candidate bêta 1 est reçue dans `main` (PR #252, `adeb8861`). **Toute branche part de `main`**, pas de la branche de Codex citée au §4–§5. Une branche par lot, supprimée à la réception.

**Ampleur.** Un prompt est un **lot complet** qui change visiblement ce que la personne voit ou peut faire. L'avancée se mesure en mètres, pas en centimètres :
- les six rubriques du §2 servent à rendre le lot **clair**, jamais à le rendre **petit** ;
- un prompt jugé incohérent ou trop ambitieux se corrige en le rendant cohérent, **pas en l'amputant** en micro-tâches ;
- le budget de preuve (§6) limite les tests, pas l'ambition des fonctionnalités.

**Pas d'initiative sur le fond.** Work transmet les prompts de Claude **tels quels**. Il ne les reformule pas, ne les réduit pas, n'ajoute ni ne retire de travail, et ne crée aucun chantier que Claude ou le propriétaire n'ont pas décidé. S'il voit une contradiction ou un lot trop gros, il le signale à Claude **en une ligne** avant l'envoi ; si Claude confirme, il l'envoie entier.

**Doublons.** Les commits de GLM sur la sauvegarde et le parcours de confiance sont dans `main` ; le lot « Santé / Assistant » de GLM (`glm/health-assistant-tu-20261031`) est reçu par Codex, pas poursuivi par GLM.

## 8. Prompt suivant de GLM — tutoiement des écrans de données et de réglages

> **Base** : `main` (SHA courant, au moins `adeb8861` + la réception du lot précédent). Branche `glm/tu-donnees-20261031…`.
> **Livrable** : tous les écrans que tu possèdes (Santé, synchronisation, sauvegarde, Assistant et ses réglages, inventaire des données) tutoient, sans un seul « vous / votre / vos » affiché, et les parcours qui les traversent passent.
> **À faire, en un seul lot** : convertir les textes affichés (environ 130) de : `HealthSync.kt` (26), `Health2027.kt` (12), `HealthConnectScreen.kt` (12), `HealthConnectDataEntry.kt` (9), `SamsungHealthDataEntry.kt`, `HealthBackupPanel.kt` (7), `SyncHubScreen.kt` (7), `AssistantSettingsScreen.kt` (8), `AssistantReadiness.kt` (6), `DataInventory.kt` (8, `engine-core`). Mettre à jour les tests qui citent ces textes. Un détecteur qui reconnaît une phrase doit accepter les deux formes. Outil de conversion à ta disposition : `tools/tutoiement-kotlin.py` ; relire le résultat, ne pas l'appliquer à l'aveugle (formules genrées : « Reprends quand tu veux », pas « quand tu es prêt »).
> **Fichiers à toi** : ceux ci-dessus, et seulement eux.
> **Preuve** : les classes de test des fichiers modifiés.
> **Interdits** : CI, reçu de CI, réenregistrement de « golden » (appliquer les mêmes remplacements de texte), textes juridiques ou de consentement imposés par la plateforme, citations éditoriales.
> **Ambition** : si en convertissant tu trouves un autre défaut de texte (faute, formulation fausse, message qui renvoie à un écran supprimé) dans ces mêmes fichiers, corrige-le dans le même lot.
