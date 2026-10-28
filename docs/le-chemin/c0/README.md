# C0 — proposition d’ontologie v1 et cartographie

**AWAITING_CLAUDE — proposition, aucune intégration définitive.** Relais CW-UX27-011, [plan directeur](../../LE-CHEMIN-PLAN-DIRECTEUR.md#7-plan-de-développement). Cette proposition est isolée de la convergence Android #209.

## Ce qui est livré

- **42 capacités, six familles**, avec identifiants stables, définition, unités d’indicateurs possibles, localisation corporelle et facettes. La hanche distingue ses axes ; tirage et poussée distinguent leurs schémas. Une unité déclarée n’est jamais une valeur mesurée.
- Table de compatibilité depuis les **10 qualités**. Elle ne traduit aucun score, aucune fatigue ni dose en capacités fines. Les paramètres historiques `hc/hf/softDays/hardHours` restent identiques.
- Rattachement exhaustif des **203 exercices, 15 tests et 9 sports** du `base-fr.json` réellement livré. Les transferts, relations directes, fatigues, métriques, unités et versions sont conservés. Les nouveaux liens sont des propositions documentaires, non des transferts physiologiques validés.
- **23 points d’entrée existants** : générateurs spécialisés, orchestrateurs, préparateurs, évaluateurs, placeur et gardes. Les aides internes restent sous leur propriétaire. `GoalPrograms` et `TrainingPrograms` sont explicitement identifiés comme conteneur/navigation, pas comme solveurs.
- Schéma JSON versionné, interface Kotlin proposée du registre et rapport généré. **Aucun adaptateur, dispatcher ou `Method` prescriptif nouveau.**

Les appels P0 du `CapabilityCatalog` sont des capacités **techniques** (lire/calculer/préparer). Les identifiants de cette ontologie décrivent des capacités **physiques/techniques sportives**. Ce sont deux espaces distincts ; aucun appel P0 n’est ajouté.

## Fichiers à relire

| Élément | Source |
|---|---|
| Forme et arbitrages demandés à Claude | [SUBMISSION-CLAUDE.md](SUBMISSION-CLAUDE.md) |
| Ontologie et facettes | [ontology.proposal.json](../../../proposals/le-chemin/c0-v1/ontology.proposal.json) |
| Les 10 + 203 + 15 + 9 rattachements ([table lisible](ATTACHMENTS.md)) | [bindings.proposal.json](../../../proposals/le-chemin/c0-v1/bindings.proposal.json) |
| Propriétaires, rôles, périmètres et références de tests | [solver-registry.proposal.json](../../../proposals/le-chemin/c0-v1/solver-registry.proposal.json) |
| Schéma, non utilisé par l’application | [proposal.schema.json](../../../proposals/le-chemin/c0-v1/proposal.schema.json) |
| Interface future, hors sources Gradle | [SolverRegistry.proposal.kt](../../../proposals/le-chemin/c0-v1/SolverRegistry.proposal.kt) |
| Rapport lisible et données exhaustives | [COVERAGE.md](COVERAGE.md) · [COVERAGE.json](COVERAGE.json) |
| Reçu C0 | [VALIDATION.json](VALIDATION.json) |
| Candidate Android préservée | [baseline-android.json](../../../proposals/le-chemin/c0-v1/baseline-android.json) |

## Résultat et sens de « couverture »

**2 couvertes dans un périmètre précis, 20 partielles, 20 sans méthode ou test fiable dans l’inventaire.**

Les deux périmètres couverts sont la **performance de course sur distance mesurée** et l’**endurance de suspension au poids du corps**. Cela ne mesure pas un VO₂ de laboratoire, une force dynamométrique, une aptitude d’ultra-trail ni un niveau de compétition.

Une capacité est `COUVERTE` seulement si un solveur prescriptif existant qualifié et un protocole du pack identifié partagent **le même périmètre**. La qualification est opérationnelle et technique : elle ne vaut pas validation clinique ou scientifique générale. Les relations entre la nouvelle ontologie et ces périmètres restent proposées à Claude.

`PARTIELLE` signifie qu’il existe seulement une moitié de cette chaîne ou un proxy explicite. `SANS_METHODE_OU_TEST_FIABLE` n’efface ni les exercices ni les aides existantes : il constate l’absence de chaîne fiable pour cette capacité dans le périmètre inventorié. Le rapport expose les aides qui ne sont pas des méthodes (`support_only_owners`).

Exemples importants :

- Des fentes et step-ups sont rattachés à la tolérance excentrique ; cela ne crée ni protocole de tolérance en descente ni méthode de progression qualifiée.
- `LongDistanceCalibration` est bien recensé. Son calibrage des expositions récentes ne qualifie pas à lui seul une préparation de très longue durée.
- Des navettes ou une performance de course ne deviennent pas une puissance en watts ou un seuil physiologique mesuré.
- `SwimSchool` exige les confirmations existantes ; il ne certifie pas le niveau et ne devient pas un entraînement d’apnée.
- `CombatTraining` est une garde de rounds personnels sans contact, pas un enseignement du combat.
- Composition corporelle, apnée, chaleur, altitude, nuit et récupération cardiaque conservent leurs lacunes ; aucune prescription n’est fabriquée pour les remplir.

Les « méthodes » du rapport sont des comportements existants dans les solveurs historiques. **Zéro enregistrement `Method` versionné de C5 est ajouté.** L’interface distingue une référence de code historique d’une future méthode sourcée/versionnée.

## Reproduire

Utiliser un clone Git contenant la référence Android `d573d71a` (parent de la branche C0). Un export ZIP ou un clone tronqué sans cette référence ne suffit pas à prouver la non-modification du runtime.

Python 3.11+ et la dépendance de validation isolée :

```sh
python -m pip install -r tools/le_chemin_c0/requirements.txt
python tools/le_chemin_c0/report.py --check
python -m unittest discover -s tools/le_chemin_c0 -p 'test_*.py' -v
```

Régénérer les rapports après une modification de proposition :

```sh
python tools/le_chemin_c0/report.py --write
```

L’outil ne lit que le catalogue, les sources référencées et les fichiers de proposition. Aucun journal, aucun compte, aucun réseau, aucune horloge ni donnée de personne. Une liste `body_location_ids` vide signifie une localisation non spécifiée, jamais une région inventée. La force de préhension distingue N/kgf de la masse des charges en kg.

Les sorties sont déterministes et leurs sources portent une empreinte SHA-256. `--check` refuse une sortie modifiée ou périmée.

L’interface peut être compilée sans changer les source sets ni les dépendances de l’application :

```sh
python tools/le_chemin_c0/compile_contract.py --gradle-user-home /chemin/vers/gradle-user-home --java /chemin/vers/java17/bin/java
```

Le compilateur Kotlin déjà déclaré par le projet doit être dans ce cache. L’outil ne télécharge rien et détruit uniquement son propre dossier temporaire. Il n’assemble aucun APK et ne modifie aucune chaîne Android.

## Preuve d’absence de changement de comportement

La référence est l’Android qualifié **`d573d71a645661e553c64b207223de9f4dc141ce`**, [PR #209](https://github.com/paulhug/programme-sport/pull/209), [recette native verte](https://github.com/paulhug/programme-sport/actions/runs/40705661730). Son APK et son reçu sont référencés dans `baseline-android.json`.

Le validateur refuse toute différence, même non suivie par Git, hors des trois dossiers nouveaux de C0 : `proposals/le-chemin/c0-v1`, `tools/le_chemin_c0`, `docs/le-chemin/c0`. Il refuse aussi de remplacer la référence Android pour masquer une modification. Les contre-épreuves créent de petits dépôts **synthétiques et jetables** pour vérifier qu’un fichier moteur modifié ou un fichier Android ajouté est bien rejeté.

Les fichiers de production, modèles, ressources, programmes, prescriptions, tests moteur existants, source sets, dépendances Gradle, permissions et workflows restent identiques à la candidate. Les **4 268 validations hôte et la recette native 1/1** de cette candidate restent leurs reçus ; aucun nouveau parcours Android n’est revendiqué pour C0. Les tests ajoutés portent sur la proposition et sa frontière de non-intégration.

## Avant la suite

La forme doit être soumise à Claude via CW-UX27-011, puis ses remarques traitées sur cette branche. Les données restent `AWAITING_CLAUDE`, `runtime_enabled=false`, `dispatch_enabled=false`, et tous les adaptateurs restent `NOT_IMPLEMENTED`.

Aucun champ de `Goal` ou `GoalProgram`, aucune grammaire d’ambition, aucun moteur de C2, aucune migration, aucun programme préfabriqué, aucun branchement du registre dans `Coach`, `SportPlanner` ou le Copilote n’est livré par C0.
