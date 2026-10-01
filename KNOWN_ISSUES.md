# Limites, anomalies et essais ouverts

Version publiée pour la recette : **0.40.0/code50**.
`release_go` reste `false` : c'est une bêta de recette, pas une version stable, et aucune des
vérifications qui demandent l'appareil n'a eu lieu.

## Ce que le cycle 0.40 a corrigé

### Le constat physique : « Repli déterministe · modèle non installé »

Le badge disait vrai. Ce qu'il ne disait pas, c'est pourquoi l'application se trouvait dans cet
état ni comment en sortir — et aucune des trois causes n'était dans un modèle.

- **Le téléchargement mourait avec la composition.** Il vivait dans le
  `rememberCoroutineScope()` d'une carte placée dans un panneau repliable de l'écran Assistant.
  Replier le panneau ou quitter l'écran annulait 3,66 Go en cours, sans un mot. La portée vit
  désormais dans l'application ; quitter l'écran ne fait plus rien, et un téléchargement
  interrompu est retrouvé et repris au démarrage suivant.
- **Tous les échecs rendaient la même phrase.** 404, coupure réseau, disque plein, reprise
  refusée, empreinte fausse : cinq `require` sans message, donc un seul écran indifférencié.
  Chaque refus porte maintenant une phrase qui nomme sa cause.
- **Le nom du fichier était une certitude invérifiable depuis cet environnement.** L'appareil
  demande au dépôt sa liste réelle et choisit dedans ; le nom déclaré est devenu une préférence.

### Trouvés pendant le cycle, non signalés par la recette

- Le sélecteur de modèles de la 0.39 **n'indiquait pas lesquels étaient installés** : choisir
  une autre entrée éteignait l'Assistant conversationnel en silence, alors que le modèle
  précédent était toujours sur l'appareil.
- **« Comment courir un 10 km en 40 min ? » ne créait aucun objectif** — la forme interrogative
  n'était pas reconnue, alors que « mon objectif est 10 km en 40 min » créait l'objectif et sa
  feuille de route.
- **« m'en rapprocher » ne désignait pas l'objectif du tour précédent**, alors que c'est la
  formulation exacte du second tour que la recette impose.
- **La moitié des champs chiffrés ouvrait un clavier AZERTY complet** — nombre de séries,
  repos en secondes, distance en mètres, charge en kg, allure. Le motif correct existait
  ailleurs dans le même code depuis longtemps.
- **Le repli déterministe renvoyait à la formulation** (« Reformulez ») alors que la cause était
  connue : aucun modèle installé.
- **Aucune conversion distance/durée/allure n'était calculée** : « combien de temps pour 15 km à
  4:33/km ? » partait au modèle, qui se trompe d'une façon qu'aucun garde-fou ne rattrape.
- **Demander une fenêtre plus large que celle du fichier de modèle empêche le moteur de
  démarrer**, et le symptôme s'affichait « moteur non démarré » — indiscernable d'une mort
  mémoire.

### Livré

- Le catalogue descend à **312 Mo** (Qwen 3 0.6B) ; le candidat recommandé pèse **557 Mo**
  (Gemma 3 1B), contre 3,4 Go jusqu'ici.
- Une bannière permanente tant qu'aucun modèle n'est installé, avec le candidat le moins cher à
  essayer et la progression en cours.
- `PaceQuestions` : les conversions sont exactes et, quand un modèle répond, le chiffre lui est
  joint comme fait vérifié.

## BLOQUANT — la création du tag est refusée au jeton du workflow

**État au 1er octobre 2026, après le run 35.** La bêta 0.40.0 est **construite, signée, vérifiée
— et toujours non publiée**. Il ne reste qu'un seul obstacle, et il est entièrement hors de ce
dépôt : le jeton dont dispose le workflow n'a pas le droit de créer une référence Git.

```
08:25:17  Creation du tag v0.40.0-beta sur dc30f0b679acf1b7a686b7afb6f9da246baa35f1
08:25:17  gh: Resource not accessible by integration (HTTP 403)
```

Vérifié par l'API au moment d'écrire ces lignes : le tag `v0.40.0-beta` **n'existe pas** (404) et
la dernière Release du dépôt reste **v0.39.0-beta** du 22 septembre.

### Ce que le run 35 a établi, et qu'aucun run antérieur ne pouvait établir

| Fait | Preuve |
| --- | --- |
| La restriction de facturation est levée | le job **démarre** et exécute ses pas, alors que le run 34 s'arrêtait à zéro pas en six secondes |
| Le quota d'artefacts ne bloque plus | `programme-sport-beta` téléversé, 36,5 Mo, run 35 |
| L'APK est bon | compilé depuis `dc30f0b`, signé, contrôles d'identité, de signature et de contenu passés |
| Le refus est isolé | il tombe sur `POST /git/refs`, **un seul appel**, et rien d'autre dans le run n'échoue |

Autrement dit : les deux causes précédentes sont réellement éteintes, et il n'en reste qu'une.

### Ce que vous seul pouvez faire — deux voies, l'une ou l'autre suffit

**Voie 1 — le réglage du dépôt.** `https://github.com/paulhug/programme-sport/settings/actions`
→ **Workflow permissions** → **Read and write permissions** → **Save**. Ce réglage a déjà été
activé une fois ; le refus a persisté. Il faut donc **revérifier qu'il est bien enregistré**, et
notamment que la case **« Allow GitHub Actions to create and approve pull requests »** n'est pas
le seul élément coché. Si l'écran montre déjà *Read and write*, cette voie est épuisée : passer à
la voie 2.

**Voie 2 — un secret `RELEASE_TOKEN`** (la voie sûre, et le workflow la consomme déjà).
1. `https://github.com/settings/personal-access-tokens/new` — jeton **fine-grained**.
2. *Repository access* → **Only select repositories** → `paulhug/programme-sport`, **et aucun autre**.
3. *Permissions* → *Repository permissions* → **Contents : Read and write**. Rien de plus : ni
   Actions, ni Workflows, ni Administration.
