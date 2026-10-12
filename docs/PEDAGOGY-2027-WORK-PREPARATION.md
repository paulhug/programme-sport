PRÉPARATION WORK — NON NORMATIVE

Kit de reprise pour Claude ; faits et outils, aucune pédagogie rédigée ni choix visuel arrêté.
Base Work **3da0a370b9718f38797786c1dc7182946e5110de**, branche exclusive
`chatgpt/samsung-health-android-043`. Claude **15d9cd4f5a6f23358e4a6afa92d3b97aaa53d5db**,
inchangé à la reprise ; aucun nouveau commit/P1 ni chantier Pédagogie commencé. Les deux
convergences Experience restent acquises. Claude peut adopter, adapter ou ignorer ce kit.

## Commencer immédiatement

Lire le [résumé généré](generated/pedagogy-2027/SUMMARY.md), ouvrir la
[matrice CSV](generated/pedagogy-2027/coverage.csv), puis demander les listes par
[outil de requête](../tools/pedagogy/README.md). Les preuves exactes sont dans
[local-tests.json](evidence/pedagogy-2027-work-preparation/local-tests.json).

| Fait actuel | Nombre |
| --- | ---: |
| Exercices canoniques / matériels | 201 / 46 |
| Modèles fixes / étapes / protocoles | 6 / 48 / 15, dont 14 guidés |
| Exercices dans les modèles fixes | 17 |
| Exercices dans modèles, sorties moteur de fixture ou tests guidés | 38 |
| Anatomie mappée / dessins historiques Android | 201 / 201 |
| Guides 2027 / motions 2027 | 5 / 5 |
| Assets du manifeste média | 0 |
| Priorités P1 / P2 / P3 / P4 | 11 / 27 / 17 / 146 |

**Présence ≠ qualité.** Les 201 fiches ont des champs techniques ; les cinq JSON 2027 sont les
seuls guides de ce chapitre. Les dessins historiques, références web (36 fiches) et prototypes
SVG/PNG ne deviennent ni vidéo embarquée ni guide 2027. Rien ne prouve une relecture professionnelle.

## Usages et ordre factuel proposé

Le [graphe](generated/pedagogy-2027/usage-graph.jsonl) relie chaque ID à ses étapes, blocs,
modèles, tests, fixtures, variantes et sources exactes. Les [sélecteurs dynamiques](generated/pedagogy-2027/runtime-selectors.json)
indexent composition libre, live, objectifs, répétition et capacités/historique. Les blocs WARMUP,
MAIN, CORE, MOBILITY et COOLDOWN sont conservés ; « accessoire » n'est pas un rôle stocké distinct,
donc n'est pas déduit du nom. Les variantes/régressions viennent des liens `catalogId`/`EASIER`.
HYROX existe comme sport et matériel/exercices de catalogue ; aucun programme complet HYROX ou
circuit fixe dédié n'a été trouvé parmi les six modèles. Aucun programme actif/journal/séance
privée n'est fourni : fréquence personnelle et état actif restent **inconnus**, pas zéro.

P1 = au moins trois modèles fixes **ou** cible explicite d'un test guidé ; P2 = autre modèle ou
sortie réelle des fixtures ; P3 = variante structurée sans prescription observée ; P4 = aucun de
ces usages. Aucun score pondéré, jugement de complexité ou priorité médicale. Les comptages des
fixtures sont séparés des occurrences fixes ; les mêmes plans vus sous Engine/Coach ne créent
pas des programmes supplémentaires. Claude peut changer ces catégories.

Les **9 P1 sans guide** sont `ankle`, `walk`, `breathing`, `dead_bug`, `wall_slide`, `run`, `dips`,
`dead_hang`, `front_plank`. Les cinq premiers apparaissent dans 4 à 6 modèles ; `run` porte les
8 tests course ; les trois derniers sont des cibles de tests dédiés. Les tags de préparation
disent couverture/matériel/alias/visuel, sans transformer « prêt » en validation pédagogique.

