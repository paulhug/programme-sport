> **Suite de réception C1/M6 — 29/10/2026.** Le contrôle courant compare la réception à `113079b5`, via [C1-M6-RECEPTION-CONTEXT.json](C1-M6-RECEPTION-CONTEXT.json). Le [nouveau reçu](../../evidence/c1-m6-reception-20261029/RECEPTION.md) contient C1 candidat, les observations techniques M6 et les validations actuelles. Les reçus ci-dessous restent liés à leurs propres sources ; les données de proposition C0 et ses soutiens sont inchangés.

> **Réception dans #209 (29/10/2026).** Les données de proposition de #226 restent strictement identiques à `4b9a9944`. Le baseline `d573d71a` ci-dessous est leur provenance historique, pas une preuve sur le nouvel Android. Le contrôle courant utilise la base de réception `9592afcb` et le delta exact de #234, séparément : [contexte versionné](INTEGRATION-CONTEXT.json), [reçu de convergence](../../evidence/convergence-c0-backup-20261029/RECEPTION.md). `VALIDATION.json`, `TEST-OUTPUT.txt` et les autres reçus source restent des preuves historiques de #226 ; les résultats réexécutés sont dans le reçu de convergence. Les commandes ci-dessous valident maintenant cette frontière de réception sans remplacer le baseline historique. C0 reste documentaire, tous les périmètres et relations PROPOSED, C2 fermé.

# C0 — réception unique M1 à M6 (CW-UX27-012)

**APPROVED_WITH_CHANGES_BY_CLAUDE** : D-04 approuve la forme avec modifications. Cela n’approuve aucun des nouveaux périmètres ou relations. Tous restent **PROPOSED**, à examiner par Claude dans [SCOPES-SUBMISSION.md](SCOPES-SUBMISSION.md). La [décision originale copiée sans modification](DECISION-CLAUDE-C0-C1.source.md) provient de #209 ; ses liens relatifs gardent leur contexte d’origine.

La branche C0 reste fondée sur son Android historique `d573d71a645661e553c64b207223de9f4dc141ce`. Ce baseline n’est pas remplacé par le code Android qualifié ultérieurement de #209. Aucun fichier runtime n’est modifié. Aucune APK, activation, prescription C5 ou C2.

## Modifications livrées ensemble

- **M1** : trois définitions distinctes pour puissance gestuelle isolée, puissance anaérobie et capacité anaérobie, sans durée inventée.
- **M2** : identifiants historiques conservés ; `skill.<sport_id>` résout les alias historiques (run → running, bike → cycling, swim → swimming, climb → climbing, combat inchangé). `skill.hybrid_transitions` reste transversal. Les extensions du catalogue documentaire sont versionnées, sans changement du moteur. `skill.unmapped:<texte>` est explicitement non qualifiée. Le catalogue Android reste ses neuf sports ; une extension documentaire ne l’active pas.
- **M3** : facette ouverte `modality` pour les capacités `energy.*`, valeurs du catalogue documentaire versionné. Modalité absente = inconnue, jamais toutes les modalités. Aucune course plate ne qualifie nage, vélo, rameur ou trail. Les preuves sont liées au tuple capacité/facettes/périmètre.
- **M4** : 47 objets issus des 23 anciennes chaînes, désormais séparés par capacité et facettes, avec définition, conditions, protocoles, statut et relations explicites. Une relation `adapts_to` candidate est justifiée et limitée ; zéro relation approuvée. Les références sources anciennes sont conservées dans une table de correspondance multivaluée, sans équivalence. Les 202 regroupements C1 sont archivés et proposés séparément ; **108 restent sans candidat M4** après respect des modalités/disciplines.
- **M5** : `counts_as_method` dérive exclusivement des trois rôles générateurs autorisés, contrôlé dans le schéma, le validateur et le contrat Kotlin. PREPARER, lecteurs, évaluateurs, gardes, placeurs et compositeurs restent non-méthodes. Aucune méthode C5 versionnée ajoutée ; sa future introduction exigera son propre contrat, pas une simple référence de code.
- **M6** : les cinq anciens soutiens qualifiés n’avaient que des fichiers de tests. Ils passent tous à PROXY. Aucun test nommé audité du tuple complet n’est inventé. La forme future impose nom `@Test`, fichier, empreinte du corps, tuple exact, protocoles et pertinence ; elle ne peut être utilisée sans preuve technique auditée. Le registre d’audit actuel ne contient aucune qualification. Les tests négatifs refusent faux noms, corps périmés, mauvais périmètres/facettes/protocoles et déclarations libres.

## Résultat et exhaustivité

**Avant : 2 couvertes / 20 partielles / 20 sans chaîne fiable. Après : 0 / 22 / 20.** [Détail reproductible](BEFORE-AFTER.json). Les 42 capacités et six familles sont conservées ; les dix qualités, 203 exercices, 15 tests, neuf sports et 23 propriétaires restent exhaustifs. Aucun poids, paramètre de récupération, unité, version de protocole, transfert ou fatigue historique n’est réécrit.

[Couverture](COVERAGE.md) · [JSON](COVERAGE.json) · [rattachements](ATTACHMENTS.md) · [périmètres soumis](SCOPES-SUBMISSION.md) · [correspondances C1](C1-MAPPING.md) · [validation](VALIDATION.json).

Dans M4, `associated_protocol_ids` contient les associations, même indirectes. **`protocol_ids` ne contient que les protocoles techniquement qualifiés pour ce même tuple**, car C1 utilise ce champ pour ADAPTÉ après approbation. Une suspension associée à la préhension ne devient pas une mesure de force. Aucune approbation de périmètre n’en découle.

## C1 et limites

Le calculateur exact de #225 (`e917de9b`) charge ce registre sans modification. [Compatibilité en lecture seule](C1-COMPATIBILITY.json) : 200 cas du corpus et 47 sondes structurelles ; aucun CONSTRUIT. Ce n’est ni une réannotation sémantique du corpus, ni une réception C2. Les `unregistered:*` restent HORS_CHAMP ; les rapprochements proposés ne remplacent pas `requiredScopes` automatiquement. Les archétypes et méthodes documentaires #230/#227 restent hors C0.

Avant tout sceau meilleur : Claude doit examiner définitions, conditions et relations ; les protocoles doivent être comparables dans leur contexte ; les tests nommés doivent démontrer le périmètre du solveur. Les inconnues de terrain, charge, modalité ou population ne sont pas des jokers. L’extension ou l’approbation ultérieure nécessitera une nouvelle version et un nouveau reçu. Le schéma actuel interdit toute approbation forgée.

## Reproduire

```sh
python3 -m pip install -r tools/le_chemin_c0/requirements.txt
python3 tools/le_chemin_c0/report.py --write
python3 tools/le_chemin_c0/report.py --check
python3 -m unittest discover -s tools/le_chemin_c0 -p 'test_*.py'
python3 tools/le_chemin_c0/check_c1.py --check
python3 tools/le_chemin_c0/compile_contract.py --gradle-user-home <cache-Gradle-existant> --java <java-17>
```

Un clone contenant le baseline D, la proposition initiale ab790926 et C1 e917de9b est requis. Le compilateur Kotlin 2.4.20 existant compile uniquement le contrat détaché hors sources Gradle. `runtime_enabled=false`, `dispatch_enabled=false`, tous les adaptateurs `NOT_IMPLEMENTED`.
