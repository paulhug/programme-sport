# D37 — complétude des seules activités qui alimentent l’entraînement

La contre-épreuve réelle sur la source `783deffb0` démontrait qu’une tête canonique COMPLETED, d’entraînement, pouvait être absente d’Input alors que la pratique de nuit était admise. Le rouge ciblé est conservé (1 cas, 1m03).

Le helper garde Input ⊆ têtes et rétablit l’inverse seulement pour `ActivityFacts.isTrainingInput`. Deux lignes, aucun nouveau prédicat d’activité et aucune modification de C3/CandidateCapacitySources. Les intentions PLANNED/PROPOSED absentes d’Input restent lisibles pour réserver leur cadence ; les activités Outdoor en attente de vérification restent exclues conformément au prédicat existant. Un payload différent dans Input reste refusé.

Qualification : `:engine-core:test --tests com.programmesport.D37CanonicalTrainingBoundaryTest --tests com.programmesport.RunSessionsOnDemandD37Test --tests com.programmesport.D37NightUnknownEffortTest`, dépendances strictes et un worker. **15/15 verts distincts**, zéro échec/ignoré, BUILD SUCCESSFUL en 43 s (3 nouveaux +8+4 directement dépendants). Les quatre transactions Room acquises chez C3 ne sont pas rejouées. Ce commit est distinct du test Main encore à préparer/qualifier. Aucun APK, appareil ni accès Santé nouveau.
