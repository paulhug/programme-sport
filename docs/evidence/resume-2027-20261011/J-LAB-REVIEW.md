# J — qualification isolée des candidats SPORT et Outdoor

Base Work compilée : `7b274d989ef42dc4eea2d39513cd5840d9c363da`.
Sources Git exactes : 47 Kotlin domaine, 115 moteur, 2 contenu et ressources vérifiées,
174 fichiers au manifeste. Aucun substitut de domaine ou moteur fictif.
Compilation locale JDK17 / K2 JVM 2.4.20, plugin sérialisation et jars vérifiés par
`gradle/verification-metadata.xml`. Ce n'est ni un build Gradle Android ni une preuve Robolectric/ART.
Les compilations H/les 72 tests verts restent conservés.

Les textes de banc disparus après la coupure sont **reconstitués**, puis réellement exécutés.
Sources candidates inchangées, provenance vérifiée par SHA Git blob et SHA-256 ;
elles sont hors du graphe produit dans `tools/lab-compatibility/candidates/`.
Aucune branche partenaire modifiée, aucune PR fusionnée, aucune migration ni dépendance ajoutée.

## Mistral PR4, candidat 76ff971

Trois fichiers principaux : `SportDecisions`, `ProgressionStates`, `MultisportContract`.
Ils compilent contre Work. Deux suites inchangées de Mistral :
**19 tests JVM exécutés, 0 échec, 0 ignoré**.
Cela ne couvre pas les invariants de raccord ci-dessous.

Banc Work : **27 vérifications, 23 violations reproduites, 4 contrôles positifs**.
Il s'agit de vérifications d'intégration, pas de 27 cas JUnit ni de 23 défauts indépendants.

| Famille | Observation réelle | Condition de reprise propriétaire |
| --- | --- | --- |
| Péremption | Digest identique après changement de cible/priorité, statut/expiration/red flag douleur, matériel, allure, technique/RIR/latéralité, prescription/contexte ou validité/protocole de test | Inclure les faits utilisés par la décision ; ordre canonique déterministe et correction qui invalide réellement |
| Référence | Dose bilatérale avec RIR=3 devient `perSide=true` ; preuve datée `0` ; baseline datée du dernier événement plutôt que du fait cité | Latéralité indépendante du RIR ; date réelle de chaque preuve ou absence explicite ; baseline liée à son identité |
| Protection | Le vrai moteur Work refuse le red flag, mais l'explicateur étiquette le Step inchangé `PAIN_PROTECTION` ; douleur expirée citée | Ne décrire que le mécanisme effectivement appliqué ; distinguer refus/protection et citer seulement les faits causaux |
| Phase | run/bike/run : troisième dose rattachée à « Phase 1 » | Identité stable de Step/phase portée par dose, pas rapprochement par seul exercice |
| Stagnation | 10 km de plus en plus rapides déclarés stagnants ; distances différentes dites comparables ; date décalée après une durée absente | Mesure comparable et direction de progrès par objectif ; garder identité/date dans les séquences filtrées |

Contrôles positifs : digest déterministe, changement de distance détecté, deux expositions
réelles reconnues par Work, refus effectif du red flag.
**Décisions/progression bloquées à l'intégration.** Pas de correction interne du moteur par Work.
Les écarts de types avec CW-ENGINES-001 restent ouverts : Step.id, nombres de charge/RIR,
confiance, retour et déclencheurs typés. Un adaptateur ne doit pas inventer ces faits.

## Grok PR3, candidat 898250b

Quatre fichiers corrigés compilent contre Work : `RouteFreshness`, `OfflineCoverage`,
`SunlightWindows`, `GpxReceivedTimes`.
**Les quatre contre-exemples D ne se reproduisent plus** :
pas de temps XML attaché à une autre géométrie ; clés indépendantes de la locale ;
fin nocturne de 30 min non annoncée de jour.
Contrôle positif : nanosecondes GPX conservées.
Six tests JVM du correctif solaire, avec oracle NOAA indépendant, exécutés sans échec.
Les 600 essais aléatoires internes ne sont pas comptés comme 600 cas JUnit.

**ACCEPTABLE TECHNIQUEMENT pour ces seuls correctifs JVM**, candidat non adopté dans l'application.
Le solaire produit existant reste unique ; aucune insertion d'un second calcul.
Façade/index/GNX/persistance mmap et leur contrat Android sont examinés séparément.
Aucune preuve Android instrumentée, physique ou Galaxy de ces sources.

## Reproduire et lire

[Reçu structuré](lab-review/results.json), [sources Work](lab-review/work-sources.json),
[compilation pure](lab-review/pure-compile.json).
`tools/lab-compatibility/review.py` compile les sources candidates dans des dossiers temporaires,
exécute les fixtures et JUnit avec les classpaths vérifiés fournis.
Un exit 0 signifie que la collecte du banc s'est achevée ; il **ne signifie pas l'acceptation**.
Lire `groups.sport.fixture.violations` et les résultats de chaque groupe. Aucun gate vert
d'adoption n'est produit. Ce contrat explicite évite de transformer les 19 tests hérités
réussis en preuve d'absence des 23 violations.
