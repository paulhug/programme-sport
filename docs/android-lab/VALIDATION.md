# Réception de l’infrastructure — 25 octobre 2026

Branche technique isolée : `codex/android-shared-lab-20261025`. Base vérifiée local/distant : `ad66e482037a17223ef6211185eb006355047f1a`. Aucun changement sur `claude/ux-refonte-20261025`, les branches graphiques ou la chaîne Preview. Le SHA technique publié portant ce reçu est l’identité à reprendre ; le message de livraison en fournit la valeur complète.

## Contrôles exécutés ici

- Python : `python -m unittest discover -s tools/shared-android-lab -p 'test_*.py' -v` — **16 tests réussis**. Contrôleur exercé avec réponses ADB simulées exclusivement dans les tests unitaires : aucune connexion physique, clé cryptographique, APK ou SDK fictif produit.
- Cas vérifiés : identité exacte, terminal manquant, zéro test, échec/skip/assumption, doublon, mauvais SHA/variante, payload de log exclu, demande injectant une commande, timeout réel d’un sous-processus Python jetable, sélection/partition de classes, rapport JUnit vide/étranger/dupliqué, installation fraîche, absence de permissions/effacement/capture globale, refus d’installation existante, certificat/approbation erronés, certificat Preview interdit, clé hôte ADB absente, téléphone réservé, nettoyage incomplet, arrêt du gate hôte après premier timeout.
- Gradle : `./gradlew --dependency-verification strict :app-ui:compileDebugAndroidTestKotlin` — **réussi**. Sources instrumentées réellement compilées avec les dépendances actuelles ; aucun `assemble`, `validateSigning`, APK, signature ou nouvelle clé. Les tâches `package…Resources` de compilation ne produisent pas une APK signée.
- Configuration Gradle à blanc (`--dry-run`) vérifiée après évaluation de tous les projets : un fork, `forkEvery=1`, fail-fast, `ignoreFailures=false`, timeout 240 s et dossier XML isolé. Correction de l’ordre des scripts : le profil laboratoire est appliqué après l’observateur existant et après le timeout de 40 minutes du module, sans changer leur configuration normale. Aucun test applicatif exécuté par ce contrôle.
- CLI `request` / `plan` et partition hôte `plan --area graphics --shards 2` exercés sans exécution de tests applicatifs.
- Aucune campagne générale JVM/Robolectric, aucun run GitHub, aucun test appareil exécuté.

## Non vérifié et réception propriétaire nécessaire

- PowerShell/ADB sur Windows, pilote USB, `get-devpath` et association RSA du vrai poste.
- Galaxy S21+ Android 15 / One UI 7 : installation, runtime, comportement UI/GPU, collecte des captures propres à Compose et arrêt des processus.
- Certificat debug existant et provenance de deux APK d’essai local : aucun binaire n’a été scellé ni installé ici.
- Variante Samsung authentique : seulement protocole de vérification préparé ; aucun AAR transporté ou compilé pour ce lot.
- Budgets de temps/RAM sur le poste Windows, efficacité réelle du partitionnement et réduction mesurée de durée.
- Automatisation GitHub/service local : analyse seulement, aucune activation.

**État : infrastructure locale préparée et testée hors appareil ; réception Windows/Galaxy à effectuer par le propriétaire.** Les trois scénarios natifs sont compilés, pas déclarés réussis sur téléphone. Aucune équivalence entre ces scénarios courts et le gate complet de livraison.