4. Expiration courte (30 jours suffit : c'est pour publier des bêtas).
5. `https://github.com/paulhug/programme-sport/settings/secrets/actions` → **New repository
   secret** → nom exactement **`RELEASE_TOKEN`** → coller la valeur.

Le workflow lit `${{ secrets.RELEASE_TOKEN || github.token }}` : si le secret existe il est
utilisé, sinon le jeton du workflow continue d'être employé. **Aucune modification de code n'est
nécessaire** une fois le secret créé — il suffit de relancer.

### La relance, après l'une ou l'autre voie

`build-preview.yml` → **Run workflow**, sur la branche `claude/youthful-faraday-jfif52`, avec :

| Entrée | Valeur |
| --- | --- |
| `source_ref` | `dc30f0b679acf1b7a686b7afb6f9da246baa35f1` |
| `publish_release` | `true` |

Ce commit est celui que le gate 145 a validé vert et que les runs 31, 32, 33 et 35 ont chacun
compilé et signé. **Ne pas relancer depuis la tête de branche** : les commits postérieurs sont
de la documentation et des correctifs de workflow, pas du code recetté.

### Ce que je ne peux pas faire moi-même, et pourquoi

Ce ne sont pas des renoncements de confort : chacun est un refus vérifié de l'infrastructure.

| Action | Refus exact |
| --- | --- |
| Créer le tag ou la Release par l'API | `Write access to this GitHub API path is not permitted through this proxy.` — toutes les écritures de l'API GitHub sont fermées à cet environnement |
| Télécharger l'artefact pour en extraire l'APK | la redirection part vers `productionresultssa2.blob.core.windows.net`, `connect_rejected` |
| Lire le réglage Workflow permissions | `/actions/permissions/workflow` est fermé au proxy |

Je peux donc préparer, construire, signer et vérifier — mais **pas publier**. Tant que l'une des
deux voies n'est pas ouverte, relancer un build de vingt minutes ne produirait que le même refus
sur la même ligne.

### Le garde-fou qui manquait

Le run 35 est **vert** et n'a **rien publié**. Mon propre pas de vérification finale acceptait
« l'artefact de run est là » comme preuve de livraison, alors que `publish_release` valait `true`.
C'est corrigé : quand une Release est demandée, **l'artefact de run ne tient pas lieu de
Release** et le run échoue. Un substitut n'est pas le livrable, et un vert qui ne livre rien est
pire qu'un rouge — il endort.

### Trois diagnostics, deux faux, et ce que cela a coûté

Il faut que cela reste écrit, parce que c'est la leçon la plus chère du cycle.

| # | Cause affirmée | Sort |
| --- | --- | --- |
| 1 | « Vérifier **Workflow permissions** » | plausible — un 403 en écriture désigne naturellement un droit d'écriture. Le réglage a été activé, le refus est resté identique. **Insuffisant, mais pas absurde : c'est redevenu la voie 1.** |
| 2 | « `gh release create --target` sur un commit qui n'est plus la tête » ([cli/cli#9514](https://github.com/cli/cli/issues/9514)) | **faux.** Le run 32 l'a réfuté : le refus tombe un appel plus tôt, sur `POST /git/refs`. |
| 3 | « Le compte est restreint pour facturation » | **vrai au run 34**, et éteint depuis — le run 35 démarre. Ce n'était pas la cause unique. |

Les deux premières expliquaient tous les faits connus. **Une théorie qui explique tous les faits
connus n'est pas un diagnostic.** Ce qui a tranché le run 34 n'est aucun raisonnement : c'est une
annotation de job que personne n'avait lue, parce que les runs précédents échouaient assez tard
pour qu'on lise leur journal plutôt que leurs annotations.

### Le ménage des artefacts a été fait

2,24 Go → **1,13 Go**, 129 → 112 artefacts : les 17 artefacts d'APK périmés (0.30 à 0.36, plus
trois copies des APK signés 0.37/0.38/0.39 déjà joints à leurs Releases — vérifié avant
suppression) ont été supprimés. Aucune preuve de gate n'a été touchée. Utile en soi, et le run 35
confirme que le téléversement passe de nouveau — mais ce n'était pas le blocage de la Release.

### Empreinte : il n'y en a pas encore

Aucune empreinte SHA-256 ne peut être annoncée pour la 0.40.0, et **l'empreinte
`d9f2f35162dfb93af85980a9dd67be17488b7b06fbef3dbe81b87cda5af935d4` du run 32 ne doit pas être
utilisée** pour vérifier un téléchargement : ce binaire n'existe plus, et une reconstruction
n'est pas identique au bit près — l'horodatage de signature change l'empreinte. L'empreinte de
livraison sera celle que produira le run qui publiera réellement la Release.

## Un gate rouge dont le code était juste

Le gate 144 a été rendu **rouge par son dernier pas** alors que la validation était verte de
bout en bout : `BUILD SUCCESSFUL in 17m 36s`, tous les tests, Lint, les dix contrôles statiques
et les tests d'outillage. Le message est `Artifact storage quota has been hit`.

Le téléversement ne décide donc plus du verdict du gate : un plafond de stockage ne peut plus
faire passer une validation verte pour un échec. L'étape reste visible, et son échec est
désormais **écrit dans le journal** au lieu de disparaître.

## Ce que le cycle 0.40 n'a pas pu vérifier — et c'est l'objet de la recette

Tout ce qui demande l'appareil. Cet environnement n'exécute aucun modèle, ne rend ni ne
photographie l'application, et n'atteint ni `huggingface.co`, ni `dl.google.com`, ni
`developer.samsung.com`.

- **Une installation de modèle aboutit-elle ?** Scénario I. C'est le seul résultat qui compte
  de ce cycle : tout le reste de l'Assistant en dépend.
- **Les sept messages imposés.** Scénario J. Le badge moteur doit nommer le modèle installé.
- **Le crash P0 est-il réellement mort ?** Scénario A — corrigé au cycle 0.39, **toujours non
  confirmé sur appareil**, la recette de cette bêta n'ayant pas eu lieu.
- Chauffe, mémoire réelle (RSS/PSS), Health Connect réel, Doze, arrêt forcé, Play Protect.
- **La refonte visuelle est-elle perceptible ?** Toujours la seule chose qu'aucun cycle ne peut
  instruire depuis ici.

## Limites connues, non traitées dans ce cycle

