# Prévalidation Samsung avant signature — proposition à intégrer par Cursor

Base : `04ca52216f9bac8c489bd5c3de060ec1cd96a0d5`.
PR Lint #52 indépendante : intégrer également son correctif. Ce lot ne change aucun Kotlin,
SDK, secret, exception de sécurité, versionCode, applicationId ou certificat.

## Architecture

Un seul workflow existant modifié : `.github/workflows/build-preview.yml`.

| Job | Dépendances | Rôle |
|---|---|---|
| preflight | aucune | Ref/Release, provenance, sécurité historique, SDK officiel, contrôles statiques existants |
| lint | preflight | Android `:app-ui:lintPreview`, sans assemblage et sans clé |
| tests | preflight | Neuf modules complets JVM/Robolectric, sans assemblage signé ni clé |
| diagnostic | preflight | Une ou deux classes isolées, runners parallèles, aucune preuve de gate |
| build-preview | preflight, lint, tests | Réaudit, preuve des tests, assemblage Preview, signature historique et audits APK |
| summary | tous, always() | Tableau de résultats, aucun faux succès de livraison |

Lint/tests utilisent des runners isolés et peuvent s'exécuter en parallèle. Pas de matrice
fail-fast : un échec Lint ne masque pas le résultat des tests. Chaque runner de travail
vérifie son checkout complet, le SHA workflow/source, l'historique et l'AAR officiel avant
Gradle. La répétition explicite de ces étapes évite une nouvelle action composite ou un
workflow réutilisable privilégié. Coût : quatre audits et quatre transports SDK, trois
compilations froides possibles; aucune promesse de durée absolue. Lint peut donc encore
prendre du temps, mais n'attend plus toute la campagne de tests pour commencer.

## Passage à la signature

Condition exacte du job `build-preview` :

```yaml
needs: [preflight, lint, tests]
if: ${{ success() && needs.preflight.result == 'success' && needs.lint.result == 'success' && needs.tests.result == 'success' && inputs.validation_only == false && inputs.publish_release == false && inputs.diagnostic == 'none' }}
```

Échec, annulation ou job sauté bloque l'assemblage/signature. `validation_only` est un
nouvel input booléen **true par défaut** : changement volontaire de comportement du dispatch.
Une future livraison autorisée exige explicitement false; `publish_release` reste false.
Le gate complet et la signature restent exclusivement sur `chatgpt/samsung-health-android-043`.
Le diagnostic seul autorise aussi `work/samsung-preview-prevalidation-20261013`, avec
`validation_only=true` imposé; toute autre branche est refusée.
`source_ref` doit résoudre au même SHA que `github.sha`, le checkout et `github.workflow_sha`.
Le chemin/ref du workflow est également contrôlé. Une branche mobile n'est pas relue comme
source différente au milieu du run : tous les checkouts utilisent le SHA immuable du run.

Les références aux secrets SPORT_PREVIEW_* et le keystore restent dans le seul job signé.
L'URL privée du SDK et le token de lecture GitHub sont uniquement injectés au pas SDK;
ils ne sont pas des secrets de signature. L'AAR est contrôlé à chaque récupération par
le script existant, puis effacé. Aucun artefact ni cache ne transporte l'AAR ou la clé.
La clé est préparée après import/vérification des preuves et préparation de l'outillage,
puis effacée par always(). Les contrôles certificat, identité, DEX, Samsung, sécurité APK,
provenance et disponibilité de l'artefact privé restent obligatoires.

## Preuves entre jobs

`health_gate_report.py` reste inchangé : neuf modules, aucun failure/error/skipped.
`preview_test_receipt.py` transmet via une sortie de job un petit JSON agrégé lié au
SHA/run/tentative. Le job signé revalide ces champs, tous les modules, les comptes et
l'absence de sources modifiées avant d'accéder à la clé. Sortie vide/supprimée par le
masquage GitHub ou JSON incohérent = refus, jamais un succès implicite.

