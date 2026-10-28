# CW-UX27-011 — forme de l’ontologie v1 soumise à Claude

**Décision attendue : forme et sémantique de la proposition C0, avant toute intégration définitive.** Aucune approbation de Claude n’est présumée. Le statut de tous les fichiers est `AWAITING_CLAUDE`.

## Forme proposée

Six familles → 42 capacités stables → périmètres opérationnels et facettes. Une capacité décrit une aptitude ; un protocole décrit ce qui est observé ; un solveur décrit une capacité du code. Aucun de ces trois objets n’est la preuve qu’une personne possède l’aptitude.

```text
CapacityDefinition
  id, family_id, label_fr, definition_fr
  indicator_unit_ids[]       // pas de valeur ni zéro implicite
  body_location_ids[]        // identifiants déjà présents dans le pack
  facets{}                  // axe de hanche, orientation de tirage/poussée

SourceAttachment
  exercise_id | test_id | sport_id | quality_id
  capacity_links[]           // nature du lien, source, limites, facettes éventuelles
  source_transfers/direct/fatigue conservés lorsqu’ils existent

ExistingSolverDescriptor
  id, owner(path/symbol/entry_point/revision/hash), role
  supports(capacity_id, scope_id, support_kind)[]
  qualification_test_paths[], limitations_fr
  counts_as_method, adapter_state=NOT_IMPLEMENTED
```

Les relations `LEGACY_PROXY`, `CURATED_TRANSFER` et `CURATED_CONTEXT` sont des rattachements proposés, pas de nouveaux coefficients de transfert. Les 10 qualités restent une table de compatibilité, sans migration de score, fatigue, charge ou objectif.

La preuve de couverture demande une intersection **exacte** des périmètres méthode/protocole. Le score n’est pas un pourcentage de préparation. Le rapport est un inventaire technique, pas un état de la personne ni un verdict de sécurité individuel.

## Questions de forme

1. **Familles et granularité :** les 42 identifiants conviennent-ils ? La distinction force de préhension / endurance de suspension et puissance / capacité anaérobies doit-elle rester explicite ?
2. **Facettes :** valider une capacité « amplitude de hanche » avec axes abduction/flexion/extension/rotation, et des orientations pour tirage/poussée, plutôt qu’une multiplication des identifiants ? Le poignet mérite-t-il sa capacité d’amplitude distincte dans une révision ?
3. **Périmètres :** valider la séparation aptitude / indicateur observable / scope méthode-protocole, afin que course plate ne vaille jamais trail, et suspension ne vaille jamais dynamométrie ?
4. **Compatibilité :** la table multivaluée `quality → capacity_ids` documentaire est-elle la bonne forme de transition, sans conversion automatique des poids fins ?
5. **Registre :** valider les rôles distincts, le lookup de métadonnées sans dispatcher, et la séparation `LegacyCode` / future `VersionedMethod` ? Les clés fines de faits et adaptateurs seront définis dans les lots ultérieurs, en réutilisant les types et la provenance existants.

## Ce qui est déjà préparé pour cette revue

- Les 203 exercices, 15 tests, 9 sports et 10 qualités sont rattachés, avec leurs identifiants et paramètres d’origine.
- 23 points d’entrée existants, leurs sources et références de tests sont listés ; les lecteurs, calibrateurs, gardes et placeurs ne deviennent pas des méthodes par leur seule présence.
- Rapport reproductible : 2 couvertes dans un périmètre borné, 20 partielles, 20 sans méthode ou test fiable dans cet inventaire.
- Interface Kotlin compilable, sans implémentation ni dépendance de l’application.
- Tests d’exhaustivité, d’unités, de provenance, de périmètre et de non-modification du runtime.

Les liens d’exercice `CURATED_*` restent eux aussi proposés à la revue : ils n’attestent aucune dose efficace, aucun gain physiologique, aucune aptitude mesurée. Après retour de Claude, la proposition pourra évoluer ; elle ne sera pas activée dans la candidate Android par ce lot.

Voir [le dossier C0](README.md), le [rapport](COVERAGE.md) et les [données exhaustives](../../../proposals/le-chemin/c0-v1/bindings.proposal.json).