- **Le comparatif n'a pas de Qwen à une taille utilisable.** Ce serait le candidat le plus
  intéressant qui manque : une autre famille, à une taille qui tienne la conversation. La
  recherche de ce cycle confirme `litert-community/Qwen3-0.6B` et `Qwen3-8B` par leur URL, pas
  le 1.7B ; l'inscrire aurait mis dans l'application un bouton rendant un 404.
- **`SyncRunOutcome.NEEDS_REVIEW` n'est pas exercé par le bouton « Vérifier maintenant ».** Les
  six autres issues le sont. Le produire demanderait de semer l'état de synchronisation
  chiffré ; la correspondance elle-même est testée en pur et le pipeline de relecture a ses
  propres tests. Coût élevé, gain faible.
- **Le téléchargement n'a pas de service de premier plan.** Le manifeste retire délibérément
  `FOREGROUND_SERVICE`. Avec un modèle de 557 Mo, une portée de processus suffit et coûte zéro
  autorisation nouvelle. Si la recette montre des installations tuées en arrière-plan, c'est là
  qu'il faudra revenir.
- **La variante déclarée pour Gemma 4 E2B est la variante « gpu » du dépôt**, alors que le
  moteur s'exécute sur le processeur. S'il refuse de s'ouvrir, c'est la première piste — et
  Gemma 3 1B est le candidat à essayer à la place.

## Cycle 0.39 — historique

Publiée le 22 septembre 2026 : [v0.39.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.39.0-beta),
APK `Programme-Sport-0.39.0-a-installer.apk`, empreinte
`63d310a1cbf48e6aa0021e5c288cc28dff2566f1cb6e347b4579eb371b0849f0`, depuis le commit
`dbac9bff137dbf4e73ddbf0145a61f569c426b28`. **Jamais recettée sur appareil.**

## Ce que le cycle 0.39 a corrigé

### P0 de la bêta 0.38 — l'application se fermait sur « Vérifier maintenant »

Cause racine vérifiée dans le code, et deux défauts superposés. « sync_run » n'était pas
déclaré dans `Journal.kinds`, donc `Repository.append` refusait l'écriture du compte rendu par
`require(Journal.validate(…).isEmpty())` ; et l'action vivait dans un `scope.launch` de
composition que rien ne protégeait, donc l'exception atteignait le fil principal. Corrigé des
deux côtés : le `kind` est déclaré et validé, et toute action d'écran passe désormais par une
frontière qui produit un message au lieu d'une fermeture.

Deux contrôles statiques ferment la famille : `tools/check_journal_kinds.py` (tout `kind`
écrit doit être déclaré) et, pour un sujet voisin, `tools/check_cloud_activation.py`.

### Trouvés pendant le cycle, non signalés par la recette

- Une source Health Connect qui lève une exception était consignée « source indisponible » ;
  et quand une autre lecture tenait le verrou, le centre consignait « indisponible » sur une
  source que personne n'avait regardée. Les deux sont corrigés, et le renoncement est devenu
  observable (`HealthImportState.skipped`).
- Le bouton « Synchroniser Health Connect » de l'écran Aujourd'hui annonçait
  « Synchronisation terminée » après une simple actualisation — le faux succès corrigé au
  cycle 0.38, survivant dans un second écran. Retiré.
- Le format **FIT** était annoncé à quatre endroits sans qu'aucun analyseur n'existe.
- L'écran cloud offrait un plafond de dépense réglable dont rien ne lisait la valeur.

### Livré, demandé depuis plusieurs cycles

- **Mesures modifiables et supprimables à l'unité** (ouvert depuis le cycle 0.35).
- **Historique de synchronisation** : une source garde ses vingt dernières tentatives.
- **Modèle local interchangeable** et un second candidat plus léger réellement installable.
- **Contexte sportif permanent** injecté dans les deux modes de l'Assistant.

## Ce que le cycle 0.39 n'a pas pu vérifier — et c'est l'objet de la recette

Tout ce qui demande l'appareil. Cet environnement n'exécute aucun modèle, ne rend ni ne
photographie l'application, et n'atteint ni `huggingface.co`, ni `dl.google.com`, ni
`developer.samsung.com`.

- **Le crash P0 est-il réellement mort ?** Sept gestes, scénario A de la recette. C'est le seul
  résultat qui compte.
- **L'Assistant se sert-il du contexte ?** Scénario B. Le verdict est simple : redemande-t-il
  une information qu'il aurait dû avoir ?
- **Le second modèle est-il utilisable ?** Scénario C. Première comparaison chiffrée entre deux
  modèles de ce projet ; protocole complet dans `docs/MODELES-LOCAUX.md`, §5.
- Chauffe, mémoire réelle (RSS/PSS), Health Connect réel, Doze, arrêt forcé, Play Protect.
- **La refonte visuelle est-elle perceptible ?** Toujours la seule chose qu'aucun cycle ne peut
  instruire depuis ici.

## Limites connues, non traitées dans ce cycle

- **`MeasurementIntake` ne couvre pas encore l'import par lot.** La couche de vraisemblance est
  écrite, testée et branchée sur la saisie manuelle ; le cas qui l'a motivée — photographier un
  compte rendu Boditrax — demande un modèle de vision qu'aucune entrée du catalogue ne fournit
  aujourd'hui. Aucune capture, aucune extraction, aucun écran de validation par lot n'existe, et
  rien ne prétend le contraire.

- **`SyncCore` n'a toujours aucun consommateur.** Le noyau (idempotence, reprise, conflits sans
  destruction) est complet et testé ; le seul connecteur implémenté porte déjà un mécanisme
  équivalent dans son propre vocabulaire, et le réécrire serait un risque de régression pour
  aucun gain visible. Arbitrage inchangé depuis le cycle 0.37, et toujours assumé.
- **Neuf familles de données Health Connect ne sont pas lues**, dont la composition corporelle
  — le terrain des futures mesures Boditrax. Aucune autorisation Samsung n'est nécessaire pour
  cela : c'est la prochaine étape de plus forte valeur. Détail : `docs/SAMSUNG-HEALTH.md`, §5.
- **Aucune intégration Samsung directe.** Trois obstacles nommés, un seul dépendant de Samsung.
  Rien n'est simulé ; chaque ligne de la matrice porte `verifiedOnDevice = false`.
