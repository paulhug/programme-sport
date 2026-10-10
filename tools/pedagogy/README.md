# Inventaire de préparation Pédagogie 2027

**PRÉPARATION WORK — NON NORMATIVE.** Outil en lecture seule, hors graphe produit. Aucun
guide, exercice, alias, rôle anatomique, prescription, écran ou média n'est modifié.

Depuis la racine, Java 17 ou plus récent et les jars du banc JVM existant sont nécessaires.
Leur téléchargement reste explicite : `tools/local-jvm-harness/fetch.sh`. Le compilateur,
serialization et les frontières de module sont vérifiés contre les builds réels ; un changement
de dépendances demande d'aligner le banc, jamais d'élargir silencieusement son classpath.

```sh
# Exporter le registre Android réel, sans APK (SDK Samsung/Android habituel nécessaire).
./gradlew :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.PedagogyInventoryPlatformTest

# Regénérer le paquet complet ; aucune donnée privée ni réseau dans le générateur.
python tools/pedagogy/build_pedagogy_inventory.py build \
  --platform-facts app-ui/build/pedagogy/android-sketches.json

# Recompiler/exécuter les moteurs et vérifier chaque artefact octet pour octet.
python tools/pedagogy/build_pedagogy_inventory.py check \
  --platform-facts app-ui/build/pedagogy/android-sketches.json

python -m unittest discover -s tools/pedagogy -p test_inventory.py -v
```

Sans SDK, la même lecture des modèles, moteurs, guides et anatomie reste possible :

```sh
python tools/pedagogy/build_pedagogy_inventory.py build --output build/pedagogy/pure-only
```

Dans ce cas `legacy_visual=null` veut dire **non exécuté**, jamais « absent ». L'outil refuse
d'écraser un paquet complet avec une preuve Android omise. L'export Android porte les SHA-256
des sources de dessins, du pack, du loader et du test ; un export périmé est refusé.

## Requêtes de reprise

```sh
python tools/pedagogy/build_pedagogy_inventory.py query --priority P1 --without-guide --limit 20
python tools/pedagogy/build_pedagogy_inventory.py query --equipment bar20 --without-visual
python tools/pedagogy/build_pedagogy_inventory.py query --family running
python tools/pedagogy/build_pedagogy_inventory.py query --machines-without-guide
python tools/pedagogy/build_pedagogy_inventory.py query --anatomy-complete --without-guide
```

`--without-visual` désigne le **renderer 2027**, séparé des dessins historiques. Les matériels
se filtrent par ID, les conventions de charge par `--load-kind BAR_TOTAL`/`PAIR`/`MACHINE`.
`--full` donne la matrice complète ; sans lui les résultats restent courts. `--limit` ne complète
jamais artificiellement une liste. « Machines » couvre ici les charges `MACHINE` (poulies
incluses) et la Smith identifiée, pas toutes les tares inconnues (EZ, traîneau, trap bar…).

## Artefacts générés

Depuis la convergence n°3, `pedagogy_tier` distingue les **5 guides complets** (`FULL`) des
**196 fiches essentielles** (`ESSENTIAL`). `essential_sheet` et `coached` restent des faits
de présence ; `coached=false` ne garantit aucune pratique autonome. `guide_2027` et
`--without-guide` continuent de désigner les seuls guides complets, sans effacer cette différence.

Dans `docs/generated/pedagogy-2027/` :

| Fichier | Usage |
| --- | --- |
| `SUMMARY.md` | Comptages et P1 sans guide, lisibles immédiatement |
| `coverage.csv` | Une ligne par ID, couverture et fréquence des modèles fixes |
| `inventory.json` | Matrice détaillée, blocs, matériels, priorités et limites |
| `usage-graph.jsonl` | Arêtes exactes : source/ligne ou pointeur JSON, programme, test, fixture, variante |
| `runtime-selectors.json` | Lieux des sélecteurs dynamiques à examiner ; aucune fréquence déduite |
| `identities.json` | Noms/alias exclusifs certains, records distincts, collisions ambiguës |
| `equipment.json` | IDs réels, exercices liés, guides, codes d'appareil des dessins |
| `runtime-facts.json` | Résultats des moteurs et du codec, anatomie, rig, tempo |
| `android-sketches.json` | Métadonnées du registre Android réellement exécuté |
| `source-manifest.json` | Empreintes des sources utilisées, sans timestamp ni HEAD mutable |

