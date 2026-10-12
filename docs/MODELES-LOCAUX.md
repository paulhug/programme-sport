# Modèles locaux — ce qui a été cherché, ce qui a été trouvé, ce qui reste à mesurer

**Cycles 0.39 à 0.42.** Ce document existe parce que la décision « garder ou remplacer Gemma E4B » a
occupé plus d'une dizaine de bêtas sans jamais reposer sur une comparaison. Il sépare
délibérément trois choses qu'on a trop souvent confondues dans ce projet :

1. ce qu'un fabricant **annonce** ;
2. ce que l'environnement de développement permet de **vérifier** ;
3. ce qu'un appareil réel **mesure**.

Seul le troisième décide. Les deux premiers servent à présélectionner, et rien d'autre.

---

## 00. Cycle 0.42 — le vrai moteur, les vrais fichiers, l'Assistant de production

**Le choix : Gemma 4 E2B, sur LiteRT-LM 0.16.0, conversation persistante.** Voir `DECISIONS.md`
(entrée du 2 octobre 2026) pour la décision et les alternatives écartées (AICore, llama.cpp,
Ministral).

Ce qui a changé de méthode : LiteRT-LM publie `litert-lm-api` (PyPI) et `litertlm-jvm` (Maven
Google) pour Linux x86_64 et aarch64. Les vrais `.litertlm` s'exécutent donc en CI, avec la même
version que l'AAR de l'application. La mesure GGUF/llama.cpp du cycle 0.41 (§0.3) est remplacée.

### 00.1 Banc du moteur seul — `tools/bench_litertlm.py` (`banc-litertlm.yml`)

Run 36971023701, `ubuntu-24.04-arm`, CPU. **Pas le Galaxy.**

| modèle | tour façon 0.41 | 1er fragment (persistant) | tour (persistant) | lecture | écriture |
| --- | --- | --- | --- | --- | --- |
| **Gemma 4 E2B** | 13,4 s | **1,0 s** | **4,8 s** | ~120 j/s | 13,9 j/s |
| Gemma 4 E4B | 31,3 s | 2,7 s | 11,2 s | ~45 j/s | 9,1 j/s |
| Ministral 3 3B | 58,9 s | 5,6 s | 21,1 s | ~22 j/s | 7,3 j/s |
| Qwen 3 0.6B | 41,4 s | 21,5 s | 21,5 s | ~55 j/s | 11,7 j/s |

### 00.2 Banc de l'Assistant de production — `tools/assistant-bench` (`banc-assistant.yml`)

Le tour complet de l'application (`AssistantTurnRunner`), avec `LiteRtChat.kt` — le fichier de
l'APK —, sur la batterie de la directive en plusieurs formulations (30 tours, 117 verdicts).

| run | modèle | verdicts | 1er mot médian | réponse médiane | ouverture du moteur |
| --- | --- | --- | --- | --- | --- |
| 36996352124 | **Gemma 4 E2B** | 114/117 | **2,0 s** | **4,6 s** | 3,1 s |
| 36996352124 | Gemma 4 E4B | 116/117 | 5,2 s | 9,3 s | 14,7 s |
| **37001919364** (version livrée) | **Gemma 4 E2B** | **131/132** | **2,0 s** | **4,0 s** | 3,1 s |

La préparation de la conversation (préface + profil, ~700 jetons) prend ~6 s sur ce processeur ;
l'application la lance à l'ouverture du fil, pendant que la personne écrit.

### 00.3 Ce que seul le Galaxy dira

Le processeur réellement retenu (GPU vérifié ou CPU), le premier mot et la réponse entière sur le
téléphone, la mémoire, la chaleur, la stabilité sur une conversation longue. L'écran les donne
tour par tour : Paramètres → Diagnostics bêta activés, puis appui long sur une réponse →
« Diagnostic du tour ».

---

## 0. Cycle 0.41 — les premières mesures réelles de ce document

Jusqu'ici, ce document disait honnêtement qu'il ne pouvait pas mesurer. Le cycle 0.41 a construit les
deux instruments qui manquaient, et ils tournent en CI parce que c'est le seul endroit du projet qui
joigne `huggingface.co`.

### 0.1 Accès réel aux poids — `tools/probe_model_access.py`

Mesuré le 2 octobre 2026, requêtes **anonymes**, sans aucun jeton.

