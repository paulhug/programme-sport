> [!IMPORTANT]
> **ATTENTION — `main` est un instantané historique, pas la version actuelle de Programme Sport Experience 2027.**
>
> La source Android de convergence en cours se trouve sur **[`codex/integration-experience-190-20261027`](https://github.com/paulhug/programme-sport/tree/codex/integration-experience-190-20261027)**, suivie par **[PR #209](https://github.com/paulhug/programme-sport/pull/209)**. Vérifier son HEAD avant toute édition.
>
> La branche **`integration/experience-2027`** est la base historique de la PR #209 ; **elle n'est pas automatiquement synchronisée avec son HEAD**. Ne pas démarrer de chantier depuis `main` ou cette base sans vérifier les commits.
>
> **Direction de Claude protégée** : [`claude/ux-entrainement-20261026`](https://github.com/paulhug/programme-sport/tree/claude/ux-entrainement-20261026) et `docs/DIRECTION-CLAUDE.md` sur cette branche. Ne pas réécrire ses branches.
>
> Les PR historiques fermées lors du tri sont **archivées, pas fusionnées**. Leurs commits restent référencés dans GitHub. Aucun changement de code, de signature ou de données par cet avertissement.

# Programme Sport

Application Android native **Kotlin / Jetpack Compose**, moteur déterministe, Room/SQLCipher, **offline/local-first**. Android 14 minimum. Aucun calendrier hebdomadaire imposé, aucune dette après refus/repos, aucune donnée inventée.

**Commencer par [HANDOFF.md](HANDOFF.md).** Dernière bêta publiée : **[0.32.0/code42](https://github.com/paulhug/programme-sport/releases/tag/v0.32.0-beta)**, candidat méga-bêta (~90 %). APK signé avec le certificat historique ; preuves du gate et du build dans [le bilan de livraison](docs/evidence/beta-0.32.json).

## Reprendre sans ancien fil de conversation

1. Lire [HANDOFF.md](HANDOFF.md), [CHANGELOG.md](CHANGELOG.md), [DECISIONS.md](DECISIONS.md) et [KNOWN_ISSUES.md](KNOWN_ISSUES.md).
2. Lire la référence **V1.9.1 finale certifiée** et ses compléments Coach/Android 14 dans [docs/specification](docs/specification/), puis [la couverture](docs/COUVERTURE.md) et [l'architecture/ADR](docs/ARCHITECTURE.md).
3. Choisir le commit/tag explicitement stable dans le HANDOFF. Vérifier les différences avant de changer de branche.
4. Activer les hooks et suivre [le workflow Git](docs/GIT-WORKFLOW.md). `main` conserve l'historique stable antérieur ; le développement Experience 2027 se fait sur la branche de convergence indiquée dans l'avertissement ci-dessus, pas sur `main`.

Le dépôt contient les six modules, ressources, schémas Room, tests, Gradle/verrous/empreintes, scripts, spécifications et preuves textuelles. Les APK vont dans GitHub Releases. Les secrets, keystores, journaux personnels et annexes brutes restent hors Git. Les checkpoints originaux privés sont préservés.

## Construction et validation

Banc épinglé : Gradle 9.6.0, JDK17 pour Gradle et JDK21 pour les tests Android ; SDK37. Restaurer avec `tools/restore_android_toolchain.py --archives <cache-externe> --destination <nouveau-banc>` ; voir `docs/RESTAURATION-BANC-0.22.md` et `docs/OUTILLAGE-REPRISE-2026-09-18.md`. Les empreintes Gradle sont vérifiées strictement.

Configurer `JAVA_HOME`, `SPORT_TEST_JAVA_HOME`, `ANDROID_HOME`, `SPORT_GRADLE_BIN` et un `SPORT_BUILD_DIR` externe. Copier au besoin `local.properties.example` vers `local.properties` sans le committer. Les quatre variables privées de signature sont nommées dans `.env.example` ; ce modèle n'est pas chargé automatiquement par Gradle. La clé historique et ses valeurs sont fournies par un canal privé, jamais dans Git ou les logs. Pas de clé de remplacement.

```sh
python3 -m unittest discover -s tools -p 'test_*.py'
python3 tools/check_repository.py --history
python3 tools/build_isolated.py :engine-core:test :connectors:testDebugUnitTest :app-ui:testDebugUnitTest :app-ui:assemblePreview :app-ui:lintPreview :toolingInventory --no-build-cache --rerun-tasks
python3 tools/audit_dependencies.py --output docs/evidence/dependency-advisories
python3 tools/audit_dependencies.py --tooling-inventory docs/evidence/current-build/tooling-coordinates.tsv --output docs/evidence/tooling-advisories
SPORT_INTERNAL_CHECKPOINT=1 python3 tools/package_delivery.py
```

Sans les secrets de signature, les sources et tests restent consultables/exécutables ; une mise à jour installable compatible exige la clé historique. Les 696 tests applicatifs et 22 contrôles APK du checkpoint sont des résultats archivés. L'import Git a sa propre validation limitée, décrite dans le HANDOFF. Aucune recette physique nouvelle n'est déclarée.

L'historique fonctionnel détaillé demeure dans [l'ancien README](docs/releases/README-PRE-GIT-0.29.1.md), les lots et le changelog. Aucun ancien engagement du cahier des charges n'est annulé.
