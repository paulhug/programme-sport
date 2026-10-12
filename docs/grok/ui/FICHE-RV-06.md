# Fiche RV-06 — diagnostic de position visible

Constat de Claude, revue `637c6d5`, gravité majeure. Vérifié sur la base `cd806d6`, fichier non modifié.

`NativeMap.kt` ligne 611 affiche « Diagnostic de position local » dès que la position est active. Le panneau parle de moteur graphique, d'âge en millisecondes et de pixels. L'interrupteur existe déjà : `settings.developerDiagnosticsEnabled`, éteint par défaut.

Proposition pour Cursor, pas appliquée ici (le registre interdit d'éditer `NativeMap`) :

- ajouter au composable un paramètre `diagnosticsEnabled: Boolean = false` ;
- n'afficher le bouton que si `locationEnabled && diagnosticsEnabled` ;
- les appels actuels restent valides grâce à la valeur par défaut ;
- l'hôte passe `settings.developerDiagnosticsEnabled`.

Le bouton Recentrer et le suivi de caméra restent visibles : ce ne sont pas des diagnostics.