Le `test-summary.json` de l'artefact signé devient un résumé par module avec identité du
run; les listes détaillées de suites restent dans l'artefact séparé `samsung-tests-*`.
Les rapports Lint sont séparés (`samsung-lint-*`). Leur upload diagnostique peut échouer
sans inverser le verdict des tests : l'étape reste visible; les logs et le résumé sont
conservés dans Actions. L'upload de l'APK, lui, est strictement bloquant. Il ne peut plus
être suivi d'un message de disponibilité si l'upload ou une vérification a échoué.

## Debug n'est pas Preview

`validate-cycle.yml` est volontairement inchangé. Il assemble Debug, contrôle lintDebug,
exécute une liste différente de tâches et ne prépare pas le SDK Samsung officiel. Son
succès ne remplace pas la recette Samsung. Ici la liste historique des neuf tâches est
conservée exactement (y compris testDebugUnitTest, avec les sources Samsung activées),
et Lint porte explicitement sur Preview. Cela ne crée pas une preuve de tests unitaires
Preview, de tests instrumentés ART ou de recette Galaxy.

L'ancien workflow de `chatgpt/samsung-health-integration-043` n'est pas modifié ni réutilisé.
Ne pas relancer le run 38394547578. Il ne reçoit pas les garanties de cette PR.

## Dépendances et caches

Actions épinglées et liste des pins inchangées; wrapper et vérification stricte conservés.
`cache-disabled: true` et `--no-build-cache` restent en place : aucune restauration de cache
partagé de scripts ou de transformations du SDK privé. Les contrôles/15 exceptions exactes
existantes ne sont ni supprimés ni élargis. Aucun changement de dépendance applicative.
Le SDK Android 37.0/build-tools 36.0.0 est préparé comme dans le workflow natif existant.

## Vérifications réellement exécutées

- 41 méthodes unittest : 11 tests de supply chain existants + 30 nouveaux tests (plus leurs
  sous-cas). Mutations de configuration : suppression de gate/module/provenance, fuite de
  secret dans validation, changement de variante Lint; refus de preuves incorrectes.
- Exécution des gardes Bash sur fixtures : branche erronée, Release, workflow SHA/ref.
- `bash -n` sur tous les blocs run du workflow modifié.
- YAML et validation JSON Schema GitHub Workflow (SchemaStore), pour les deux workflows.
- `check_ci_supply_chain.py` : 13 workflows, zéro signalement.
- `check_workflow_refs.py` et `check_workflow_self_trigger.py` : succès sur les 13 workflows.
- Contrôle du diff : aucun espace final introduit.

Ces tests ont utilisé un snapshot local des workflows/scripts concernés récupérés au SHA
ci-dessus, pas un clone complet. L'audit de tout l'historique n'a donc pas été exécuté
localement; il reste obligatoire dans Actions. Java local 17; pas de Java 21/SDK Android
opérationnel identifié : aucun Gradle, Lint Android, test applicatif, build ou signature
exécuté. Actionlint indisponible (téléchargement bloqué); contrôle de syntaxe effectué par
schéma YAML/Actions et Bash, pas par actionlint. Aucun dispatch effectué.

## Contrôle avant activation

1. Cursor revoit le diff, intègre séparément #52, puis cette PR dans Samsung. Pas de cherry-pick
   des modifications dans les branches des développeurs. Adapter uniquement les conflits CI réels.
2. Sur checkout complet, lancer les trois contrôles CI ci-dessus, puis :
   `python3 -m unittest discover -s tools -p 'test_ci_*.py'`.
   Exécuter aussi `actionlint .github/workflows/build-preview.yml` si disponible.
3. Première qualification du gate complet après diagnostic : branche Samsung, `source_ref` = nouveau HEAD exact,
   `publish_release=false`, **validation_only=true**, `diagnostic=none`, transport SDK officiel habituel.
   C'est une qualification sans signature : preflight/lint/tests doivent réussir;
   build-preview doit être skipped et le résumé doit annoncer aucune APK.
