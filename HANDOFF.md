# HANDOFF — reprise technique et passation Claude Code

## Cycle en cours — stabilisation 0.34.0/code44 après le retour de recette Galaxy sur la 0.33.0

**Branche de travail : `claude/programme-sport-handoff-jjr9go`.** `main` et `cycle/mega-beta-90`
n'ont toujours pas reçu ce travail ; GitHub reste la source de vérité.

La méga-bêta 0.33.0 a échoué sa recette physique. Dix points ont été signalés. Ce cycle les traite
comme **un lot unique de stabilisation**, pas comme une série de correctifs d'interface.

### Méthode : diagnostiquer avant de modifier

Les dix points ont d'abord été ramenés à **six défauts structurels**, chacun avec une cause racine
vérifiée dans le code — `docs/DIAGNOSTIC-RECETTE-0.33.md`. Deux constats ont changé le plan :

- Les points **5 et 6** n'étaient pas deux bugs mais **un seul chaînon manquant** : aucun outil
  conversationnel ne pouvait porter « distance + chrono », et tout objectif créé par l'Assistant
  était forcé à `metric = "custom_progress"`, donc invisible pour le moteur de feuille de route.
  Le « Course prévue » observé venait du modèle, qui avait bien tourné et avait choisi le seul
  outil disponible pour une course future : **le défaut était dans le contrat, pas dans le modèle.**
- Les points **3, 7, 8 et 10** tenaient à des **primitives partagées** (un `Row` sans stratégie de
  débordement, un `FormDialog` figé à 93 % de hauteur, un bouton désactivé sans raison rattachée),
  pas aux écrans où ils ont été constatés.

### Un banc de vérification local, qui change la méthode de travail

`tools/local-jvm-harness/` compile et exécute les suites de `domain-model`, `content` et
`engine-core` **hors Gradle**, en ~12 s. Maven Central est accessible depuis l'environnement de
développement, même si `dl.google.com` et `downloads.gradle.org` restent bloqués par la politique
d'égress. Toute la couche moteur se vérifie donc avant commit — au lieu de coûter un run CI par
hypothèse, ce qui avait mené à treize runs rouges consécutifs sur le cycle précédent.

**Limite à ne jamais présenter autrement : `app-ui` n'est pas couvert.** Compose et Robolectric
exigent le SDK Android ; le gate CI reste la seule validation de cette couche.

### Ce que ce cycle corrige, par défaut structurel

1. **Diagnostic du moteur (point 1)** — sept conditions distinctes produisaient le même message
   opaque parce qu'un `catch` unique jetait la cause. Chaque échange porte désormais un rapport
   persistant (moteur, modèle, raison du repli, latence), affiché en badge : « Gemma local · 4,2 s »
   ou « Repli déterministe · mémoire insuffisante ». **C'est ce badge qui tranchera la recette.**
2. **Politique mémoire (point 1b)** — le garde exigeait 4 002 Mio disponibles en comparant
   l'allocation attendue à la **taille du fichier** de poids, que LiteRT-LM mappe au lieu de
   l'allouer. Sur un Galaxy sain la condition n'était quasiment jamais remplie : c'est la cause la
   plus probable du repli systématique constaté. Remplacée par une fonction pure testée
   (`InferenceMemoryPolicy`) fondée sur le working set réel et `MemoryInfo.threshold`.
3. **Objectif de course de bout en bout (points 5 et 6)** — intent canonique, outil
   `create_running_goal`, règle déterministe générique, construction unique de la métrique, allure
   affichée dans la revue avant confirmation, feuille de route ouverte après confirmation.
4. **Réponse contre reçu (point 4)** — la réponse en langage naturel est affichée et persistée ; le
   compte rendu technique passe sous un « Détail » replié ; la salutation n'est plus émise deux fois.
5. **Insets IME (point 2)** — `targetSdk 37` impose l'edge-to-edge, `adjustResize` n'a plus d'effet
   et `imePadding()` n'existait nulle part. Barre de saisie et fil suivent désormais le clavier.
6. **Primitives partagées (points 3, 7, 8, 10)** — navigation ramenée à cinq destinations avec un
   « Plus » explicite, menu de débordement dans l'Assistant, modales à la taille de leur contenu,
   règle « aucun bouton essentiel grisé sans raison affichée à côté de lui ».

**Apparence (point 9)** : le sélecteur Système/Clair/Sombre existait et persistait ; le thème de
plateforme était figé en clair (aucun `values-night`, `windowLightStatusBar` en dur). Thème nuit
ajouté, fond de fenêtre et icônes de barres système pilotés par le mode réellement choisi.

### Incident CI résolu — cause racine trouvée

