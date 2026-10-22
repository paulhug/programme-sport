# Jalon 31 — batteries réelles reçues, régressions bornées

## Périmètre et preuve exécutée

Mandat : consolider les capacités déjà engagées, réceptions P0 130–136 et vrais composants batteries Claude, sans nouvelle fonctionnalité indépendante. Branche exclusive #112 ; aucune modification des branches donneuses. Détails fonctionnels et sources : preuves 28/29, provenance.json et registre des 72 CV.

SHA **63a90b91b034b0f24de997fa6fc67d8781956ec6**, run https://github.com/paulhug/programme-sport/actions/runs/39283618666, job 118163339658 : compilation stricte app et **tous les tests hôtes** réussie en **5 min 36 s**. Réception ciblée moteurs/Experience 1 min 15, app-ui 1 min 23. **162/162 ciblés verts**, dont les **17 nouveaux cas batteries réellement exécutés** : 6 binding JVM, 7 journal Room/Robolectric, 4 parcours Compose/Robolectric. Première évaluation existante 4/4 et convergence Sport 3/3 passent. Coût notification : 107,535199 ms / 20 000, seuil 2 000 ms inchangé.

La régression transversale a ensuite réellement démarré :

```sh
./gradlew :domain-model:test :content:test :engine-core:test :experience-2027:test :data-local:testDebugUnitTest --continue --dependency-verification=strict --no-daemon --console=plain
```

Bilan des XML finaux : **2 144 cas distincts, 2 142 réussis, 2 échecs, 0 ignoré**, 266 classes ; détail machine `31-RESULTATS-63a90b91.json`. Certaines classes ciblées sont réexécutées par la régression : ces 2 144 sont le nombre de cas dans les XML finaux, pas une somme des invocations. Les journaux terminés font foi ; les API d'état Actions peuvent rester périmées. Les autres commandes exactes figurent dans `.github/workflows/codex-beta-qualification.yml` du SHA testé.

## Deux écarts précisément traités

1. `CwEngines002GoldenTest` : contexte historique `paused-run-bike`, demande `run-10` attend une cause de budget ; après #131, la discipline en pause est refusée avant proposition. Les cinq autres demandes null/EASY de ce même contexte proposaient également à tort une course. Correction du comparateur **limitée aux six clés exactes**, comptage obligatoire de six ; sortie attendue entière = état non admissible et motif exact de pause. Toute proposition/avis/plan supplémentaire échoue. Les autres contextes, disciplines et demandes de course typée restent comparés exactement ; snapshot gzip **non réenregistré**, neutralisation VMA inchangée. Aucun code moteur modifié pour satisfaire le golden.

2. `OutdoorRouteTest.durationMetadata…` : échec déjà démontré sur 57461b2c et les bases antérieures (reçu Oki conservé dans sources/OKI-57461b2c.md). Le contrat actuel reçoit `OutdoorInputs.planReading` calculé par le contrôleur hors UI. Le test passait seulement une route, sans cette lecture, puis attendait une méthode de calcul. Sans lecture, la scène indique désormais précisément « méthode non documentée » ou l'absence de durée. Le test fournit la vraie lecture existante `OutdoorUse.plan` pour vérifier le libellé du relief incertain ; une nouvelle contre-épreuve vérifie la montée réellement justifiée, et qu'une lecture explicitement sans durée **ne retombe jamais sur l'ancien nombre enregistré**. Une ancienne note française ne constitue pas une preuve de méthode. Aucun parseur de phrase, routage, distance, relief ou résultat inventé.

Fichiers fonctionnels : `engine-core/src/test/kotlin/com/programmesport/CwEngines002GoldenTest.kt`, `experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/OutdoorRoute.kt`, `experience-2027/src/test/kotlin/com/programmesport/experience/outdoor/OutdoorRouteTest.kt`. Provenance, HANDOFF et registre CV actualisés ; aucune admission graphique modifiée.

## Vérifications du correctif et réception suivante

Sur l'arbre corrigé : verify-assembly vert (empreintes/provenance/72 CV/absence de tests désactivés) ; build-coverage vert (322 références) ; 35 tests Python réellement exécutés : `python3 -m unittest discover -s tools -p test_ci_supply_chain.py` 11/11, `test_check_workflow_self_trigger.py` 18/18, `test_check_workflow_refs.py` 6/6. Ce ne sont pas des tests Android. Le nouveau SHA déclenche sa propre compilation/qualification stricte ; **les résultats de 63a90b91 ne le qualifient pas**. Le nouveau cas Outdoor est écrit, pas encore exécuté lors de publication.

Les batteries sont réellement utilisables via Programmes : créer/choisir, préparer dans le moteur existant, confirmer la technique, enregistrer au journal canonique et associer dans la même transaction, lire le bilan, corriger ou consulter Progrès, revenir, interrompre/Undo sans fabriquer de score. Les 17 cas nouveaux verts sur 63a90b91 constituent une preuve JVM/Room/Compose hôte, pas Galaxy.

Limites : pas de gate complet de tous les tests app-ui, ni compilation/exécution instrumentée, ni SQLite/SQLCipher natif ART, ni SDK privé Samsung ni test physique. GPS/tuiles Galaxy et date historique de reprise des batteries restent ouverts (aucune date inventée). Les anciens échecs app-ui du reçu Oki ne sont pas déclarés résolus par cette sélection. Aucune APK utilisateur, signature, Release ou fusion. Aucun changement de dépendances/permissions/chiffrement/clé. Oki conserve la qualification indépendante : contrôler le nouveau SHA publié dans #112, puis élargir les parcours manquants sans refaire les anciennes campagnes sur d'anciens SHA.