JSON volumineux compacté ; CSV, résumé et `query` sont les entrées humaines. Aucun de ces
artefacts n'est une seconde source éditable : modifier le dépôt source puis régénérer.

## Portée du graphe et des fréquences

- Les six modèles fixes donnent des occurrences **d'étape**, de **séries** et de **modèles distincts**.
  Pas de fréquence personnelle, de pourcentage d'adoption ou de calendrier inventé.
- Les moteurs réels sont exécutés avec horloge fixe : recommandation/Coach froid avec et sans
  matériel, les 22 calibrations et échauffements spécifiques, les huit objectifs course sans test
  puis avec leur résultat standardisé synthétique, les échauffements des 14 tests guidés.
  Les sorties ne publient que IDs, blocs et présence des paramètres, pas une nouvelle prescription.
- Répéter une fixture, voir le même plan dans Coach et Engine ou compter un warmup ne gonfle
  jamais `template_count`. Les occurrences synthétiques sont séparées et le scénario est nommé.
- Les chemins manuels, ajout/remplacement live, objectifs, sessions enregistrées, répétition et
  capacités choisissent les IDs via les données d'exécution. Le probe expose leur représentabilité
  et le résultat borné d'un ajout à froid ; le fichier des sélecteurs donne leurs lieux réels.
  Les fixtures ne prétendent pas épuiser tous les journaux/douleurs/charges possibles.
- Le scan lexical de **tous les textes main suivis** trouve les littéraux d'IDs exacts (commentaires
  exclus) et listes explicites. Il ne constitue ni AST ni preuve de contrôle de flux. Un littéral
  `run` peut aussi nommer un sport ; ces arêtes restent des références, jamais des prescriptions.
- Les générateurs Python originaux et liens typés du glossaire sont indexés, sans compter leur
  prose comme prescription. Le test non guidé n'a pas d'ID structuré : pas de lien deviné par nom.
- Aucun journal privé, programme actif ou séance active n'est disponible dans le dépôt : champs
  correspondants `null`. Un P4 est « aucun usage observé dans ces chemins structurés », pas la
  preuve que la personne ne l'a jamais réalisé. HYROX/circuits : catalogue et sports représentés,
  aucune séance complète dédiée inventée à partir de ces labels.

## Validation

`build`, `check` et `validate` exécutent les moteurs puis les contrôles de cohérence. ID inconnu
dans le pack, les guides, les mappings, les étapes statiques connues ou les fixtures ; doublons ;
matériel inconnu ; anatomie inconnue/non dessinable ; phase/index/rig invalides ; tempo numérique
invalide ; coordonnées non finies ; variante inconnue ou sur elle-même ; média absent, chemin hors
répertoire, provenance ou repli accessible absent. Le validateur média Kotlin existant contrôle
aussi octets, formats, empreintes, licences, audio et fallback, avec les vrais fichiers embarqués.

Un cycle de variantes est **détecté et rapporté REVIEW**, sans interdire automatiquement une
relation alternative réciproque. Les parcours futurs devront prévenir les boucles s'ils traversent
ce graphe. Les structures profondes dessinées par région sont distinguées des structures directes.
Aucune longueur de prose, quantité d'étapes, vues, angles ou modèle de mouvement n'est imposé.
Les tests Claude existants des cinq références sont une preuve de compatibilité datée ; leurs
exigences actuelles de curation ne deviennent pas une norme Work pour les futures fiches.
