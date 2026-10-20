# Checkpoint 55 — prérequis disque et une reprise native bornée

Parent : 988923e77438c3734f5088e7bd7c98cd47cc2b23. Périmètre : environnement du seul runner GitHub jetable ; aucun code du produit ni test Kotlin modifié. Le gate hôte53 poursuit son arbre figé indépendamment.

## Cause de l’arrêt réellement observé

Run39346433040 /job118380046605, SHA988923e7 : les63 tests Python de l’outillage passent, puis l’émulateur s’arrête avant le boot. Dernière phase `EMULATOR_BOOT`, sortie1, catégories **DISK_SPACE_LOW / PANIC_OR_FATAL**. Libre mesuré7730401280octets, seuil technique6442450944octets (6Gio) : le précontrôle était trop optimiste pour ce lancement. Aucun overlay appliqué, aucune compilation des fixtures, aucune instrumentation exécutée. Reçu durable `54-RESULTAT-PREFLIGHT.json` ; aucune conclusion sur la carte tirée de ce refus d’environnement.

## Correction bornée du prérequis

Les deux contrôles disque du banc passent à **8Gio**. Après `sdkmanager`, avant le premier boot, `prepare_runner_space.py` mesure l’espace du checkout et du répertoire temporaire. Si la marge manque, la seule cible admissible est **/usr/share/dotnet**, outillage inutilisé par ce projet Android : aucun projet.csproj/fsproj/vbproj/sln suivi ; aucun appel dotnet/nuget/msbuild dans les réglages Gradle ou le workflow natif. Cette opération est refusée hors `GITHUB_ACTIONS=true` et `RUNNER_ENVIRONMENT=github-hosted`, ainsi qu’en présence d’un lien symbolique dans le chemin cible. Aucun SDK Android, source, clé ou donnée applicative visé.

Commande limitée au runner jetable :

```sh
sudo --preserve-env=GITHUB_ACTIONS,RUNNER_ENVIRONMENT python3 tools/native-durability/prepare_runner_space.py --output build/reports/codex-beta-native/runner-space.json
```

Le reçu donne les octets avant/après et si la cible a été retirée. Si8Gio restent indisponibles sur l’un des deux volumes, le job s’arrête **avant tout boot**. Le nettoyage existant des caches/intermédiaires Gradle conserve les mêmes cibles, outputs/APK et garanties, avec le seuil relevé. Aucune dépendance, version, vérification stricte ou permission Android changée. Le décodeur de refus extrait seulement les quantités «available/need» et leurs unités lorsqu’elles sont présentes, jamais les chemins ou URLs de l’émulateur.

Une seule reprise corrigée de la contre-épreuve54 est lancée. Si la capacité reste insuffisante ou le boot échoue à nouveau, arrêt des répétitions et passation à un environnement plus spacieux ; aucune boucle de réinstallation. Cette reprise reste **diagnostique, non qualifiante**, avec les trois séquences et les six booléens décrits à54.

## Contrôles réellement exécutés

`python3 -m unittest discover -s tools/native-durability -p 'test_*.py'` : **69 tests Python verts**. Nouveaux cas : nettoyage limité sur faible capacité, aucun retrait quand la marge suffit, volume temporaire insuffisant non masqué, poste local/self-hosted refusés, liens refusés, chiffres d’espace sans chemin privé. Le nettoyage réel n’a pas été exécuté dans cette session locale ; seuls des fixtures temporaires ont été utilisées. Contrôles CI/références/auto-déclenchement15workflows verts. Compilation et ART de cette nouvelle reprise à exécuter, pas présumés.

Après résultat : diagnostiquer la condition caméra/projection/marqueur qui reste fausse, puis corriger uniquement le mécanisme établi. Le natif vert3e7e0bb1 ne ferme pas l’intermittence constatée à400f6fb2. Le gate hôte53 doit fournir son propre bilan. Samsung officiel, Galaxy/GPU/GPS réels et Gemma avec poids demeurent ouverts ; plan de jalon48, aucun paquet utilisateur/Preview/Release ou fusion.
