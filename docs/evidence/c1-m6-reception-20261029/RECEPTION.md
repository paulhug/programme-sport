# Réception indépendante C1 et preuves techniques M6

**CANDIDAT NON APPROUVÉ**, réception interne sur #209. Base `113079b5ad381051a399ffa9f5827168daf31aef`. Le HEAD final est le commit portant ce dossier, publié sur la convergence. Les empreintes des entrées et les JUnit lient les résultats au code réellement testé ; aucune nouvelle APK.

## Provenance et décision de réception

- C1 #225 : `e917de9b16e2d56d6c8bacb8cc1b5991f5c06984`.
- #235 : `02a564a877c1bf650bccaf195a3b42562f21d14b`, **un seul commit empilé sur e917de9b**, 34 fichiers ajoutés/modifiés. [Delta exact](STACK-DELTA.json).
- C0 #226 : `4b9a99442e4a4a98406ca097a882d9b85ac0419f`, déjà reçu dans #209 ; toutes les données C0 restent identiques. La copie sous `c0-alignment/snapshot-c0-4b9a9944/` est une preuve de source en lecture seule, pas une seconde ontologie active.
- Claude : `9e118f188d91b67e30a3d5c1f2bf785ef6e720ca`, direction et D-01…D-07 / CW-UX27-011/012 préservés. HEAD distants vérifiés avant modification, sources récupérées par Git.

**Travail reçu comme candidat, avec corrections techniques vérifiées.** Réception sélective du sous-arbre C1, de ses deux dossiers de preuves, du test structurel JVM et du seul raccord `sourceSets.test.resources` de #225. Aucun ancien commit Android ou changement runtime de la branche source n'est réimporté. [Inventaire source/reçu avec SHA-256](RECEIVED-FILES.json).

Sur les 90 fichiers source examinés, **81 sont reçus et neuf laissés hors réception**. Les 34 fichiers du delta #235 sont tous reçus. Cinq fichiers reçus sont adaptés : calculateur, évaluateur/self-test, rapport SELFTEST généré, README de statut et métadonnées du test JVM. Ajouts de réception : huit tests de contrat indépendants, trois tests Kotlin M6, statut candidat explicite, contexte de frontière C0 et outils/rapports de réception. Aucun registre C0 n'est modifié, aucun soutien n'est promu.

**Refus sélectif documenté** : `_rows.tsv` contient des sceaux CONSTRUIT/ADAPTE manuscrits ; `_part_header.py` écrit encore expectedSeal et `generate_corpus.py` assemble cet ancien format. Ses données/helpers et les quatre scripts historiques de migration ne sont pas nécessaires à `validate_corpus`, `replay`, au juge ni au test Kotlin. Ces neuf fichiers restent sur les branches sources avec leurs empreintes dans [REFUSED-FILES.json](REFUSED-FILES.json), sans suppression amont. Le corpus JSONL/manifest validé et les rapports historiques de sa migration sont conservés. Aucune assertion n'est retirée ; les validateurs et tests C1 sont rejoués après cette sélection.

## Contrôle C1 sur les données réelles

**583 exigences** : identité, capacité, facettes, périmètre original, présence de justification et références contrôlés ligne par ligne. Les **27 ALIGNE / 35 A_REVOIR / 521 NON_ENREGISTRE** sont les statuts **candidats de GrokBot**, pas 27 décisions de Claude. Les 202 regroupements antérieurs et les six discriminants sont contrôlés par le validateur source ; le [registre indépendant par exigence](REVIEW-PER-REQUIREMENT.jsonl) garde ses réserves sans modifier les annotations.

`ambitions.jsonl`, `adverses.jsonl` et `manifest.json` sont identiques à #225 et #235. Les 583 `requiredScopes` restent **unregistered**. Pas de migration, changement de capacité ou perte de distinction. Les classifications « offre seulement », les propositions P-* et CL-* du rapport GrokBot restent soumises à Claude.