Treize gates consécutifs échouaient sur `ComposeTimeoutException`. **Cause réelle : trois
`performClick()` sans `performScrollTo()`** sur une tuile de l'écran Aujourd'hui. Hors champ, le
clic tombe à côté de sa cible : rien ne se passe, aucune erreur n'est levée, l'écran de départ
reste affiché — exactement le symptôme documenté. Cela explique aussi l'apparition du motif à
`cad5c80`, commit qui allongeait précisément l'écran Aujourd'hui. Les trois hypothèses précédentes
(tas JVM, `forkEvery`, synchronisation) cherchaient une cause d'infrastructure là où le défaut
était dans l'instrumentation de test. Détail : `docs/INCIDENT-CI-INSTABILITE-2026-09-19.md`.

### Validation

**Gate CI entièrement vert — le premier après treize échecs** :
[run 35507425921](https://github.com/paulhug/programme-sport/actions/runs/35507425921), commit
`096e374`. `BUILD SUCCESSFUL`, 152/152 tâches actionnables, `:app-ui:testDebugUnitTest` réussi,
assemblage Debug, Lint Debug 0 erreur, audit d'historique 0 signalement, 26 tests Python, audits
OSV runtime (127) et outillage (134) sans avis. Côté banc local : **425 tests moteur verts**
(389 avant ce cycle).

**Deux causes distinctes ont été trouvées, pas une.** La seconde est la plus grave : le cache de
build Gradle servait des classes compilées périmées, si bien que le gate n'exécutait pas
nécessairement le code du commit testé. Preuve directe : un run a échoué en citant une ligne et un
délai qui n'existaient plus dans le commit testé. Cela rendait tous les résultats antérieurs
douteux **dans les deux sens** — c'est d'ailleurs ce qui avait laissé passer, sur deux gates verts,
une référence à `kotlinx.coroutines` non déclarée par `engine-core` que le build signé a rejetée.
`--no-build-cache` est désormais appliqué aux deux workflows, comme le faisait déjà la procédure
locale documentée dans `README.md`.

Gate final : [run 35512062463](https://github.com/paulhug/programme-sport/actions/runs/35512062463)
sur `8dbd33b`, **premier exécuté avec le cache désactivé — vert**. La clôture formelle de
l'incident demande encore plusieurs runs verts consécutifs dans ces conditions.

### Bêta 0.34.0/code44 publiée

**[Release v0.34.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.34.0-beta)**,
prerelease publiée automatiquement par
[build-preview.yml run 23](https://github.com/paulhug/programme-sport/actions/runs/35511525666).

- **Commit source construit** : `16560b56d223c8695751bf51259c22fbae268773`, vérifié par le
  `head_sha` du run et par `git rev-parse HEAD` exécuté dans le job (`source-sha.txt`).
- **SHA-256 de l'APK publié** (identique pour les trois noms de fichier) :
  `83da5f6a7adee9e101a2675c7004e379911c4f1a32e1ba974feab713b4801a22` — distincte des bêtas
  0.33.0 (`a4dd979b…`) et 0.32.0 (`7ee347a3…`). 90 857 855 octets.
- **Certificat de signature** : empreinte historique attendue
  `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f` vérifiée. Aucun changement
  de clé.
- **applicationId / version** : `com.programmesport.adaptive.preview`, `44`/`0.34.0`, vérifiés
  dans le manifeste extrait de l'APK **signé**, pas seulement dans les sources.
- **Audit sécurité statique de l'APK** et contrôle d'absence de contenu sensible : passés.
- **Aucun second APK reconstruit** : le binaire publié est exactement celui vérifié par ce run.
- Ce build est le premier produit **avec `--no-build-cache`**, donc sans risque qu'une sortie de
  tâche périmée soit servie à la place du code du commit.

Une première tentative de publication (run 22, commit `b755a11`) avait échoué sur
`HTTP 403: Resource not accessible by integration` à la seule étape de publication, alors que le
build et tous ses contrôles avaient réussi. La tentative suivante, inchangée sur ce point, a
publié sans erreur : l'échec était transitoire, pas un réglage de permissions à corriger.

### Statut### Statut

- **Version** : 0.34.0/code44 (`versionCode` 43→44), même certificat Preview, même `applicationId`.
- **Aucune migration destructive** : les nouveaux champs d'`AssistantTurn` ont des valeurs par
  défaut, schéma Room 18 inchangé. Installation par-dessus la 0.33.0 attendue sans perte.
- **`release_go=false`** : rien n'est déclaré résolu tant que la recette physique n'a pas eu lieu.
  Suivre `docs/RECETTE-MEGA-BETA.md` (5 scénarios, calqués sur les dix points signalés).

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
