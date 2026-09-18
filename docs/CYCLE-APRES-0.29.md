# Cycle cumulatif après la bêta 0.29

Ce cycle regroupe environ dix lots fonctionnels ou davantage avant de proposer une nouvelle bêta utilisateur. Un correctif isolé ne justifie pas une bêta. Chaque lot reste récupérable par commit sur la branche courante ; `main` conserve le dernier état stable validé tant que le cycle n'est pas fusionné.

## Lot 1 — sélection multi-objectifs du Coach

Le Coach permet de sélectionner simultanément plusieurs objectifs actifs de natures différentes, par exemple un objectif d'exercice **Tractions** et une qualité **Grip durable**. Les sélections alimentent une seule trajectoire ; les objectifs restent distincts dans le journal, leurs analyses et leur historique.

Compatibilité : un ancien journal sans sélection explicite continue d'utiliser tous les objectifs actifs. Une sélection vide demande seulement l'entretien général compatible. Mettre un objectif hors du focus ne le supprime, ne le met en pause et ne modifie aucune performance. La sélection est locale, persistante et incluse dans les sauvegardes existantes sans migration Room.

Validation ciblée exécutée : `CoachExtensionTest` et `CoachCycleJourneyTest`, vérification Gradle stricte hors ligne. La recette physique Android reste ouverte. Aucun APK ni changement de version.

## Lot 2 — périodisation conditionnelle par objectif

Chaque objectif suivi reçoit un état recalculé depuis son échéance civile, sans créer de semaines d'entraînement : horizon continu sans date, développement au-delà de 21 jours, spécifique à 8–21 jours, allègement conditionnel à 4–7 jours, fraîcheur/technique à 1–3 jours, échéance du jour, puis réexamen si la date est passée.

Les objectifs conservent des phases indépendantes dans la trajectoire commune. La phase spécifique augmente seulement le classement de prescriptions déjà complètes et compatibles. L'allègement dépriorise le travail difficile directement lié. À 0–3 jours, une proposition difficile servant directement l'objectif est écartée ; le moteur ne crée pas de séance de test, n'invente pas la récupération et ne déduit jamais un résultat d'une date passée. Les autres contraintes, la fatigue calculée, le matériel et les douleurs restent prioritaires.

La vue Coach affiche l'état et sa justification pour chaque objectif. Tests ciblés exécutés sur les frontières de phase, les échéances multiples, la conservation des faits et le parcours Compose. Aucun APK ni recette physique.

## Lots prévus ensuite

3. Arbitrage explicable entre échéances concurrentes.
4. Reprise prudente après interruption à partir du réalisé.
5. Fatigue anatomique et asymétries.
6. Couverture normative des qualités et zones encore manquantes.
7. Accessibilité et usage à une main des nouvelles vues.
8. Gros historiques, pagination et mémoire.
9. Connecteurs réellement accessibles et diagnostics sans simulation.
10. Pack distant signé et repli local sûr, si l'infrastructure réelle est disponible.

Cette liste est un ordre de travail, pas un calendrier ni une promesse de contenu figé. Les contraintes, données réelles et découvertes de validation peuvent modifier l'ordre sans créer de dette de séance ni inventer une capacité.
