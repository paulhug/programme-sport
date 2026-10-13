# Sweep ponctuel Samsung — inventaire, jamais validation de livraison

## Candidate et périmètre

Préparation sur `4102e0cc4d0bfcfd35027173b2bf06eba9ef95fb`. Au moment de la préparation, le correctif audio de Cursor n'est pas encore publié sur Samsung. Ne pas lancer cette ancienne candidate à sa place. Aucun fichier Android, assertion, secret, certificat, identité ou exception de sécurité n'est changé.

Sept fichiers CI/documentation seulement : build-preview.yml, ci-test-observer.gradle, ci_gradle_watch.py, check_preview_pipeline.py, ci_sweep_report.py, test_ci_sweep.py et ce document. Pas de nouveau workflow, action, cache ni service. Les contrôles d'historique et les 15 exceptions exactes restent ceux du dépôt. Le transport du SDK Samsung officiel 1.1.0 reste prepare_samsung_ci_sdk.py, empreinte obligatoire, blob privé éprouvé `cc5663cca21cae8b2acf1f0558b98d3bb574bbb8`. Aucun AAR, cache Gradle ou contenu SDK dans les chemins d'artefacts.

## Exécution et limites

`diagnostic=sweep` réutilise preflight puis une seule entrée de la matrice diagnostic existante. Les neuf tâches sont celles du gate : domain-model, engine-core, content, experience-2027, exercise-visual-2027, editorial-2027 (`test`), connectors, data-local et app-ui (`testDebugUnitTest`). Ce sont les variantes du gate réel ; aucune substitution par un validateur Debug sans SDK.

Dans ce seul mode : failFast=false, ignoreFailures=false, Gradle --continue. Un échec ordinaire reste rouge mais n'interrompt plus les autres tests ou les tâches indépendantes. Les tâches dépendantes d'une compilation échouée ne peuvent pas être exécutées. Aucune relance automatique. Pas de filtre --tests. Le gate normal garde failFast=true, ignoreFailures=false, sa garde d'arrêt après échec, son reçu complet et son Lint Preview obligatoire. Les modes ciblés coach/editorial/both gardent leurs budgets.

Budget sweep : Gradle 48 minutes incluant compilation ; tâche Test au maximum 40 minutes ; test actif au maximum 300 secondes ; terminaison SIGTERM puis SIGKILL après 10 secondes (drainage borné 2 secondes). Job diagnostic : 55 minutes incluant installation et upload ; preflight : 10 minutes ; résumé : 5 minutes. Maximum 70 minutes hors attente de runners. En cas de vrai blocage, le processus est interrompu : le reste est déclaré non observé, jamais vert. Un test légitimement supérieur à cinq minutes sera classé comme interruption à investiguer. Pas d'installation locale Android longue.

Rapports `always()` : XML déjà écrits, HTML de tests, journal directement flushé par tâche, copie des événements stdout, gradle.log, result.json, inventory.json et inventory.md. Le JSON conserve tous les échecs observés, classe/méthode, module, messages, exceptions, traces et chemins XML. Le regroupement Audio/Santé/Éditorial/Outdoor/Coach est une aide de tri, pas une attribution définitive de cause. Les étapes Gradle échouées sont classées compilation/Lint/test/environnement ; le premier échec et l'interruption restent deux informations distinctes.

Compter les tests exécutés par les événements SUCCESS/FAILURE ; SKIPPED séparément. Les nombres JUnit et événements se recouvrent : ne pas les additionner. Les tests commencés sans fin et modules sans début sont listés. Après interruption, les méthodes jamais découvertes sont inconnues : aucune liste exhaustive fictive. Les XML incomplets restent conservés et signalés. Une annulation externe brutale, panne de runner ou timeout du job peut empêcher la dernière génération ou l'upload ; always() ne garantit pas la survie à une perte de machine.

## Isolation de la signature et provenance

Sweep impose validation_only=true, publish_release=false. Lint, tests complets et build-preview sont exclus par diagnostic != none ; le job diagnostic ne contient ni secret de signature, ni assemblePreview, ni reçu de gate. Le reçu existant rejette scope=sweep même avec neuf modules verts. gateComplete=false dans les observations.

Checkout exact GITHUB_SHA, source_ref identique, workflow_sha identique et workflow_ref lié au chemin/branche : contrôles inchangés. Sweep est autorisé seulement sur les deux branches Work nommées ci-dessous. Son commit doit avoir pour parent direct le HEAD Samsung extrait par checkout ; le diff doit être limité aux sept fichiers précités. Toute candidate obsolète ou contenant une modification produit est refusée avant le SDK. La branche Samsung n'est jamais modifiée par ce protocole.

## Premier lancement manuel après publication audio par Cursor

Le connecteur de cette session permet lecture/PR/commits mais n'expose pas workflow_dispatch. Aucun run n'a été déclenché par Work. Dans un clone authentifié, propre, après avoir reçu de Cursor le SHA Samsung contenant son correctif audio :

