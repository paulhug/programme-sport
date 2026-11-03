# Reprise du service sur une séance déjà en pause

- La course historique CW-UX27-002 est déjà corrigée (#201, `awaitPublished` et réception écran) ; aucune réouverture de son ancienne campagne.
- Défaut nouveau reproduit : un second START reçu après `pausedStop`, avant `onDestroy`, remplace la notification par « Restauration » mais conserve `lastSession`. Le snapshot PAUSED inchangé n'est plus rendu et le service reste inutilement foreground.
- Contre-épreuve initiale : 1 cas Robolectric FAILED à l'attente de la deuxième notification en pause (`red.xml`).
- Correction du rendu : invalider `lastSession` seulement après une nouvelle promotion foreground réussie ; un START sur service déjà foreground conserve ses ressources.
- La qualification a révélé une deuxième course : `Main.immediate` peut rendre PAUSED avant affectation du Job observateur. `pausedStop` annulait alors l'ancien Job (2 FAILED SDK34/36, 24 PASS, `render-only-red.xml`).
- Correction d'ownership : création LAZY, affectation de `observer`, puis démarrage ; l'arrêt synchrone annule désormais le bon Job. `pendingCommands` reste incrémenté avant l'observation pour préserver RESUME.
- Compilation Kotlin 2.4.20 et classe complète `ActiveSessionAndroidTest` : **26 PASS / 0 FAILED / 0 SKIP**, SDK34/36 Robolectric, `green.xml`.
- Runtime de référence source11 `3f45889b` : JAR de projet vérifiés contre leurs empreintes archivées, superposition uniquement du fichier produit et de sa classe test modifiés ; provenance et empreintes jointes.
- Le test vérifie aussi Reprendre, absence d'observateur/délai actif et session durable inchangée. Ni écriture, ni moteur sportif, ni nouvelle permission, ni reprise automatique ajoutée.
- Revue indépendante journeys : aucun bloquant de rendu ou de cycle de vie trouvé après les deux corrections.
- Aucune installation ni preuve S21+ ; correctif destiné à la candidate suivante, sans modifier la candidate14 gelée en parallèle.