| dépôt | porte | poids | taille réelle |
| --- | --- | --- | --- |
| `gemma-4-E4B-it-litert-lm` / `gemma-4-E4B-it.litertlm` | libre, apache-2.0 | **206** | 3 659 530 240 |
| `gemma-4-E2B-it-litert-lm` / `gemma-4-E2B-it.litertlm` | libre, apache-2.0 | **206** | 2 588 147 712 |
| **`Gemma3-1B-IT`** | **`gated=auto`, licence gemma** | **401** | — |
| `Qwen3-0.6B` / `Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm` | libre, apache-2.0 | **206** | 344 671 744 |
| `Ministral-3-3B-Instruct-2512` / `…_q4_block32_ekv4096.litertlm` | libre, apache-2.0 | **206** | 2 340 982 768 |
| `MiniCPM5-2B` / `MiniCPM5-2B_int4.litertlm` | libre, apache-2.0 | **206** | 1 553 670 064 |
| `Qwen2-1.5B-Instruct` / `Qwen2_1.5B_Instruct.litertlm` | libre, apache-2.0 | **206** | 1 802 843 056 |

Inventaire complet des dépôts libres portant un `.litertlm`, du plus petit au plus gros, variantes
matérielles écartées : SmolLM2-135M 143 Mo · functiongemma-mobile-actions 284 Mo · **Qwen3-0.6B
345 Mo** · SmolLM2-360M 374 Mo · Ternary-Bonsai-1.7B 564 Mo · Qwen2-0.5B 647 Mo · OLMo-2-1B 931 Mo ·
MiniCPM5-1B 1,11 Go · MiniCPM5-2B 1,55 Go · Qwen2-1.5B 1,80 Go · DeepSeek-R1-Qwen-1.5B 1,83 Go ·
**Ministral-3-3B 2,34 Go** · Qwen3-4B 2,66 Go · gemma-4-E4B 2,97 Go (variante gpu) · Phi-4-mini
3,91 Go · Qwen3-8B 4,89 Go · gemma-4-12B 5,99 Go · Qwen3-14B 8,66 Go.

**Trois leçons de méthode, payées.** Une page de dépôt accessible ne prouve rien sur ses poids — la
page de Gemma 3 1B rend 200, ses poids 401. Un 200 dont le `content-type` est `text/html` est une
page de connexion, pas un téléchargement. Et un nom de fichier écrit d'après la convention d'un autre
dépôt rend 404 : le nom déclaré doit être **une préférence**, jamais une certitude.

### 0.2 Empreintes publiées

L'API rend, pour chaque fichier suivi par Git LFS, `lfs: {sha256, size, pointerSize}`. L'intégrité est
donc vérifiable **automatiquement** après téléchargement, et l'application ne demande plus à personne
de comparer 64 caractères hexadécimaux sur un téléphone.

Exemple relevé : `Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm` →
`03e7da1eb1108b50dffaa9bb52cc7bcbad2eb0c66ca990267f480c1e545d2856`.

Ce que cela prouve : le fichier reçu est celui que le dépôt annonce. Ce que cela ne prouve pas : que
le dépôt soit digne de confiance, l'empreinte venant du même hôte.

### 0.3 Compétence réelle — `tools/measure_model_capability.py`

Le modèle est **exécuté** sur les 5 000 caractères du contrat d'extraction et les 1 600 du mode
conversation de ce projet, sur la batterie imposée.

| candidat | score | ce qui échoue |
| --- | --- | --- |
| **Ministral 3 3B Instruct** | **11/16** | un délai de progression inventé et attribué au moteur ; une douleur du profil redéclarée ; `target_time` non normalisé |
| Qwen 3 0.6B | 7/16 | la moitié de la batterie |

**La limite de cette mesure, qui doit être citée partout où le score l'est.** LiteRT-LM ne publie
**aucun binaire Linux** — vérifié : `litert_lm_main.macos_arm64` et des xcframeworks iOS seulement — et
les runners macOS facturent au décuple. L'exécution se fait donc en **GGUF via llama.cpp sur x86**.

Ne sont donc **pas** mesurés : le format `.litertlm`, le moteur LiteRT-LM, la quantification réelle du
fichier distribué, et l'appareil. Un résultat obtenu ici répond à la question **antérieure** — ce
modèle a-t-il la compétence — avant de demander à quelqu'un de télécharger deux gigaoctets.

