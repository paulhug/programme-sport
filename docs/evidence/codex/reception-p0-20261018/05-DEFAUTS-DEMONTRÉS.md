# P0 — défauts supplémentaires démontrés de SportPlanner

Parent Android : `85aca20f84d917221dfbafc35589f7f8121cee1f`. Relais reçu et examiné après le portage #27 : laboratoire #28, HEAD vérifié `242401a9d71365a77a285488b99072c724b1c2f3`, contrat `docs/contracts/SPORTPLANNER-HORIZON-CRENEAUX-PASSES-RELAIS-CODEX.md`. Ce lot traite des défauts existants révélés par Grok Bot 2, pas d'une fonctionnalité nouvelle.

## Réception sélective

- `SportPlanner.kt` : copie exacte du blob `81c5b9de9ec5c2665cc33bf1119c35faea427dc5` ; mouvements entrant dans l'horizon depuis une origine hors horizon, filtrage des créneaux déjà passés, occupation et conflit de la cible exacte d'une origine non résolue.
- `SportPlannerHorizonPastSlotsTest.kt` : 14 contre-épreuves copiées, blob exact `e788f95c5e3c00705e4fe58f1403924eec0c69e2`.
- `PlanningAgenda.kt` : parcours des occurrences par instant effectif pour la correspondance aux faits ; les lignes et le tri final utilisent déjà cet instant. Annulation historique conservée ; référence d'origine préservée pour les actions.
- `PlanningDstBoundaryTest.kt` : sixième cas du raccord, origine ponctuelle au-delà des 14 jours déplacée aujourd'hui, occurrence affichée à sa cible et action toujours ancrée au jour d'origine.
- Aucun autre code du laboratoire importé. CivilInstant, les 25 cas DST de #27, modèle persisté, adaptateurs d'enregistrement, cryptographie et sécurité inchangés.

## Preuves et limites

Reçu laboratoire consulté : 13 échecs /14 avant, 0 /14 après ; 1503 JVM sans échec sur la branche laboratoire. Ce sont **les résultats de Grok Bot 2 sur le laboratoire**, pas des tests exécutés par Codex ni une qualification du SHA Android publié.

Exécuté par Codex : `git diff --check`, `git hash-object` comparés aux blobs GitHub, diff vide de CivilInstant/tests DST/modèle persisté, `python3 tools/check_journal_kinds.py` OK. Les six Python exécutés aux checkpoints précédents restent leurs résultats ; pas de nouveau test Kotlin ou Android exécuté. Ne pas multiplier un essai Gradle identique : le checkpoint 03 démontre le blocage du cache avant compilation, réseau toujours limité à corretto.aws.

À qualifier sur le SHA exact de ce checkpoint : ajouter `--tests com.programmesport.SportPlannerHorizonPastSlotsTest` au groupe moteur du checkpoint 03, puis rejouer `PlanningDstBoundaryTest`, `PlanningCivilCorrectionJourneyTest` et `SportConvergenceJourneyTest`, compilation stricte et classe native entière. #107 recevra ce socle sans réécrire les 14 cas de tractions. XML et reçus indépendants attendus avant toute fusion.

Limites restantes de la source #28 : une fenêtre déjà entamée n'est pas raccourcie (la proposition suivante est choisie) ; annulation et déplacement simultanés sur une origine gardent la règle historique ; tzdb de l'environnement ; choix persistant entre deux offsets UTC hors périmètre. Aucun résultat physique/Galaxy. Pas de changement Preview, APK utilisateur, signature, Release ou fusion.