## Identités et matériel

Les [identités](generated/pedagogy-2027/identities.json) séparent **ALIAS CERTAIN**, **EXERCICES
DISTINCTS** et **AMBIGU — CLAUDE À ARBITRER**. Français/anglais et alias exclusifs explicitement
déclarés sont certains. Matériel, latéralité, impact et position overhead différents restent des
records distincts même sous le même pattern. `squat` est le poids du corps ; la référence guidée
est **`back_squat`**. `bench` existe aussi comme ID matériel : namespaces distincts, pas doublon.

**WC-PEDAGOGY-C01 (P2)** : `CrossFit` et `Crosstraining` sont alias partagés par 14 IDs ; ils ne
désignent pas un mouvement unique. Aucun alias supprimé ni ID fusionné. `assisted_pullup`, cité
par `TempoInput.example`, n'est pas dans le catalogue ; l'assistance des guides est actuellement
hors catalogue, explicitement `catalogId=null`. Ne pas inventer une identité pour l'aligner.
Historique observable du fichier : deux versions GitHub (import `a9956cd`, puis `94bcd1e`) ont
les mêmes 201 IDs/noms/alias ; aucun renommage observé dans ce périmètre. Cela n'est pas un audit
de tous les anciens dépôts/backups, et le full-history gate reste non validé.

La [cartographie matériel](generated/pedagogy-2027/equipment.json) utilise les 46 IDs : barre,
haltères, câbles/poulies, machines, rack/banc, trap bar, kettlebell, cardio et accessoires.
**Aucune référence d'exercice vers un matériel inconnu**. Les sources citent le catalogue fourni
One Fitness et des variantes ; ce sont des matériels génériques à confirmer, sans ID fabricant,
numéro de machine physique ou réglage confirmé. Les codes du dessin (`legpress`, `seat|legcurl`) sont
une autre représentation, exportée réellement, jamais pris pour des IDs de machine. Les machines
ont anatomie et dessin historique, mais aucun guide 2027 ni réglage machine typé. Ne rien choisir
pour siège, butée, axe ou hauteur de poulie à la place de Claude.

## Les cinq références et les limites d'extension

| Guide réel | Phases actuelles | JSON/rig/anatomie/repli | Structure existante |
| --- | ---: | --- | --- |
| `bench` | 7 | compatibles | setup, cues, erreurs/corrections, sécurité, variantes, respiration/bracing |
| `deadlift` | 6 | compatibles | mêmes types, données propres au mouvement |
| `pullup` | 6 | compatibles | mêmes types, phases dans l'ordre propre au tirage |
| `pushup` | 7 | compatibles | mêmes types, charge corps représentable |
| `back_squat` | 7 | compatibles | mêmes types, barre/rack propres à cette référence |

**Généralisable tel quel** : IDs, provenance/relecture, listes de setup/cues/phases/erreurs,
corrections/sensations/sécurité, liens optionnels de variantes, rôles anatomiques, DrawOps,
fallback textuel, champs de dose `Step` (charge explicite/corps, durée/distance/répétitions,
par côté, repos, allure basse/haute, tempo, détail/purpose et blocs).

**Généralisable avec extension neutre à décider** : ancrages de matériel et réglages typés,
timeline tenue/course/carry, vue hors profil et annotation générique. `RepTimeline.of` exige
aujourd'hui excentrique **et** concentrique ; un carry/course/tenue ne doit pas inventer ces
phases pour passer. Le modèle de prescription conserve déjà les paramètres métier ; la fiche
Android reçoit actuellement surtout l'ID et le tempo, pas tout `Step`. Une liaison explicite
de contexte pourra être choisie par Claude, sans transformer `DoseReference` en deuxième dose.