- **AICore / ML Kit GenAI n'est pas embarqué.** Le projet vérifie l'empreinte de ses 564
  dépendances et `dl.google.com` est hors politique d'égress : les empreintes de
  `com.google.mlkit:genai-*` ne sont pas calculables ici. Ce qu'il faudrait :
  `docs/MODELES-LOCAUX.md`, §4.
- **Le catalogue de modèles compte un seul candidat à empreinte épinglée.** Le second est en
  « empreinte constatée à l'installation », et l'application ne prétend pas l'avoir vérifiée.
- **Transitions et animations** : aucune. Le mouvement n'a toujours pas été abordé.
- **L'import FIT n'existe pas** et n'est plus annoncé. GPX reste réservé aux parcours, TCX aux
  activités.

## Limites de l'outillage de validation — à connaître avant de s'y fier

- **Le banc local ne compile pas `app-ui`.** `tools/local-jvm-harness/` couvre `domain-model`,
  `content` et `engine-core` en ~12 s. Toute erreur d'`app-ui`, même triviale, attend la CI :
  ce cycle en a payé un tour, sur deux références à une variable supprimée par une refonte.
  Ne **jamais** élargir son classpath « pour que ça compile ».
- **`check_compose_imports` a un angle mort par construction** : il ne surveille que les noms
  déjà importés ailleurs dans le projet. Un fichier entièrement neuf qui emploie un type
  qu'aucun autre n'importe lui est invisible. Relire à la main les imports d'un fichier
  `app-ui` neuf.
- **Aucun contrôle statique ne remplace le compilateur.** Les dix contrôles ferment des
  familles précises de défauts, pas la résolution de symboles.
- **Un contrôle statique qui identifie par nom simple doit refuser de deviner.** Deux
  énumérations homonymes faisaient signaler trois branches manquantes sur un `when` complet.
  `check_sealed_when` abandonne désormais les noms ambigus **et les annonce** : une couverture
  perdue doit se voir.
- **`check_field_keyboards` ne voit pas une grandeur sans unité dans son libellé.** « Priorité »,
  « Palier », « Séries à effectuer » lui échappent. Élargir le motif ramènerait des faux
  positifs sur des champs de recherche et des noms — un contrôle qui crie à tort n'est plus lu.
- **Un point d'injection de test se vérifie, il ne se suppose pas.** Deux tentatives de
  remplacer la source de santé de l'application ont échoué avant la bonne : une sous-classe
  nommée dans `@Config(application = …)`, jamais installée ; puis une variable posée par une
  règle, installée mais lue par un seul des deux consommateurs. Les deux dépendaient de
  l'instant où un `by lazy` était résolu. La source de toute application de test est désormais
  un **relais permanent** (`TestHealthGateway`) dont seule la réponse se règle, et la classe
  commence par un parcours sans interface qui constate le câblage.
- **L'état partagé entre classes de test produit de faux symptômes.** Les tests tournent par
  lots de quarante classes dans une même JVM ; un réglage écrit par un test survit aux
  suivants du même lot. Un test qui modifie un réglage partagé le remet comme il l'a trouvé —
  y compris un fournisseur scripté statique.

---

## Bêta 0.37.0 — ce qui avait été vérifié

Publiée le 21 septembre 2026 : [v0.37.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.37.0-beta),
un seul APK depuis le commit `424e191cbf45114b5a09f6ea5863e148dfd4b765`. Première bêta dont le
gate a prouvablement porté sur son propre arbre — les précédentes validaient
`cycle/mega-beta-90` (voir plus bas).

Sa recette a produit le résultat qui a orienté tout le cycle 0.38 : le test brut réussit, donc
le modèle fonctionne, donc la cause est en aval. Elle l'était.

## Retour de recette physique de la 0.36 — traité dans le cycle 0.37, à reconfirmer sur Galaxy

Constats après essai sur Galaxy de la 0.36.0. Analyse complète : `HANDOFF.md`, section
« Cycle 0.37 », et `docs/DIAGNOSTIC-RUNTIME-IA-0.37.md` pour la cause racine du runtime IA.
Scénarios de recette : `docs/RECETTE-MEGA-BETA.md`.

| # | Constat | Traité dans le cycle 0.37 |
| --- | --- | --- |
| 1 | Le test brut du modèle échoue lui aussi, parfois avant les 90 s, avec « le processus d'inférence local s'est arrêté » | **Diagnostiqué, six causes racines corrigées, non confirmé sur appareil.** Le message identifie son origine : `onServiceDisconnected`. Ce n'est donc ni un délai ni une erreur du modèle, mais la mort du processus `:inference`. Corrections : `BIND_IMPORTANT` (le processus n'était plus prioritaire que le client), exécuteur natif dédié (le délai ne pouvait pas expirer, et le mutex restait pris — toute tentative suivante était condamnée), cache de graphe rétabli, autopsie `getHistoricalProcessExitReasons`, journaux natifs rendus audibles, rapport produit même en cas de mort du processus. |
| 2 | Impossible de distinguer les neuf hypothèses (modèle trop gros, runtime, configuration, fichier, processus tué, mémoire native, IPC, backend, lenteur) | **Corrigé dans le code, testé.** `InferenceDiagnosis.classify` rend un verdict parmi ces hypothèses, calculé à partir des mesures et non rédigé. 19 tests fixent la règle avec des chiffres réalistes. |
| 3 | Le choix de Gemma E4B n'est plus sacré : benchmarker des alternatives | **Outillage livré, une étape bloquée.** `InferenceBudget` (trois profils mémoire persistés) et `LocalModelBenchmark` (dix critères, stabilité en décompte de morts, vitesse en médiane des réussites) permettent la comparaison sur appareil. **Bloqué** : aucune seconde entrée installable, car `huggingface.co` et le dépôt Maven de Google sont hors de la politique d'égress de l'environnement de développement — aucune empreinte SHA-256 n'y est vérifiable, et en publier une non vérifiée serait une provenance fabriquée. |
| 4 | Rôle attendu du LLM : comprendre, le moteur construit | **Corrigé côté déterministe.** La phrase exemple de la recette produisait un seul signalement sur deux. `PainPhrases` lit l'énumération entière ; `AdaptedSessionRequest` porte la demande d'adaptation ; le prompt système énonce la répartition des rôles. |
| 5 | Refonte UX/UI, pas une couche de peinture | **Système de design livré, rendu non vérifié.** Le thème n'était qu'une palette : typographie, formes et densité restaient les valeurs par défaut de Material 3 — la raison pour laquelle trois recettes ont demandé une refonte et reçu des ajustements. `DesignSystem.kt` décide l'ensemble en un endroit, avec des primitives (`Metric`, `Overline`, `ListRow`, `EmptyState`, …). **Limite inchangée** : cet environnement ne peut ni rendre ni photographier l'application ; chaque décision est vérifiable dans le code, aucune n'a été jugée à l'œil. |
| 6 | « Programmes » et « Programmes d'objectifs » semblent redondants | **Corrigé.** Audit d'abord : ce ne sont pas des doublons, mais aucun n'est nommé pour ce qu'il fait, et un troisième usage n'était jamais appelé programme. Défaut de taxonomie, pas de modèle de données — aucun changement de schéma. `TrainingPrograms` nomme les trois familles ; un objectif porté par un programme n'est plus listé deux fois. |
| 7 | Peu de progrès perceptible sur la synchronisation | **Noyau livré, transport toujours bloqué.** `SyncCore` (idempotence, reprise, conflits sans destruction, état lisible) est commun à toute source. `ConnectorRegistry` nomme le blocage exact de chaque source indisponible. `HealthSynchronizer` n'est pas migré : composant qui fonctionne et largement testé, le réécrire dans ce cycle aurait été un risque de régression pour aucun gain visible. |
| 8 | « Plus » reste une liste de grosses cartes | **Corrigé.** Lignes compactes (`ListRow`) au lieu de cartes ; une carte annonce une surface propre, une entrée de menu n'est pas cela. |
| 9 | Diagnostics : deux niveaux demandés | **Corrigé.** `developerDiagnosticsEnabled` sépare l'interface normale du mode développeur ; les diagnostics restent entiers mais ne débordent plus. |
| 10 | Release : trois fichiers identiques | **Corrigé.** Un seul APK, `Programme-Sport-<version>-a-installer.apk`, nommé pour ce qu'il est ; les preuves d'intégrité restent séparées. |

