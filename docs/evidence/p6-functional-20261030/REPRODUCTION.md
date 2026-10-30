# Reproduire P6 — journal synthétique uniquement

Base reçue : `9ae7b0b984a6a0432fc5ff32d46d32361fac8cb7`. Les SHA exécutés et les reçus CI sont consignés dans RECEPTION.md et VALIDATION.json. Les fichiers `development/` sont des étapes de développement, jamais la qualification du HEAD final.

## Hôte

La commande exhaustive filtrée est versionnée dans le step **Qualifier les parcours P6 et leurs frontières sur hôte** de `.github/workflows/codex-convergence-candidate.yml` ; pas de relance de la campagne Android historique. JDK17 pour Gradle, JDK21 via SPORT_TEST_JAVA_HOME pour les modules JVM en CI ; SDK officiel. Le banc local utilise les mêmes filtres avec le cache Robolectric officiel et JDK17, et n'est pas mélangé au reçu CI.

```sh
python3 tools/le_chemin_c0/report.py --check
python3 -m unittest discover -s tools/le_chemin_c0
python3 -m unittest discover -s tools/assistant-bench/corpus/chemin-c1/c0-alignment -p 'test_*.py'
python3 -m unittest discover -s tools/assistant-bench/corpus/chemin-c5-preuves -p 'test_*.py'
python3 tools/assistant-bench/corpus/chemin-c5-protocoles/test_validate_protocoles.py
python3 -m unittest discover -s tools/native-durability -p 'test_*.py'
```

`TrajectoryP6PerformanceTest` mesure vide/36 activités de 12 semaines/2 000 de cinq ans/10 000 de cinq ans, une puis trois hypothèses, appel moteur et égalité d'un second calcul. Le delta de tas après GC est bruité : **ce n'est pas le pic RAM**. Aucun seuil arbitraire ne remplace les assertions de conservation/déterminisme. Les captures P6_TOUR=1 proviennent de MainActivity réelle sous Robolectric NATIVE graphics, données synthétiques ; elles ne sont ni des captures Galaxy ni des images inventées.

## Android jetable API34/KVM

```sh
python3 tools/native-durability/accelerated.py --campaign p6-functional --output build/reports/codex-beta-native/p6
```

Un seul scénario P6 nouveau, pas les huit anciens : `NativeFunctionalConvergenceTest#timelineP6ComparesThreeHypothesesAndInvalidatesWithoutWriting`. Installation Debug de laboratoire marquée jetable, sans base personnelle, journal canonique synthétique. Lecture Santé locale désactivée. Les APK sont identifiées par SHA-256 dans fixtures.json et results.json ; compilation AndroidTest seule ne vaut jamais succès d'instrumentation.

## Démonstration à trois hypothèses

Depuis Jour → Le Fil → Avenirs → Et si… : budget d'une séance proposée 30 minutes, suspension du cours synthétique déclaré, échéance de l'objectif synthétique décalée de 28 jours. Ajouter séparément, choisir l'horizon, comparer, parcourir les alternatives. Les lectures restent indépendantes, avec « Tel qu'il est », « Sous hypothèse », fuseau, sources, causes et inconnus. La suspension ne supprime aucune activité accomplie ; un budget ne raccourcit pas un cours déclaré. L'échéance ne promet pas la réussite.

Ouvrir le Planning par un engagement daté du Fil, revenir : même lecture et même alternative. Revenir à ma situation actuelle : aucun journal modifié. Une correction canonique explicite, hors simulateur, retire l'ancien résultat et les brouillons. Un arrêt complet du processus ne restaure aucune simulation comme situation réelle.
