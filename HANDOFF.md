# HANDOFF — reprise technique et passation Claude Code, 19 septembre 2026

## Cycle long en cours — isolation du crash Assistant, fil de discussion, allure chiffrée

**Branche de travail de ce cycle : `claude/programme-sport-handoff-jjr9go`.** `main` n'avait reçu que des commits documentaires après la 0.32 tandis que `cycle/mega-beta-90` portait les vrais correctifs du premier retour physique (singleton moteur, feuille de route adaptative, Sync Hub) sans que les deux lignes ne soient fusionnées entre elles ; cette branche fusionne les deux avant de poursuivre. Ni `main` ni `cycle/mega-beta-90` n'ont encore reçu ce travail ; GitHub reste la source de vérité et cette branche doit être fusionnée avant qu'une nouvelle Release ne soit taguée.

Répond au second retour physique consigné plus bas (`cycle/mega-beta-90`, commit `1af7144`) : crash « bonjour » persistant avant 12 Go, crash juste après une réponse complexe à 12 Go, ergonomie « 1 message/1 réponse » rejetée, plan d'entraînement non visualisable.

Travail réalisé dans ce cycle, détaillé dans `DECISIONS.md` (2026-09-19) et `CHANGELOG.md` :
1. **Isolation du moteur IA local dans un processus dédié** (`InferenceService` sur `:inference`, IPC `Messenger` via `RemoteInferenceClient`/`NativeInferenceEngine`) : un crash natif ou un arrêt mémoire système sur ce processus ne peut plus faire fermer l'application — cause racine retenue pour les deux crashs constatés, qu'aucun `try/catch` Kotlin ne pouvait intercepter puisqu'ils ne sont pas des exceptions JVM. Contrôle préalable de mémoire système, budget mémoire natif réduit.
2. **Assistant refondu en fil de discussion persistant** (écran de conversation type messagerie, gestion complète des conversations — nouvelle/liste/renommer/archiver/supprimer — sans migration Room, type de journal générique `conversation_meta`).
3. **Allure chiffrée obligatoire sur les objectifs de course** dans la feuille de route adaptative (`m:ss/km`, distance nommée ou personnalisée).
4. **Identité visuelle corail/sarcelle/ambre** remplaçant la palette bleu dominant (couleur primaire du thème, boutons, bulles de conversation) et **densification des composants partagés `Panel`/`Page`** (marges et rayons réduits) pour atténuer l'effet de grandes cartes vides empilées sur tous les écrans qui les utilisent.
5. **Écran Aujourd'hui refondu en centre opérationnel** : priorité (couleur sémantique), intensité, durée estimée et objectifs servis affichés pour la proposition du jour ; actions rapides autre sport/douleur/sans matériel, ce dernier réellement branché sur le calcul (`Coach.build(..., withoutEquipment)`).
6. **Objectifs accessibles en un geste** : bouton « Feuille de route » ajouté sur chaque objectif du Coach multisport ; navigation de l'Assistant vers un objectif ouvre sa feuille de route plutôt que son formulaire de modification.
7. **Début de design system documenté** : `Tokens.priorityColor` (nouveau fichier `DesignTokens.kt`) centralise la couleur de priorité, réutilisée par Aujourd'hui et le Coach.
8. **Audit du code existant** : l'affichage détaillé séries/répétitions/charge/repos/tempo/RIR pour les objectifs de force (`Step.label()`/`PlanDialog`) et l'horizon des prochaines séances existaient déjà avant ce cycle — confirmés par lecture du code, non réécrits.
9. Tests ajoutés : isolation/échec propre sans modèle installé, gestion des conversations, allure chiffrée. Voir `KNOWN_ISSUES.md` pour l'état détaillé, point par point, de ce qui est traité par le code contre ce qui reste à confirmer sur Galaxy physique.