```bash
set -euo pipefail
# Remplacer cette valeur par le SHA audio confirmé par Cursor, jamais par une supposition.
AUDIO_SHA='SHA_40_CARACTERES_CONFIRME_PAR_CURSOR'
test -z "$(git status --porcelain)"
git fetch origin chatgpt/samsung-health-android-043 work/samsung-diagnostic-sweep-20261013
SAM_SHA="$(git rev-parse origin/chatgpt/samsung-health-android-043)"
test "$SAM_SHA" = "$AUDIO_SHA"
CI_SHA="$(git rev-parse origin/work/samsung-diagnostic-sweep-20261013)"
git show --stat "$SAM_SHA"
git switch -c work/samsung-diagnostic-sweep-candidate-20261013 "$SAM_SHA"
# Un seul commit d'instrumentation sur la base audio, aucune fusion produit.
git cherry-pick "$CI_SHA"
CANDIDATE_SHA="$(git rev-parse HEAD)"
test "$(git rev-parse HEAD^)" = "$SAM_SHA"
git diff --stat "$SAM_SHA" HEAD
python3 -m unittest discover -s tools -p 'test_ci_*.py'
python3 tools/check_ci_supply_chain.py
python3 tools/check_workflow_refs.py
python3 tools/check_workflow_self_trigger.py
git push origin HEAD:refs/heads/work/samsung-diagnostic-sweep-candidate-20261013
gh workflow run build-preview.yml --repo paulhug/programme-sport \
  --ref work/samsung-diagnostic-sweep-candidate-20261013 \
  -f source_ref="$CANDIDATE_SHA" -f diagnostic=sweep \
  -f validation_only=true -f publish_release=false \
  -f samsung_sdk_blob_sha=cc5663cca21cae8b2acf1f0558b98d3bb574bbb8
gh run list --repo paulhug/programme-sport --workflow build-preview.yml \
  --branch work/samsung-diagnostic-sweep-candidate-20261013 --limit 1
```

Ne pas utiliser `git switch -C`, reset, force-push ou accepter automatiquement un conflit. Si la candidate existe déjà, examiner son SHA et sa provenance ; aucune réécriture de branche. Dans l'interface Actions, mêmes valeurs, branche candidate et son SHA exact dans source_ref. Consigner URL du run, candidate SHA et parent Samsung avant d'interpréter les résultats. Si GitHub ne permet pas le dispatch d'une version sur cette branche, demander à la direction l'activation autorisée ; ne pas déplacer le workflow sur main ni lancer la recette signée.

## Preuves locales, résultats historiques et suite

38 tests Python de configuration/observation exécutés sur le snapshot CI : succès. Tests subprocess réels : fail-fast conservé, sweep tolère des échecs ordinaires mais reste rouge, blocage actif, budget global, compilation/Lint distincts, reçu sweep rejeté, diff produit et base périmée refusés. YAML validé avec schéma GitHub Actions SchemaStore et bash -n des 46 blocs shell. Contrôles supply-chain, références et auto-déclenchements : 13 workflows, aucune anomalie. Pas d'actionlint disponible. Pas d'exécution Gradle/Android locale : Java17 seulement, SDK absent. Le premier run sweep doit encore qualifier l'init Groovy sur Java21 réel.

Dernière preuve distante lue : run78 https://github.com/paulhug/programme-sport/actions/runs/38458685239 sur 4102e0c. Neuf débuts de tâches, 2 757 événements SUCCESS, un FAILURE, un SKIPPED (2 758 exécutés observés). Unique échec observé : app-ui, ShuttleAudioTest.ClosingDuringAsynchronousPreparationCancelsItAndCannotStartLater, IllegalStateException « Check failed » dans ShuttleAudio.kt:82. Piste : cycle fermeture/préparation asynchrone, responsabilité Cursor ; ce document ne prétend pas corriger ni confirmer son futur correctif. Lint vert, signature sautée. Ces nombres historiques ne sont pas les résultats d'un sweep et ne prouvent pas l'exhaustivité du gate arrêté.

Après le sweep : Work regroupe une seule liste par famille avec liens XML, messages et interruptions. Cursor prend les défauts Android/Compose/audio et les tests associés ; les défauts de moteur ou contenu identifiés vont à leur propriétaire via Cursor ; Work prend l'infrastructure, les ressources et la qualité des preuves. Distinguer produit, test et environnement après analyse des traces, sans conclure de la seule couleur rouge. Corriger ensemble les défauts identifiés puis nouveau gate standard complet : la direction décide seule le lancement signé.

Retour arrière : ne pas intégrer cette branche temporaire, ou revert du seul commit CI si adopté. Les fichiers fonctionnels ne changent pas. Retirer les branches diagnostiques après exploitation selon décision de la direction. Aucune preuve du sweep ne peut être réutilisée comme reçu de livraison.
