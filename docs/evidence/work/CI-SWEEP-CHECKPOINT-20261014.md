# Work — checkpoint CI sweep, 14 octobre 2026

## Mission et livraison
Mandat exclusif CI : préparer un inventaire borné des échecs Samsung, sans signature, puis appliquer l'instrumentation après les corrections audio et GPX de Cursor. Aucun développement Android fonctionnel, aucune fusion Samsung/main, aucun secret modifié.

Instrumentation publiée : 80da3a41eac825df79e3fbb4cf10bf29d2d67ebb, PR https://github.com/paulhug/programme-sport/pull/57.
Candidate après GPX : cde48cade618bd83a97ebff5469e718daaf4f3ea, branche work/samsung-diagnostic-sweep-candidate-20261013.
Parent unique vérifié lors de publication : 2999ef7bcb55cc2cf87c6e1de9aa64d24e2c9f09, fusion de la PR Cursor #59.
Lien candidate : https://github.com/paulhug/programme-sport/commit/cde48cade618bd83a97ebff5469e718daaf4f3ea

## Produit réel et fichiers
Les sept fichiers de la candidate sont identiques aux blobs du commit d'instrumentation :
- .github/workflows/build-preview.yml
- tools/check_preview_pipeline.py
- tools/ci-test-observer.gradle
- tools/ci_gradle_watch.py
- tools/ci_sweep_report.py
- tools/test_ci_sweep.py
- docs/ci/SAMSUNG-SWEEP-20261013.md

Contrat CI : diagnostic=sweep, neuf modules sans filtre, failFast=false uniquement en sweep, ignoreFailures=false, --continue, événements début/fin et rapports XML existants conservés. Inventaire JSON/Markdown regroupé par famille ; échecs, tests inachevés et modules sans début explicités, tests jamais découverts inconnus après interruption.
Contrat livraison inchangé : gate standard failFast=true ; diagnostic ne produit aucun reçu complet, ne donne accès à aucun secret de signature et ne peut assembler/signature une APK. Provenance source/workflow, historique, exceptions exactes et SDK officiel inchangés.
Bornes : Gradle48 min, tâche Test40 min, test actif300 s, job55 min ; preflight10 min et résumé5 min. Une perte brutale de runner peut empêcher l'upload.

## Vérifications réellement exécutées lors de préparation
Snapshot CI contrôlé contre les fichiers GitHub, parent unique et diff de sept fichiers vérifiés via GitHub.
Commandes exécutées :
- python3 -m unittest discover -s tools -p 'test_ci_*.py' : 38 tests réussis.
- python3 tools/check_ci_supply_chain.py : 13 workflows, findings=[].
- python3 tools/check_workflow_refs.py : 13 workflows, OK.
- python3 tools/check_workflow_self_trigger.py : 13 workflows, OK.
- YAML chargé avec PyYAML (on conservé comme clé), jsonschema.validate avec schéma GitHub Actions SchemaStore : OK.
- bash -n sur chacun des 46 blocs run du workflow : OK.
Les tests Python comprennent des sous-processus et signaux réels, l'arrêt borné, le refus de reçu sweep et le refus d'une candidate périmée ou modifiant le produit. Ils ne constituent pas des tests Android.

## Non exécuté et limites
Aucun Gradle/Android exécuté localement : Java17, SDK Android absent. actionlint indisponible ; validation de schéma et shell effectuée à sa place.
Aucun dispatch effectué par Work : le connecteur disponible n'expose pas cette opération. Aucun nouveau verdict de campagne établi par ce checkpoint ; les résultats historiques rapportés par la direction ne sont pas requalifiés ici. Aucun APK créé.

## État revérifié le 14 octobre
La candidate distante est toujours cde48cade618bd83a97ebff5469e718daaf4f3ea.
Samsung a avancé à 3b43c48f62528a20c089274c0d007217730b213f.
La candidate livrée reste une preuve de préparation sur 2999ef7b…, mais elle est désormais périmée pour un nouveau dispatch : sa garde parent/HEAD Samsung la refuserait. Ne pas relancer aveuglément les paramètres de la livraison précédente.

Prêt : instrumentation et préparation contrôlables dans GitHub.
À vérifier : résultats du dernier run réellement exécuté sur cette candidate, si la direction l'a lancé.
Bloqué pour nouvelle exécution : alignement sur la candidate Samsung voulue et capacité de dispatch.
Dépendances : Cursor pour le SHA produit consolidé et corrections Android ; direction pour arbitrage et lancement ; Work pour CI et lecture des preuves.

## Prochaine action et conservation
La direction retrouve la candidate, choisit le run à examiner ou le nouveau SHA à préparer, puis lance uniquement un diagnostic non signé. Aucun résultat de sweep ne remplace le gate standard complet avant signature.
Ce checkpoint est ajouté à la branche de préparation Work, pas à la candidate : ajouter un commit à celle-ci casserait son parent direct et son allowlist de sept fichiers.
Pour toute nouvelle préparation, reprendre UNIQUEMENT le commit 80da3a41eac825df79e3fbb4cf10bf29d2d67ebb, jamais le HEAD documentaire de la branche de préparation. Cette consigne remplace la résolution dynamique de CI_SHA dans l'ancien guide.
La PR #57 indexe le SHA documentaire et ce chemin. Pas de fusion automatique, nouvelle infrastructure, publication sensible ou re-test Android prétendu.