**Spécifique aux guides actuels** : motions IK de profil, landmarks BAR/HOOKS/BENCH/SAFETY,
insets BENCH/DEADLIFT/PULLUP/PUSHUP/SQUAT, fautes dessinées nommées, hypothèses du cycle de
répétition. Les tests Claude de curation des cinq guides ont aussi des exigences de sujets et
longueurs : ce ne sont pas des validateurs Work universels pour l'extension.

**WC-PEDAGOGY-C02 (P2)** : tempo stocké correctement, lecteurs incompatibles. Les modèles ont
des notations `2 / 1 / 2` acceptées par l'éditeur et Explorer mais pas `TempoSpec` média ; la
course produit `3111`, accepté par `TempoSpec`, refusé par éditeur et Explorer. Ni conversion
silencieuse ni nouveau tempo prescrit. La matrice des six notations est générée ; unification
technique possible après arbitrage sémantique avec Claude.

**WC-PEDAGOGY-C03 (réserve sécurité existante)** : les **71 écarts** anatomie/articulation ↔
zones de restriction sont exportés par le calcul actuel, identiques au
[rapport déjà publié](contracts/ANATOMY-CATALOGUE-DISCREPANCIES.md). Anatomie complète ne signifie
pas restrictions complètes. Les restrictions Work restent effectives telles quelles ; aucune
zone ou consigne de sécurité ajoutée à partir d'une seule déduction du mapping. Examen séparé
de ces candidats nécessaire avant de prétendre fermer leur risque.

## Outils, validation et coût Android

Générateur déterministe, aucun ID perdu ; valide références, doublons, phases/indices/rig,
tempo numérique, médias/provenance, anatomie dessinable, matériel, coordonnées finies,
variante sur elle-même et cycles (signalés REVIEW, sans interdire les alternatives réciproques),
fallback accessible. Aucun nombre d'étapes/vues ou longueur de prose imposé.

**Aucune primitive produit ajoutée** : les champs réutilisables existent ; les limites de
timeline/ancrage/contextes sont documentées comme candidates, leur forme appartient au prochain
chapitre. Aucun renderer refactoré, aucun média produit, aucun choix visuel figé.

Inspection ciblée : guides chargés par ressource à la demande, cache ConcurrentHashMap ; membership
`Guides.IDS` et motions sont des listes O(N), pas prétendument O(1). À 5 puis quelques centaines,
aucun coût global démontré justifiant une modification ; cache fini par corpus visité, sans
éviction. `Guides.ALL` charge tout (outil/tests). Anatomy/atlas partagé et indépendant du nombre
de guides ; MediaCatalog indexe par ID, valide ses metadata à la construction ; aucun asset actuel.
L'Android prépare uniquement la fiche ouverte hors Main et son rendu léger. Les anciens sketches
sont construits en bloc pour 201 IDs. Pas de campagne benchmark ni promesse Galaxy/mémoire.

```sh
./gradlew :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.PedagogyInventoryPlatformTest
python tools/pedagogy/build_pedagogy_inventory.py build --platform-facts app-ui/build/pedagogy/android-sketches.json
python tools/pedagogy/build_pedagogy_inventory.py check --platform-facts app-ui/build/pedagogy/android-sketches.json
python -m unittest discover -s tools/pedagogy -p test_inventory.py -v
```

Tests ciblés : **67 JUnit JVM sous Gradle**, **1 test du registre Android réel sous Robolectric
SDK 36**, **36 tests Python** et deux régénérations complètes identiques (détails dans les preuves). Les cinq
guides restent compatibles ; aucun contenu nouveau rédigé. Dernier HEAD Claude observé avant
publication : **15d9cd4f5a6f23358e4a6afa92d3b97aaa53d5db**, inchangé à 18:42 UTC le 9 octobre.
Registre canonique Claude inchangé ; ces IDs sont des réponses/préparations,
pas un second registre. Aucun APK, Release, version, gate ou CI complète. SEC-O2 reste
**DÉCISION PROPRIÉTAIRE**. Arrêter ce lot au checkpoint propre.