Aucun de ces points n'est déclaré résolu sur la seule foi du code tant qu'il n'a pas été confirmé
sur Galaxy physique. **`release_go=false`.**

---

Version précédemment **publiée** : **0.36.0/code46** —
[Release v0.36.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.36.0-beta),
source `ad93875`, SHA-256 `34acbd016aa23ab9e141b4d606e82914065483da5a3beb90d3c266aa7010a4d0`.
Provenance complète dans `HANDOFF.md`. La 0.35.0/code45 (`v0.35.0-beta`) reste disponible comme
version précédente publiée.
Statut global : **`release_go=false`**. Le cycle 0.36 traite les points ouverts par le retour de
recette Galaxy sur la 0.35 (tableau ci-dessous, colonne « Traité dans le cycle 0.36 ») ; aucun
n'est déclaré résolu sur la seule foi du code tant qu'il n'a pas été confirmé sur Galaxy physique.

## Retour de recette physique de la 0.35 — traité dans le cycle 0.36, à reconfirmer sur Galaxy

Constats après essai sur Galaxy de la 0.35.0 : les deux points bloquants du cycle précédent
restaient ouverts — « comment tu vas ? » et une question de douleur produisaient toujours
`Repli déterministe · délai dépassé`, et Paramètres/Plus restaient fonctionnels sans être la
refonte haut de gamme demandée. Analyse complète : `HANDOFF.md`, section « Cycle CLOS —
0.36.0/code46 ». Scénarios de recette : `docs/RECETTE-MEGA-BETA.md`.

| # | Constat | Traité dans le cycle 0.36 |
| --- | --- | --- |
| 1 | Diagnostiquer Gemma via l'Assistant ne dit pas si le modèle ou le pipeline est en cause | **Corrigé dans le code, testé, non confirmé sur appareil.** Nouveau smoke test isolé (`RawInferenceMetrics`/`RawInferenceReport`, `NativeInferenceEngine.rawInfer`), atteignable depuis Paramètres → Assistant et IA : invite brute → moteur natif, sans parseur déterministe ni journal, budget de 90 s, mesure chargement/génération/motif exact de terminaison/réponse brute/jetons estimés/RAM et PSS avant-après-pic. Ne tranche pas lui-même entre garder ou remplacer Gemma — fournit le résultat factuel dont la prochaine recette a besoin pour trancher. |
| 2 | UX/UI encore trop proche d'un outil technique | **Partiellement traité, honnêtement limité (même limite que le cycle 0.35).** Badge moteur masqué par défaut (`assistantDiagnosticsVisible=false`) ; feuille « Plus » regroupée par catégorie au lieu de neuf destinations à poids égal ; six actions par objectif repliées derrière « Autres actions ». Un système de design cohérent appliqué globalement (typographie, densité par écran, animations) n'a pas été tenté : cet environnement de développement ne peut toujours ni rendre ni photographier l'application. |

## Retour de recette physique de la 0.34.0 — traité dans le cycle 0.35, à reconfirmer sur Galaxy

Constats après essai sur Galaxy de la 0.34.0. Chaque point a une correction dans le code de ce
cycle ; **aucun n'est confirmé sur appareil**. Analyse complète : `HANDOFF.md`, section
« Retour de recette physique 0.34.0 » et « Cycle 0.35 ». Scénarios de recette :
`docs/RECETTE-MEGA-BETA.md`.

