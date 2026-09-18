# Bêta groupée 0.22.0 — course et marche chargée

17 septembre 2026. Application 0.22.0/code 30 ; moteur 0.22.0. Schéma Room 16 et pack 1.6.0 inchangés. L’installation utilise la même identité essai 2 ; aucune nouvelle clé n’est générée.

## Ajout visible

Dans **Progrès → Course / ruck**, la discipline et la période se choisissent explicitement. La vue affiche la dernière activité réelle, le volume connu sur 28/90/365 jours ou tout l’historique, les repères d’allure comparables, une médiane et un écart récents lorsque les données le permettent, puis les trente dernières activités avec leur contexte et leur RPE déclaré.

- La dernière activité reste la dernière même si elle est incomplète ; une ancienne activité complète ne la remplace pas.
- L’allure exige distance et durée positives connues. Une distance seule peut constituer le plus long parcours connu, mais ne produit pas d’allure.
- Les comparaisons exigent le même contexte habituel/test et une distance à ±5 % de la dernière. Les contextes douleur/modifié ne sont pas promus en référence.
- En marche chargée, la charge portée exacte doit être connue et identique ; aucun équivalent de charge n’est calculé.
- La médiane et l’écart première–dernière utilisent au maximum cinq activités comparables sur 28 jours, au moins trois, incluant la dernière activité réelle.
- Le volume dépend de la période choisie ; le plus long parcours est explicitement étiqueté « de tout l’historique ». Les repères récents restent définis sur 28 jours.
- Les quatre vues de progression sont disposées sur deux lignes pour garder les libellés lisibles.

Il s’agit d’une description de faits déclarés, pas d’une capacité physiologique mesurée ni d’une prédiction. Terrain, météo et conditions ne sont pas inférés. Les calibrations spécialisées, adaptations course/ruck et asymétries restent des travaux distincts.

## Réparation du banc et du scénario de test

Les outils complets Gradle, Java 17/21 et Android ont été récupérés depuis les éditeurs, avec contrôle des empreintes. Un restaurateur versionné et cinq tests de régression permettent de refaire cette installation sans anciens chemins temporaires. Les délais de connexion du wrapper sont allongés sans désactiver ses contrôles d’intégrité.

La première validation complète a échoué sur un test existant de remise à zéro : sur son écran simulé de 320 × 470, la notification de confirmation recouvrait le bouton « Ajouter une mesure ». Le test attend maintenant l’expiration normale de la notification avant le deuxième toucher. Les assertions restent présentes : remise à zéro terminée, ancien formulaire fermé, nouveau formulaire ouvert et champ vide. Aucun défaut de conservation du formulaire n’a été reproduit, aucune logique de suppression applicative n’a été changée.

Le diagnostic initial est conservé dans `evidence/endurance-0.22.0-dev/first-full-build/` ; les résultats finaux sont distincts. Les preuves de chiffrement 0.21 ne sont pas annoncées comme de nouvelles exécutions 0.22 : les huit sources/configurations pertinentes sont comparées octet à octet dans `unchanged-encryption-sources.json`.

## Essai groupé

Cette version réunit les ajouts 0.16 à 0.22 depuis la précédente bêta 0.15.0 : matériel et préparation, douleurs/progression, tests guidés Cooper/distances/Luc Léger, correctifs d’audit, sauvegardes protégées et base chiffrée. Voir `RECETTE-BETA-0.22.md` pour l’installation sous sauvegarde et le premier essai sans effort maximal.

Les résultats exécutés, la signature et les limites sont décrits dans `BILAN.md`, `RECETTE.md` et `evidence/verification.json`. La recette Galaxy S25+/Android 16 et Play Protect restent à réaliser ; aucune conformité V1 ni publication publique n’est déclarée.
