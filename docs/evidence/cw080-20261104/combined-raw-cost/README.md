# C18 — mesure brute combinée après la candidate 360

La baseline est le code Chapitres de 360724beba80846e8218faf033e9fc95668f2eac, renommé BaselineChapters, avec son import de DigitalBody redirigé vers ReferenceDigitalBody (source inchangée avant optimisation). La version combinée utilise les deux patches reçus b203608c / 50504719. Les deux objets vivent dans le même classloader. Les désassemblages javap prouvent les cibles distinctes : baseline-bytecode.txt lignes4451/4479 et combined-bytecode.txt lignes4460/4488. Ainsi la baseline n'emprunte pas le corps optimisé.

Fixture canonique : 10000 activités, 1952 séances, 5856 séries, six années et 61 mois. Aucun appel à Chapters.Projection, aucun livre réutilisé. Après cinq paires d'échauffement, douze paires alternent l'ordre de lecture complète. L'égalité de ChapterBook et l'ordre de toutes les entrées bodyHighlights sont vérifiés après chaque paire, hors mesure. Temps et allocations HotSpot ThreadMXBean sont relevés pour le même appel brut.

Médianes hôte : baseline37.197111ms, combinée21.718821ms (−41.61%). Allocations : baseline58016176octets, combinée20510968octets (−64.65%). Les mesures brutes des douze paires sont dans run.log. Ces résultats ont été mesurés ENSEMBLE ; aucun gain isolé n'a été additionné.

Compilation et exécution CLI : codes OS0 ; sources et onze JAR épinglés restent identiques avant/après (inputs-before/after.json). Les JAR demeurent hors outputs root mutables, sous /tmp/cw078-c18-raw/jars. Le nouveau dossier pèse moins de1.5MiB, sans duplication de JAR. Aucun nouveau JFR, Gradle, APK, ADB, appel fournisseur, modification centrale ou rejeu global de23tests.

Ce sont des mesures JVM échauffées, pas une mesure process-cold ni S21+. Le seuil physique250ms reste ouvert. Le JFR antérieur /tmp/cw078-c18-raw/before.jfr est conservé pour poursuivre un diagnostic, mais ne démontre pas le classement des goulets APRÈS combinaison. Aucun nouveau patch automatique proposé depuis ces résultats.