**Suite après correction explicite de l'utilisateur** : le report ci-dessus (« volontairement non entrepris ») a été rejeté comme clôture prématurée — un cycle long ne s'arrête pas à un lot vérifié, il continue jusqu'à une transformation réellement substantielle. Repris et poursuivi dans la foulée (détail dans `DECISIONS.md`, 2026-09-19, « reprise après correction explicite ») :
10. **Navigation** : le Coach multisport (objectifs) est désormais un sixième élément permanent de la barre de navigation inférieure (« Objectifs »), plus seulement une tuile d'accès rapide ; les boutons Synchro/Assistant de la barre supérieure se masquent quand l'écran correspondant est déjà ouvert.
11. **Design system étendu** : `Tokens.priorityColor` couvre désormais aussi la liste des objectifs du Coach, le programme d'objectifs, les objectifs de course et l'écran Progrès (pas seulement Aujourd'hui/Coach). Toujours partiel (typographie/espacements pas systématisés) — le chantier continue, il n'est pas déclaré clos.
12. **Aujourd'hui moins chargé** : les trois panneaux « Construire une référence »/« Course à pied »/« Ce que vous avez fait » sont regroupés en un seul panneau « Plus d'outils », sans changer un seul bouton ni une seule action.
13. **Contrôle thermique de l'inférence locale** : refus explicite de toute nouvelle inférence au-delà de `PowerManager.THERMAL_STATUS_SEVERE`, en plus du contrôle mémoire déjà en place — même chemin d'erreur ordinaire, jamais un crash.

**Revue systématique finale du produit (20 septembre 2026)**, hors dépendance au gate CI instable — recherche ciblée de fonctionnalités décoratives, d'échecs silencieux et d'incohérences de navigation :
14. **Faux bouton d'activation du relais Cloud IA corrigé** : le panneau « Relais Cloud IA facultatif » affichait un bouton « Activer »/choix de fournisseur (Gemini/OpenAI) entièrement décoratifs — état Compose local sans aucun appel à `AssistantGateway.configureCloud`, affichant « Actif » alors que rien ne changeait réellement. Remplacé par un état honnête, conforme à la convention `ConnectorStatus` déjà en place pour Samsung/Strava.
15. **Synchronisation Health Connect silencieuse corrigée** et **navigation fantôme corrigée** (aucun des 5 onglets d'origine ne reste sélectionné quand un écran de recouvrement est ouvert) — détail dans `DECISIONS.md`, 2026-09-20.
16. **Nouvelle version signée 0.33.0/code43** pour cette production : voir plus bas.

**Instabilité CI investiguée en profondeur, traitée comme incident distinct et non bloquant** : treize gates CI consécutifs ont échoué sur le même motif (`ComposeTimeoutException` sur une navigation ordinaire, sous-ensemble de tests touchés différent à chaque run), **déjà présent avant tout changement de ce sous-cycle** et **jamais lié au code applicatif livré** (confirmé par lecture des treize traces d'échec, y compris les deux runs sur la version 0.33.0/code43 elle-même). Trois hypothèses distinctes testées et infirmées par preuve : synchronisation de test insuffisante, pression mémoire du fork JVM (`maxHeapSize`), accumulation d'état natif Robolectric (`forkEvery`). Une quatrième tentative de rerun pur n'a pas non plus donné de run vert. Détail complet, preuves et pistes de reprise dans `docs/INCIDENT-CI-INSTABILITE-2026-09-19.md`. **Validation alternative indépendante mise en place** : `benchmark-assistant-contract.yml` (workflow existant du dépôt, déclenché sur cette branche), qui exécute le véritable moteur LiteRT-LM avec le modèle de production sur 20 scénarios de contrat réalistes, entièrement indépendant de Robolectric. Conformément à l'instruction reçue, ce point n'est plus retenté sans preuve nouvelle et ne bloque plus la production de la méga-bêta.

**Validation** : dernier gate CI **complet et entièrement vert** avant l'apparition de cette instabilité : [35468201182](https://github.com/paulhug/programme-sport/actions/runs/35468201182) sur `claude/programme-sport-handoff-jjr9go`, source `58c49877aece6f0b7dae7a877134d78ab5e61e29`. Compile, l'ensemble de la suite de tests applicatifs (content, engine-core, connectors, app-ui — historiquement 807 tests), l'assemblage Debug et Lint Debug sans erreur, l'audit de l'historique Git, 26 tests Python et les audits OSV runtime (127) et outillage (134) sans avis. Chaque commit de ce cycle (navigation/design system/revue systématique/version 0.33.0) a été validé par CI : **compilation, tests JVM purs (`content`/`engine-core`/`connectors`), assemblage Debug, Lint Debug et audits sécurité/dépendances/git confirmés à chaque fois** (13/13 runs), mais aucun de ces runs n'est entièrement vert à cause de l'instabilité Robolectric/Compose décrite ci-dessus, indépendante de ces commits.

## Production de la méga-bêta 0.33.0/code43

**Nouvelle version** : `versionCode` 42→43, `versionName` 0.32.0→0.33.0 (`app-ui/build.gradle.kts`), pour garantir une empreinte SHA-256 distincte de la bêta 0.32.0/code42 déjà publiée. Même certificat de signature Preview, même `applicationId`. `build-preview.yml` et `tools/package_delivery.py` mis à jour en conséquence (voir `DECISIONS.md`, 2026-09-20).

**Absence de migration destructive** : la table Room `journal` (schéma version 18, inchangé depuis le début de ce cycle) stocke tous les types d'événements de façon générique ; aucune nouvelle entité, colonne ou migration n'a été nécessaire. L'installation de 0.33.0 par-dessus 0.32.0 ne doit provoquer aucune perte de données (à confirmer sur Galaxy, scénario « Persistance » de la recette).

**Vérification explicite du contenu de la transformation avant production** (0.33.0 n'est pas un simple renommage de 0.32.0) :

| Transformation demandée | Vérifiée dans le code | Où |
| --- | --- | --- |
| Fil de discussion Assistant réellement persistant | Oui | `ChatThread`/écran de conversation type messagerie, historique complet chargé et affiché (point 2 ci-dessus) |
| Reprise/continuation de conversation | Oui | `repo.conversation()` (pagination), liste des conversations, chargement du contexte historique canonique |
| Stabilité mémoire IA locale améliorée | Oui | Isolation processus `:inference` (`InferenceService`/`RemoteInferenceClient`), contrôle mémoire système avant inférence |
| Protections thermiques | Oui | Refus explicite de nouvelle inférence au-delà de `PowerManager.THERMAL_STATUS_SEVERE` (point 13) |
| Assistant connecté aux actions réelles du moteur | Oui | `AppModel.confirmAssistant()` → `Repository.confirmAssistant()`, `AssistantGateway` (tiers de consentement HEALTH/MEDICAL) |
| Écran Aujourd'hui redessiné | Oui | Centre opérationnel : priorité, intensité, durée, objectifs servis, actions rapides branchées (point 5) |
| Navigation revue | Oui | Objectifs en 6ᵉ élément permanent, boutons Synchro/Assistant masqués si déjà ouverts, onglet fantôme corrigé (points 10, 15) |
| Design system cohérent | Partiel, assumé | `Tokens.priorityColor`/`intensityContainerColor` centralisés et réutilisés sur les écrans concernés ; pas étendu artificiellement aux ~115 fichiers restants (risque non justifié, instruction reçue) |
| Objectifs/trajectoires réellement exploitables | Oui | Feuille de route adaptative accessible en un geste depuis chaque objectif du Coach |
| Plan d'entraînement visible pour objectifs de course | Oui | Allure chiffrée obligatoire (`m:ss/km`), feuille de route dédiée |
| Prescriptions détaillées séries/reps/charge/repos/tempo/RPE-RIR | Oui (préexistant, confirmé) | `Step.label()`/`PlanDialog`, champs Tempo/RIR du Builder |
| Horizon des prochaines séances | Oui (préexistant, confirmé) | « Prochains entraînements » du Coach |
| Corrections de la revue systématique finale | Oui | Cloud IA (faux bouton retiré), Health Connect (échec silencieux corrigé), navigation fantôme (points 14–15) |
| Absence de faux boutons/fonctions décoratives | Oui | Revue ciblée du 20 septembre : seul cas trouvé était le relais Cloud IA, corrigé (point 14) |

**Build signé — publié en prerelease GitHub, résultat vérifié** :

**Release officielle : [v0.33.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.33.0-beta)**, publiée automatiquement par [build-preview.yml, run n°20](https://github.com/paulhug/programme-sport/actions/runs/35502239480) (`publish_release=true`), premier build produit depuis l'ajout de cette règle durable (voir `DECISIONS.md`, 2026-09-20, « publication automatique en prerelease GitHub »). **Source construite : commit `fb00746a8665eea88ad22e9826d070defad68128`** — vérifié à la fois par le `head_sha` du run GitHub Actions et par `git rev-parse HEAD` exécuté à l'intérieur du job lui-même (`source-sha.txt`), les deux concordent exactement. C'est le HEAD de la branche au moment de ce build, incluant l'intégralité du cycle final (revue systématique, incrément de version, documentation complète, et la règle de publication automatique elle-même).

- **Empreinte SHA-256 de l'APK publié** (identique pour les trois noms de fichier, jointe dans `SHA256SUMS.txt` de la Release) : `a4dd979b24d2c90fe0bb8583e39534ec29b313da5b98fb53f0ba596e2042ad6c` — **distincte** de l'empreinte de la bêta 0.32.0/code42 déjà publiée (`7ee347a312dca426f419da025ee5cb7ac6b25c18269ec1fdef5f1c0e947b40d9`), conformément à l'exigence de ne pas livrer un APK renommé mais identique.
- **Certificat de signature** : vérifié conforme à l'empreinte historique attendue `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f` (même clé Preview que 0.32.0, aucun changement de clé).
- **applicationId** : `com.programmesport.adaptive.preview` (vérifié dans le manifeste extrait de l'APK signé).
- **versionCode/versionName** : `43`/`0.33.0` (vérifiés dans le manifeste extrait de l'APK signé, pas seulement dans le code source).
- **Audit sécurité statique de l'APK** (`tools/audit_apk_security.py`) : 22/22 contrôles réussis, aucun échec.
- **Contenu sensible** : contrôle explicite de l'archive APK pour l'absence de keystore/mot de passe/secret — passé.
- **Aucun second APK reconstruit pour la Release** : le binaire publié est exactement celui produit et vérifié par ce même run (certificat, `applicationId`, version, contenu, audit — voir ci-dessus), copié tel quel dans la Release, pas rebuild séparé.
- **Contenu de la Release** : APK signé (3 noms de fichier identiques, compatibilité avec la convention 0.32.0), `SHA256SUMS.txt`, `apk-security.json`, `source-sha.txt`, notes de Release avec provenance complète (commit, run CI, certificat, version) et changelog extrait automatiquement de `CHANGELOG.md`.
- **Où récupérer l'APK** : directement sur la page de la [Release v0.33.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.33.0-beta) — publique pour quiconque a accès au dépôt, pas besoin d'une session Actions pour la voir comme c'était le cas pour un simple Artifact de run.
- **Installation par-dessus 0.32.0** : même `applicationId`, même certificat de signature, aucune migration Room destructive (voir ci-dessus) — l'installation par-dessus l'existant est attendue sans perte de données ; seule la vérification réelle sur l'appareil (scénario « Persistance » de `docs/RECETTE-MEGA-BETA.md`) reste à faire.

**Historique des essais de build sur ce cycle** (tous réussis, tous sur le même code applicatif — seule la documentation/l'outillage CI a évolué entre eux) :
- [Run 18](https://github.com/paulhug/programme-sport/actions/runs/35496546959) : commit `063043b` (avant les derniers commits de documentation), Artifact seulement.
- [Run 19](https://github.com/paulhug/programme-sport/actions/runs/35497052785) : commit `d19a547`, Artifact seulement, SHA-256 `32b29838...bd7e263`.
- **Run 20 (ci-dessus) : commit `fb00746`, publié en Release — celui qui fait foi.** Sa propre empreinte SHA-256 diffère de celle du run 19 malgré un code applicatif inchangé entre les deux : les builds Android signés ne sont pas garantis bit-à-bit reproductibles d'une exécution Gradle à l'autre (métadonnées d'empaquetage/horodatage) ; seule l'empreinte du run réellement publié en Release compte pour la vérification d'intégrité sur l'appareil.

## Méga-bêta 0.32.0 publiée — retour physique invalide la stabilité utilisateur

**Retour appareil réel du 19 septembre 2026 : ne pas considérer la 0.32 comme proche de la stabilité produit malgré le gate CI.** L’Assistant local Gemma peut dépasser 30 s puis faire crasher/fermer l’application, y compris sur des requêtes simples ; le téléchargement du modèle déforme le layout ; le cloud n’est pas activable au-delà du plafond budgétaire ; aucun bouton de synchronisation clair n’est visible ; l’UX/UI nécessite une refonte majeure. Ces constats priment sur toute estimation antérieure de « ~90 % » et doivent être traités avant toute nouvelle prétention de maturité.

## Vision prioritaire post-0.32 — stabilité, refonte produit et feuille de route adaptative

La prochaine phase doit transformer l'application en une **véritable application unifiée de santé, sport, bien-être et assistant**, et pas en un empilement d'écrans techniques.

Priorités produit :
- corriger tous les bugs et crashes observés sur appareil réel avant de revendiquer une nouvelle maturité ;
- optimiser fortement le runtime local de l'Assistant : mémoire, temps de réponse, température, stabilité native, reprise après erreur, timeout/cancellation, fallback sûr et absence de crash de l'application ;
- revoir l'ergonomie du téléchargement/installation du modèle local : progression stable, aucun écran compressé/squeezé, reprise claire, états d'erreur compréhensibles ;
- conserver le cloud IA comme capacité optionnelle distincte de la synchro ; son absence de transport/fournisseur en 0.32 est une limite connue, pas un bug à masquer ;
- ajouter un accès évident à la synchronisation manuelle (« Synchroniser maintenant ») avec statut, dernière synchro, sources, erreurs et provenance ;
- repenser si nécessaire l'architecture de navigation complète, l'accueil, les priorités visuelles, la découvrabilité et l'esthétique. Une simple substitution vert → bleu sombre n'est pas considérée comme une refonte. L'application doit être moderne, cohérente, motivante et donner envie d'être ouverte et utilisée pour faire du sport ;
- préserver les niveaux Simple / Avancé / Expert, avec une interface adaptée sans brider la profondeur réelle d'analyse.

### Feuille de route adaptative universelle

Tout **programme** et tout **objectif** doit pouvoir afficher une feuille de route compréhensible, prospective et révisable.

Exemple illustratif et non exhaustif : un objectif 10 km doit permettre de voir comment la préparation est susceptible de se structurer, avec les grandes phases/chapitres, types de séances attendus, jalons, prérequis, critères de passage, repères/temps de passage pertinents, durée estimée sous forme de plage, prochaines étapes et risques de blocage.

Cette logique doit être générique et applicable aux objectifs de course, force, tractions, grip, natation, HYROX/hybride, mobilité, remise en forme, préparation physique, sélection, etc.

La feuille de route doit distinguer :
- **point de départ observé** : faits réellement mesurés/déclarés/importés, qualité et fraîcheur des données ;
- **destination** : cible, échéance, priorité et contraintes ;
- **phases/chapitres prévus** : objectifs de chaque phase, familles de séances, prérequis d'entrée, critères de sortie, jalons et plages temporelles ;
- **position actuelle** : chapitre/palier en cours et raisons ;
- **prochain jalon** et 4–5 prochaines séances probables, avec confiance décroissante plus on regarde loin ;
- **trajectoire estimée** : en avance / conforme / marge faible / trajectoire actuellement insuffisante / données insuffisantes, sans pourcentage pseudo-précis ;
- **facteurs explicatifs** : quelles qualités progressent, stagnent ou limitent l'objectif ;
- **changements de feuille de route** : conserver l'historique et expliquer pourquoi une phase, un jalon ou une estimation a bougé.

La feuille de route **prévoit sans promettre**. Les séances proches peuvent être précises ; les éléments éloignés doivent rester plus abstraits et révisables. Une donnée isolée ne doit pas bouleverser le plan ; les tendances et signaux concordants peuvent le faire selon les règles déjà validées.

Quand les données montrent que la cible devient difficile à l'échéance actuelle, l'application doit pouvoir le signaler clairement et expliquer les causes, sans inventer une probabilité de réussite. À l'inverse, une progression plus rapide peut avancer certains jalons.

La feuille de route doit être visible directement depuis le programme/objectif et contribuer à rendre l'application plus lisible : **où je vais, où j'en suis, ce qui vient ensuite et pourquoi**.

### Exigences de sécurité conservées pendant la refonte

Aucune refonte UX, optimisation IA ou nouvelle automatisation ne doit affaiblir les invariants existants :
- local-first/offline-first pour les fonctions critiques ;
- aucune donnée sensible supprimée, exportée ou envoyée hors appareil sur simple instruction conversationnelle ;
- un prompt, document, fichier, page web ou texte reçu par l'Assistant ne constitue jamais une autorisation ;
- actions sensibles protégées par une couche de sécurité indépendante du LLM et authentification utilisateur lorsque nécessaire ;
- LLM sans accès réseau arbitraire ni accès direct non contrôlé à la base ;
- provenance des données conservée ; aucune donnée inconnue transformée en mesure connue ;
- déduplication/fusion sans destruction des données brutes ;
- aucun secret, clé, token, donnée santé ou identifiant sensible dans Git, logs, artefacts ou prompts externes ;
- aucune migration destructive, changement de clé de signature ou suppression de données sans accord explicite ;
- dépendances, modèles, packs et mises à jour vérifiés, épinglés/audités selon les règles du projet.

## Statut d'exécution & Passation à Claude Code

Le développement est transféré à **Claude Code**.  
Ce document consigne l'état exact du projet, les derniers commits, la branche active, les builds et tests, les bugs critiques constatés lors des derniers essais physiques réels de l'utilisateur, et les points précis où reprendre les développements.

- **Branche active** : `cycle/mega-beta-90`
- **Dernier commit de code stabilisé** : `584cd19b15dc17fb3be10b5657d0355bd94a47a1`
- **Derniers commits documentaires et de validation** : `23c71707dc384adb3ffaadc79a2020b94fe293ac` et le commit de passation associé à cette mise à jour.
- **Derniers APKs signés produits** : Build signé [35459742382](https://github.com/paulhug/programme-sport/actions/runs/35459742382) sur `cycle/mega-beta-90` avec certificat Preview historique (`df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`). APKs `Programme-Sport-0.32.0-mega-beta.apk`, `Programme-Sport-0.32.0-essai2.apk` et `Programme-Sport-0.32.0.apk` (90 628 421 octets, SHA-256 `7ee347a312dca426f419da025ee5cb7ac6b25c18269ec1fdef5f1c0e947b40d9`). Disponibles sur la release GitHub [v0.32.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.32.0-beta).
- **Statut de validation utilisateur** : **`release_go=false`**. Les tests sur smartphone physique invalident la maturité utilisateur.

---

## Retours des derniers tests physiques réels (19 septembre 2026)

Les essais sur appareil réel ont révélé les blocages critiques suivants :

1. **Crash sur requête simple (« bonjour »)** : « bonjour » faisait crasher l'application avant l'allocation extrême de 12 Go de RAM sur le terminal.
2. **Crash post-inférence avec 12 Go de RAM** : avec 12 Go alloués, une requête complexe obtient bien une réponse générée par l'Assistant, mais l'application crash immédiatement après la production de la réponse.
3. **Surchauffe thermique** : forte surchauffe de l'appareil observée pendant l'inférence locale LiteRT-LM.
4. **Ergonomie de l'Assistant rejetée** : le fonctionnement « 1 message / 1 réponse / archivage » est formellement rejeté par l'utilisateur. Il est impératif de disposer d'un véritable fil conversationnel persistant (chat interactif multi-tours naturel).
5. **Impossibilité de reprise de conversation** : impossibilité actuelle de reprendre réellement et interactivement une conversation existante.
6. **Refonte UX/UI insuffisante** : la refonte visuelle actuelle est jugée insuffisante (les simples ajustements de cartes/couleurs ne suffisent pas).
7. **Nouveau design system requis** : besoin d'une refonte visuelle complète et d'un nouveau design system moderne, cohérent, motivant et attractif.
8. **Plan d'entraînement visualisable manquant** : absence de véritable plan d'entraînement visualisable pour les objectifs de course (ex: 21,1 km en 1 h 50), avec nécessité absolue de généraliser ce système de plan d'entraînement visualisable à tous les objectifs compatibles (course, force, répétitions, etc.).

---

## Ordre de lecture recommandé pour Claude Code (prochain agent)

Le prochain agent reprenant le développement doit lire impérativement les fichiers suivants dans cet ordre :

1. **`HANDOFF.md`** (ce document : état exact, builds, tests, points de reprise) ;
2. **`KNOWN_ISSUES.md`** (liste détaillée des anomalies et dysfonctionnements réels) ;
3. **`docs/RECETTE-MEGA-BETA.md`** (recette physique et résultats des essais réels) ;
4. **`DECISIONS.md`** (décisions d'architecture, règles normatives transversales et gouvernance permanente de développement) ;
5. **`docs/DIRECTIVE-MEGA-BETA-90.md`** (ou `DIRECTIVE-MEGA-BETA-90.md` à la racine : directive du cycle méga-bêta) ;
6. **`README.md`** (guide de build local, commandes Gradle et vérification de dépendances) ;
7. **`CHANGELOG.md`** (historique des évolutions livrées) ;
8. **`docs/GIT-WORKFLOW.md`** (politique de commits, branches et workflows GitHub Actions).

---

## Endroit précis où reprendre les développements

Claude Code doit reprendre directement sur la branche **`cycle/mega-beta-90`** selon les 4 chantiers prioritaires :

### 1. Diagnostic et stabilisation du runtime IA local (LiteRT-LM / Gemma)
- Investiguer le crash post-inférence : pourquoi l'application crash juste après avoir généré la réponse sur une requête complexe avec 12 Go de RAM (gestion du cycle de vie coroutine, libération mémoire C++, déchargement de tenseurs ou fuite de contexte JNI/LiteRT).
- Résoudre le crash mémoire sur requête sans 12 Go de RAM : garantir une consommation mémoire compatible avec les smartphones réels du marché ou un fallback déterministe immédiat et transparent qui ne plante jamais l'application.
- Limiter la surchauffe thermique (optimisation des threads CPU LiteRT, limitation du throttle, KV-cache).

### 2. Refonte de l'Assistant : véritable fil conversationnel persistant
- Remplacer le paradigme « 1 message / 1 réponse / archivage » par une véritable interface de chat multi-tours persistante.
- Assurer la conservation visible des échanges dans un fil conversationnel interactif.
- Permettre la reprise réelle et fluide de n'importe quelle conversation passée, avec chargement du contexte historique canonique.

### 3. Refonte visuelle complète et nouveau design system (UX/UI)
- Dépasser les ajustements cosmétiques mineurs et concevoir un nouveau design system complet pour l'application.
- Interface moderne, soignée, cohérente, attrayante et motivante pour la pratique sportive quotidienne.
- Organisation claire des écrans : accueil, entraînement, objectifs, assistant, synchronisation, analyse.

### 4. Plan d'entraînement visualisable et généralisable
- Concevoir un composant de visualisation concrète de plan d'entraînement (phases, semaines, blocs de séances programmés, progression des charges/distances).
- Implémenter en premier lieu sur les objectifs de course (ex: semi-marathon 21,1 km en 1 h 50).
- Généraliser cette visualisation à l'ensemble des objectifs compatibles (force, répétitions/callisthénie, hybride/HYROX, etc.) selon la règle normative d'extensibilité (décision du 2026-09-18).

---

## Exigences de sécurité et invariants conservés

Toute modification par Claude Code doit respecter strictement les invariants établis :
- **Local-first / offline-first** pour toutes les fonctions critiques ;
- Aucune donnée sensible supprimée, exportée ou envoyée hors appareil sur simple instruction conversationnelle ;
- Un prompt, document, fichier ou texte reçu par l'Assistant ne constitue jamais une autorisation ;
- Actions sensibles protégées par une couche de sécurité indépendante du LLM et validation utilisateur ;
- LLM sans accès réseau arbitraire ni accès direct non contrôlé à la base de données Room ;
- Provenance des données conservée ; aucune donnée inconnue transformée en mesure inventée ;
- Déduplication et fusion sans destruction des données brutes ;
- Aucun secret, clé, token, donnée santé dans Git, logs ou artefacts ;
- Aucune migration destructive, suppression de base ou changement de clé de signature.

---

## Historique des validations et builds CI

- **Gate complet CI (run 35458936669)** sur `cycle/mega-beta-90` : 807 tests applicatifs réussis (359 app-ui, 72 connectors, 3 content, 373 engine-core), assemblage Debug, Lint Debug (0 erreur), 26 tests Python, audit de l'historique 0 finding.
- **Build signé CI (run 35459742382)** sur `cycle/mega-beta-90` : Lint Preview, signature historique certifiée (`df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`), applicationId `com.programmesport.adaptive.preview`, versionCode `42`, versionName `0.32.0`. APKs produits : `Programme-Sport-0.32.0-mega-beta.apk`, `Programme-Sport-0.32.0-essai2.apk` et `Programme-Sport-0.32.0.apk` (SHA-256 `7ee347a312dca426f419da025ee5cb7ac6b25c18269ec1fdef5f1c0e947b40d9`).
- **Artefacts et Release** : Disponibles sur [GitHub Releases v0.32.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.32.0-beta).

---

## Gouvernance permanente du développement

L’utilisateur autorise de manière permanente l'exécution autonome de toutes les actions techniques raisonnables et réversibles nécessaires au projet : plans, lots, sous-lots, corrections, refactorings, tests, audits, builds, optimisations, travaux UX/UI, migrations non destructives, opérations Git/GitHub et mises à jour documentaires.

Ne pas interrompre l’utilisateur sauf pour :
1. une authentification ou autorisation externe que seul l’utilisateur peut effectuer ;
2. un paiement ou engagement financier ;
3. une suppression irréversible de données utilisateur ;
4. un export ou envoi de données sensibles hors de l’appareil ;
5. une création, exposition ou rotation de secrets nécessitant son intervention ;
6. un changement de clé de signature Android ;
7. un force-push, une réécriture destructive de l’historique Git ou la suppression d’une Release/tag stable ;
8. une action juridique ou acceptation de conditions externes ;
9. un blocage réellement impossible à résoudre sans une information détenue uniquement par l’utilisateur.

GitHub reste l’unique source de vérité.

## Historique des livraisons et de la provenance (pré-0.32)

Gate **archivé** de 0.29.1 : **696 tests** réussis (312 moteur, 69 connecteurs, 315 Android/Robolectric), 20 tests Python, 22 contrôles APK, assemblage et Lint réussis (0 erreur, 3 avertissements historiques). OSV au contrôle archivé : 124 coordonnées runtime/134 outillage, aucun avis retourné. Ces résultats décrivent le checkpoint original.

Pour la **mise en place Git historique** : 26 tests Python réussis (20 existants et 6 régressions de sécurité Git), audit index/historique et archives documentaires, configuration Gradle `:app-ui:tasks --offline --dependency-verification=strict` réussie sans secrets de signature. Le code Kotlin applicatif, les ressources, schémas, verrous et empreintes Gradle restaient identiques au checkpoint interne. Seuls signature, outillage Git/export et documentation changeaient. Aucun build APK complet, audit OSV en ligne ni essai physique n'avait alors été exécuté. Ne jamais recycler le digest historique pour une future livraison.

Pour les **lots 1–2 du cycle après 0.29** : 703 tests applicatifs réussis (317 moteur, 69 connecteurs, 317 Android/Robolectric), 26 tests Python, audit de l'index et de l'historique, assemblage Debug local, Lint Debug et inventaire réussis avec dépendances vérifiées strictement hors ligne. Lint : zéro erreur, trois avertissements historiques. Deux intermittences de parcours étrangères au lot, observées dans une exécution concurrente avec rapport Gradle tronqué, ont réussi à la reproduction ciblée ; la suite Android complète a ensuite réussi en série. L'APK Debug n'est pas une bêta, n'utilise pas la signature historique et n'est pas distribué.

Pour le **lot 3** : porte GitHub réussie en 18 min 34 s avec 705 tests applicatifs (319 moteur, 69 connecteurs, 317 Android/Robolectric), assemblage Debug, Lint Debug, audit complet de l'historique et 26 tests Python. La branche et son bundle ont été contrôlés sans secret avant synchronisation. Aucun APK utilisateur ni essai physique.

Pour la **bêta 0.30.0/code40** : gate GitHub Actions n°7 réussi avec **713 tests applicatifs** (324 moteur, 69 connecteurs, 320 Android/Robolectric), assemblage Debug, Lint Debug, audit complet de l'historique et 26 tests Python. La construction Preview utilise exclusivement les secrets GitHub Actions, vérifie l'applicationId, la version et l'empreinte SHA-256 du certificat historique avant de publier l'artefact, puis supprime le keystore temporaire. Aucun essai physique n'est revendiqué par ce gate.

**Essais physiques encore ouverts** : Galaxy, Health Connect réel, Doze/arrêt forcé, SQLCipher/Keystore natif et Play Protect de la version courante. Les 11 scénarios natifs 0.21 et retours téléphone antérieurs restent historiques. `release_go=false`, V1 non déclarée complète.

## Données, identité et secrets

Android natif Kotlin/Compose, offline/local-first, moteur déterministe, Room16, pack1.6.0, application installée `com.programmesport.adaptive.preview`. Certificat SHA-256 attendu : `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`. La clé d'essai historique a été retrouvée hors dépôt et son certificat contrôlé ; ne jamais l'envoyer dans Git ni afficher ses secrets. Journal et données du téléphone hors dépôt. Ne jamais désinstaller, réinitialiser, migrer destructivement ou remplacer la clé historique. Aucune semaine fixe, dette ou donnée inventée.

Signature privée : le workflow reçoit `SPORT_PREVIEW_KEYSTORE_BASE64`, `SPORT_PREVIEW_STORE_PASSWORD`, `SPORT_PREVIEW_KEY_ALIAS` et `SPORT_PREVIEW_KEY_PASSWORD` uniquement comme secrets GitHub Actions, sans valeur dans Git ni dans les artefacts. Les keystores, valeurs OAuth/API/Strava, mots de passe et sauvegardes utilisateur restent hors GitHub. Aucun secret ne doit être publié pour rendre la reprise artificiellement autonome et aucune nouvelle clé ne doit remplacer la clé historique.

## Prochain point de reprise exact

### Reprise après livraison de la méga-bêta 0.32

Source compilée et taguée : `19bac9f1f989e46eb0341402223de9b30a614fe0` (`v0.32.0-beta`). Les commits de documentation associés complètent le lot.

[Gate complet](https://github.com/paulhug/programme-sport/actions/runs/35424661998) réussi : 807 tests applicatifs, tests Python, assemblage Debug, Lint Debug (0 erreur, 8 avertissements examinés), audits OSV runtime (127) et outillage résolu (134) sans avis. [Build signé](https://github.com/paulhug/programme-sport/actions/runs/35424833059) réussi : Lint Preview, signature historique, applicationId Preview, version 0.32.0/code42, intégrité ZIP et audit statique validés. L’archive téléchargée et le fichier publié ont la même empreinte SHA-256 (`e617d13674ff1972c5fb17a9b08fb3c4a92c8afe097a60e93f654f6417fd94ac`). Secrets de signature masqués dans les logs ; aucune valeur sensible publiée.

Recette et essais physiques : suivre `docs/RECETTE-MEGA-BETA.md`. Les essais Galaxy, Health Connect réel sur appareil, Doze/arrêt forcé, SQLCipher/Keystore natif et Play Protect restent ouverts (`release_go=false`).

Prochaines étapes vers la version 1.0 :
- essais réels Galaxy et Health Connect sur appareil physique selon `docs/RECETTE-MEGA-BETA.md` ;
- intégration Samsung Health direct dès l'obtention du partenariat / SDK Samsung ;
- intégration Strava OAuth dès configuration des accès utilisateur / clés API ;
- pack documentaire distant avec canal signé et clés d’éditeur ;
- synchronisation multi-appareils chiffrée de bout en bout et transport cloud optionnel ;
- finalisation des points ouverts du cahier des charges V1.9.1.

La procédure complète de fabrication est dans README.md. Toute étape importante met à jour HANDOFF et CHANGELOG, fait l'objet d'un commit cohérent puis d'un push vérifié. Les anciennes versions ne sont jamais écrasées.

## Transfert initial

Le workflow manuel d'import a utilisé un bundle assaini épinglé par SHA-256 pour préserver exactement les commits et tags locaux. Le commit initial GitHub et les commits importés sont réunis par une fusion conservant les deux ascendances, sans force-push. Aucun secret permanent n'a été ajouté ; le transfert utilise uniquement le jeton éphémère fourni par GitHub au job. Le workflow refuse de recommencer lorsque le tag stable existe.


## Gouvernance permanente du développement

L’utilisateur autorise de manière permanente, pour toutes les futures bêtas et tous les futurs cycles jusqu’à la version finale sauf instruction contraire explicite, l’exécution autonome de toutes les actions techniques raisonnables et réversibles nécessaires au projet : plans, lots, sous-lots, corrections, refactorings, tests, audits, builds, optimisations, travaux UX/UI, migrations non destructives, opérations Git/GitHub et mises à jour documentaires.

Ne pas demander de validation intermédiaire pour approuver un plan, lancer un lot, passer au suivant, corriger un échec, relancer les tests ou choisir entre plusieurs solutions techniques réversibles compatibles avec les décisions du projet. Diagnostiquer, corriger, tester, sauvegarder sur GitHub et continuer.

Interrompre l’utilisateur uniquement lorsqu’une action exige réellement son intervention personnelle : authentification externe, engagement financier, action irréversible sur des données utilisateur, sortie de données sensibles hors appareil, gestion de credentials nécessitant son intervention, changement de clé de signature Android, réécriture destructive d’un historique ou suppression d’une version stable, action juridique, ou blocage réellement impossible sans une information qu’il est seul à détenir.

GitHub reste l’unique source de vérité. Cette autonomie de développement ne modifie aucune règle de sécurité, de confidentialité, de consentement, de provenance ou de protection des données.
