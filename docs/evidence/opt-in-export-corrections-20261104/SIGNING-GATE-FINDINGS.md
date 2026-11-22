# Exigences réelles de réception / signature — lecture seule

Aucun gate modifié, aucun build lancé. Il n'existe pas une exigence universelle « tout refaire en une invocation locale sur le HEAD documentaire » déduite du commentaire Gradle.

## D20 de test, voie existante réellement documentée

`tools/native-durability/build_d20_candidate.py:120–148` contrôle les reçus preflight de la source exacte, historique complet/scanner, ancien couple admis, AAR officiel, sorties fraîches, puis assemble **seulement** `assembleD20` et `assembleD20AndroidTest`. Il ne lit ni JUnit, ni test-summary, ni compteur skipped, ni reçu de campagne complète. `:66–73` exige checkout propre/SHA exact et, sous GitHub, SHA du workflow identique. `:156–179` signe puis contrôle les deux artefacts et publie `QA_D20_CANDIDATE_ONLY`.

Cette voie est celle de `docs/operations/D20-LINUX-CANDIDATE.md:8–12`, pas le workflow Preview final. Les contrôles installés/UID/marqueur et le supplément KeyInfo/C14/C18/CW076 restent distincts. Aucun de ces scripts de contrôle statique ne transforme un résultat composite en campagne physique ou ne réclame une campagne JUnit complète « zéro skip » pour signer D20. Donc **pas de justification de refaire une heure de full local pour la seule signature D20** sur cette base.

## Preview privée finale, workflow CI actif

`.github/workflows/build-preview.yml:368–382` lance une campagne **neuf modules non filtrée** avec `ci_gradle_watch.py --mode full`, puis `health_gate_report.py` sur les sorties JUnit courantes (pas `--results-dir`) et `preview_test_receipt.py export`.

- `tools/health_gate_report.py:15–28` exige des XML présents pour chacun des neuf modules et zéro failures/errors/skipped.
- `tools/preview_test_receipt.py:18–36` exige scope full, SHA GitHub, **même runId et runAttempt**, source propre, neuf modules non vides, zéro failures/errors/skipped.
- `:50–57` exige aussi l'observation originale du run full : cause success, exitCode 0, aucune interruption, aucun test inachevé/premier échec, même SHA/run/attempt.
- Workflow `:384–396` conserve les rapports originaux/XML/observations comme artefacts du job tests. Le job signature consomme le résumé validé, sans recopier les XML comme substitut à une campagne.
- Workflow `:524–525` dépend du succès preflight+lint+tests ; `:605–607` importe le reçu du **même run avant accès à la clé** ; `:639–648` assemble Preview ensuite.
- `tools/check_preview_pipeline.py:58–72` verrouille cette structure : pas `--tests` dans le job full, diagnostic sans attestation, export/import du reçu avant clé. Ce n'est pas seulement un commentaire.
- `verify_private_final_review.py:23–33,75–91` exige par ailleurs le vrai visa final privé Claude et un code inchangé après le SHA visé (seul son reçu peut suivre). Un succès de tests ne remplace pas ce visa.

Un composite local explicite et honnête n'est **pas** le reçu full de ce workflow et ne peut pas être renommé comme tel. Mais une nouvelle consolidation locale, même entièrement verte, ne satisferait pas non plus par elle-même la provenance GitHub runId/attempt de la signature CI. Si cette voie finale est utilisée, elle exécutera sa propre campagne conforme au moment approprié. Il n'est donc pas démontré qu'un **rejeu local supplémentaire maintenant** soit requis, en plus du futur gate CI.

Point concret pour ce futur gate : le workflow courant ne définit pas `CANDIDATE3D_DIR`, `EMPTY_TOUR` ni `GRID_TOUR`. Les defaults AUDIT_DIR/CAPTURES_DIR ajoutés dans `app-ui/build.gradle.kts:37–44` ne sont pas les opt-ins de ces six cas. Sans configuration explicite de ces opt-ins dans la campagne finale réellement lancée, les six restent skipped et le résumé est refusé. Aucun changement proposé/appliqué ici.

## Autres outils : ne pas confondre portée

`health_gate_report.py:40` propose explicitement `--results-dir` pour des **JUnit locaux fusionnés**. Ce helper permet un rapport local composite ; il ne supprime ni l'observation originale full ni la provenance run/attempt exigées par `preview_test_receipt.py` et le workflow réel.

`tools/package_delivery.py:44–50` est un autre packager existant : reçu `current-build/build-result.json` exit0, tâches complètes engine-core/connectors/app-ui + assemblePreview/lintPreview/toolingInventory, strict et **aucun --tests/-x/rewriting** ; `:65–74` lie le contenu source au hash de build ; `:77–87` lit les XML originaux courants de ces trois modules et refuse les skips ; `:60–64` exige aussi les tests sécurité sans skip. Il n'a pas le même contrat neuf modules/même GitHub run/attempt. Il n'est pas invoqué par le workflow Preview actuel (recherche des invocations). Ce n'est pas une voie de remplacement pour contourner le gate Preview CI ou la décision finale Claude.

Le runner hôte `/workspace/qualification-consolidated-final/run.py` lance ses neuf modules et garde ses preuves/source/exit, mais n'appelle pas `preview_test_receipt.py` et n'est pas lui-même le reçu de signature CI. Les six acquisitions ciblées peuvent compléter honnêtement la preuve hôte par agrégation disjointe, sous contrôle d'identité/entrées ; elles ne réécrivent pas son full original et ne satisfont pas automatiquement les gates de livraison décrits ci-dessus.
