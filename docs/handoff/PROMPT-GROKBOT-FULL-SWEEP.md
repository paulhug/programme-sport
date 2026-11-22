Mission GrokBot (repo paulhug/programme-sport) — relance complète de la suite de tests avant l'APK.

P9 est validé et fusionné (ProgressLongitudinalJourneyTest 5/5). Merci.

Pars de origin/claude/sharp-knuth-ox64hf (HEAD actuel) et crée la branche helper/full-sweep. Publie ton avancement au moins toutes les 30 minutes dans docs/handoff/HELPER-FULL-SWEEP.md (commit et push). Claude surveille la branche.

1. Lance TOUTE la suite unitaire, en lots de taille raisonnable (une exécution Gradle à la fois, chacune sous 40 minutes) :
   - ./gradlew -q :domain-model:test :engine-core:test :data-local:test --max-workers=2 -Dorg.gradle.jvmargs=-Xmx5g -Pkotlin.compiler.execution.strategy=in-process
   - :app-ui:testDebugUnitTest découpé par préfixes de classes (par exemple '*Health*', '*Outdoor*', '*Planning*', '*Training*', '*Ambition*', '*Assistant*', '*Goal*', '*Program*', puis tout le reste).
2. Liste chaque test en échec avec son message. Relance-le seul une fois : note « stable » s'il échoue encore, « instable » s'il passe à la relance.
3. Pour chaque échec stable, essaie de corriger le code produit, jamais les tests : aucun test affaibli, ignoré, ralenti ou supprimé. Budget d'environ 25 minutes par cas. Au-delà, ou s'il faut une décision produit, documente la cause et passe au suivant.
4. Les limites d'environnement connues (DigitalBody/BodyImage rendu, OutdoorTraceRestore « Restauration atomique non disponible sur cet hôte ») sont à noter sans les corriger.

Hors périmètre : P4 (HealthFactsReadingTest) et P6 (HealthMeasuresCaptureTest), que GLM traite sur helper/glm-health.

INTERDITS :
- toucher au stockage chiffré, au schéma de l'archive, aux sauvegardes, aux permissions ou à la signature ;
- modifier les fichiers épinglés par tools/v2/quality (HealthReading2027, Health2027, Brief2027, Chapters2027, Ask2027, Surfaces2027) ;
- mettre des données de santé personnelles dans les sorties ;
- pousser ailleurs que sur helper/full-sweep.

Préviens quand c'est terminé, avec le tableau final : classe, test, stable ou instable, corrigé ou cause.
