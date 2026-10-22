# Checkpoint65 — reprise conforme au contrat LivePresence

Base revérifiée PR112 : `14725741c14d7c53a8c2a56afb25f83d68bc12b4`. Run39401376593/job118556645090 terminal rouge : compilation principale, tests et sources instrumentées réussies ; Experience25/25 et app-ui52/53. Échec unique TodayFunctionalConvergenceTest:33. Reçu par classe : `65-RESULTAT-PHANTOM-PARENT.json`. Résultats du parent uniquement, aucune validation Galaxy/ART.

Le diagnostic est démontré par `MainActivity.kt` (LaunchedEffect de l'identité active appelle `LivePresence.openOnLaunch`), `LivePresence.kt` (fenêtre stricte90minutes) et le contrat WC-G46-TRAINING-01 : séance récente au premier plan, réduction volontaire respectée ; ancienne dans la barre. `LiveSessionNavigationStateTest` passe déjà sur le parent. Le nouveau test attendait la barre sans réduire ; défaut du scénario, pas défaut démontré du produit.

Modifications :
- `TodayFunctionalConvergenceTest` : attendre training-live, réduire, attendre Aujourd'hui et barre, reprendre la même séance, aller à Entraînement, réduire et reprendre encore. Session intégrale, liste singleton et absence d'activité vérifiées ; entrées session/decision/activity du journal comparées avant/après.
- Même classe : nouvelle contre-épreuve à deux heures sans activité, Aujourd'hui et barre présents, plein écran absent jusqu'au clic explicite, identité conservée, aucun résultat fictif.
- `LivePresenceTest` : frontière90minutes vérifiée à -1ms et exactement90minutes, en complément du cas91minutes, horloge reculée et séance terminée existants.
- Workflow : d'abord LivePresenceTest + TodayFunctionalConvergenceTest + LiveSessionNavigationStateTest ; PHANTOM élargie seulement si ce préalable réussit. Délais existants20minutes et attente UI20secondes inchangés, aucun sleep. Aucun code de production ni dépendance modifié.

Contrôles locaux : diff-check, check_workflow_refs (15 workflows), check_workflow_self_trigger (15 workflows dont12push bornés), verify-assembly (provenance, contrats protégés et72CV). Kotlin/Gradle non relancés localement : limite d'environnement connue ; aucun succès fonctionnel local revendiqué.

Réception demandée sur le commit de code contenant ce checkpoint : compilation stricte, préalable de navigation puis16classes PHANTOM. Ne pas attribuer les résultats du parent au nouveau SHA. Si verts, consolider le gate complet avec les contrôles existants puis ART ; ne pas lancer de nouvelle fonctionnalité pour contourner un échec. Aucun APK utilisateur, signature, Release ou fusion.