| # | Constat | Traité dans le cycle 0.35 |
| --- | --- | --- |
| A | Gemma : « moteur interrompu » puis « délai dépassé » | **Cause de la mort du processus toujours non établie** — aucun accès à un appareil réel pour l'instrumenter. Traité autrement : `Settings.localAssistantEnabled` fait de l'IA locale un choix explicite plutôt qu'un mode qui échoue silencieusement ; désactivée, aucune tentative de démarrage n'a lieu et le moteur déterministe répond seul (point C ci-dessous comblant l'essentiel de la valeur conversationnelle perdue). |
| B | 23 km en 1 h 45 → 4:34/km compris | Déjà confirmé sur appareil en 0.34.0 ; aucune régression attendue (non retouché ce cycle). |
| C | Question de suivi (6:00/km → objectif) non comprise | **Corrigé dans le code, testé, non confirmé sur appareil.** `FollowUpQueries` résout « cet objectif » depuis l'état réel (l'objectif de course actif le plus récemment modifié), répond par un calcul d'allure sans dépendre du modèle. |
| D | Pas de véritable espace Paramètres | **Corrigé.** `SettingsScreen`, atteignable depuis « Plus » en un tap, six sections extensibles (Apparence, Assistant et IA, Intégrations, Gestion des données, Diagnostics bêta, Informations). L'ancien chemin reste accessible, rien n'est supprimé. |
| E | Gestion incomplète objectifs/programmes | **Corrigé.** Suppression de programme ajoutée (même mécanisme que la suppression d'objectif déjà en place) ; objectifs enfants conservés et rendus indépendants. Modification/pause/archive existaient déjà. |
| F | Réinitialiser les données de test | **Reconnu, non changé.** `vm.reset()` reste la seule remise à zéro complète, désormais atteignable depuis Paramètres → Gestion des données. La suppression individuelle d'un objectif ou d'un programme de test (point E) couvre le cas d'usage principal sans affaiblir la protection de l'effacement complet. |
| G | Apparence : Système / Clair / Sombre | **Corrigé.** Libellé « Suivre l'appareil » renommé « Système » (dans le nouveau réglage direct de Paramètres et dans les Préférences avancées) ; réglage désormais accessible en un tap. |
| H | Chantier UX/UI global demandé | **Partiellement traité, honnêtement limité.** Échelle d'espacement plus généreuse appliquée aux primitives partagées (`Panel`/`Page`, donc la quasi-totalité des écrans) ; diagnostic moteur rendu secondaire/activable ; Paramètres allégé de son propre texte explicatif. Une refonte visuelle plus profonde (typographie, densité par écran) n'a pas été tentée : cet environnement de développement n'a aucun moyen de rendre ou photographier l'application pour vérifier un résultat visuel avant de le livrer. |

**Audit complémentaire du cycle 0.35, hors des huit points ci-dessus** : les signalements de
douleur n'avaient aucune suppression (seulement une modification) — corrigé sur le même modèle que
E. Les mesures/observations (poids, etc.) restent créables mais toujours ni modifiables ni
supprimables après coup : identifié, non traité dans ce cycle (portée déjà large), signalé comme
point de reprise dans `HANDOFF.md`.

---

## Statut des dix points du retour Galaxy sur la 0.33.0 (20 septembre 2026)

Diagnostic complet et causes racines : `docs/DIAGNOSTIC-RECETTE-0.33.md`. Les dix points se
ramènent à six défauts structurels ; « corrigé » signifie ici *corrigé dans le code et vérifié
par le gate CI*, jamais *confirmé sur appareil*.

| # | Point | État | À vérifier en recette |
| --- | --- | --- | --- |
| 1 | Gemma installé mais non utilisé | Cause racine trouvée et corrigée : le garde mémoire exigeait 4 002 Mio disponibles en se fondant sur la **taille du fichier** de poids, que LiteRT-LM mappe au lieu de l'allouer. Politique recalibrée et testée. | **Le badge sous chaque réponse doit afficher « Gemma local ».** S'il affiche « Repli déterministe », il en donne désormais la raison exacte : c'est cette raison qu'il faut relever. |
| 1b | Diagnostic du moteur | Ajouté : moteur, modèle, raison du repli et latence, persistés par échange. | Que le badge soit lisible et que la raison affichée corresponde au comportement constaté. |
| 2 | Clavier masquant le fil | Corrigé : insets IME consommés (edge-to-edge imposé par targetSdk 37). | Saisie multi-lignes, clavier Samsung **et** Gboard, rotation, reprise du défilement manuel. |
| 3 | Layout cassé, « Outils » vertical | Corrigé : navigation ramenée à 5 destinations, actions secondaires en menu de débordement, barre supérieure allégée. | Largeur réelle du Galaxy, et au moins une autre taille d'écran. |
| 4 | Fil affichant des reçus et doublons | Corrigé : réponse en langage naturel d'abord, reçu replié, salutation émise une seule fois. | Que les réponses se lisent comme une conversation, y compris après réouverture d'un fil. |
| 5 | « 23 km en 1 h 45 » mal compris | Corrigé à la racine : aucun outil conversationnel ne pouvait porter distance + chrono, et tout objectif créé par l'Assistant était forcé à `custom_progress`. | Que la revue affiche distance, chrono **et allure (4:34/km)** avant confirmation. |
| 6 | Plan d'entraînement inatteignable | Corrigé : l'objectif créé est désormais résolvable par le moteur, et confirmer ouvre directement la feuille de route. | Le parcours complet : demande → revue → confirmation → objectif → feuille de route → séances. |
| 7 | Modale « J'ai compris » géante | Corrigé dans la primitive partagée : la hauteur épouse le contenu. | Que **toutes** les modales de l'application soient à la taille de leur contenu. |
| 8 | « Tout enregistrer » grisé sans raison | Corrigé : la raison est affichée à côté du bouton. | Qu'aucun bouton désactivé ne reste muet, ailleurs aussi. |
| 9 | Apparence Système/Clair/Sombre | Le sélecteur existait et persistait ; le thème de plateforme était figé en clair. Thème nuit ajouté, barres système pilotées par le mode choisi. | Que Clair et Sombre s'appliquent vraiment, y compris fond de fenêtre et barre d'état, en contradiction avec le thème du téléphone. |
| 10 | Ergonomie encore insuffisante | Partiellement traité : navigation, densité des modales, hiérarchie du fil. Le design system reste partiel et le chantier n'est pas déclaré clos. | Impression d'ensemble : est-ce enfin une application mobile cohérente ? |

## Incident CI — cause principale trouvée, clôture non prononcée

Treize gates consécutifs échouaient sur `ComposeTimeoutException`. Cause principale identifiée le
20 septembre : trois `performClick()` sans `performScrollTo()` sur une tuile hors champ — le clic
tombait à côté de sa cible, sans erreur. Premier gate entièrement vert au run 35507425921.

**Le run suivant a toutefois de nouveau échoué**, avec **un seul** test sur 366 au lieu de 2 à 7 :
une attente budgétée à 10 s là où le reste de la suite en accorde 15, sur un écran lourd à
composer. Corrigée séparément. L'amplitude du problème est donc passée de 2-7 échecs à 1, puis à 0
sous réserve de confirmation : **la clôture demande plusieurs runs verts consécutifs, pas un seul.**
Détail : `docs/INCIDENT-CI-INSTABILITE-2026-09-19.md`.

**Seconde cause, trouvée le 21 septembre 2026 — celle qui rendait les résultats illisibles.** Les
deux workflows déclenchés à la main portaient `default: cycle/mega-beta-90` sur leur entrée
`source_ref`. Un dispatch qui omettait l'entrée validait donc cette branche — restée en
`versionName = "0.32.0"` — sans la moindre erreur, et l'interface affichait quand même le commit
d'où partait le dispatch. Vérifié deux fois dans les logs de checkout bruts (runs 35518710698 et
35527083579). Conséquences : la « divergence Debug/Preview » des cycles 0.35 et 0.36 n'a jamais
existé, **la bêta 0.36 n'a jamais été validée**, et les 34 tests « inexpliqués » du cycle 0.37
étaient rouges depuis le commit `80516a8` sans qu'aucun gate ne les ait jamais exécutés.
Valeurs par défaut retirées ; `tools/check_workflow_refs.py` empêche leur retour ; le commit
réellement extrait est désormais écrit dans le log et le résumé du run.