Réserves indépendantes prioritaires :

- **12 candidats ALIGNE** de course plate ne déclarent pas le terrain plat dans la phrase. « Asphalte » (155) décrit une surface, pas sa pente. Les 11 autres avaient déjà une hypothèse d'archétype signalée par GrokBot. Aucune de ces hypothèses ne devient un fait.
- **Six candidats ALIGNE** (001, 006, 009, 014, 080, 170) portent une distance annotée différente du protocole mentionné : par exemple C1 42 195 m contre `run_42k` 42 000 m ; C1 21 100 m contre `run_21k` 21 000 m. Ce sont des comparaisons entre les deux données versionnées, pas des chiffres officiels ajoutés. Aucune équivalence, correction de cible ou modification de protocole n'est appliquée.
- La modalité énergétique manque sur 029#0 ; elle est inconnue des deux côtés, pas universelle. Le libellé de cible Cooper 099 reste ambigu entre temps et distance sur durée fixée. La répartition du relais 131 reste une hypothèse. Les conditions nulles (dont charge) ne prouvent ni permission générale ni exclusion explicitement définie.

Le [contrôle indépendant](C1-INDEPENDENT-REVIEW.json) charge **les registres de la convergence**, compare leurs empreintes et exécute 200 ambitions dans chacune de trois passes : corpus original, substitutions candidates ALIGNE en mémoire, ALIGNE+A_REVOIR en mémoire. **200 HORS_CHAMP dans chaque passe**, zéro CONSTRUIT. Les substitutions diagnostiques ne sont jamais sauvegardées dans le corpus ; les 47 scopes restent PROPOSED et l'audit de qualification reste vide. [Détail des trois rejeux](ACTUAL-C0-REPLAYS.json).

## Défauts techniques reproduits et corrigés

Sur des copies **SYNTHETIC-DERIVED en mémoire**, #235 renvoyait ADAPTE pour une cible FIELD demandée avec `energy.threshold` ou `modality=swim` alors que la cible réelle était aerobic_base/run : la branche `adapts_to` remplaçait le tuple demandé par celui du donneur avant de vérifier la cible. Le calculateur contrôle désormais le tuple cible avant toute relation. La vraie adaptation sur le bon tuple reste ADAPTE dans la sonde ; aucun transfert produit n'est approuvé.

Un solveur étiqueté `FUTURE_VERSIONED_METHOD` obtenait aussi ADAPTE sans contrat de méthode future. Ce rôle anticipé est retiré des admissions : les trois rôles M5 actuels restent seuls utilisables. Une méthode future attend son propre contrat.

Enfin, le self-test exigeait toujours `real is None` dans son résultat final, malgré un commentaire tolérant M4 présent : il était rouge sur la convergence. Il vérifie maintenant le refus conservateur d'une exigence unregistered dans les deux contextes (registre absent/présent) et annonce honnêtement la présence documentaire de M4.

Le test JVM source publiait `m4Published=false` et `semanticQualified=true` sans examiner M4. Ses métadonnées deviennent `m4InspectedByThisStructuralTest=false`, `semanticCandidateOnly=true`, `approval=NONE`. **Aucune assertion de corpus n'est changée.**

Les **35 attentes synthétiques source sont intactes et passent**. Les **sept divergences e917de9b→#235** sont reproduites indépendamment : six faux CONSTRUIT supprimés et une adaptation approuvée synthétique auparavant manquée. [Comparaison exacte](35-SCENARIOS-OLD-RECEIVED.json). Les sondes supplémentaires refusent nom de fichier seul, test hors audit, corps périmé, protocole/périmètre/facette incorrects et test inexistant, avec un contrôle positif pour éviter un refus systématique.

## Audit des cinq soutiens M6

[Matrice complète](M6-AUDIT.md) · [JSON détaillé](M6-AUDIT.json) · [12 segments exacts inspectés](M6-TEST-BODIES.md).

