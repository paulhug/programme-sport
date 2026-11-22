# D49 — Base marathon sans résultat marathon

Base : `92d675cde63757bddeafac23be6945515065e56d`. Décision Claude : `aad3d0bc02bfb4dfba11c7e86c63216bd9cae39e`, `docs/le-chemin/DECISION-CLAUDE-D49-MARATHON-SANS-RESULTAT.md`, commentaire285/6627783477.

Le protocole marathon exact peut maintenant recevoir les plans d'endurance et de soutien déjà produits par `RunningPrograms` avec une liste de tests vide (`reference=null`). Le raccord admet uniquement ces deux familles d'identifiants. Aucun résultat10km ne devient une mesure marathon, aucune allure spécifique n'est créée. Les trois sorties réelles et le test10km éligible sont cités avec date et révision canonique disponible. Sans réalisé daté admissible, aucune provenance n'est inventée.

La phrase exacte « Les séances à allure marathon viendront avec une mesure : un semi ou une sortie test. » et la provenance passent par les critères existants des chapitres/jalons. Le résultat marathon reste UNKNOWN. Les solveurs, doses, gardes D41/D43, modèles, journal et validations P4 sont inchangés.

Le scénario physique choisit réellement le protocole `run_marathon_42195` après son témoin explicite « inconnu ». Ce dernier n'est jamais silencieusement réparé par le produit. Le scénario exige ensuite une proposition d'endurance, UNKNOWN visible et aucun spécifique avant son placement P4 existant.

Preuve finale CLI : mêmes cinq tests avec entrées encodées et révisions réelles ; ancienne production rouge (1 échec /5, absence d'endurance), correctif vert (20/20 avec D42CoverageRoutingTest et PathMethodsTest). Commandes et vrais codes de sortie : `revision-red-cli-receipt.json`, `revision-cli-receipt.json`. Dépendances épinglées sous `/tmp/d49-marathon/dependencies`, empreintes dans le manifeste ; aucun JAR de construction concurrent utilisé.

Le premier essai vert avait une ressource de test absente du classpath (19/20), corrigée dans le classpath seul puis20/20 ; traces conservées dans `initial-299719`. La version finale a été compilée et exécutée à nouveau après le raccord des révisions, puis son rouge exact acquis. Aucun résultat physique déduit : compilation AndroidTest et rejeu S21+ restent à effectuer par les responsables du banc.

Patch final : `combined.patch`, SHA256 `74489074fe2b3d96ebe2a0ce084feb0cd2893556a652ab72fdf9ba3e103401b8`. Application à blanc avec contrôle d'espaces réussie, scanner des quatre blobs complets sans exception : zéro finding. Aucune édition centrale, aucun Gradle/ADB/APK.
