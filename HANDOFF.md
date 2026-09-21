# HANDOFF — reprise technique et passation Claude Code

## PASSATION — à lire en premier

**État au 21 septembre 2026.** Le cycle **0.38** répond au retour de recette de la 0.37 et au
mandat d'autonomie produit qui l'accompagnait. La bêta est publiée et attend la recette sur
appareil.

| | |
| --- | --- |
| Branche de travail | `claude/dreamy-ride-lzuhsy` — **source de vérité** |
| Version | 0.38.0 / code 48 |
| Statut produit | **`release_go=false`** — la recette physique n'a pas eu lieu |
| Bêta à tester | [v0.38.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.38.0-beta) — un seul APK : `Programme-Sport-0.38.0-a-installer.apk` |
| Commit construit | `792c6adbce859b7cfba2cffd55717ba672d79f4d`, gate vert sur ce même commit (418 tests, 0 échec) |
| Bêta précédente | [v0.37.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.37.0-beta) |
| Diagnostic du runtime IA | `docs/DIAGNOSTIC-RUNTIME-IA-0.37.md` (0.37) puis la section « Cycle 0.38 » ci-dessous |
| Recette | `docs/RECETTE-MEGA-BETA.md` |

### CHECKPOINT DE FIN DE SESSION — 21 septembre 2026

Écrit pour qu'une session qui ne connaît rien de la précédente reprenne **uniquement depuis
GitHub**. Tout ce qui suit est vérifiable dans le dépôt ou dans la Release ; rien ne dépend d'un
historique de conversation.

#### Coordonnées exactes

