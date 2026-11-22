Mission GrokBot (repo paulhug/programme-sport) — P9, page Progrès « Période trop dense ».

Ta mission helper/narration-planning est validée et fusionnée. Merci.

Pars de origin/claude/sharp-knuth-ox64hf (HEAD actuel) et crée la branche helper/p9-progress. Publie ton avancement au moins toutes les 30 minutes (commit, push et mise à jour de docs/handoff/HELPER-P9-PROGRESS.md). Claude surveille la branche. Pousse sur helper/p9-progress et sur aucune autre branche.

Tests à faire passer, sans les modifier : ProgressLongitudinalJourneyTest (4 tests en échec).

Cause exacte (traces de Claude, voir docs/handoff/HELPER-HEALTH.md section P9) :
- HealthDashboardProjectionStore.read renvoie 8 jours, tous complets, mais complete=false parce que eventViews.ambiguous=true.
- Une nuit de sommeil qui traverse minuit est projetée dans les deux jours civils. Chaque jour construit l'épisode avec ses seules observations (HealthEpisodes.build par jour, dans la préparation de projection). Les deux vues partagent l'ancre de séance sans que l'une contienne l'autre, et HealthEpisodeViews.singleViews les déclare contradictoires. HealthReading2027.universe (fichier épinglé, interdit) renvoie alors limited=true.

Correctif attendu, hors fichiers épinglés : construire chaque épisode qui traverse un jour avec TOUTES ses observations, quel que soit le jour de stockage (dans la préparation de projection, data-local HealthDashboardProjectionStore), pour que les vues d'une même nuit soient identiques ou incluses l'une dans l'autre. Une fusion à la lecture est déconseillée : les résumés de sommeil déjà calculés ne s'additionnent pas.
- Si le contenu projeté persisté change, incrémente la version de règle de projection (RULE / HealthDashboard.VERSION ou équivalent) pour que les projections existantes soient reconstruites. C'est autorisé : il s'agit d'une projection dérivée et reconstruisible, pas du schéma de l'archive. Ne crée ni table ni migration, et ne change pas SCHEMA_VERSION.

Commande, une seule exécution Gradle à la fois :
./gradlew -q :app-ui:testDebugUnitTest --tests '*NomDeLaClasse' --max-workers=2 -Dorg.gradle.jvmargs=-Xmx5g -Pkotlin.compiler.execution.strategy=in-process

Non-régression obligatoire : HealthPlatformStoreTest, HealthDense*, HealthArchive*, HealthDashboard*, HealthSleep*, HealthEpisode*, ProgressLongitudinalReceptionTest et le test domain-model HealthEpisodeViewsTest.

INTERDITS :
- toucher au stockage chiffré, au schéma de l'archive, aux sauvegardes, aux permissions ou à la signature ;
- modifier les fichiers épinglés par tools/v2/quality (HealthReading2027, Health2027, Brief2027, Chapters2027, Ask2027, Surfaces2027) ;
- mettre des données de santé personnelles dans les sorties (uniquement des jeux SYNTHETIC).

Préviens quand c'est terminé.