4. Vérifier les rapports réels des neuf modules, le total réellement exécuté (pas un nombre
   figé de 1 238), Lint Preview, le SHA et l'absence de secrets de signature dans validation.
5. Une livraison nécessite une autorisation distincte applicable et un dispatch explicite
   avec validation_only=false. Les contrôles sont réexécutés dans ce run; aucun ancien vert
   d'un autre run ou commit n'est accepté pour signer.

## Risques et retour arrière

La parallélisation augmente les minutes-runner et peut subir la file d'attente; elle
réduit le retard de détection, sans promettre une baisse du coût. Le graphe Gradle Lint sans
credentials et le provisionnement SDK restent à éprouver dans le premier run non signé.
Le résumé global informatif peut être vert alors qu'un job est rouge : ce sont les jobs
preflight/lint/tests qui commandent la signature, jamais summary.

Retour arrière : PR de revert du commit CI, revue/intégration par Cursor; conserver #52.
Le revert restaure l'ancien dispatch potentiellement signé par défaut : ne pas relancer
ensuite sans revue des inputs et autorisation. Aucun secret/clé à restaurer, aucune migration
produit. Si la qualification échoue, conserver validation_only=true, corriger la cause
sans retirer de garde ni signer pour tester.


## Actualisation urgente : diagnostic et arrêt après échec

Run examiné : https://github.com/paulhug/programme-sport/actions/runs/38407967314
Job 115332470404. Coach échoue à 14:03:48 UTC (ComposeTimeoutException, setup:62).
Editorial démarre à 14:05:05; timeout de tâche 40 min signalé à 14:40:08. La cause racine
fonctionnelle des tests intermittents n'est pas résolue par cette PR.

Nouveau choix `diagnostic` : `none` (gate complet), `coach`, `editorial`, `both`.
En diagnostic : Lint, gate complet, export de preuve complète et signature sont sautés.
`both` crée deux runners indépendants, un par classe; matrix.fail-fast=false conserve
le résultat de la seconde classe si la première échoue. Ce fail-fast de matrice n'est pas
le failFast Gradle : celui-ci est bien actif dans chaque tâche Test.

`tools/ci-test-observer.gradle`, chargé explicitement par -I dans les campagnes complètes
et diagnostiques, impose failFast=true et ignoreFailures=false sur les tâches Test de tous
les modules. Il ne modifie ni code Android, ni assertions, ni sélection du gate complet,
ni heap/forkEvery existants. En diagnostic seulement, il borne chaque tâche Test à 3 min.
Le succès d'une campagne complète conserve tous ses tests; un arrêt anticipé reste rouge
et ne produit pas de preuve complète. Aucun changement app-ui/build.gradle.kts nécessaire.

Référence de l'API Gradle : https://docs.gradle.org/current/userguide/java_testing.html
(failFast arrête une tâche après échec, les rapports partiels portent sur les tests terminés).
La syntaxe/l'exécution réelle de cet init script sur le Gradle Android du dépôt reste à
qualifier en CI : les tests Python valident sa configuration, pas son exécution Gradle.

Le processus Gradle est supervisé par `tools/ci_gradle_watch.py`. Il ne relance jamais un
test et ne convertit jamais un échec en succès. Il conserve gradle.log, les événements
start/end avec classe/méthode/tâche, result.json avec première erreur, tâche, dernière
observation et tests sans résultat. L'init script écrit aussi un journal JSONL immédiat
par tâche, sans attendre la génération des rapports JUnit. L'upload always() conserve
les fichiers JUnit réellement générés : aucun faux JUnit de réussite n'est reconstruit.