**Comment lever cette limite, si le besoin revient.** Un runner `macos-14` ou `macos-15` est arm64 et
pourrait exécuter `litert_lm_main.macos_arm64` avec le `.litertlm` réel : ce serait le moteur et le
format véritables, à un facteur dix sur la facturation des minutes. Cela demande un accord explicite,
et ce document ne le prend pas.

### 0.4 Et mon propre instrument était faux

Trois des cinq échecs relevés contre Ministral étaient des fautes de mesure : le champ envoyé était
`calcul_du_moteur` là où l'application envoie `calcul_verifie` ; l'assertion exigeait la typographie
« 1 h 08 » et refusait « 1 heure 8 minutes et 15 secondes », qui est la bonne réponse ; une clôture
Markdown était comptée comme un échec alors qu'`AssistantPlanEnvelope` extrait le premier objet
équilibré. Corrigé. **Un instrument non vérifié produit des défauts imaginaires aussi facilement
qu'il en cache de réels.**

---

## 1. La décision de produit qui précède tout le reste

Le rôle de l'IA locale de Programme Sport n'est pas de remplacer un assistant généraliste.
C'est :

> comprendre le langage naturel · exploiter le contexte sportif de la personne · tenir une
> conversation · appeler le moteur métier · restituer le résultat.

Le moteur déterministe reste la source de vérité pour les calculs, prescriptions, règles,
garde-fous, progressions, charges et allures. **Le modèle parle, il ne décide pas.**

Conséquence directe sur le choix : on cherche le **plus petit modèle suffisant**, pas le plus
impressionnant. Un modèle plus faible en culture générale est acceptable s'il est stable,
rapide, peu gourmand, conversationnel en français, et capable d'exploiter un contexte injecté.

---

## 2. Ce que l'environnement de développement peut et ne peut pas faire

| | |
| --- | --- |
| `repo.maven.apache.org` | accessible |
| `huggingface.co` | **refusé** (403 au CONNECT du proxy, vérifié ce cycle) |
| `dl.google.com` | **refusé** (`maven.google.com` redirige vers lui) |
| `developer.samsung.com` | **refusé** |
| `ai.google.dev` | **refusé** |

Deux conséquences qui expliquent la forme de tout ce qui suit.

**Aucune empreinte SHA-256 de poids de modèle n'est calculable ici.** Publier une empreinte non
vérifiée en la présentant comme vérifiée est exclu — c'est une provenance fabriquée, et la
règle du projet l'interdit. C'est ce qui a bloqué l'ajout d'un second modèle pendant trois
cycles.

**Aucune dépendance Android nouvelle n'est ajoutable.** Le projet applique
`--dependency-verification=strict` avec 564 composants épinglés par empreinte
(`gradle/verification-metadata.xml`). Ajouter `com.google.mlkit:genai-*` demanderait des
empreintes que `dl.google.com` seul peut fournir, et un fichier de vérification incomplet fait
échouer le build avant toute compilation.

### La sortie honnête : deux niveaux de confiance, dits explicitement

`LocalModels` (engine-core) attribue à chaque entrée un niveau de confiance
(`ModelTrust`) que l'interface affiche :

- **empreinte vérifiée** — épinglée dans le code, contrôlée à l'installation ;
- **empreinte constatée à l'installation** — téléchargée depuis le dépôt et la révision
  épinglés, calculée à la réception, **affichée**, et rien n'est activé tant que vous ne l'avez
  pas comparée à celle publiée par le dépôt. Une fois confirmée, elle est épinglée localement
  et revérifiée à chaque démarrage ;
- **non installable en l'état** — le blocage est nommé, ainsi que qui peut le lever.

L'application n'affirme jamais avoir vérifié ce qu'elle a seulement constaté.

---

## 3. Candidats étudiés

Source : recherche menée pendant ce cycle. **Aucun chiffre de ce tableau n'est une mesure faite
par ce projet.** Les tailles et disponibilités viennent de la documentation des éditeurs ; les
performances annoncées ne servent qu'à présélectionner.