Chaque preuve donne solveur/capacité/facettes/scope, protocole réellement exercé, classe et test exacts, chemin, empreinte du fichier et du segment contractuel, conditions couvertes/non couvertes et besoin de contre-épreuve. Les **12 tests nommés ont tous réellement été exécutés** dans la sélection JVM finale.

| Soutien | Conclusion sur le périmètre proposé |
|---|---|
| legacy.running_programs | **Partielle** : référence propre standardisée, terrain plat déclaré dans la fixture, doses distinctes et cible future sans effet sur la dose. Portée de population/conditions et admission restent ouvertes. |
| legacy.run_on_demand | **Insuffisante pour flat_running_performance** : les tests nommés utilisent effectivement Luc Léger, même si l'objectif porte une métrique 5 km. Ne pas confondre objectif et protocole de référence. |
| legacy.grip_programs | **Partielle** : 44 s → 22 s au poids du corps, tentative discordante refusée. Nouveau test : référence récente éligible plutôt qu'ancien meilleur score ou référence récente invalide ; frontière 28 jours et mauvais protocole refusés. |
| legacy.hyrox_programs | **Partielle** : plan non nul, alternance course/stations, allures, blocs et gardes. Aucun protocole qualifié de transition ni équivalence avec compétition officielle. |
| legacy.brick_programs | **Partielle après contre-épreuves** : l'ancien test `if (tri.plan != null)` était insuffisant seul. Deux nouveaux tests exigent plans/sessions non nuls, ordre triathlon et swimrun, phases distinctes, transitions adjacentes à durée inconnue et refus d'une discipline inconnue. Aucun protocole de transition qualifié. |

Les preuves de comportement de code recevables ne deviennent pas une qualification de tout le périmètre. Le nouveau fichier M6 n'est pas ajouté silencieusement aux `qualification_test_paths`. **technical_qualifications reste vide, les cinq soutiens restent PROXY**, tous les scopes et la relation candidate restent PROPOSED. Aucune prescription ou règle de moteur modifiée pour fabriquer une preuve.

## Validations exécutées

| Validation | Résultat final |
|---|---|
| C0 Python, dont frontière refusant du code applicatif non suivi par Git | **73 tests**, zéro échec/erreur/ignoré |
| C1 formats réels, rapport et refus des corruptions | **12 tests**, zéro échec/erreur/ignoré |
| Contrats indépendants cible/M5/M6 et présence de C0 | **8 tests**, zéro échec/erreur/ignoré ; sept variantes de falsification M6 en sous-cas |
| Scénarios source de calcul de sceau | **35/35**, sept anciennes divergences reproduites |
| JVM : cinq solveurs, contre-épreuves et corpus structurel | **59 tests**, zéro échec/erreur/ignoré dans la sélection consolidée finale |
| Corpus / alignement | 200 ambitions, 40 adverses, 583 exigences, références et empreintes valides |
| Rejeux sur C0 réel | Trois passes de 200, toutes HORS_CHAMP |
| Rapports C0, revue C1 et audit M6 | `--check` réussis ; reconstruction déterministe et test C0 des deux dossiers indépendants |

La première sélection JVM avait **59 cas / un échec** : le raccord de ressources de test de #225 n'avait pas encore été reçu, d'où NPE dans `resourceLines`. Il est reçu exactement et uniquement dans les ressources de test. La sélection finale complète ci-dessus passe après ce raccord et le renforcement du test grip. [Échec initial conservé](INITIAL-JVM.txt) · [campagne finale](JVM-FINAL.txt) · JUnit `junit-initial/` et `junit-final/` · [entrées JVM](JVM-INPUTS.json) · [reçu machine](VALIDATION.json).

Gradle 9.6.0, JDK 17, dépendances vérifiées strictement. Les 59 cas finaux sont exécutés depuis `/workspace/programme-sport`, la vraie convergence. La première sélection utilisait un snapshot isolé des mêmes sources. Les autres tests Kotlin sont compilés, **pas déclarés exécutés**. Aucun test Android ou campagne historique de sauvegarde/clavier relancé : leurs fichiers runtime sont identiques à la base 113079b5. Aucun nouvel APK ou essai Galaxy/SQLCipher revendiqué.

