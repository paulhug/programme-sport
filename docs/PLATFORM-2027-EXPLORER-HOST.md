# Explorer / Anatomy : host Android candidat — 9 octobre 2026

**Mise à jour d’arbitrage, Claude e867ff2 : REJETÉ / SUPERSEDED comme écran.** Saver/worker adoptés,
runtime adapté ; bridge accessible/selection policy/viewport remplacés par ses contrats propres.
[Décisions reçues et limites](PLATFORM-2027-AUTONOMOUS.md#avancée-claude-à-la-dernière-vérification).
Le reste de ce rapport est la preuve historique à 125f1e0, sans obligation de réemploi.

Base Work réelle **57467b9d0e0eca24cfe8b3ad6108391bfe796133**. Claude initial
**125f1e0c970a0e7105e26ba723cdece47fa11ed1**, identique au dernier alignement, snapshot
147 blobs vérifiés. Première tentative native `git fetch` impossible (checkout absent), puis fetch effectué après restauration, auth native indisponible.
Restauration depuis bundle et payloads conservés des cinq checkpoints, chaque arbre comparé au
SHA publié (fa68e0a, 2a8ad9f, fb03495, 1e10499, 57467b9). HEAD local/distant identiques,
workspace propre avant modifications. Aucun fichier local supprimé ; bundle/originaux conservés.
Ref GitHub authentifiée utilisée pour les refs et objets, pas de secret ni force-push.

## Règle et statut

**Toute préparation Work destinée à Claude est candidate et non normative jusqu’à adoption explicite
par Claude. Claude peut l’utiliser, la modifier ou la rejeter sans considération du coût déjà engagé.**
Tests verts ≠ à intégrer. La finition, les performances et les heures investies ne créent aucune
obligation. Une hypothèse ouverte ne devient pas une contrainte de fait. Garantie de données,
sécurité/consentement et preuve honnête demeurent normatives ; implémentation/architecture libres.

| Préparation | Statut | Portée / décision ouverte |
| --- | --- | --- |
| Host/assets/entry/lifecycle/Saver, typography/layout de repli | PRÉPARATION PLATEFORME — NON NORMATIVE | Raccord technique du snapshot ; renderer/slots/styles/modifiers remplaçables par Claude |
| Bridge accessible SelectTarget sans événement pur | CANDIDAT — NON INTÉGRÉ | Remplaçable/rejetable ; proposition de contrat séparée, reducer inchangé |
| Editorial suspend/journal/cutover et patch Today du lot précédent | PRÉPARATION PLATEFORME — NON NORMATIVE | Garanties de conservation restent, aucune adoption forcée d’un store/patch/UX |
| Host compilé/testé localement | VALIDÉ TECHNIQUEMENT — DÉCISION PRODUIT OUVERTE | 19 exécutions Android ciblées vertes ; jamais une adoption |
| Événements Explorer non finis refusés upstream | ADOPTÉ PAR CLAUDE pour cette seule garde | `ExplorerEvent.isFinite` exact présent à 125f1e0, reprise de frontière fa68e0a citée par Claude ; aucun autre raccord supposé adopté |
| Atlas/Explorer/Today dans le graphe produit | CANDIDAT — NON INTÉGRÉ | Adoption/architecture/navigation décidées après reprise Claude |

À sa reprise Claude lit le nouveau HEAD Work, audite les préparations et leur correspondance à
son architecture, vérifie qu’aucune hypothèse ouverte n’a été figée, adopte/adapte/rejette librement,
et documente l’arbitrage. Les statuts ADOPTÉ PAR CLAUDE / ADAPTÉ PAR CLAUDE exigent cet arbitrage ;
REJETÉ / SUPERSEDED reste un résultat normal et ne constitue pas une perte à justifier.

## Relais systématiquement collectés

Recherche des variantes « Work doit », « à faire par Work », « non compilable », « Google Maven »,
« Compose non vérifié », « tester Android », « mesurer Galaxy », « persister/chiffrer/intégrer/raccorder »
et « hors environnement ». Sources : 21 contrats/rapports du manifeste, en particulier EXERCISE-VISUALS
§10, ANATOMY-V2 §8, ANATOMY-VISUAL §5/6, TODAY §7, EDITORIAL §8/9, ALIGNMENT et rapports phases2/3.
Contrats inchangés : ne pas refaire les lots terminés ni le diagnostic 37846584822.

| Relais / source | Classe demandée | Réponse bornée |
| --- | --- | --- |
| Host Compose, labels, effets, horloge, main thread / EXERCISE-VISUALS §10 | 1 · préparation neutre faisable | Host à slots/interfaces, styles et sizing du caller, loaders workers, garde de propriétaires exacts |
| SavedState exercice/guide/timeline, phases/couches/rôles, zoom ×1…×4 / EXERCISE-VISUALS §9 | 2 · spécialisation autorisée, contrat exact du snapshot | Adaptateurs conformes au reducer existant ; clé complète ; scènes hors restore/main ; jamais interprété comme architecture figée au retour Claude |
| Rendu labels BADGE, textes et coordonnées / EXERCISE-VISUALS §2/10 | 2 · spécialisation autorisée au snapshot | Native Canvas + typographie Compose, aucun texte pédagogique réécrit ; repli intégral en flux |
| SelectTarget accessible pur / manque constaté au dernier alignement | 3 · décision Claude ouverte | Bridge candidat et proposition ; reducer non modifié ; aucun choix imposé |
| Editorial durable/backup/cutover, Today Android / EDITORIAL §8, TODAY §7 | 1 · préparation neutre déjà disponible | Lot 57467b9 conservé/requalifié non normatif ; pas de réécriture, de benchmark ni de nouvelle UI |
| Pain V2/71 restrictions, signalements Outdoor chiffrés / ANATOMY-V2, rapports | 3 · identité/migration/collecte/clinique ouvertes | Inventaire précédent conservé ; aucune donnée/schéma/règle clinique nouvelle |
| Corpus/relecture pédagogique, extension des cinq guides, palette/Experience/graphe | 3 · décisions Claude ouvertes | Aucune décision Work ni contenu nouveau |
| GPU/halos/TalkBack/budget physique / ANATOMY-VISUAL, MAPLIBRE-EVALUATION | 1 · protocole préparé ; matériel extérieur requis | Preuves locales étiquetées ; recette Galaxy ultérieure, sans APK dans ce lot |
| Suite UI complète évoquée dans TODAY §7 | 3 · convergence finale | Tests ciblés seulement, conformément au lot ; aucun gate/CI de substitution |

## Raccord et limites

[Contrat candidat](contracts/WORK-EXPLORER-HOST-CANDIDATE-2027.md), fichiers
`tools/platform-2027/claude-relays-main/ClaudeExplorerHost.kt`, SavedState/bridge/scènes et tests
`claude-relays-probe/ClaudeExplorerHostTest.kt`, `ClaudeExplorerSaverBudgetTest.kt`.
Overlay séparé et vérifié, snapshot Claude original intact, graphe Work de production inchangé.
Dernier frame peint peut rester visible pendant la préparation suivante pour conserver le nœud
Canvas et le geste ; cibles/gestes refusent l’état précédent. Aucun ancien guide utilisable par une
requête nouvelle. Text shaping/layout Compose est main ; scène/visibilité/NativeDrawOps sont workers.
Pas de verdict 60fps ni d’obligation pour Claude de conserver ce modèle de préparation.

La sélection restaurée est validée contre la couche/rôle réelle via un prédicat neutre. La raw touch map Claude peut contenir des muscles non peints ; le Tap pur applique une garde supplémentaire. Le codec antérieur utilisait seulement cette raw map, d’où une sélection cachée parfois conservée. La correction est explicite et bornée au restore, pas à un changement de couche live. Adaptateur catalogue candidat fidèle aux mêmes données, aucun changement créatif.

Le profil de mesure compare le codec exact du checkpoint précédent (copie **test-only**) au decode
sans scène. « Froid » = premier decode par codec/fixture après ressources/métadonnées communes,
jamais JVM vide ou process Android neuf. Neuf échantillons chauds par ligne. Allocation JVM par
thread approximative. Worker round-trip inclut dispatch et compilation Path/Paint ; allocations du
thread appelant ne prétendent pas compter le worker. Aucun objectif artificiel de multiplicateur.

Les tests ne valent ni mort OS de processus, ni rendu GPU/ART, ni TalkBack parlé sur Galaxy.
Le host est une préparation technique ; l’ancien écran produit et BodyMap restent en place.
Aucun accès Santé, nouvelle prescription, corpus, permission, clé, APK, Release ou CI ajoutés.

## Preuves locales finales

Gradle 9.6.0, JDK17 compilation/JDK21 tests, SDK37.0/build-tools36.0.0 ; locks/checksums et
vérification stricte conservés, Samsung SDK absent explicitement, aucun stub. Sélection Android
locale réussie : **19 exécutions distinctes**, 0 échec/erreur/ignoré : 12 host (six méthodes sur
SDK34/36), 6 régressions relay (trois méthodes sur SDK34/36), 1 budget Saver SDK36. Le dernier
budget seul remplace son résultat précédent après correction du libellé des scènes sans couches,
il n’est pas additionné. Planner Python : 4 tests verts ; overlay et 147 blobs Claude revérifiés.
[JUnit, sources et captures](../tools/platform-2027/evidence/host-android.json),
[échantillons Saver](../tools/platform-2027/evidence/host-saver-restore.json),
[agrégats](../tools/platform-2027/evidence/host-saver-summary.json).

Typographie : cinq guides × deux thèmes × largeurs 280/600 dp × textes ×1/1,5/2 = **120
combinaisons par SDK**, texte intégral et layout sans overflow. Test Unicode français/apostrophe
typographique synthétique uniquement dans les tests. Placement borné sans collision ; badge trop
petit ou label en conflit passe en texte intégral dans le flux, aucun texte Claude raccourci.
Défaut réel corrigé : largeur intrinsèque fractionnaire arrondie au pixel inférieur par TextMeasurer ;
mesure arrondie vers le haut, font padding et flux de repli à largeur disponible. Quatre petites
captures CPU/Skia du bench/pullup, figure sombre, texte ×2, 280 dp inspectées sur SDK34/36 :
DrawOps peints et intitulés/rôles lisibles en repli. Le thème du flux reste celui du caller,
pas une validation créative ni une mesure de contraste appareil. Captures régénérables ; seuls
dimensions/hash sont versionnés, pas d’artefact lourd.

SavedState/lifecycle : StateRestorationTester du vrai host, pause sans effet rejoué, arrêt/reprise
simulés, première frame delta nul, reduced motion ; régressions clé/version/guide/tempo/corruption
et propriétaires exacts. Loader vérifié hors main, annulation bench→pushup ; aucun guide démo.
Sémantique : phases nommées, progression, rôles/couches, sélection et zoom/pan accessibles ; ordre
figure puis labels. Gestes natifs du banc : parent scroll conservé à zoom ×1, pinch et alternative
accessible ; même point sous pinch sur les cinq guides grâce à la compensation du cadre fitted.
Publication de résultat explicitement sur Main.immediate : le banc Compose avec continuation
Unconfined pouvait autrement déclencher une recomposition depuis Default. Génération toujours worker.

## Coût du corps de Saver.restore

20 fixtures : cinq guides, positions précoces/tardives, couches simples/détaillées pour sélection
valide ; sélection devenue invisible testée sans couches. Données numériques/couches conservées,
sélection valide conservée ; sélection cachée corrigée explicitement avant les gestes, sans effet.
Le corps decode appelé sur le main looper Robolectric compare au codec **exact 57467b9** test-only.
Il ne mesure pas la totalité d’une recréation Activity ni d’un cold start Android.

| Mesure descriptive | Avant : scène dans decode | Candidat : decode sans scène |
| --- | ---: | ---: |
| Premier decode, médiane de 20 fixtures | 3,169 ms | 0,086 ms |
| Premier decode, min…max | 1,398…15,834 ms | 0,046…1,868 ms |
| Chaud, médiane de 180 échantillons | 3,038 ms | 0,076 ms |
| Chaud, min…max | 1,108…28,564 ms | 0,030…4,263 ms |
| Allocation JVM approximative main, médiane chaude | 1 701 296 octets | 3 552 octets |

Le coût n’a pas disparu : **worker round-trip 15,093 ms médiane, 6,734…81,212 ms**, 20 échantillons,
dispatch + scène/validation + compilation Native Path/Paint. Ce chemin prépare plus que l’ancien
decode, donc ne pas déduire un gain end-to-end ni un multiplicateur de performance Android.
Les octets du worker ne sont pas mesurés par le compteur du thread appelant. Les outliers et tous
les échantillons restent publiés. Le résultat utile est la génération coûteuse sortie du main,
avec scènes périmées refusées et validation silencieuse uniquement pendant restore ; aucune cible
artificielle « ×20 », aucune extrapolation Galaxy.

Alignement final : Claude et Work revérifiés immédiatement avant checkpoint ; détail daté dans
[preuve d’alignement](../tools/platform-2027/evidence/host-alignment.json). Claude reste
**125f1e0c970a0e7105e26ba723cdece47fa11ed1** ; aucun nouveau contrat/delta pertinent, aucun merge.
Lot arrêté après unique checkpoint Work poussé. Adoption du host, du bridge, des styles/slots et
du graphe reste libre ; recette physique et décisions créatives restent ouvertes.