## Banc de vérification local

`tools/local-jvm-harness/` compile et teste `domain-model`, `content` et `engine-core` hors
Gradle en ~12 s (Maven Central reste accessible alors que `dl.google.com` et
`downloads.gradle.org` sont bloqués). **`app-ui` n'est pas couvert** : Compose/Robolectric exigent
le SDK Android, le gate CI reste la seule validation de cette couche.

## Points hérités du premier retour physique, à reconfirmer

Le premier retour physique avait aussi signalé : compression/squeeze de l'écran pendant le téléchargement du modèle, absence de bouton d'activation Cloud IA utilisable, absence de bouton de synchronisation visible. Le Centre de synchronisation (Sync Hub) et les cartes d'accueil Assistant/Feuille de route/Synchro ont depuis été ajoutés (voir DECISIONS.md, 2026-09-19). Ces points restent à reconfirmer sur appareil réel et ne doivent pas être déclarés résolus sans nouvelle recette physique.

---

## 1. Anomalies critiques issues des derniers tests réels (19 septembre 2026)

Les tests sur appareil physique réel ont invalidé la stabilité utilisateur et mis en évidence les blocages suivants :

### A. Crashs et instabilités du runtime IA local (LiteRT-LM / Gemma) — cause racine traitée, confirmation physique requise
- **Crash immédiat sur salutation simple (« bonjour »)** et **crash post-inférence sur requête complexe** : le diagnostic retenu est qu'un échec d'allocation native ou un arrêt mémoire du système (low-memory killer Android) ne sont jamais des exceptions JVM interceptables, quel que soit le soin apporté au `try/catch` applicatif. Le moteur natif LiteRT-LM s'exécute désormais dans un processus Android isolé et dédié (`InferenceService`, `:inference`), relié à l'interface par IPC `Messenger` (`RemoteInferenceClient`, `NativeInferenceEngine`) : un crash natif ou un arrêt mémoire de ce processus se traduit côté interface par une erreur ordinaire et interceptée, plus jamais par la fermeture de l'application. Contrôle préalable de mémoire système avant de démarrer ce processus, budget mémoire natif réduit (`maxNumTokens` 1536, `maxOutputToken` 768). **Vérifié par le gate CI complet — [run 35465542980](https://github.com/paulhug/programme-sport/actions/runs/35465542980), succès total (compile, tests, Lint, audits) — mais non encore confirmé sur Galaxy physique — c'est la prochaine recette à faire.**
- **Comportement thermique critique** : la réduction du budget mémoire natif et l'absence de rechargement inutile du moteur limitent la charge CPU soutenue, et un contrôle explicite (`PowerManager.currentThermalStatus`) refuse désormais toute nouvelle inférence locale à partir du statut SEVERE plutôt que d'ajouter de la charge sur un appareil déjà en surchauffe — même chemin d'erreur ordinaire que le contrôle mémoire existant, jamais un crash. Non retesté sur appareil réel dans ce cycle : reste à confirmer que le seuil SEVERE se déclenche assez tôt en usage réel pour être utile, et non seulement en théorie.

### B. Ergonomie et persistance de l'Assistant conversationnel — traité par le code, à valider en usage réel
- **Paradigme « 1 message / 1 réponse / archivage »** : remplacé par un véritable fil de discussion persistant (liste virtualisée de tous les échanges, scroll automatique intelligent, génération annulable, erreur affichée dans le fil avec reprise, copie, pagination des échanges anciens). Aucune conversation n'est plus automatiquement archivée après un seul échange.
- **Reprise d'une conversation existante** : gestion complète des conversations ajoutée (liste, ouverture, renommage, archivage volontaire, suppression volontaire), sans perte des échanges déjà enregistrés.
- Non testé physiquement : fluidité réelle du scroll sur de longues conversations (50-100 messages), comportement après rotation/mise en arrière-plan prolongée sur appareil réel.

### C. Expérience utilisateur et interface graphique (UX/UI) — en cours, non figé sur un périmètre restreint
- **Palette et densité** : la couleur primaire du thème est passée du bleu dominant à un corail énergique (secondaire sarcelle et tertiaire ambre conservés), et les composants de mise en page partagés `Panel`/`Page` ont des marges, rayons et espacements réduits — effet appliqué automatiquement à tous les écrans qui les utilisent.
- **Écran Aujourd'hui** : la proposition du jour affiche désormais priorité (couleur sémantique via `Tokens.priorityColor`), intensité, durée estimée et objectifs servis, plus des actions rapides autre sport / douleur / sans matériel (ce dernier réellement câblé au calcul). Les trois panneaux secondaires (référence, course à pied, activité libre) sont regroupés en un seul panneau « Plus d'outils » pour réduire l'empilement de grandes cartes, sans changer un seul libellé ni une seule action.
- **Navigation globale** : le Coach multisport (objectifs, trajectoires, priorités) est désormais une destination permanente de la barre de navigation inférieure (« Objectifs »), plus seulement une tuile d'accès rapide. Les boutons Synchro/Assistant de la barre supérieure se masquent quand l'écran correspondant est déjà ouvert, pour réduire la redondance de navigation.
- **Design system** : `Tokens.priorityColor` couvre désormais Aujourd'hui, le Coach multisport, le programme d'objectifs, les objectifs de course et l'écran Progrès (couleur sémantique de la priorité partout où elle est affichée en texte). Couverture réelle mais toujours partielle : reste ouvert l'alignement de la typographie/des espacements sur le reste des écrans. Ce chantier n'est pas considéré terminé ni figé sur ce périmètre ; il se poursuit par lots vérifiés en CI plutôt que par une réécriture large non vérifiable (voir DECISIONS.md, 2026-09-19, « reprise après correction explicite »).