Causes distinctes : assertion-failure, test-timeout (dont Compose), test-failure autre,
test-stalled (délai individuel dépassé, pas une preuve de deadlock), task-timeout,
compilation-failure, lint-failure, gradle-failure-before-lint, command-timeout. Une erreur
initiale reste identifiée même si l'arrêt forcé intervient ensuite : le champ interruption
est séparé. Un exit 0 avec événement d'échec ou test sans fin est refusé.

L'export de preuve exige maintenant une observation full réussie du même SHA/run/tentative,
sans test inachevé, puis le rapport complet des neuf modules. Les preuves portent scope=full;
un reçu diagnostic est refusé à l'import. Le job diagnostic n'a ni sortie de gate ni appel
à health_gate_report/preview_test_receipt. Même validation_only=false ne peut ouvrir la
signature en diagnostic : preflight refuse et la condition signée exige diagnostic=none.

### Premier diagnostic GitHub, avant toute fusion

Ne pas fusionner pour simplement essayer. Workflow existant build-preview.yml, branche
`work/samsung-preview-prevalidation-20261013`, source_ref = HEAD exact de cette PR actualisée.
Inputs : diagnostic=both, validation_only=true, publish_release=false; transport SDK officiel
inchangé (samsung_sdk_blob_sha si nécessaire). Vérifier workflow SHA = source SHA.
Exemple de commande à exécuter par Cursor après revue (NON exécutée par Work) :

```bash
gh workflow run build-preview.yml --repo paulhug/programme-sport \
  --ref work/samsung-preview-prevalidation-20261013 \
  -f source_ref=REMPLACER_PAR_LE_SHA_EXACT_DE_LA_PR \
  -f diagnostic=both -f validation_only=true -f publish_release=false
```

Si le transport officiel existant l'exige, ajouter `-f samsung_sdk_blob_sha=SHA_OFFICIEL_EXISTANT`;
ne pas modifier de secret. Utiliser coach ou editorial pour reprendre uniquement une classe.
Les artefacts samsung-diagnostic-<classe>-<sha>-<run>-<tentative> sont séparés, privés, 3 jours.
Un diagnostic vert ne prouve ni le gate complet ni la résolution des intermittences : après
analyse par Cursor, qualifier diagnostic=none/validation_only=true sur Samsung.

### Budget explicite

| Borne | Diagnostic | Gate complet |
|---|---|---|
| Preflight | 10 min max | 10 min max |
| Job diagnostic par classe | 20 min max, en parallèle si both | Sans objet |
| Commande Gradle diagnostic (compilation incluse) | 12 min max | 48 min max pour la commande complète |
| Tâche Test | 3 min | Timeout historique conservé (40 min app-ui) |
| Test actif sans événement de fin | 120 s | 300 s |
| Après premier échec observé ou timeout de tâche | 30 s de grâce, puis TERM; KILL après 10 s, drainage borné 2 s | Identique |

Donc diagnostic both : plafond de jobs 30 min hors file d'attente, et non deux fois 30 min.
La compilation froide peut consommer l'essentiel des 12 min : result.json indique alors
la dernière tâche; ne pas présenter cela comme un échec de test. Le plafond de 20 min laisse
une réserve pour audit/SDK, upload et nettoyage. Après un rouge observé, l'arrêt de la commande
est borné à environ 42 s supplémentaires (plus ordonnancement), pas 40 min. Les tests locaux
exercent de vrais sous-processus synthétiques bloqués avec délais raccourcis; aucun Android
n'a été exécuté et aucun délai réel Android n'est revendiqué.

Limites : cancellation forcée du runner, panne machine ou quota artefacts peuvent empêcher
l'upload; les événements déjà écrits restent dans les logs tant que GitHub les conserve.
Le superviseur arrête le groupe de processus; le runner éphémère assure ensuite le nettoyage.
Le seuil de test actif peut révéler un cas lent légitime : qualifier la mesure avant tout
ajustement, sans supprimer failFast ni les assertions. Cette PR ne répare pas les deux tests.
