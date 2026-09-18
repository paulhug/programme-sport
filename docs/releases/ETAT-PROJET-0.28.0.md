# Passation — bêta groupée 0.28.0

17 septembre 2026. **Ne pas repartir de zéro.** Version actuelle 0.28.0/code 37, Room 16, pack 1.6.0, identité essai 2 conservée. La 0.27.0 a réussi Play Protect selon l’utilisateur. La 0.27.1 était un audit interne ; ses correctifs sont intégrés dans cette bêta 0.28.0. Le nouvel APK est préparé pour livraison, sans résultat physique ou Play Protect encore reçu.

## Lire en premier

`docs/BILAN.md`, `docs/AUDIT-SECURITE-0.28.0.md`, `docs/LOT-0.28.0.md`, `docs/RECETTE-BETA-0.28.md`, puis `docs/specification/Directives-complementaires-Coach-multisport.md`. Cahier des charges, annexes et ajouts restent cumulatifs ; Google/Samsung Calendar seuls restent reportés selon le complément. Les états précédents sont conservés dans `docs/releases/`.

## Intégré et vérifié

Trajectoire commune coordonnant le moteur, les programmes de course et les répétitions pertinentes ; priorités distinctes de l’intensité ; refus sans dette ; contexte sans matériel ; objectifs par exercice et amélioration générale ; analyse comparable avec provenance, tendance et projections conditionnelles. Sept familles de corrections de l’audit intégrées. Aucun journal simulé, migration SQL, remplacement de clé ou nouveau format chiffré.

668 tests applicatifs réussis (296 moteur, 69 connecteurs, 303 Android), zéro échec/erreur/ignoré ; 14 tests d’outils ; 22 contrôles APK ; lint 0 erreur/3 avertissements. Signature essai 2 inchangée et inspection des huit bibliothèques natives réussie. Preuves finales dans `docs/evidence/coach-0.28.0/final-summary.json`, `docs/evidence/current-build/` et `docs/evidence/verification.json`.

Sources compilées : `11e941bfce101e1c02c024170cc4ebb5aee70e5caa0f3ce8d3d8fb05f264424c`. APK : `eda90023ab54d17b4006596b689e192ef373da89e399215ef20bf472d3b183cc`. La validation finale comprend les cinq tâches habituelles sans filtre ni réécriture des verrous. Les échecs intermédiaires et captures diagnostiques sont historiques ; leurs corrections passent la suite finale complète.

## Suite prioritaire

1. Recueillir la recette regroupée sur Galaxy et le verdict Play Protect propre à la 0.28.0. Vérifier conservation du journal, gros historiques, Health Connect, Doze, arrêts de processus et ergonomie. Aucun nouvel APK pour un détail isolé hors correctif urgent.
2. Mettre à jour l’outillage de façon coordonnée : sept coordonnées avec avis connus, zéro avis renvoyé sur les 124 coordonnées runtime. Graphes et avis détaillés dans l’audit 0.27.1. KSP actif, aucun plugin KAPT, pas de cache de build non fiable ; ces propriétés ne valent pas correction des avis.
3. Continuer les exigences ouvertes : périodisation avancée, fatigue musculaire/asymétries, synthèse plus large de prescriptions compatibles, intégrations à autorisations appropriées, KnowledgePack signé et accessibilité. Conserver `release_go=false` tant que les exigences et validations de production ne sont pas satisfaites.

## Décisions à conserver

Français, Android natif et noyau hors ligne ; objectifs séparés des capacités ; aucun réalisé inventé ; volume toléré avant intensité ; restrictions toujours prioritaires ; aucune dette après repos/refus ; Samsung prioritaire pour les doublons forts hors pesage ; distances libres autorisées ; sauvegardes chiffrées. Les nouvelles données inconnues restent inconnues, les projections conditionnelles restent des prévisions.

`Coach.kt`, `GoalProgress.kt`, `CoachModel.kt`, `CoachScreen.kt` et `ExerciseGoalForm.kt` portent le complément. `Journal.kt` contrôle les nouveaux champs. `CoachExtensionTest.kt` et `CoachJourneyTest.kt` donnent les cas limites. `AppModel.start` revalide les prescriptions. Le correctif de fixture du cache dans AuditResetIntegrationTest ne modifie pas le nettoyage de production.

`tools/package_delivery.py` version 0.28.0 exige les cinq tâches complètes et les mêmes sources. Le certificat privé est conservé séparément ; jamais dans une archive. Aucun dépôt Git externe. La reprise intermédiaire Coach et son checkpoint sont supplantés par cette livraison. Les tests natifs 11/11 de la 0.21 restent historiques, non rejoués.