Tous les arbres `src/main` restent identiques à 113079b5 ; les seules modifications Gradle sont dans `sourceSets.test.resources`. Le garde C0 compare maintenant cette réception à 113079b5 via `C1-M6-RECEPTION-CONTEXT.json`, sans réécrire la provenance historique D ni le reçu précédent de sauvegarde. Les espaces/saut de ligne finaux des fichiers sources ou des preuves brutes sont conservés.

## Reproduire

Clone avec les sources SHA indiquées, environnement Python de `tools/le_chemin_c0/requirements.txt`, Gradle/JDK 17 existants :

```sh
python3 tools/assistant-bench/corpus/chemin-c1/validate_corpus.py
python3 tools/assistant-bench/corpus/chemin-c1/c0-alignment/validate_alignment.py
python3 tools/assistant-bench/corpus/chemin-c1/c0-alignment/test_c0_alignment.py
python3 tools/assistant-bench/corpus/chemin-c1/c0-alignment/test_reception_contract.py
python3 tools/assistant-bench/corpus/chemin-c1/evaluate_semantic.py --self-test --report /tmp/c1-selftest.json
python3 tools/assistant-bench/corpus/chemin-c1/replay.py /tmp/c1-replay
python3 tools/le_chemin_c0/review_c1.py --check
python3 tools/le_chemin_c0/audit_m6.py --check
python3 tools/le_chemin_c0/report.py --check
python3 -m unittest discover -s tools/le_chemin_c0 -p 'test_*.py'
./gradlew :engine-core:test --tests '*CheminC1CorpusReplayTest' \
  --tests '*M6ExistingSolversEvidenceTest' --tests '*RunningProgramsTest' \
  --tests '*RunSessionsOnDemandTest' --tests '*SportConsolidationTest' \
  --tests '*SportReceptionLoopTest' --tests '*HyroxProgramsTest' \
  --max-workers=2 --dependency-verification=strict --no-daemon --console=plain
```

`audit_m6.py --write` et `review_c1.py --write` régénèrent uniquement les observations documentaires. Le self-test sémantique régénère ses fixtures de contrôle, jamais les JSONL du corpus. Les SHA-256 des corps suivent exactement le contrat M6 existant (segment @Test→@Test suivant ou fin du fichier), et le hash du fichier conserve le contexte et les helpers.

## Questions laissées à Claude

1. Quels objets des 47 périmètres M4 et quelle décision sur l'unique `adapts_to` course plate→proxy terrain ? Aucune approbation donnée par ce lot.
2. Les 27 ALIGNE et 35 A_REVOIR peuvent-ils être retenus après examen de leurs conditions, notamment terrain non déclaré, distances C1/protocoles distinctes, relais, modalités manquantes et Cooper ? Les 521 sans périmètre et les propositions P-*/CL-* restent candidats.
3. Faut-il revoir le rattachement de `legacy.run_on_demand` au temps sur distance, au vu de sa référence Luc Léger effectivement testée ? Les prescriptions existantes restent intactes.
4. Quelles conditions de comparabilité de prise/barre/population et quels futurs protocoles de transition rendent les preuves M6 suffisamment bornées ? Le test grip et les deux nouveaux tests brick ne les inventent pas.

**C0 reste documentaire ; C1 est candidat non approuvé ; C2 fermé.** Runtime/dispatch false, adaptateurs NOT_IMPLEMENTED. Les corpus et registres existants sont préservés ; aucune nouvelle interface Ambition, méthode C5, programme préfabriqué, permission, clé, signature, schéma, APK utilisateur, fusion main ou modification de branche Claude/GrokBot. Les conditions d'ouverture de C2 ne sont pas déclarées réunies.