| | |
| --- | --- |
| Branche | `claude/dreamy-ride-lzuhsy` (locale et distante identiques) |
| Version | `0.38.0`, `versionCode = 48` (`app-ui/build.gradle.kts`) |
| Release | [`v0.38.0-beta`](https://github.com/paulhug/programme-sport/releases/tag/v0.38.0-beta), prerelease |
| APK à installer | `Programme-Sport-0.38.0-a-installer.apk` — **le seul APK de la Release** |
| Commit construit ET validé | `792c6adbce859b7cfba2cffd55717ba672d79f4d` |
| applicationId | `com.programmesport.adaptive.preview` |
| Certificat Preview | `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f` |
| Preuves jointes | `SHA256SUMS.txt`, `apk-security.json`, `source-sha.txt` |

**Le commit de tête de la branche est plus récent que le commit validé.** Les commits qui
suivent `792c6ad` ne touchent **que des fichiers `.md`** (passation, notes de version, limites
connues). Le gate vert et l'APK portent sur `792c6ad` ; aucun code n'a changé depuis. Le
vérifier avant de supposer autre chose : `git diff --stat 792c6ad..HEAD`.

#### État CI et tests réellement exécutés

- **Gate `validate-cycle.yml`, run 134 sur `792c6ad` : succès.** `app-ui` : 418 tests exécutés,
  0 échec (Robolectric, SDK 34 et 36). Les modules moteur, connecteurs et contenu passent dans
  le même run. Outillage Python : 94 tests.
- **Build signé `build-preview.yml`, run 29 sur `792c6ad` : succès**, contrôles d'identité, de
  signature et de contenu de l'APK inclus, puis publication de la prerelease.
- **Banc local** (`tools/local-jvm-harness/`) : 593 tests verts en ~12 s sur `domain-model`,
  `content`, `engine-core`. **Il ne compile pas `app-ui`** — limite structurelle, voir plus bas.
- Sept contrôles statiques verts : `check_compose_imports`, `check_sealed_when`,
  `check_workflow_refs`, `check_destinations`, `check_modal_routes`, `check_gradle_scripts`,
  `check_internal_exposure`.

**Ce que cela ne dit pas** : tout ce qui précède est de la validation JVM/CI. **Rien n'a été
exécuté ni observé sur un appareil Android réel.** Voir « à trancher sur Galaxy ».

#### Ce qui est réellement terminé (code + tests, validé en CI)

- **Cycle de vie objectifs et programmes** : modifier, mettre en pause, archiver, désarchiver,
  supprimer, dans une feuille d'actions commune (`app-ui/.../EntityLifecycle.kt`), à un tap de
  la liste, sur les **deux** écrans qui listent des objectifs. Suppression avec confirmation
  énonçant les conséquences, et nettoyage transactionnel des références
  (`engine-core/.../GoalLifecycle.kt`).
- **Paramètres → Gestion des données** (`app-ui/.../DataManagementScreen.kt`) : inventaire
  chiffré par catégorie, effacement par catégorie, remise à zéro complète, chaque effacement
  derrière l'authentification système indépendante du modèle.
- **Effort ressenti** : `engine-core/.../EffortScale.kt`. RPE expliqué comme le RIR l'était,
  correspondance `RPE ≈ 10 − RIR`, saisie non redondante, valeur déduite marquée comme déduite
  et jamais enregistrée comme une déclaration.
- **Routage des destinations** : liste unique (`engine-core/.../AppDestinations.kt`), branche
  `else` explicite, et `NavigationRoutesTest` ouvre chaque destination en l'identifiant par un
  texte que seul l'écran attendu produit.
- **Comptes rendus de synchronisation** : `engine-core/.../SyncRuns.kt` + écriture dans le
  journal (`kind = "sync_run"`), consommé par le Centre de synchronisation et par l'écran
  Health Connect.

#### Partiellement implémenté — ne pas lire comme terminé

- **Refonte UX/UI** : intégralement écrite (système de design, `SportIcons`, palette, hiérarchie
  des écrans) et **jamais jugée à l'œil**. Cet environnement ne rend ni ne photographie
  l'application. « Perceptible au premier lancement » est exactement la question ouverte.
- **Assistant ↔ Gemma** : la cause mécanique du repli est corrigée et testée, mais le
  comportement complet de bout en bout sur appareil n'est pas vérifié. Voir ci-dessous.
- **Mesures et observations** : créables, effaçables **en bloc** par catégorie depuis la gestion
  des données ; **ni modifiables ni supprimables à l'unité**. Identifié au cycle 0.35, toujours
  ouvert.

#### Préparatoire ou sans consommateur — architecture présente, fonction non utilisable

- **`SyncCore` / `SyncQueue`** (`engine-core/.../SyncCore.kt`) : complet et testé, **aucun
  consommateur**. Le seul connecteur implémenté (Health Connect) porte déjà un mécanisme
  équivalent dans son propre vocabulaire. Ce n'est pas un oubli, c'est un arbitrage documenté ;
  le réécrire serait un risque de régression pour aucun gain visible.
- **Second modèle local installable** : aucun. `LocalModelCatalogue` ne propose qu'un candidat
  installable ; les autres portent `provenance = "Non installable en l'état"`. Raison :
  `huggingface.co` et le Maven Google sont hors de la politique de sortie réseau, donc aucune
  empreinte SHA-256 ne peut être vérifiée depuis ici, et publier une empreinte non vérifiée
  serait une provenance inventée — ce que les règles du projet interdisent.
- **Connecteurs autres que Health Connect et fichiers** : `ConnectorRegistry` nomme pour chacun
  le blocage exact et qui peut le lever (identifiants utilisateur, accord d'un tiers). Aucun
  n'est fonctionnel.

#### État par sujet demandé

**Gemma / Assistant.** Le modèle **fonctionne** : la recette 0.37 sur Galaxy l'a établi en test
brut — chargé, réponse correcte, génération terminée, 8,7 à 12,8 s, jusqu'à 11 jetons/s. Ce qui
empêchait l'Assistant de répondre était **en aval, dans le pipeline** : la fenêtre de contexte
était plus petite que le prompt (profil Équilibré à 1536 jetons contre plus de 2 000 jetons
d'instructions système seules). Corrigé, avec quatre autres défauts du même pipeline. **Le
comportement complet dans l'Assistant reste à valider sur appareil** : les six messages imposés,
avec le badge moteur affichant « Gemma local ».

**Benchmark des modèles locaux.** Conservé et outillé (`LocalModelBenchmark`, écran de test
brut). Le test brut envoie désormais **les instructions réelles de la production**, et son
rapport porte la taille de l'entrée, la fenêtre du profil et la marge restante — c'est ce qui
permet de distinguer modèle / runtime / pipeline en deux essais, au lieu de conclure « le modèle
fonctionne » sur une invite nue. Verdict `PROMPT_EXCEEDS_WINDOW` placé avant tous les autres.
**Le comparatif chiffré entre E4B et une alternative plus légère n'a pas pu être produit** :
aucune seconde entrée installable, pour la raison ci-dessus. Les anciennes autopsies Android
montrant des **morts de processus pour pression mémoire** à plusieurs niveaux de RSS restent au
dossier et **ne sont pas invalidées** par le fait que le modèle ait ensuite répondu : la décision
finale demande des mesures sur appareil.

**Synchronisation / `SyncRun` / Health Connect / imports.** Health Connect est le seul connecteur
réel : lecture par catégories autorisées, aperçu avant enregistrement, confirmation explicite.
`SyncRun` consigne ce qui s'est **réellement** produit (terminée, rien de nouveau, changements à
relire, autorisation requise, source indisponible, échec) ; une simple vérification ne peut
structurellement pas produire « terminée », réservé au moment où des éléments entrent au journal
après relecture. Imports de fichiers : **TCX seulement** pour les activités ; les traces GPX sont
des parcours, traitées par le planificateur, pas des activités réalisées.

**Modifier / archiver / supprimer.** Terminé et testé, voir plus haut. C'était le point déclaré
bloquant depuis plusieurs cycles.

**Reset des données de test.** Terminé : `Paramètres → Gestion des données`, effacement par
catégorie et remise à zéro, sans désinstaller. Un test vérifie que confirmer la boîte de dialogue
**seule** n'écrit rien — la barrière est l'authentification système, pas le dialogue.

**RPE / RIR.** Terminé, voir plus haut.

#### Régressions trouvées et corrigées pendant ce cycle

- **Le Centre de synchronisation ne menait nulle part.** Ses deux seules actions posaient
  `modal = "health-connect"` et `modal = "file-import"`, deux valeurs qu'**aucune branche ne
  traitait** : elles refermaient l'écran sans rien ouvrir, pendant tout le cycle 0.37. Health
  Connect n'était atteignable que par Profil.
- **Le même écran annonçait un faux succès.** « Synchronisation terminée avec succès » dès la
  pression du bouton, quel que soit le résultat, y compris autorisation manquante ou Health
  Connect absent — et l'information disparaissait à la fermeture de l'écran.
- **L'import de fichiers annonçait « GPX / FIT »** alors qu'il ne lit que du TCX.
- **Plusieurs parcours UI anciens pilotaient encore une navigation obsolète** : le repli
  « Autres actions », supprimé ce cycle parce qu'il cachait précisément ce que la recette
  réclamait. Ils passent par la feuille commune et par le `testTag` de l'action plutôt que par
  son libellé.

#### Bugs connus, limitations, sécurité

- Aucun bug fonctionnel connu et non corrigé à la clôture. Les limites réelles sont listées dans
  `KNOWN_ISSUES.md` ; les plus importantes sont celles du dessus (refonte non jugée à l'œil,
  Assistant non validé sur appareil, `SyncCore` sans consommateur, mesures non éditables à
  l'unité).
- **Aucun problème de sécurité ouvert identifié.** Les invariants du projet tiennent et sont
  testés : aucune écriture déclenchée par une phrase du modèle (l'analyse déterministe porte
  seule les écritures proposées) ; actions sensibles derrière une authentification système
  indépendante du modèle ; provenance conservée, aucune donnée inconnue transformée en mesure
  connue ; aucun secret, clé, jeton ni donnée de santé au dépôt, dans les journaux ou les
  artefacts (`check_repository.py --history` passe sur l'historique atteignable).
- **Écart connu dans les notes de la Release**, sans effet sur le binaire : elles sont figées au
  moment du build (`792c6ad`) et annoncent une journalisation de l'événement Gradle « started »
  qui a été retirée depuis, et ne mentionnent pas les deux dernières trouvailles du cycle. Le
  `CHANGELOG.md` du dépôt fait foi et le dit explicitement.

#### Décisions d'architecture et d'UX prises ce cycle

Les dix entrées datées du 21 septembre 2026 dans `DECISIONS.md` en portent le raisonnement
complet — les cinq premières en tête de fichier, les cinq autres en fin de fichier, ajoutées au
fil du cycle. En résumé :

- Le modèle comprend et parle ; **le moteur déterministe calcule et décide**. Une phrase du
  modèle ne peut jamais devenir une écriture.
- La tolérance de décodage porte sur **l'enveloppe** d'une réponse, jamais sur son contenu :
  noms d'outils, clés d'arguments et types restent validés.
- Le vocabulaire des zones corporelles appartient au moteur déterministe, pas au modèle.
- **Tout routage par chaîne est soit exhaustif par construction, soit couvert par un contrôle
  statique** qui compare les valeurs émises aux valeurs traitées. Un `when` de routage sans
  `else` est un défaut en soi.
- **Un écran n'affirme que ce qui a été mesuré, et s'en souvient.** La règle de provenance ne
  s'applique pas qu'aux mesures de santé : une phrase d'interface qui affirme un résultat est
  une donnée, et doit avoir une provenance.
- UX : une seule feuille d'actions pour le cycle de vie, partagée par les écrans jumeaux ; les
  groupes se posent sur le fond de page au lieu d'empiler des cartes de même valeur ; icônes
  dessinées en vecteurs ; le jargon runtime reste derrière le mode développeur.

#### Enseignements de méthode, à ne pas réapprendre

1. **Quand un symptôme survit à plusieurs cycles de corrections justes, la mesure qui disculpe un
   composant ne mesure pas la même chose que celle qui l'accuse.** Le test brut (≈10 jetons) et
   l'Assistant (≈2 000) donnaient des verdicts opposés avec des rapports d'apparence identique.
   C'est ce qui a coûté trois cycles.
2. **L'état partagé entre tests produit de faux symptômes, et ils ont l'air aléatoires.**
   `AppLockJourneyTest` activait le verrou de l'application — c'est son sujet — et laissait la
   préférence active. Elle survit d'un test à l'autre dans une même JVM, et le contrôleur
   verrouille au moindre doute. Tout ce qui tournait ensuite dans le même fork démarrait sur
   l'écran de verrouillage. `forkEvery = 40` n'exposait qu'une partie des classes, et laquelle
   dépendait du **nombre** de classes — donc de ce qu'on venait d'ajouter. Six tours de CI pour
   le nommer. **Règle : un test qui modifie un réglage d'appareil le remet comme il l'a trouvé.**
3. **Une attente qui échoue doit dire ce qu'il y avait à l'écran.** `JourneySupport.awaitOrDump`
   joint les textes et les repères de test de **toutes** les fenêtres (dialogues et feuilles
   comprises). C'est ce qui a fait lire « Programme Sport verrouillé » au lieu de continuer à
   deviner. Corollaire appris à ses dépens : un outil de diagnostic ne doit jamais pouvoir
   masquer ce qu'il diagnostique — `onRoot()` échoue dès qu'un dialogue est ouvert, et Compose
   signale cela par une `AssertionError`, qui n'est pas une `Exception`.
4. **Le message affiché en bas d'écran est là où l'on clique ensuite.** Enchaîner deux actions
   sans attendre que le message se referme fait cliquer dans le message : le clic ne lève rien,
   et l'attente suivante expire quinze secondes plus tard sur un écran d'apparence normale.
   `vm.message` redevient nul quand il se referme : c'est la source de vérité.
5. **Les routages par chaîne ont déjà avalé trois valeurs en silence** en trois cycles
   (« running-program », « settings », puis « health-connect » et « file-import »).
   `check_destinations.py` et `check_modal_routes.py` ferment cette famille, et chacun est validé
   sur le défaut réel qu'il aurait attrapé, reproduit tel quel dans ses tests.

#### À trancher physiquement sur Galaxy — rien de tout cela n'est vérifié

`docs/RECETTE-MEGA-BETA.md`, scénarios 0 à 7. Les points qui décident de la suite :

1. **L'Assistant répond-il réellement avec Gemma ?** Les six messages imposés ; badge moteur
   « Gemma local » attendu. Si non, le test brut en mode « Prompt de conversation » dit
   immédiatement de quel côté chercher.
2. **La refonte se voit-elle au premier lancement ?** Seule question que ce cycle ne peut pas
   instruire du tout.
3. **Le Centre de synchronisation** (scénario 7, nouveau) : les deux boutons ouvrent-ils bien
   leur écran, le compte rendu survit-il à la fermeture de l'écran, et ne dit-il jamais
   « terminée » après une simple vérification.
4. Cycle de vie complet d'un objectif fictif, puis effacement par catégorie.
5. Chauffe, mémoire réelle (RSS/PSS), Health Connect réel, Doze, arrêt forcé, Play Protect.

**`release_go` reste `false` tant que cette recette n'est pas terminée.** La 0.38.0 est une bêta
de recette, pas une version stable.

#### Où reprendre, très précisément

1. `git checkout claude/dreamy-ride-lzuhsy && git pull` — c'est la source de vérité.
2. Lire ce checkpoint, puis `KNOWN_ISSUES.md` (limites), puis « Ce qu'il faut savoir avant de
   toucher au code » ci-dessous (banc local, contrôles statiques, leurs angles morts).
3. Installer `Programme-Sport-0.38.0-a-installer.apk` depuis la Release et **dérouler
   `docs/RECETTE-MEGA-BETA.md`, scénarios 0 à 7**. Le cycle suivant part de ce retour.
4. Ne rien conclure sur Gemma sans le test brut : il tranche modèle / runtime / pipeline en deux
   essais, et c'est la leçon la plus chère de l'historique de ce projet.

### Ce que la 0.38 a tranché, et qui change la lecture de tout ce qui précède

La recette 0.37 a établi sur Galaxy que **Gemma fonctionne** : chargé, réponse correcte,
génération terminée, 8,7 à 12,8 s, jusqu'à 11 jetons/s. Le test brut le disait, et il avait
raison. L'Assistant, au même moment et sur le même appareil, retombait toujours sur le moteur
déterministe.

La cause n'était ni le modèle, ni un délai, ni un garde-fou : **la fenêtre de contexte était
plus petite que le prompt**. Le profil Équilibré déclarait `maxNumTokens = 1536` ; les seules
instructions système de l'Assistant pesaient 6 745 caractères, soit plus de deux mille jetons,
avant la requête et avant de réserver les 768 jetons de sortie. Aucun message ne pouvait tenir.

C'est ce qui explique rétrospectivement pourquoi **trois cycles d'ajustement de garde-fous,
de délais et de priorités de processus n'ont rien changé** : ils corrigeaient des défauts
réels — ils l'étaient tous — mais aucun n'était celui-là. Et pourquoi le test brut et
l'Assistant rendaient des verdicts opposés : ils n'envoyaient pas la même chose, et rien dans
les rapports ne le disait.

**Règle qui en découle, à appliquer avant toute autre hypothèse sur l'IA locale : vérifier
d'abord que ce qu'on envoie tient dans la fenêtre qu'on accorde.** `AssistantPromptBudget` le
calcule, `InferenceDiagnosis` rend le verdict `PROMPT_EXCEEDS_WINDOW` avant tous les autres, et
`AssistantPromptBudgetTest` fait échouer la suite si un profil cesse de pouvoir contenir les
vraies instructions du produit.

Le test brut peut désormais envoyer les instructions réelles de la production. **Deux essais
suffisent à trancher « le modèle ou le pipeline »** : même invite en « Invite nue », puis en
« Prompt d'extraction ». Deux résultats différents désignent la taille de l'envoi ; deux
résultats identiques désignent le modèle.

### Point de reprise : ce que la recette 0.38 doit trancher

**A. L'Assistant répond-il réellement avec le modèle ?** Les six messages imposés, dans l'ordre.
Le badge moteur (mode développeur) doit afficher « Gemma local » et non « Repli déterministe »
pour les quatre premiers. Si ce n'est pas le cas, le test brut en mode « Prompt de
conversation » dit immédiatement de quel côté chercher.

**B. La refonte visuelle est-elle perceptible au premier lancement ?** C'est la seule chose que
ce cycle ne peut pas vérifier : cet environnement ne rend ni ne photographie l'application.
Chaque décision a été choisie pour être vérifiable dans le code — une primitive, une échelle,
un libellé — et **aucune n'a été jugée à l'œil**. Des captures d'écran après recette
débloqueraient la passe suivante.

**C. Le cycle de vie et l'effacement.** Créer un objectif fictif, le modifier, le mettre en
pause, l'archiver, le supprimer ; vérifier qu'il ne reste nulle part. Puis
Paramètres → Gestion des données → effacer la catégorie « Objectifs et programmes ».

**D. Migrer `HealthSynchronizer` sur `SyncCore`.** Toujours non fait, et toujours délibérément.
`SyncCore` est complet et testé mais **n'a aucun consommateur** : le seul connecteur implémenté
porte déjà un mécanisme équivalent, bien testé, dans son propre vocabulaire, et le réécrire
serait un risque de régression réel pour aucun gain visible. Les connecteurs qui en
bénéficieraient demandent tous des identifiants que seul l'utilisateur peut créer. C'est
l'audit honnête du point 9, pas un report de plus.

**E. Mesures et observations : créables, toujours ni modifiables ni supprimables.** Identifié au
cycle 0.35. L'effacement par catégorie les couvre désormais en bloc ; l'édition unitaire reste
à faire.

### Gouvernance

L'autonomie de développement est pré-approuvée, et le retour de recette 0.38 l'étend
explicitement au produit : auditer, trouver les incohérences sans qu'elles soient signalées, et
prendre les décisions UX réversibles. Interrompre l'utilisateur uniquement pour les neuf cas
listés plus bas.

### Ce qu'il faut savoir avant de toucher au code

**1. Un banc de vérification local existe — servez-vous-en.** `tools/local-jvm-harness/` compile
et teste `domain-model`, `content` et `engine-core` hors Gradle en ~12 s (Maven Central est
accessible ; `dl.google.com`, `maven.google.com` et `huggingface.co` sont bloqués — donc pas de
build Android local, pas de téléchargement de modèle, et **pas de vérification de l'API de
LiteRT-LM depuis ici**).

```sh
./tools/local-jvm-harness/fetch.sh   # une fois
./tools/local-jvm-harness/build.sh && ./tools/local-jvm-harness/test.sh
python3 tools/check_compose_imports.py && python3 tools/check_sealed_when.py
python3 tools/check_workflow_refs.py && python3 tools/check_destinations.py
python3 tools/check_modal_routes.py && python3 tools/check_gradle_scripts.py
python3 tools/check_internal_exposure.py
python3 -m unittest discover -s tools -p 'test_*.py'
```

Sa limite reste absolue : **`app-ui` n'est pas compilé**. Ne jamais élargir son classpath « pour
que ça compile » : une version antérieure y avait mis kotlinx-coroutines et a laissé passer une
référence non déclarée que le build signé a rejetée.

**2. Trois contrôles statiques compensent en partie cette limite — c'est nouveau en 0.37.** La
règle permanente n°5 constatait, sans l'expliquer, qu'un import manquant traversait un gate vert
et n'était vu que par le build signé. Le phénomène n'avait rien de mystérieux : `app-ui` n'étant
pas compilé localement, **toute** erreur triviale de cette couche attendait la CI. Trois classes
sont désormais détectées en une seconde, et **chaque détecteur a été validé contre le défaut réel
de l'historique**, pas seulement sur des cas construits :

| Contrôle | Défaut réel sur lequel il a été validé |
| --- | --- |
| `tools/check_compose_imports.py` | `padding` (0.35), `rememberSaveable` (0.36), `Snapshot` importé du mauvais paquet (0.37) |
| `tools/check_sealed_when.py` | `when` non exhaustif sur `AssistantIntent` dans `AssistantScreen.kt` (0.37) |
| `tools/check_workflow_refs.py` | `default: cycle/mega-beta-90` sur `source_ref` (0.35 et 0.36, trouvé en 0.37) |
| `tools/check_destinations.py` | « settings » routé sans être déclaré, donc introuvable par la recherche (0.36) ; absence de branche `else` |
| `tools/check_modal_routes.py` | « health-connect » et « file-import » posés sur `modal` sans aucune branche : les deux actions du Centre de synchronisation n'ouvraient rien (0.37, trouvé en 0.38) |
| `tools/check_gradle_scripts.py` | `java.time.Duration` dans un `.gradle.kts`, où `java` est l'extension Gradle et masque le paquet (0.38) |
| `tools/check_internal_exposure.py` | `DataManagementScreen` public exposant un type `internal` (0.38) |

Ce cycle en a tout de même payé deux tours de CI avant de les écrire. **Les lancer avant chaque
commit touchant `app-ui`.**

**Un test qui modifie un réglage d'appareil le remet comme il l'a trouvé.** Constaté en 0.38,
après six tours de CI. `AppLockJourneyTest` activait le verrou — c'est son sujet — et laissait
la préférence `device-lock` active. Elle survit d'un test à l'autre dans une même JVM, et
`AppLockController` verrouille au moindre doute : tout ce qui tournait ensuite dans le même fork
démarrait sur « Programme Sport verrouillé » et attendait quinze secondes une barre de
navigation qui n'existait pas. `forkEvery = 40` faisait repartir une JVM neuve toutes les
quarante classes, donc seules les classes du même fork étaient touchées — et lesquelles dépendait
du nombre de classes, c'est-à-dire de ce qu'on venait d'ajouter. D'où une apparence de fragilité
aléatoire qui n'en était pas une.

**Leur angle mort, constaté en 0.38.** `check_compose_imports` ne surveille que les noms *déjà
importés quelque part* dans le projet : c'est ce qui lui permet de travailler sans classpath.
Un fichier neuf qui emploie un type qu'aucun autre n'importe est donc hors de sa portée —
`JourneySupport.kt` a coûté un tour pour `ComposeTestRule`, qui vit dans
`androidx.compose.ui.test.junit4` et non dans `androidx.compose.ui.test`. Une fois le bon import
écrit, le nom entre dans le corpus et le prochain oubli sera signalé. Conséquence pratique :
**relire à la main les imports d'un fichier `app-ui` entièrement nouveau**, le contrôle ne le
fera pas pour vous.

**3. Un gate CI vert ne prouvait pas que le code du commit compile.** Le cache de build Gradle
servait des sorties périmées. `--no-build-cache` est appliqué aux deux workflows. Lire
`docs/INCIDENT-CI-INSTABILITE-2026-09-19.md` **avant** d'interpréter un résultat CI.

**4. Diagnostiquer avant de modifier.** Méthode consignée dans
`docs/DIAGNOSTIC-RECETTE-0.33.md`, appliquée de nouveau en 0.37
(`docs/DIAGNOSTIC-RUNTIME-IA-0.37.md`) : ramener les symptômes à un petit nombre de défauts
structurels, chacun avec une cause racine **vérifiée dans le code**, avant d'écrire.

**5. Ne pas fabriquer une provenance vérifiée qui ne l'est pas.** `huggingface.co` est hors
politique d'égress : aucune empreinte de modèle n'y est vérifiable. C'est la seule raison pour
laquelle le catalogue ne compte toujours qu'un modèle installable, et cette raison est écrite en
clair dans `LocalModelCatalogue.profiles`.

**6. Toujours lancer un workflow avec une référence explicite, et vérifier laquelle il a extraite.**
La « divergence Debug/Preview » des cycles 0.35 et 0.36 n'existait pas : les deux workflows
portaient `default: cycle/mega-beta-90` sur leur entrée `source_ref`, branche restée en 0.32.0.
Un dispatch omettant l'entrée validait donc cet arbre-là, sans erreur — et le `head_sha` affiché
par l'interface est celui de la branche d'où part le dispatch, pas celui du code extrait. Les
gates « verts » des bêtas 0.35 et 0.36 n'ont jamais porté sur leur code. Les valeurs par défaut
sont retirées, `tools/check_workflow_refs.py` empêche leur retour, et `validate-cycle.yml` écrit
maintenant dans le log et dans le résumé du run le commit réellement extrait et la version
d'`app-ui`. **Lire ce résumé avant de croire un résultat.** Preuves :
`docs/INCIDENT-CI-INSTABILITE-2026-09-19.md`.

Deux conséquences pratiques qui restent :

  · un gate vert et un build signé restent deux exécutions distinctes, et c'est le build signé
    qui produit l'APK livré : **ne jamais publier une prerelease sur la seule foi d'un gate** ;
  · `actions/checkout` refuse une **empreinte courte** (`e9551bb`) : passer les 40 caractères.
    Cette erreur a coûté deux runs à ce cycle, elle échoue en quinze secondes sans message
    explicite dans la liste des runs.

### Point de reprise : ce que la recette 0.37 doit trancher

**A. Le verdict du runtime IA — scénario 1, le plus important.** Le test brut rend désormais un
VERDICT nommé parmi les neuf hypothèses que la recette demandait de distinguer, calculé à partir
des mesures (autopsie du processus par Android incluse) et non rédigé à la main. Trois essais
suffisent : Équilibré, puis un second essai immédiat (avant la 0.37 il était condamné d'avance,
le mutex restant pris par l'appel natif du premier), puis Prudent. La réponse à « garder ou
remplacer Gemma » sort de ces trois rapports.

> **Correction d'une règle antérieure.** Le point de reprise A de la 0.36 prévoyait deux issues,
> « COMPLETED » ou « TIMEOUT/ERROR ». La recette en a produit une troisième, non anticipée : le
> processus meurt avant de conclure, donc aucune mesure n'est rendue. Ne pas reconduire cette
> dichotomie.

**B. Le rendu visuel — la seule chose que ce cycle n'a pas pu vérifier.** Le système de design
existe désormais réellement (avant la 0.37, le thème n'était qu'une palette, ce qui explique que
trois recettes aient demandé une refonte et reçu des ajustements). Mais cet environnement ne peut
ni rendre ni photographier l'application : chaque décision a été choisie pour être vérifiable
dans le code — une échelle, une primitive, un libellé — et **aucune n'a été jugée à l'œil**. Des
captures d'écran après recette débloqueraient la passe suivante, et c'est le seul moyen de le
faire.

**C. Migrer `HealthSynchronizer` sur `SyncCore`.** Non fait délibérément : composant qui
fonctionne et largement testé, le réécrire dans ce cycle aurait été un risque de régression réel
pour aucun gain visible par l'utilisateur. Le noyau est l'architecture déclarée pour la suite.

**D. Mesures et observations : créables, toujours ni modifiables ni supprimables.** Identifié au
cycle 0.35, non traité depuis — la portée de chaque cycle était déjà large.

### Gouvernance

L'autonomie de développement est pré-approuvée (voir « Gouvernance permanente », plus bas).
Interrompre l'utilisateur uniquement pour les neuf cas listés.

---

## Cycle 0.38 — pipeline de l'Assistant, cycle de vie des données, refonte visible

Retour de recette de la 0.37 : « le test brut isolé de Gemma fonctionne réellement », « le
problème prioritaire devient le pipeline », et un mandat d'autonomie produit explicite.

### Le chaînon cassé, cinq défauts

| Défaut | Correction |
| --- | --- |
| A — la fenêtre de contexte (1536 jetons) était plus petite que les seules instructions système (plus de 2 000 jetons) | `AssistantPromptBudget` ; profils redimensionnés 2560/3072/6144 ; un test porte sur les vraies valeurs |
| B — le service accordait le budget du tour DEUX fois (chargement puis génération), le client une seule | échéance unique partagée entre les deux étapes |
| C — `decodeFromString` sur la sortie brute : une clôture Markdown coûtait le tour | `AssistantPlanEnvelope` retrouve l'objet ; la validation du contenu est inchangée |
| D — salutation et suivi court-circuitaient le modèle | ils deviennent le filet de sécurité, employés quand le modèle n'aboutit pas |
| E — aucune voie conversationnelle : deux mille jetons d'outils pour répondre « Paris » | deux modes (`AssistantPromptMode`), routage pur et testé |

**Ce qu'il faut retenir pour la suite.** Les défauts corrigés en 0.35, 0.36 et 0.37 étaient
tous réels. Aucun n'était celui-là. Quand un symptôme résiste à trois cycles de corrections
justes, l'hypothèse à tester n'est pas une quatrième correction du même genre : c'est que la
mesure qui disculpe un composant ne porte pas sur la même chose que celle qui l'accuse. Ici, le
test brut envoyait dix jetons et l'Assistant deux mille ; les deux rapports se ressemblaient.

### Cycle de vie et gestion des données

Une feuille d'actions commune (`EntityLifecycle`) porte modifier, mettre en pause, archiver et
supprimer, pour un objectif comme pour un programme. Les deux écrans jumeaux qui listent les
objectifs l'appellent tous les deux — après qu'une correction eut été appliquée à l'un et
oubliée sur l'autre au cycle précédent.

`Repository.deleteGoal` et `deleteGoalProgram` nettoient les références dans la même
transaction. Le calcul est pur (`GoalLifecycle`) et testé sur chaque détenteur de référence :
le `goalOrder` du programme, les objectifs suivis du coach, le `programId` des enfants.

`Paramètres → Gestion des données` (`DataManagementScreen`, `DataInventory`) : ce qui est
stocké, le compte par catégorie, l'effacement par catégorie et la remise à zéro. Les réglages
ne sont dans aucune catégorie effaçable, et un `kind` ajouté puis oublié est détecté par un
test plutôt qu'effacé en silence.

### Refonte visuelle

`Panel` était une `Card` grise appelée près de cent cinquante fois. Elle est plate par défaut ;
`elevated` reste disponible pour ce qui mérite une surface, et une page n'en compte qu'une.
`SportIcons` remplace les glyphes typographiques par vingt-deux vecteurs dessinés. La bande
portant le nom de l'application disparaît. La palette descend au quasi-noir en sombre et au
papier franc en clair.

**Aucune de ces décisions n'a été jugée à l'œil** : cet environnement ne rend pas
l'application. Chacune est vérifiable dans le code, et c'est la recette qui dira si l'effet est
celui qui était demandé.

### Ce que l'audit a trouvé de lui-même

- Le routage des destinations n'avait pas de branche `else` : un identifiant inconnu fermait
  tout et n'ouvrait rien, sans un mot. Et deux listes décrivaient les mêmes écrans sans que rien
  ne vérifie qu'elles s'accordent — `AppDestinations` + `tools/check_destinations.py`.
- Une déclaration publique exposant un type `internal` — `tools/check_internal_exposure.py`.
- La relation RPE ≈ 10 − RIR existait, écrite une fois et sans nom : ailleurs, une série
  renseignée en RIR seul ne comptait pour rien dans la référence de travail.
- `NavigationRoutesTest` : le seul test qui touchait la feuille « Plus » vérifiait que les
  entrées existent, jamais ce qu'elles ouvrent.
- Le Centre de synchronisation, livré en 0.37, ne menait nulle part : ses deux boutons posaient
  une valeur de `modal` qu'aucune branche ne traitait, donc refermaient l'écran sans rien
  ouvrir. Un `when` sans `else` n'échoue pas — il ne fait rien. C'est la troisième occurrence
  en trois cycles d'un routage par chaîne qui avale silencieusement une valeur ;
  `tools/check_modal_routes.py` ferme cette famille-là.
- Le même écran affichait « Synchronisation terminée avec succès » sans que rien n'ait été lu,
  et l'oubliait à sa fermeture. `SyncRun` consigne ce qui s'est réellement produit, et une
  simple vérification ne peut structurellement plus produire « terminée ».

### Ce qui n'a pas été fait, et pourquoi

`SyncCore` reste sans consommateur. C'est l'audit honnête du point 9 : le seul connecteur
implémenté (Health Connect) porte déjà un mécanisme équivalent et bien testé dans son propre
vocabulaire, le réécrire serait un risque de régression pour aucun gain visible, et tous les
connecteurs qui bénéficieraient du noyau demandent des identifiants que seul l'utilisateur peut
créer. Le catalogue de modèles ne gagne toujours aucune seconde entrée installable, pour la
raison écrite en clair dans `LocalModelCatalogue.profiles`.

Ce que la synchronisation a gagné de concret, en revanche, ne demandait aucun identifiant : ses
deux actions ouvrent enfin un écran, et son compte rendu dit ce qui s'est réellement produit au
lieu d'annoncer un succès. `SyncRun` est volontairement écrit dans le vocabulaire de
`ConnectorRegistry`, pour qu'un deuxième connecteur n'ait pas à en inventer un troisième. Un
connecteur qui apporte réellement des données — un import de fichier, par exemple — peut
consigner son propre `SyncRun` sans rien changer d'autre ; c'est le point d'entrée naturel du
prochain cycle sur ce sujet.

## Cycle 0.37 — refonte

Retour de recette Galaxy sur la 0.36 : « La 0.36 ne constitue toujours pas le saut qualitatif
attendu. Je ne veux plus d'une succession de petites retouches. » Avec autorisation explicite de
revoir l'organisation, la navigation, le système de design et l'architecture IA.

### P0 — l'IA locale

Le test brut ajouté en 0.36 échouait lui aussi, parfois avant les 90 s accordées, avec « le
processus d'inférence local s'est arrêté ». Cette formulation n'existe qu'à un endroit du code :
`RemoteInferenceClient.onServiceDisconnected`. Ce n'est donc **ni un délai dépassé ni une erreur
du modèle**, mais la mort du processus `:inference` : le modèle n'a jamais eu l'occasion de
répondre, et l'accuser aurait été une conclusion non étayée.

Six défauts structurels, cause racine vérifiée dans le code pour chacun
(`docs/DIAGNOSTIC-RUNTIME-IA-0.37.md`) :

| Défaut | Correction |
| --- | --- |
| A — processus lié par `BIND_AUTO_CREATE` seul, donc classé simple service alors qu'il porte la plus grosse empreinte de l'appareil | `BIND_IMPORTANT` |
| B — le délai ne pouvait pas expirer : `sendMessage` est un appel JNI bloquant, l'annulation est coopérative, donc le mutex restait pris et **toute tentative suivante était condamnée quel que soit le modèle** | exécuteur natif dédié ; budget appliqué à l'attente du résultat ; thread enlisé abandonné, pas attendu |
| C — `cacheDir = ":nocache"` : préparation complète du graphe de 3,66 Go à chaque démarrage à froid | répertoire de cache réel sous `codeCacheDir`, présence et taille mesurées |
| D — aucune autopsie du processus mort | `getHistoricalProcessExitReasons` : motif exact, PSS et RSS à la mort, importance |
| E — `LogSeverity.INFINITY` réduisait au silence toute trace native | sévérité adaptée au contexte, extrait de journal joint au rapport |
| F — une mort du processus ne produisait aucune mesure | rapport complet portant l'autopsie |

Au-dessus : `InferenceDiagnosis.classify`, fonction pure (19 tests), rend un verdict parmi les
neuf hypothèses listées par la recette. `InferenceBudget` (trois profils persistés) rend
mesurable la distinction « ce modèle est trop gros » / « nos budgets le rendent trop gros ».
`LocalModelBenchmark` agrège les essais sur les dix critères demandés — stabilité en décompte de
morts du processus, vitesse en médiane des seules réussites.

**Ce qui n'a pas pu être fait, et pourquoi** : aucune seconde entrée installable au catalogue.
`huggingface.co` et le dépôt Maven de Google sont hors politique d'égress, donc aucun dépôt,
révision ou SHA-256 n'y est vérifiable. Publier une empreinte non vérifiée pour un fichier de
3,6 Go que l'application mappe ensuite serait la provenance fabriquée que `DECISIONS.md`
interdit. Le candidat figure au comparatif comme non installable, blocage écrit en clair.

### Rôle du LLM face au moteur

La phrase donnée en exemple par la recette produisait **un seul** signalement sur deux. Une
contrainte à moitié entendue est pire qu'aucune : le moteur aurait adapté autour de la hanche
tout en programmant l'épaule. `PainPhrases` lit l'énumération entière ; `AdaptedSessionRequest`
porte la demande d'adaptation ; le prompt système énonce la répartition des rôles.

### Système de design

Le thème s'écrivait `MaterialTheme(colorScheme = colors)` — une palette et rien d'autre.
Typographie, formes et densité restaient les valeurs par défaut de Material 3 : voilà pourquoi
trois recettes ont demandé une refonte et reçu des ajustements, et pourquoi le seul geste
disponible était de retoucher les écrans un par un. `DesignSystem.kt` décide l'ensemble en un
endroit, avec des primitives réutilisables (`Metric`, `Overline`, `SectionHeader`, `ListRow`,
`EmptyState`, `GroupDivider`).

### Programmes, synchronisation, diagnostics, Release

Voir `CHANGELOG.md`, section « Cycle 0.37 », et le tableau point par point de `KNOWN_ISSUES.md`.

### Validation

**Banc local** : 510 tests moteur verts (437 à la clôture de la 0.36). **Outillage** : 50 tests
Python (36). Deux tours de gate CI ont rejeté des erreurs réelles de compilation dans `app-ui`
avant que les contrôles statiques correspondants ne soient écrits.

---

---

## Cycle CLOS — 0.36.0/code46, retour de recette Galaxy sur la 0.35

**Branche de travail : `claude/programme-sport-handoff-jjr9go`.** Les deux points bloquants du
retour de recette Galaxy sur la 0.35 (valeur réelle de l'IA locale, niveau d'UX) restaient
ouverts : « comment tu vas ? » et une question de douleur produisaient toujours `Repli
déterministe · délai dépassé`, et Paramètres/Plus restaient fonctionnels sans être la refonte
haut de gamme demandée. Traité comme un lot unique.

### Ce que ce cycle corrige, par point du retour de recette

1. **Cesser de diagnostiquer Gemma par l'intermédiaire de l'Assistant (point 1).** Nouveau smoke
   test d'inférence brute (`RawInferenceMetrics`/`RawInferenceReport` en engine-core,
   `NativeInferenceEngine.rawInfer` côté runtime), atteignable depuis Paramètres → Assistant et
   IA → « Test brut du modèle ». Invite → moteur natif directement : aucun `AssistantIntake`,
   aucun `FollowUpQueries`, aucune écriture de journal, et ni le garde mémoire ni le garde
   thermique de `interpret()` ne s'appliquent — ce sont eux-mêmes une part du pipeline que ce
   test existe à auditer. Budget de 90 s (contre 28 s en production) pour distinguer un modèle
   lent d'un modèle réellement bloqué. Mesure et affiche : modèle chargé, moteur déjà chaud ou
   non, durée de chargement, durée de génération, durée totale, motif exact de terminaison
   (COMPLETED/TIMEOUT/ERROR/MODEL_NOT_INSTALLED/MODEL_FILE_ALTERED), réponse brute complète,
   caractères et jetons estimés (≈4 caractères/jeton, explicitement une approximation),
   jetons/seconde estimés, benchmark natif de litertlm-android si la bibliothèque l'expose
   (accédé par réflexion — voir `DECISIONS.md` pour pourquoi), état thermique, RAM système et RAM
   du processus d'inférence (PSS) avant/après/pic. **Ce test ne recommande rien lui-même** : il
   produit le résultat factuel qui doit trancher entre « corriger le pipeline » et « arrêter de
   maintenir Gemma coûte que coûte », comme demandé explicitement — la décision elle-même attend
   toujours un run sur un appareil réel (voir « Point de reprise » plus haut).
2. **Diagnostic moteur : le défaut change, pas le mécanisme (point 2, suite).** Le cycle 0.35
   avait déjà replié le badge moteur derrière `Settings.assistantDiagnosticsVisible`, mais avec un
   défaut à `true` : sur Galaxy, le badge restait donc visible par défaut, exactement ce que la
   recette venait de signaler une deuxième fois comme faisant partie de « l'expérience utilisateur
   normale ». Le défaut passe à `false` ; la bascule, le repli dans « Détail » et la persistance
   du choix sont inchangés.
3. **La feuille « Plus » n'est plus neuf destinations à poids visuel identique.** Restructurée en
   Paramètres isolé au-dessus d'un séparateur, puis trois groupes étiquetés (Entraînement, Corps
   et suivi, Système). Mêmes neuf destinations, mêmes `testTag`, un tap partout comme avant.
4. **Moins d'actions visibles simultanément par objectif.** Les six actions par carte objectif de
   « Tous mes objectifs » (feuille de route, historique, analyser, modifier, pause/réactiver,
   supprimer) — jusqu'à vingt fois répétées sur la liste complète — se réduisent à un bouton
   principal et un lien « Autres actions : nom » qui déplie les cinq autres. Même geste de
   divulgation progressive que « Détail » (Assistant, 0.33) et « Pourquoi cette séance ? »
   (Coach) : réutilisation d'un motif déjà validé, pas une nouvelle convention.
5. **Limite honnête, inchangée depuis la 0.35.** Cet environnement de développement ne peut
   toujours ni rendre ni photographier l'application. Le système de design cohérent demandé avant
   toute passe visuelle (typographie à plusieurs échelles, densité par écran, animations, refonte
   des cartes) reste un chantier ouvert, pas traité par ce cycle — voir « Point de reprise ».

### Validation

**Banc local** : 437 tests verts (433 à la clôture de la 0.35), dont 4 nouveaux ciblés sur
l'estimation de jetons et le formatage du rapport du smoke test (`RawInferenceMetricsTest.kt`,
engine-core — la partie testable sans SDK Android).

**Gate CI** : [run 35527083579](https://github.com/paulhug/programme-sport/actions/runs/35527083579)
sur `ad93875b1e42a9127d0397128a7725ce8cedbcbb`, **vert** en 14 min 52 s. Un run précédent sur un
commit intermédiaire (`165831a`) avait échoué sur un seul test parmi 362
(`RunningProgramsJourneyTest`, fichier non touché par ce cycle, `ComposeTimeoutException` — flake
reconfirmé par un re-run réussi sur du code identique) : voir
`docs/INCIDENT-CI-INSTABILITE-2026-09-19.md`.

**Tests Robolectric ajoutés** (`RecetteGalaxyRegressionTest.kt`) : le smoke test brut est
atteignable depuis Paramètres avec ses trois invites de recette ; le badge de diagnostic est
masqué par défaut. Quatre parcours existants (`CoachJourneyTest`, `RunningGoalsJourneyTest`,
`GoalLifecycleJourneyTest`, `CoachCycleJourneyTest`) mis à jour pour déplier « Autres actions »
avant de cliquer une action désormais repliée.

### Bêta 0.36.0/code46

**[Release v0.36.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.36.0-beta)**, prerelease publiée automatiquement par [build-preview.yml run 27](https://github.com/paulhug/programme-sport/actions/runs/35527084424).

- **Commit source construit** : `ad93875b1e42a9127d0397128a7725ce8cedbcbb`, vérifié à la fois par le `head_sha` du run, par `git rev-parse HEAD` exécuté dans le job (`source-sha.txt`) et par le `target_commitish` de la Release elle-même — les trois concordent.
- **SHA-256 de l'APK publié** (identique pour les trois noms de fichier) : `34acbd016aa23ab9e141b4d606e82914065483da5a3beb90d3c266aa7010a4d0` — distincte de la 0.35.0/code45 (`493f391c…4d8be1601`) et de toutes les bêtas précédentes.
- **Certificat de signature** : empreinte historique attendue `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f` vérifiée. Aucun changement de clé.
- **applicationId / version** : `com.programmesport.adaptive.preview`, `46`/`0.36.0`, vérifiés dans le manifeste extrait de l'APK **signé**.
- **Aucun second APK reconstruit** : le binaire publié est exactement celui vérifié par ce run.

**Deux essais précédents sur ce même cycle ont échoué et ont été corrigés avant publication** :
1. Le premier build signé ([run 35526766395](https://github.com/paulhug/programme-sport/actions/runs/35526766395), commit `4645f38`) a rejeté `RawModelSmokeTestScreen.kt` — `Unresolved reference 'rememberSaveable'`, un import manquant réel (`androidx.compose.runtime.saveable.rememberSaveable`) — alors que le gate `validate-cycle.yml` sur ce même commit avait réussi, y compris la compilation de ce même fichier côté Debug. **Deuxième occurrence indépendante de la divergence Debug/Preview déjà documentée en 0.35** (fichier et symbole différents à chaque fois) : voir `docs/INCIDENT-CI-INSTABILITE-2026-09-19.md`, désormais expliquée : ce gate-là validait `cycle/mega-beta-90` (0.32.0), pas `4645f38`. Voir la règle permanente n°6.
2. Un gate intermédiaire (commit `165831a`) a échoué sur un flake `ComposeTimeoutException` sans rapport avec le code de ce cycle — voir « Validation » plus haut.

Corrigé (commit `ad93875`), reconfirmé vert sur les deux workflows indépendamment avant de publier.

**Aucune migration destructive** : aucun nouveau champ persistant sauf la nouvelle valeur par
défaut de `Settings.assistantDiagnosticsVisible` (champ déjà existant depuis la 0.35, seul son
défaut change) ; aucun changement de schéma Room (version 18 inchangée). Installation par-dessus
la 0.35.0 attendue sans perte.

---

## Cycle CLOS — 0.35.0/code45, retour de recette Galaxy sur la 0.34.0

**Branche de travail : `claude/programme-sport-handoff-jjr9go`.** Lot cohérent UX + gestion des
données + stratégie IA, en réponse explicite au retour de recette physique sur la 0.34.0. Traité
comme un lot unique, pas comme une série de correctifs indépendants — même méthode que le cycle
0.34.

### Ce que ce cycle corrige, par point du retour de recette

1. **Audit du moteur IA local (point A du retour).** Gemma continue de produire
   `ENGINE_PROCESS_LOST` puis `TIMEOUT` sans réponse exploitable sur Galaxy. Cause profonde toujours
   non établie — aucun accès à l'appareil pour l'instrumenter. Décision retenue : ne pas chercher à
   le maintenir coûte que coûte. `Settings.localAssistantEnabled` (nouveau réglage, Paramètres →
   Assistant et IA) fait de l'IA locale un choix explicite plutôt qu'un mode qui échoue en silence ;
   désactivée, aucune tentative de démarrage n'a lieu (`AssistantSession.interpretAssistant`, nouveau
   garde avant le chemin modèle) et le moteur déterministe répond seul.
2. **Suivi conversationnel sans le modèle (point C).** « Si actuellement je suis à 6 min/km,
   combien de temps me faudrait-il pour atteindre cet objectif ? », posée juste après la création
   d'un objectif, n'était pas comprise : `AssistantIntake.parse` est sans état. Nouveau module
   `FollowUpQueries` (engine-core) : résout « cet objectif » depuis l'état réel — l'objectif de
   course actif le plus récemment modifié dans `state.goals` — plutôt qu'en relisant le texte des
   tours précédents, et répond par un calcul arithmétique (temps à l'allure indiquée comparé à
   l'allure cible), jamais une prévision d'entraînement qui inventerait une probabilité.
3. **Contradiction d'état à la confirmation.** Après confirmation, le fil continuait d'afficher
   « Rien n'est enregistré tant que vous n'avez pas confirmé » alors que le détail, actualisé
   séparément, disait déjà « Déclarations confirmées et enregistrées ». `AssistantReplyComposer
   .confirmed()` remplace uniquement cette clause finale devenue fausse ; ce qui a été compris reste
   affiché, y compris à la relecture d'une conversation (le correctif touche `AssistantTurn.answer`
   lui-même, pas seulement le receipt, donc le tour persisté est correct, pas seulement l'état en
   mémoire pendant la confirmation).
4. **Un véritable espace Paramètres (point D).** `SettingsScreen.kt`, atteignable depuis « Plus » en
   un tap (nouvelle tuile en tête de liste), six sections extensibles : Apparence (thème appliqué
   directement sur la page, libellé « Système » au lieu de « Suivre l'appareil »), Assistant et IA,
   Intégrations et synchronisation, Gestion des données, Diagnostics bêta, Informations. L'ancien
   `SettingsForm` reste accessible comme « Préférences avancées » ; `ProfileScreen` n'a pas été
   modifié — rien n'est supprimé, uniquement réorganisé.
5. **Cycle de vie complet des objectifs et programmes (point E).** Modification/pause/archive
   existaient déjà (statuts `GoalStatus`/`GoalProgramStatus`) ; seule la suppression de programme
   manquait. Ajoutée sur le même modèle que la suppression d'objectif déjà en place
   (`Repository.delete("goal_program", id)`, tombstone générique, confirmation avant destruction) :
   les objectifs enfants sont conservés et redeviennent indépendants
   (`GoalPrograms.trainingGoals` traitait déjà un `programId` orphelin ainsi — vérifié par test, pas
   seulement supposé). Audit des autres objets créés par l'utilisateur : les signalements de douleur
   n'avaient aucune suppression, seulement une modification — corrigé de la même façon
   (`Repository.delete("pain", id)`). Les mesures/observations restent un point ouvert (voir
   « Point de reprise » plus haut).
6. **Réinitialisation des données de test (point F).** `vm.reset()` n'a pas changé de comportement
   ni de protection ; il est désormais atteignable depuis Paramètres → Gestion des données plutôt
   qu'enfoui dans Profil. La suppression individuelle d'un objectif/programme de test (point 5)
   couvre le cas d'usage principal sans avoir à tout effacer.
7. **Apparence, libellé et accès (point G).** « Suivre l'appareil » renommé « Système » (dans le
   nouveau réglage direct et dans les Préférences avancées) ; accessible en un tap depuis Paramètres
   plutôt qu'au bout du chemin du point D.
8. **Diagnostic moteur rendu secondaire/activable.** Demande explicite : les informations
   techniques comme « Repli déterministe · moteur interrompu » sont utiles pendant la bêta mais ne
   doivent pas rester l'élément principal de l'expérience. `Settings.assistantDiagnosticsVisible`
   contrôle si le badge s'affiche sous chaque réponse ou se replie dans « Détail » —
   jamais perdu, seulement moins central une fois le choix de moteur stabilisé.
9. **Passage UX/UI, par les primitives partagées (point H, partiel).** Même méthode que la refonte
   de navigation 0.34.0 : `Tokens.Spacing` (nouveau, `DesignTokens.kt`) change `Panel` et `Page` —
   utilisées par la quasi-totalité des écrans — en un seul endroit (coins 16→20dp, marges 14→16dp,
   espacement interne 8→10dp, espacement entre sections 12→16dp) plutôt que de retoucher des écrans
   un par un. `SettingsScreen` a été délibérément allégé de son propre texte explicatif redondant.
   **Limite honnête** : aucune vérification visuelle réelle n'a eu lieu, cet environnement de
   développement n'ayant aucun moyen de rendre ou photographier l'application. Une passe plus
   profonde (typographie, densité par écran, divulgation progressive) reste à faire avec un moyen de
   voir le résultat.

### Validation

**Banc local** : 433 tests verts (425 à la clôture de la 0.34.0), dont 8 nouveaux tests ciblés sur
les cas exacts du retour de recette (contradiction de confirmation persistée, suivi conversationnel
avec allure actuelle et cible, IA locale désactivée qui n'appelle jamais le modèle — vérifié par un
faux moteur qui échoue si on l'appelle).

**Gate CI** : [run 35518710698](https://github.com/paulhug/programme-sport/actions/runs/35518710698) sur `993c2d16e6bb9792b2fc6e6acc919d8311b6eeb1`, **vert** en 14 min 30 s (compilation, lint, l'ensemble de la suite de tests applicatifs y compris les huit tests ajoutés ce cycle, audit de l'historique, tests Python, audits OSV). Un run précédent sur un commit intermédiaire (`840e561`) a été annulé après plus de 50 minutes sans progression observable — anomalie d'exécution, pas un échec réel : le run relancé sur le même code a réussi en un temps normal.

**Tests Robolectric ajoutés** (`RecetteGalaxyRegressionTest.kt`) : écran Paramètres atteignable
depuis « Plus » avec bascule IA locale persistée ; suppression de programme conservant ses
objectifs comme indépendants ; suppression de signalement de douleur retirant l'entrée de
l'instantané courant.

### Bêta 0.35.0/code45

**[Release v0.35.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.35.0-beta)**, prerelease publiée automatiquement par [build-preview.yml run 25](https://github.com/paulhug/programme-sport/actions/runs/35520739531).

- **Commit source construit** : `14c7da6fc038bebbc2e45e19a4e8949b4c644c22`, vérifié à la fois par le `head_sha` du run et par `git rev-parse HEAD` exécuté dans le job (`source-sha.txt`) — les deux concordent, et correspondent au HEAD exact de la branche au moment du build.
- **SHA-256 de l'APK publié** (identique pour les trois noms de fichier) : `493f391c9d792f40cd8d875d3ba8c780cd641a8fdfa2300a95d880d4d8be1601` — distincte de la 0.34.0/code44 (`83da5f6a…4801a22`) et de toutes les bêtas précédentes.
- **Certificat de signature** : empreinte historique attendue `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f` vérifiée. Aucun changement de clé.
- **applicationId / version** : `com.programmesport.adaptive.preview`, `45`/`0.35.0`, vérifiés dans le manifeste extrait de l'APK **signé**.
- **Audit sécurité statique de l'APK** : 22/22 contrôles réussis. Contrôle d'absence de contenu sensible dans l'archive : passé.
- **Aucun second APK reconstruit** : le binaire publié est exactement celui vérifié par ce run.

**Un essai précédent sur ce même cycle a échoué et a été corrigé avant publication** : le premier build ([run 24](https://github.com/paulhug/programme-sport/actions/runs/35519543036), commit `993c2d1`) a rejeté `SettingsScreen.kt` — `Unresolved reference 'padding'`, un import manquant réel — alors que le gate `validate-cycle.yml` sur ce même commit avait réussi, y compris la compilation de ce même fichier côté Debug. Corrigé (commit `14c7da6`), reconfirmé vert sur les deux workflows indépendamment avant de publier. Cause de cette « divergence Debug/Preview » établie depuis : le gate validait une autre branche (`docs/INCIDENT-CI-INSTABILITE-2026-09-19.md`, règle permanente n°6).

**Aucune migration destructive** : `Settings` gagne deux champs (`localAssistantEnabled`,
`assistantDiagnosticsVisible`) à valeurs par défaut ; le journal reste du JSON générique par type
`kind`, aucun changement de schéma Room (version 18 inchangée). Installation par-dessus la 0.34.0
attendue sans perte.

---

## Cycle CLOS — stabilisation 0.34.0/code44 après le retour de recette Galaxy sur la 0.33.0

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

## Retour de recette physique 0.34.0 — constats et état vérifié dans le code

> **Traité dans le cycle 0.35** (voir plus haut, « Cycle CLOS — 0.35.0/code45 ») — dans le code
> et par le banc local/gate CI, **pas encore confirmé sur Galaxy physique**. Section conservée
> intacte pour la traçabilité des constats d'origine.

Constats rapportés après essai sur Galaxy de la bêta 0.34.0/code44. Pour chacun : ce qui a été
observé, puis **ce que dit le code**, vérifié dans cette session. `release_go` reste `false`.

### 1. Gemma : « moteur interrompu » puis « délai dépassé »

**Observé** : le badge de diagnostic affiche successivement « Repli déterministe · moteur
interrompu », puis « Repli déterministe · délai dépassé ».

**Ce que cela établit** — et c'est la première fois qu'on peut le dire :
- **Le diagnostic ajouté en 0.34.0 fonctionne.** On ne lit plus « modèle local indisponible ou
  différé » : on lit la cause réelle, et elle change d'un essai à l'autre.
- **Le garde mémoire n'est plus le blocage.** Ni « mémoire insuffisante » ni « modèle non
  installé » n'apparaissent : la recalibration de `InferenceMemoryPolicy` a bien levé le verrou
  qui empêchait Gemma d'être tenté. C'était la cause du repli systématique en 0.33.0.
- **La containment tient.** L'application ne se ferme pas, conformément à l'isolation du
  processus `:inference` livrée en 0.33.0.

**Ce que cela ne résout pas — le vrai sujet du prochain cycle** : le moteur est maintenant
*tenté* mais n'aboutit pas.
- `ENGINE_PROCESS_LOST` (« moteur interrompu ») est émis par `RemoteInferenceClient` sur
  `onServiceDisconnected`/`onBindingDied` : le processus `:inference` **est mort** pendant le
  travail — arrêt par le low-memory killer du système, ou échec natif de LiteRT-LM.
- `TIMEOUT` (« délai dépassé ») vient du `withTimeout(28_000)` de `LocalAssistantRuntime` :
  l'inférence n'a pas rendu de réponse en 28 s.

Pistes, par ordre de coût : instrumenter la mémoire réellement consommée par le processus
`:inference` (`Debug.MemoryInfo` côté service, journalisé dans le rapport de moteur) pour savoir
si la mort vient de la pression mémoire ou du natif ; réduire encore `maxNumTokens` /
`maxOutputToken` et mesurer l'effet sur la latence ; envisager un backend GPU/NNAPI plutôt que
`Backend.CPU()` ; relever le timeout seulement une fois la cause de la mort connue — un timeout
plus long sur un moteur qui meurt ne fait que retarder le repli.

### 2. L'objectif de course est correctement compris — point 5 confirmé sur appareil

**Observé** : « 23 km en 1 h 45 » est compris, avec l'allure **4:34/km**, par le moteur
déterministe. C'est la confirmation sur appareil du chaînon rétabli en 0.34.0
(`RunningGoalPhrases` → `AssistantIntent.RunningGoal` → `RunningGoals.timedGoal`). Le fait que
cela marche **sans** Gemma est le comportement voulu : la règle déterministe n'est pas un
pis-aller, c'est le socle hors-ligne.

### 3. La question conversationnelle de suivi n'est pas comprise

**Observé** : après la création de l'objectif, la question de suivi sur le passage de 6:00/km à
l'allure cible n'est pas comprise.

**Ce que dit le code** : c'est une lacune réelle et structurelle, pas un réglage.
`AssistantIntake.parse` est **sans état** — il analyse une phrase isolée, sans aucun accès aux
tours précédents ni aux objectifs existants autrement que pour les apparier par nom. Le contexte
conversationnel n'existe que dans le chemin modèle : `AssistantOrchestrator.request(...)` reçoit
bien `previous: List<AssistantTurn>`. Or Gemma n'aboutit pas (point 1) — **tout retombe donc sur
un parseur qui ne sait pas ce qui vient d'être dit.**

Conséquence à retenir pour le prochain cycle : les points 1 et 3 sont **liés**. Tant que le
moteur local n'aboutit pas, aucune question de suivi ne sera comprise, sauf à donner au chemin
déterministe une mémoire de conversation minimale (dernier objectif créé, dernière allure
évoquée) — ce qui est faisable et testable sur le banc local, indépendamment de Gemma.

### 4. Il manque un véritable espace Paramètres

**Observé** : pas d'espace Paramètres identifiable.

**Ce que dit le code** : les réglages existent mais sont enfouis à **trois niveaux** —
*Plus → Profil → Préférences* (`ProfileScreen` déclenche `modal = "settings"` →
`SettingsForm`). **Et c'est une régression que j'ai introduite en 0.34.0** : avant la refonte de
navigation, Profil était un onglet de la barre inférieure ; il est maintenant derrière « Plus ».
En corrigeant l'encombrement de la barre (point 3 du retour précédent), j'ai éloigné les
réglages. À traiter comme tel : ce n'est pas une fonctionnalité manquante, c'est une
arborescence à revoir.

### 5. Gestion incomplète des objectifs et programmes

**Observé** : il manque une gestion complète modification / archive / suppression.

**Ce que dit le code**, précisément — les briques existent mais sont dispersées et incomplètes :
- Objectifs : les six statuts (`ACTIVE`, `MAINTAIN`, `PAUSED`, `COMPLETE`, `ABANDONED`,
  `ARCHIVED`) **sont** proposés, mais seulement à l'intérieur du formulaire d'édition. La
  suppression existe comme bouton séparé dans la liste du Coach (`CoachScreen`), avec
  confirmation. Rien ne réunit ces actions en un endroit cohérent.
- Programmes : le changement d'état, archive comprise, est dans le formulaire d'édition
  (`GoalProgramsScreen`). **Aucune suppression de programme n'est exposée** — c'est un manque
  réel, pas une question de découvrabilité.

### 6. Réinitialiser les données de test

**Observé** : besoin de pouvoir réinitialiser les données de test.

**Ce que dit le code** : `vm.reset()` existe, atteignable par *Plus → Profil → Effacer le journal
local*, protégée par authentification (`protectedAction`) et par une confirmation explicite. Deux
écarts avec le besoin exprimé : elle est enfouie au même endroit que les réglages (point 4), et
elle est présentée comme un effacement définitif du journal, pas comme une remise à zéro de jeu
d'essai. **Ne pas affaiblir la protection** en la rendant plus accessible : c'est une suppression
irréversible de données utilisateur.

### 7. Apparence : Système / Clair / Sombre

**Observé** : Apparence doit proposer Système / Clair / Sombre.

**Ce que dit le code** : le sélecteur existe déjà avec exactement ces trois valeurs
(`Forms.kt`, `Choose("Apparence", …)`), mais la première est libellée **« Suivre l'appareil »** et
non « Système », et l'ensemble est au fond du même chemin à trois niveaux que le point 4. Le
mécanisme livré en 0.34.0 (thème `values-night`, barres système pilotées par le mode choisi) est
en place ; c'est le libellé et l'emplacement qui sont en cause, pas la fonction.

### 8. Nouveau chantier UX/UI global demandé

**Demande** : une interface plus simple et plus élégante — « premium » — tout en restant
professionnelle et riche fonctionnellement. Ce chantier **n'est pas commencé** : il constitue
l'objet du prochain cycle. Cadrage en fin de document, section « Passation ».

---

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

## Statut d'exécution de la 0.32 — HISTORIQUE, ne plus utiliser comme point de reprise

> **Section historique.** Les valeurs ci-dessous décrivent le cycle 0.32 et sont **périmées** :
> branche, commits et APK ne sont plus ceux du projet. L'état courant est en haut de ce
> document, et le point de reprise est la section « Passation ». Conservée pour la traçabilité
> des livraisons, pas comme consigne.

- **Branche active (à l'époque)** : `cycle/mega-beta-90`
- **Dernier commit de code stabilisé** : `584cd19b15dc17fb3be10b5657d0355bd94a47a1`
- **Derniers commits documentaires et de validation** : `23c71707dc384adb3ffaadc79a2020b94fe293ac` et le commit de passation associé à cette mise à jour.
- **Derniers APKs signés produits** : Build signé [35459742382](https://github.com/paulhug/programme-sport/actions/runs/35459742382) sur `cycle/mega-beta-90` avec certificat Preview historique (`df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`). APKs `Programme-Sport-0.32.0-mega-beta.apk`, `Programme-Sport-0.32.0-essai2.apk` et `Programme-Sport-0.32.0.apk` (90 628 421 octets, SHA-256 `7ee347a312dca426f419da025ee5cb7ac6b25c18269ec1fdef5f1c0e947b40d9`). Disponibles sur la release GitHub [v0.32.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.32.0-beta).
- **Statut de validation utilisateur** : **`release_go=false`**. Les tests sur smartphone physique invalident la maturité utilisateur.

---

## Retours des tests physiques du 19 septembre 2026 (bêta 0.32.0) — HISTORIQUE

> Constats qui ont motivé les cycles 0.33 et 0.34. Le retour courant est celui de la 0.34.0,
> plus haut.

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

## Ordre de lecture recommandé (prochain agent)

1. **`HANDOFF.md`** (ce document) — en commençant par « Passation » et « Cycle CLOS —
   0.36.0/code46 », qui sont l'état courant ; le reste est historique ;
2. **`KNOWN_ISSUES.md`** — état point par point, ce qui est corrigé vs ce qui attend l'appareil ;
3. **`docs/DIAGNOSTIC-RECETTE-0.33.md`** — méthode de diagnostic et six défauts structurels du
   cycle précédent ; à lire avant de rouvrir un de ces sujets ;
4. **`docs/RECETTE-MEGA-BETA.md`** — scénarios de recette physique ;
5. **`DECISIONS.md`** — décisions d'architecture, règles normatives et gouvernance permanente ;
6. **`docs/INCIDENT-CI-INSTABILITE-2026-09-19.md`** — pourquoi le gate a menti pendant treize
   runs ; indispensable avant d'interpréter un résultat CI ;
7. **`tools/local-jvm-harness/README.md`** — banc de vérification local et sa limite ;
8. **`docs/DIRECTIVE-MEGA-BETA-90.md`** — directive de cycle long, toujours normative ;
9. **`README.md`**, **`CHANGELOG.md`**, **`docs/GIT-WORKFLOW.md`**.

---

## Chantiers prioritaires du cycle 0.32 — HISTORIQUE

> **Section historique.** Ces quatre chantiers ont été traités par les cycles 0.33 et 0.34 ; la
> branche citée n'est plus la branche de travail. Le point de reprise réel est la section
> « Passation », en haut de ce document. Conservée pour comprendre d'où vient le produit.

Sur la branche de l'époque **`cycle/mega-beta-90`**, les 4 chantiers prioritaires étaient :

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

## Point de reprise de la 0.32 — HISTORIQUE

> **Section historique**, conservée pour la provenance de la 0.32. Le point de reprise courant
> est la section « Passation », en haut de ce document.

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
