> **ARCHIVE — SUPERSEDED comme guide de développement actuel.** Les preuves datées et contrats utiles restent consultables ; appliquer les lois et BOUNDARIES 2027 du dépôt courant. Cette archive ne réactive aucun gel ni aucune ancienne UI.
>
> Copie intégrale de `README.md` au HEAD `8fd0a2d8917cb37748faee36876e7b2930fd52b4`, blob `08c9743d53be634cbb35a7d9193a660cf60d1c90`. Le corps original commence après le séparateur ; il est conservé sans modification. Les liens relatifs historiques se résolvent dans [le document du snapshot source](https://github.com/paulhug/programme-sport/blob/8fd0a2d8917cb37748faee36876e7b2930fd52b4/README.md), pas depuis ce dossier d’archive.

---

# Programme Sport

Application Android native **Kotlin / Jetpack Compose**, moteur déterministe, Room/SQLCipher, **offline/local-first**. Android 14 minimum. Aucun calendrier hebdomadaire imposé, aucune dette après refus/repos, aucune donnée inventée.

**Avant toute modification, lire [PROJECT-LAWS.md](PROJECT-LAWS.md)** — les lois permanentes du projet, valables pour tout agent (Claude, ChatGPT/Codex, Gemini) et indépendantes du cycle. Les points d'entrée [CLAUDE.md](CLAUDE.md), [GEMINI.md](GEMINI.md) et [AGENTS.md](AGENTS.md) n'y ajoutent rien : ils y conduisent.

**Reprise active : [HANDOFF.md](HANDOFF.md), puis DECISIONS et KNOWN_ISSUES.** Branche
`chatgpt/samsung-health-android-043`. Le retour physique Run50 est consigné : consultation
dense et dates à corriger ; inspection tactile d’un point et pause/reprise validées sur Galaxy.
Le cycle **Run51 / 0.44.0 / code 54** consolide l’archive pluriannuelle, l’accès santé local
contrôlé de l’Assistant, les objets enregistrés et Outdoor. Une seule nouvelle bêta signée
après gate ; aucun tag ni Release pour cette recette Samsung. État exact et manifeste dans HANDOFF.

Mandat actif : [DIRECTIVE-RUN51](docs/samsung-health/DIRECTIVE-RUN51.md). Détails et preuves :
[CONSOLIDATION-RUN51](docs/samsung-health/CONSOLIDATION-RUN51.md). La
[recette Galaxy Run51](docs/samsung-health/RECETTE-RUN51.md) distingue les validations logicielles
des essais matériels encore ouverts. Les anciens cycles de l’Assistant restent documentés dans
CHANGELOG, DECISIONS et KNOWN_ISSUES ; ils ne définissent plus l’état de livraison courant.

## Reprendre sans ancien fil de conversation

1. Lire **[PROJECT-LAWS.md](PROJECT-LAWS.md) en premier**, puis [HANDOFF.md](HANDOFF.md), [DECISIONS.md](DECISIONS.md), [KNOWN_ISSUES.md](KNOWN_ISSUES.md) et [CHANGELOG.md](CHANGELOG.md).
2. Lire la référence **V1.9.1 finale certifiée** et ses compléments Coach/Android 14 dans [docs/specification](docs/specification/), puis [la couverture](docs/COUVERTURE.md) et [l'architecture/ADR](docs/ARCHITECTURE.md).
3. Choisir le commit/tag explicitement stable dans le HANDOFF. Vérifier les différences avant de changer de branche.
4. Activer les hooks et suivre [le workflow Git](docs/GIT-WORKFLOW.md). `main` est la branche stable ; les commits incomplets restent sur une branche de lot si nécessaire.

Le dépôt contient les six modules, ressources, schémas Room, tests, Gradle/verrous/empreintes, scripts, spécifications et preuves textuelles. Les APK suivent le canal explicitement autorisé dans HANDOFF ; la recette Samsung utilise les artefacts Actions privés, sans Release. Les secrets, keystores, journaux personnels et annexes brutes restent hors Git. Les checkpoints originaux privés sont préservés.

## Construction et validation

Banc épinglé : Gradle 9.6.0, JDK17 pour Gradle et JDK21 pour les tests Android ; SDK37. Restaurer avec `tools/restore_android_toolchain.py --archives <cache-externe> --destination <nouveau-banc>` ; voir `docs/RESTAURATION-BANC-0.22.md` et `docs/OUTILLAGE-REPRISE-2026-09-18.md`. Les empreintes Gradle sont vérifiées strictement.

Configurer `JAVA_HOME`, `SPORT_TEST_JAVA_HOME`, `ANDROID_HOME`, `SPORT_GRADLE_BIN` et un `SPORT_BUILD_DIR` externe. Copier au besoin `local.properties.example` vers `local.properties` sans le committer. Les quatre variables privées de signature sont nommées dans `.env.example` ; ce modèle n'est pas chargé automatiquement par Gradle. La clé historique et ses valeurs sont fournies par un canal privé, jamais dans Git ou les logs. Pas de clé de remplacement.

```sh
python3 -m unittest discover -s tools -p 'test_*.py'
python3 tools/check_compose_imports.py     # symboles non importes / imports qui ne resolvent pas (app-ui)
python3 tools/check_sealed_when.py         # `when` non exhaustif sur une hierarchie scellee
python3 tools/check_workflow_refs.py      # reference par defaut sur un workflow declenche a la main
python3 tools/check_workflow_self_trigger.py # workflow capable de se declencher lui-meme sans borne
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