### D. Plans d'entraînement visualisables — déjà largement couvert, confirmé par audit
- **Allure chiffrée pour la course** : toute cible de course chronométrée (distance nommée du catalogue ou personnalisée) affiche sa durée et son allure cible en `m:ss/km` dans la feuille de route adaptative. Une prescription ne doit plus jamais se limiter à « course facile ».
- **Séries/répétitions/charge/repos/tempo/RIR pour la force** : audit du code confirme que `Step.label()` (utilisé par `PlanDialog` pour toute séance prévisualisée, course comme force) affichait déjà l'ensemble de ces informations avant ce cycle — poids du corps explicite, charge barre comprise, repos, tempo, RIR cible, allure. Ce n'est pas une lacune restée ouverte.
- **Horizon des prochaines séances** : déjà présent (Coach « Prochains entraînements », feuille de route « Prochaines séances probables »), confirmé et non réécrit dans ce cycle.

---

## 2. Connecteurs et synchronisation

- **Cloud IA** : désactivé par défaut, sans transport ni fournisseur payant configuré. Registre chiffré et passerelle étanches. **Corrigé (revue systématique du 20 septembre 2026)** : le panneau « Relais Cloud IA facultatif » de l'Assistant affichait jusque-là un bouton « Activer »/sélecteur Gemini/OpenAI purement décoratif — un `rememberSaveable` local sans aucun appel à `AssistantGateway.configureCloud`, affichant « Actif »/« Traitement distant » alors que rien ne changeait réellement (toujours 100% local). Remplacé par un état honnête et non interactif expliquant qu'aucun relais n'est disponible dans cette version. Le réglage du plafond budgétaire (`CloudBudgetLedger`), réel et fonctionnel, est conservé.
- **Samsung direct & Strava OAuth** : SDK officiel Samsung Health et clés Strava non embarqués ; Health Connect et imports GPX/FIT/TCX restent les voies physiques réelles.
- **Centre de synchronisation (Sync Hub)** : présent localement, mais synchronisation multi-appareils non livrée.

---

## 3. Synthèse et statut des essais

- Les tests unitaires et Robolectric JVM (807 tests) sont validés à 100 % en CI, mais ne reproduisent pas les contraintes réelles de mémoire native, de gestion thermique et de cycle de vie sur smartphone.
- **Instabilité CI identifiée, non résolue après trois hypothèses testées (19-20 septembre 2026)** — **détail complet, preuve par preuve et pistes de reprise dans `docs/INCIDENT-CI-INSTABILITE-2026-09-19.md`** : onze gates CI consécutifs ont échoué de façon non déterministe sur `androidx.compose.ui.test.ComposeTimeoutException`, toujours sur le même motif — une navigation ordinaire (cliquer une tuile d'accès rapide) dont l'écran cible n'apparaît jamais, y compris sur des parcours jusque-là toujours verts (`RunningProgramsJourneyTest`). Le sous-ensemble de tests touchés change à chaque run (2 à 7 échecs selon le run, toujours 366 tests au total) et **aucun des changements de code applicatif de ce cycle n'apparaît dans une seule des traces d'échec** : le motif était déjà présent sur `cad5c80`, avant toute modification de navigation ou de design system de ce lot. Un dump de l'arbre de sémantique (commit `6812d50`) confirme que l'application reste bloquée sur l'écran de départ (la tuile cliquée est toujours visible, aucune erreur affichée) plutôt que de simplement mettre du temps à afficher l'écran suivant.
  - Trois hypothèses distinctes, testées et **toutes infirmées par preuve** (pas seulement non confirmées) : (1) synchronisation insuffisante du test — un `waitUntil` actif de 15s ne change rien par rapport à `performScrollTo()` échouant immédiatement ; (2) pression mémoire du fork JVM de test — `maxHeapSize` relevé à 3 Go (commit `a9120f2`) ne change rien, motif identique au run suivant ; (3) accumulation d'état natif Robolectric à travers ~730 exécutions dans un seul fork — `forkEvery=40` (commit `26eb105`) ne change rien non plus, motif identique une nouvelle fois.
  - **Décision** : arrêt des correctifs à l'aveugle sur cette piste précise après trois tentatives raisonnées et documentées — la directive de ce cycle demande justement d'éviter ce genre de cycle répétitif sans nouvelle preuve, et cela s'applique aussi à l'instrumentation de test elle-même, pas seulement au code produit. Les réglages `maxHeapSize`/`forkEvery` sont conservés (défensifs, sans risque comportemental sur l'application) mais ne sont plus présentés comme un correctif de ce problème précis.
  - **Ce qui est établi avec confiance** : le code applicatif livré dans ce cycle (navigation, design system, regroupement des cartes d'Aujourd'hui, contrôle thermique de l'inférence) n'est impliqué dans aucune des dix traces d'échec observées — le motif est antérieur à ces changements et leur est indépendant. **Ce qui ne l'est pas** : la cause racine exacte de l'instabilité CI elle-même, qui nécessiterait un accès direct au runner (profilage mémoire/CPU en direct, reproduction locale avec un SDK Android réel) hors de portée de cet environnement de développement. Prochain pas utile si repris : comparer un run réussi archivé (par ex. `run 35468201182`) à un run échoué sur des métriques d'exécution Gradle (temps par tâche, usage mémoire du build scan) plutôt que sur le code des tests.
- Aucun ticket ne doit être clos tant que ces 8 points critiques ne sont pas résolus et validés sur appareil physique.

Références normatives : `HANDOFF.md`, `DECISIONS.md`, `docs/DIRECTIVE-MEGA-BETA-90.md`, `docs/RECETTE-MEGA-BETA.md`.
