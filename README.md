# Programme Sport

Application Android native **Kotlin / Jetpack Compose**, moteur déterministe, Room/SQLCipher, **offline/local-first**. Android 14 minimum. Aucun calendrier hebdomadaire imposé, aucune dette après refus/repos, aucune donnée inventée.

**Avant toute modification, lire [PROJECT-LAWS.md](PROJECT-LAWS.md)** — les lois permanentes du projet, valables pour tout agent (Claude, ChatGPT/Codex, Gemini) et indépendantes du cycle. Les points d'entrée [CLAUDE.md](CLAUDE.md), [GEMINI.md](GEMINI.md) et [AGENTS.md](AGENTS.md) n'y ajoutent rien : ils y conduisent.

**Commencer par [HANDOFF.md](HANDOFF.md), section « PASSATION ».** Cycle en cours : **0.40.0 / code 50**, branche `claude/youthful-faraday-jfif52`. Dernière bêta **publiée** : [0.39.0/code49](https://github.com/paulhug/programme-sport/releases/tag/v0.39.0-beta) — un seul APK, `Programme-Sport-0.39.0-a-installer.apk`, depuis le commit `dbac9bff137dbf4e73ddbf0145a61f569c426b28`. Les trois autres fichiers joints ne s'installent pas : ce sont les preuves d'intégrité.

> **La bêta 0.40.0 est construite, signée et vérifiée ; sa publication reste bloquée par un seul refus, hors du dépôt.** Le run 35 a démarré et téléversé son artefact — la restriction de facturation et le quota d'artefacts sont donc éteints — mais la création du tag est refusée au jeton du workflow : `gh: Resource not accessible by integration (HTTP 403)` sur `POST /git/refs`. Vérifié : le tag `v0.40.0-beta` n'existe pas, la dernière Release du dépôt est toujours v0.39.0-beta. **Rien à corriger dans le code.** Deux voies, l'une ou l'autre suffit : revérifier *Settings → Actions → General → Workflow permissions* = **Read and write**, ou créer un secret **`RELEASE_TOKEN`** (PAT fine-grained, `Contents: Read and write`, ce dépôt seulement) que le workflow consomme déjà. Puis relancer `build-preview.yml` avec `source_ref = dc30f0b679acf1b7a686b7afb6f9da246baa35f1` et `publish_release = true`. Mode opératoire complet et historique des trois diagnostics : en tête de [`KNOWN_ISSUES.md`](KNOWN_ISSUES.md).

`release_go=false` : **aucune recette physique n'a eu lieu depuis la 0.38.** Tout ce qui est dit « corrigé » l'est au sens du code et de la CI, pas de l'appareil. Les scénarios à dérouler : [docs/RECETTE-MEGA-BETA.md](docs/RECETTE-MEGA-BETA.md), **I et J d'abord**, puis A à E.

Le cycle 0.40 part d'un seul constat physique — « comment courir un 10 km en 40 min ? » rendait `Repli déterministe · modèle non installé` — et sa réponse n'est dans aucun modèle : **le téléchargement mourait dès qu'on refermait le panneau qui le portait**, tous les échecs rendaient la même phrase, et le nom du fichier était une certitude invérifiable depuis cet environnement. Le catalogue descend par ailleurs de 3,4 Go à 312 Mo, et le candidat recommandé pèse 557 Mo.

Documents à lire avant de reprendre l'IA locale ou les connecteurs : [docs/MODELES-LOCAUX.md](docs/MODELES-LOCAUX.md) (candidats, blocages et protocole de mesure sur Galaxy), [docs/SAMSUNG-HEALTH.md](docs/SAMSUNG-HEALTH.md) (matrice Samsung Health → Health Connect → Programme Sport) et [docs/CLOUD-AUDIT-0.39.md](docs/CLOUD-AUDIT-0.39.md).

## Reprendre sans ancien fil de conversation

1. Lire **[PROJECT-LAWS.md](PROJECT-LAWS.md) en premier**, puis [HANDOFF.md](HANDOFF.md), [DECISIONS.md](DECISIONS.md), [KNOWN_ISSUES.md](KNOWN_ISSUES.md) et [CHANGELOG.md](CHANGELOG.md).
2. Lire la référence **V1.9.1 finale certifiée** et ses compléments Coach/Android 14 dans [docs/specification](docs/specification/), puis [la couverture](docs/COUVERTURE.md) et [l'architecture/ADR](docs/ARCHITECTURE.md).
3. Choisir le commit/tag explicitement stable dans le HANDOFF. Vérifier les différences avant de changer de branche.
4. Activer les hooks et suivre [le workflow Git](docs/GIT-WORKFLOW.md). `main` est la branche stable ; les commits incomplets restent sur une branche de lot si nécessaire.

Le dépôt contient les six modules, ressources, schémas Room, tests, Gradle/verrous/empreintes, scripts, spécifications et preuves textuelles. Les APK vont dans GitHub Releases. Les secrets, keystores, journaux personnels et annexes brutes restent hors Git. Les checkpoints originaux privés sont préservés.

## Construction et validation

Banc épinglé : Gradle 9.6.0, JDK17 pour Gradle et JDK21 pour les tests Android ; SDK37. Restaurer avec `tools/restore_android_toolchain.py --archives <cache-externe> --destination <nouveau-banc>` ; voir `docs/RESTAURATION-BANC-0.22.md` et `docs/OUTILLAGE-REPRISE-2026-09-18.md`. Les empreintes Gradle sont vérifiées strictement.

Configurer `JAVA_HOME`, `SPORT_TEST_JAVA_HOME`, `ANDROID_HOME`, `SPORT_GRADLE_BIN` et un `SPORT_BUILD_DIR` externe. Copier au besoin `local.properties.example` vers `local.properties` sans le committer. Les quatre variables privées de signature sont nommées dans `.env.example` ; ce modèle n'est pas chargé automatiquement par Gradle. La clé historique et ses valeurs sont fournies par un canal privé, jamais dans Git ou les logs. Pas de clé de remplacement.

```sh
python3 -m unittest discover -s tools -p 'test_*.py'
python3 tools/check_compose_imports.py     # symboles non importes / imports qui ne resolvent pas (app-ui)
python3 tools/check_sealed_when.py         # `when` non exhaustif sur une hierarchie scellee
python3 tools/check_workflow_refs.py      # reference par defaut sur un workflow declenche a la main
python3 tools/check_destinations.py       # destinations declarees et destinations reellement routees
python3 tools/check_modal_routes.py       # `modal = "x"` sans branche : une action qui n'ouvre rien
python3 tools/check_gradle_scripts.py     # reference `java.*` masquee par l'extension Gradle
python3 tools/check_internal_exposure.py  # declaration publique exposant un type `internal`
python3 tools/check_repository.py --history
python3 tools/build_isolated.py :engine-core:test :connectors:testDebugUnitTest :app-ui:testDebugUnitTest :app-ui:assemblePreview :app-ui:lintPreview :toolingInventory --no-build-cache --rerun-tasks
python3 tools/audit_dependencies.py --output docs/evidence/dependency-advisories
python3 tools/audit_dependencies.py --tooling-inventory docs/evidence/current-build/tooling-coordinates.tsv --output docs/evidence/tooling-advisories
SPORT_INTERNAL_CHECKPOINT=1 python3 tools/package_delivery.py
```

Sans les secrets de signature, les sources et tests restent consultables/exécutables ; une mise à jour installable compatible exige la clé historique. Les 696 tests applicatifs et 22 contrôles APK du checkpoint sont des résultats archivés. L'import Git a sa propre validation limitée, décrite dans le HANDOFF. Aucune recette physique nouvelle n'est déclarée.

L'historique fonctionnel détaillé demeure dans [l'ancien README](docs/releases/README-PRE-GIT-0.29.1.md), les lots et le changelog. Aucun ancien engagement du cahier des charges n'est annulé.