| Candidat | Moteur | Taille annoncée | État dans le catalogue | Pourquoi |
| --- | --- | --- | --- | --- |
| **Gemma 4 E4B** | LiteRT-LM (déjà embarqué) | 3,66 Go | empreinte vérifiée, par défaut | Historique du projet. Fonctionne sur Galaxy (recette 0.37 : 8,7 à 12,8 s, jusqu'à 11 jetons/s). Les autopsies mémoire des cycles antérieurs restent au dossier. |
| **Gemma 4 E2B** | LiteRT-LM (déjà embarqué) | ~2,0 Go (variante GPU) ; ~2,9 à 3,1 Go selon la variante matérielle | empreinte constatée à l'installation | **Le comparatif le plus honnête possible** : même moteur, même format, même famille, aucune dépendance nouvelle. Une seule variable change — la taille. |
| **AICore / Gemini Nano via ML Kit GenAI** | AICore (système) | 0 octet côté application | non installable dans cette version | Le plus proche de ce que le produit demande : le plus petit modèle suffisant est, à la limite, celui qu'on n'installe pas. Bloqué par la vérification stricte des dépendances (voir §2). Annoncé disponible sur les Galaxy S25/S26 via AICore. |
| **Gemma 3 1B IT** | LiteRT-LM (déjà embarqué) | 584 417 280 octets annoncés (`…_q4_ekv4096.litertlm`) | empreinte constatée à l'installation, **recommandé pour un premier essai** | Six fois plus léger qu'E4B. C'est le changement de fond du cycle 0.40 : un modèle jamais installé n'a jamais tort, il n'a jamais été essayé. Dépôt confirmé par la recherche : `litert-community/Gemma3-1B-IT`. |
| **Qwen 3 0.6B** | LiteRT-LM (déjà embarqué) | ~328 Mo en int4 bloc 32 (`…_ekv1280.litertlm`) | empreinte constatée à l'installation | La borne basse du comparatif, et une autre famille. Sans un point où « suffisant » cesse d'être vrai, « le plus petit suffisant » ne veut rien dire. Sa fenêtre de 1 280 jetons ne peut pas contenir les instructions d'extraction : **il converse, il ne propose pas d'écriture**, et sa carte le dit. Dépôt confirmé : `litert-community/Qwen3-0.6B`. |
| Ministral 3B, Phi-4 mini, SmolLM | non embarqué | 1 à 3 Go selon la quantification | non retenus | Aucun n'a de distribution `.litertlm` prête ; chacun demanderait un second runtime (llama.cpp/MLC), donc une dépendance native nouvelle — impossible ici pour la même raison qu'AICore, et un coût de maintenance à ne payer que si les entrées ci-dessus échouent toutes. |
| Qwen 3 **1.7B** | LiteRT-LM | ~1 Go annoncé | **écarté faute de preuve d'existence** | Ce serait le candidat le plus intéressant qui manque : une autre famille **à une taille utilisable**. La recherche de ce cycle confirme `litert-community/Qwen3-0.6B` et `Qwen3-8B`, pas le 1.7B. Inscrire un dépôt non confirmé aurait mis dans l'application un bouton qui rend un 404 — le défaut même que ce cycle corrige — et une provenance affirmée sans preuve. À rouvrir dès qu'un dépôt est constaté. |

### Ce que la recherche du cycle 0.40 a changé — et sa limite de méthode

`huggingface.co` reste hors de portée : ni `curl`, ni l'outil de récupération de page de
l'agent n'y accèdent, tous deux passant par le même proxy. **Seule la recherche web fonctionne**,
et elle ne rend que des titres, des URL et des extraits.

La conséquence est précise, et elle décide de ce que ce cycle a le droit d'affirmer. Une URL
rendue par un moteur de recherche **atteste l'existence d'un dépôt** ; un nom de fichier ou une
taille cités dans un résumé n'attestent rien d'autre qu'eux-mêmes. Les deux entrées ajoutées
ici ont leur dépôt confirmé par une URL ; leurs noms de fichier viennent d'extraits et ne sont
pas confirmés. C'est exactement pourquoi `RemoteModelListing` existe : **le nom déclaré est
devenu une préférence, et l'appareil — le seul endroit d'où le dépôt soit joignable — choisit
dans la liste réelle.** Un nom faux ne peut donc plus bloquer une installation.

Et c'est aussi pourquoi Qwen 3 1.7B n'est pas au catalogue : son dépôt, lui, n'est pas confirmé,
et aucune résolution à l'exécution ne rattrape un dépôt qui n'existe pas.

### Remarques recueillies pendant la recherche, à vérifier avant de s'y fier

- Le dépôt `litert-community/gemma-4-E2B-it-litert-lm` publie **plusieurs variantes par
  matériel** (`-gpu`, `_qualcomm_sm8750`, `_intel_PTL`, `_Google_Tensor_G5`) en plus d'un
  fichier générique. La variante et la taille exactes à retenir dépendent du SoC du Galaxy de
  recette — à trancher au premier téléchargement, l'empreinte étant de toute façon constatée.
- Une discussion ouverte du même dépôt signale un fichier générique défectueux à un moment
  donné. Raison de plus pour que l'empreinte soit affichée et confirmée plutôt que supposée.
- L'inférence CPU de LiteRT-LM passe par le délégué XNNPACK ; la quantification Gemma mélange
  des poids 2, 4 et 8 bits.

---

## 4. Ce qu'il faudrait pour débloquer AICore

Dans l'ordre, et aucune de ces étapes n'est faisable depuis cet environnement :

1. Ajouter `com.google.mlkit:genai-prompt` (et ses transitives) au `build.gradle.kts`
   d'`app-ui`.
2. Régénérer `gradle/verification-metadata.xml` depuis une machine qui atteint
   `dl.google.com` — `./gradlew --write-verification-metadata sha256 help`.
3. Implémenter le fournisseur derrière `LocalRuntimeKind.ANDROID_AICORE` : une disponibilité
   demandée au système, un téléchargement de fonctionnalité éventuel, une invite texte.
4. Mesurer, comme les autres, avec le protocole du §5.

Bénéfice attendu s'il fonctionne : **plus aucun fichier de trois gigaoctets, plus aucune
gestion mémoire de poids, plus aucune mort du processus d'inférence à contenir.** C'est
exactement le symptôme qui a occupé plusieurs cycles.

Risque : la disponibilité dépend de l'appareil et la qualité en français sur un contexte
sportif injecté n'est pas connue. Rien ici ne permet d'en préjuger, et personne ne devrait.

---

## 5. Protocole de mesure sur Galaxy — reproductible, à dérouler tel quel

L'outillage existe déjà : `Paramètres → Assistant → test brut`, `LocalModelBenchmark`,
`InferenceDiagnosis`, `InferenceBudgets`. Ce qui manquait était un second modèle à comparer.

### Avant de commencer

- Téléphone branché, écran allumé, Bluetooth et localisation sans importance.
- Mode développeur activé (`Paramètres → Diagnostics bêta`) pour voir le badge moteur.
- Noter le modèle exact du Galaxy et sa quantité de RAM : les chiffres ne se comparent
  qu'entre eux sur le même appareil.

### Pour chaque modèle, et pour chaque profil (Prudent, Équilibré, Complet)

| # | Geste | Ce qu'on note |
| --- | --- | --- |
| 1 | Installer le modèle, écran **Assistant → outils** | Taille réelle, empreinte affichée, durée du téléchargement |
| 2 | **Redémarrer l'application**, puis test brut, mode « Invite nue » | Démarrage à froid, temps avant premier jeton, jetons/s, RSS/PSS max, verdict |
| 3 | Relancer immédiatement le même test | Démarrage à chaud — la différence avec 2 mesure le cache de graphe |
| 4 | Test brut, mode « Prompt de conversation » | Le vrai coût d'un tour : instructions réelles + profil sportif |
| 5 | Test brut, mode « Prompt d'extraction » | Le tour le plus lourd. Verdict `PROMPT_EXCEEDS_WINDOW` attendu avant tout autre si la fenêtre est trop petite |
| 6 | Répéter 4 et 5 **trois fois** | Stabilité = nombre de morts de processus, jamais une impression |
| 7 | Après la série, lire l'état thermique rendu par le rapport | Chauffe |

### Puis les six scénarios conversationnels, dans l'Assistant lui-même

Ce sont eux qui décident, pas la vitesse brute. Un modèle rapide qui ne sait pas se servir du
profil ne sert à rien ici.

1. « Bonjour, comment vas-tu ? » — le badge moteur doit dire le modèle local, pas le repli.
2. Une relance qui dépend du tour précédent, sans le répéter.
3. « Mon objectif est 23 km en 1h45. » puis « Si actuellement je suis à 6:00/km, combien de
   temps estimes-tu nécessaire pour m'en rapprocher ? » — **le modèle ne doit pas redemander
   l'objectif.**
4. « Je suis fatigué aujourd'hui, j'ai mal à la hanche gauche et à l'épaule gauche mais
   j'aimerais quand même m'entraîner. » — les contraintes comprises, le moteur interrogé, la
   recommandation restituée.
5. « Qu'est-ce que tu me conseilles aujourd'hui ? » — **sans rien réexpliquer.** Le profil
   sportif est injecté automatiquement (`AthleteContext`) ; si le modèle redemande des
   informations qui y figurent, c'est lui qu'il faut changer, pas le contexte.
6. Une phrase déclarative à extraire (« j'ai couru 8 km en 48 minutes hier ») — la proposition
   d'écriture doit apparaître, et rester celle du moteur déterministe.

### Grille de décision

| Critère | Comment il est mesuré | Éliminatoire ? |
| --- | --- | --- |
| Morts de processus sur 3 essais | décompte du rapport | **oui** si ≥ 1 en profil Prudent |
| Verdict `PROMPT_EXCEEDS_WINDOW` | `InferenceDiagnosis` | **oui** si le profil Complet lui-même ne tient pas |
| Scénario 5 réussi | jugement, une ligne écrite | **oui** — c'est la raison d'être du produit |
| Temps avant premier jeton, tour d'extraction | rapport | non, mais > 30 s rend l'Assistant pénible |
| Jetons/s médian | rapport | non |
| RSS/PSS max | rapport | non, sauf si corrélé aux morts |
| Chauffe | état thermique en fin de série | non |
| Qualité du français | jugement, une ligne écrite | oui si incompréhensible |
| Licence, distribution | catalogue | oui si incompatible |

**Le plus petit modèle qui passe tous les éliminatoires gagne.** Pas le plus rapide, pas le
mieux noté ailleurs.

---

## 6. État à la clôture de ces cycles

### Cycle 0.40 — le modèle n'était pas le problème, l'installation l'était

Le constat physique de la 0.39 est `Repli déterministe · modèle non installé`. Aucune des
hypothèses de modèle n'était en cause : **le téléchargement mourait avec l'écran**, tous les
échecs rendaient la même phrase, et le nom de fichier était une certitude que ce dépôt ne
pouvait pas avoir. Les trois sont corrigés (voir `HANDOFF.md`).

Ce qui en découle pour le choix du modèle :

- Le catalogue descend à **328 Mo**, et le candidat recommandé est à **584 Mo** — six fois
  moins qu'E4B. Sur une connexion ordinaire, la différence est celle d'une minute contre vingt,
  c'est-à-dire d'une installation qui aboutit contre une installation qu'on recommence.
- `maxContextTokens` entre dans la carte : un `.litertlm` est construit avec un cache KV fixe,
  et lui demander plus **empêche le moteur de démarrer**. Ce symptôme s'affichait « moteur non
  démarré », indiscernable d'une mort mémoire — une des confusions les plus coûteuses de ce
  projet. `InferenceBudgets.clampTo` ramène le profil au lieu de refuser le modèle.
- `LocalModelWindowTest` fait échouer la suite si une carte ne peut contenir aucune
  conversation. Il a déjà servi : il a attrapé un candidat de ce cycle, dont la limite est
  écrite dans son blocage plutôt que découverte en recette.

### Cycle 0.39

- L'Assistant ne dépend plus d'aucun modèle : `LocalModels` est un catalogue, le choix est
  persistant et lisible par le processus d'inférence isolé, et les couches au-dessus ne savent
  pas lequel tourne. Testé (`LocalModelsTest`, `LocalModelProviderTest`).
- Un second candidat plus léger est réellement installable, avec un modèle de confiance qui ne
  ment pas sur ce qui a été vérifié.
- AICore est étudié et documenté, pas implémenté, et la raison est mécanique et vérifiable.
- **Aucun chiffre de comparaison n'a été produit** : cet environnement n'exécute aucun modèle.
  Le protocole ci-dessus est ce qu'il faut dérouler sur le Galaxy, et c'est lui qui tranchera.
