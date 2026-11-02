# D42 — importance, accompagnement et distances de route exactes

Base : `d09f5c2d9655e51305a366b4c208616d150b6c5c`. Autorité : Claude `e9038a721b7c398244516dde243ea69192b700e3`, `docs/evidence/demo-cinq-ambitions/VERDICT-REPETITION-1.md` (D42). Aucun lot D41 de #350 réimporté.

## Résultat fonctionnel borné

- Grand écart : seuls les axes flexion/abduction de hanche restent déterminants. La mobilité thoracique et la stabilité articulaire sont `USEFUL`, valeur déjà existante du contrat. Leurs inconnues et leur couverture restent visibles. Deux axes réellement mesurés donnent maintenant Construit avec les prescriptions D35 inchangées.
- La garde Accompagné donne Accompagné même sans méthode de prescription. Refus, clarification, révision incohérente et compréhension non confirmée gardent leur priorité ; aucune séance d’apnée en immersion ni nouvelle dose sèche n’est inventée. Les limites de surveillance et d’apprentissage encadré sont explicites.
- Les noms route 5 km, 10 km, semi 21,1 km et marathon 42,195 km sélectionnent exactement leur protocole qualifié. Deux protocoles distincts sont ajoutés : `run_half_marathon_21100`, `run_marathon_42195`, version `ps-running-official-d42-1`. Pack `1.7.4-d42-official-road-v1`, SHA-256 `6be46757034bd0bc95614e1097a872ebff83cbfa31f3de1884a971697e73f08a`.
- Les 23 protocoles antérieurs et tous les bindings C3 antérieurs sont conservés. `run_21k` reste 21 000 m, `run_42k` reste 42 000 m. Les anciens objectifs personnalisés à 21 100/42 195 m restent personnalisés ; aucune activité, cible ou mesure historique n’est convertie.

## Contre-épreuves et validation réelle

Trois rouges sur la base intacte : marathon sans RUN_SCOPE ; grand écart Hors champ malgré les deux axes mesurés ; apnée accompagnée Hors champ. Les XML sont conservés. Le chargement des nouveaux protocoles a ensuite révélé la liste fermée `BenchmarkDefinitions.distances` : ajout des deux distances seulement, sans modification de la validation ContentPack ou du schéma.

Le raccord C3 a révélé un quatrième défaut : un résultat étiqueté semi 21,1 km mais portant 21 000 m était accepté comme mesure de ce nouveau protocole. Le hunk corrigé concerne **uniquement les deux nouveaux IDs** et réutilise `RunningGoals.eligible`, comme C4. Le rouge C3 et ses conditions exactes sont conservés.

**66 tests distincts réussis** : 60 dans la passe finale (1 min 2 s), plus six cas de raccord inchangés réutilisés ; le cas de rétrocompatibilité présent dans les deux passages n’est compté qu’une fois. Classes finales : `D42OfficialRoadEvidenceTest`, le cas historique enrichi de `D42CoverageRoutingTest`, `RunningGoalsTest`, `RunningBenchmarkTest`, `PathMethodsTest`, `PathComposerTest`, `D35HipRomTest`, `CheminProjectorJourneyTest`, `ContentEvidenceTest`. Compilation Kotlin concernée et vérification Gradle stricte conservées. Aucune suite générale, campagne C2 ou exécution native Android.

Commande finale : `:engine-core:test --tests com.programmesport.chemin.c4.D42OfficialRoadEvidenceTest --tests com.programmesport.chemin.c4.D42CoverageRoutingTest.historicalProtocolsRemainByteEquivalentAndResolveHistoricalGoalsWithoutMigration --tests com.programmesport.RunningGoalsTest --tests com.programmesport.RunningBenchmarkTest --tests com.programmesport.chemin.c4.PathMethodsTest --tests com.programmesport.chemin.c4.composition.PathComposerTest --tests com.programmesport.chemin.c5.D35HipRomTest --tests com.programmesport.chemin.c4.CheminProjectorJourneyTest :content:test --tests com.programmesport.ContentEvidenceTest`, avec `--dependency-verification=strict --max-workers=1`.

## Limites conservées

Le scénario marathon complet reste Hors champ si ses autres capacités (impact, récupération cardiaque, seuil/PMA selon la phrase) restent déterminantes sans méthode qualifiée. Ce lot ne les déclasse pas arbitrairement et ne transforme pas un 10 km ancien en référence marathon. Ce classement résiduel a été transmis à la direction. Il ne faut donc pas présenter ces raccords comme la répétition complète des cinq ambitions réussie. Les modifications C2 (durées en mots, kitesurf) sont portées séparément. Aucun changement de corpus, d’IA, de Santé, de P4, de stockage ou de données utilisateur ; aucune qualification physique revendiquée.
