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
if: ${{ success() && needs.preflight.result == 'success' && needs.lint.result == 'success' && needs.tests.result == 'success' && inputs.validation_only == false && inputs.publish_release == false }}
```

Échec, annulation ou job sauté bloque l'assemblage/signature. `validation_only` est un
nouvel input booléen **true par défaut** : changement volontaire de comportement du dispatch.
Une future livraison autorisée exige explicitement false; `publish_release` reste false.
La branche de dispatch reste exclusivement `chatgpt/samsung-health-android-043`.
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

- 26 méthodes unittest : 11 tests de supply chain existants + 15 nouveaux tests (plus leurs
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
3. Premier dispatch : branche Samsung, `source_ref` = nouveau HEAD exact,
   `publish_release=false`, **validation_only=true**, transport SDK officiel habituel.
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
