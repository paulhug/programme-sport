# Garde CI conservée

Run 40913835739, source b122a8c46aa62513611a4501da10ddb8ac62ae3f. Le contrôle de chaîne CI refuse expression-interpolated-in-shell avant toute compilation/instrumentation. Le shell de la garde finale interpolait directement steps.baseline_measurement.outcome.

Correction : transmettre cette valeur par l'environnement BASELINE_OUTCOME, puis vérifier la variable shell. Aucun changement de scanner, règle, permission ou exception. La garde finale continue de refuser un témoin échoué même si la qualification indépendante du code actuel réussit.

Aucun succès natif ni nouvelle mesure crédités à ce run. Aucun fichier runtime modifié.
