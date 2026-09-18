> État intermédiaire historique, supplanté par HANDOFF.md et les preuves finales de la bêta 0.28.0. Ne pas reprendre les validations incomplètes ci-dessous comme état courant.

# Reprise du Coach 0.28 en cours

Travail autorisé par « Alors vas y! ». Sources internes 0.28.0/code37 depuis la 0.27.1 auditée. Exigences cumulatives dans docs/specification/Directives-complementaires-Coach-multisport.md.

Intégré : priorités HAUTE/MOYENNE/FAIBLE ; objectif par exercice (répétitions, charge pour un nombre de répétitions, durée, distance, densité et fenêtre chronométrée) ; statut abandonné ; trajectoire commune de cinq étapes conditionnelles quand assez d’options sont compatibles ; dédoublonnage des courses communes ; refus enregistré sans dette ; contexte sans matériel ; Coach avec repères comparables, provenance, tendances et projections conditionnelles ; accès depuis Aujourd’hui et recherche ; conservation de tous les correctifs d’audit.

Validation intermédiaire : 292 tests moteur passent et compilation Android debug réussie. Les deux nouveaux parcours Android API34/36 sont en cours de vérification. Ce checkpoint n’est PAS une bêta finalisée ni une preuve des validations restantes.

Reprendre avec les résultats de CoachJourneyTest, corriger les erreurs, inspecter les captures ; revoir les cas limites du classement et de comparabilité, rejouer la suite complète et les cinq tâches habituelles, les contrôles APK et dépendances, puis préparer une grosse bêta avec les sources et la recette. Ne pas réutiliser les anciennes preuves comme si elles concernaient ce code. Les sept avis d’outillage restent ouverts. Aucun schéma SQL ni format chiffré n’a été remplacé ; les nouveaux champs sérialisés ont des valeurs par défaut pour lire les anciens objectifs et décisions.

Les previews conditionnelles ne sont jamais insérées comme activités ou observations et ne débloquent aucune hausse. Les références insuffisantes restent explicites. La création d’objectifs en langage naturel reste facultative et non implémentée.
