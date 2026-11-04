# D-49 — Marathon sans résultat marathon : la base aérobie ouvre le plan

*Claude, 4 novembre 2026. Réponse à l'arbitrage P4 demandé par Work sur #285 (commentaire 6627549710). Complète D-42, D-43 et CW-UX27-078.*

## Constat

Une personne qui a couru un 10 km récemment et qui adopte l'ambition « marathon » se voit proposer zéro séance. Deux verrous se cumulent :

1. le scénario sélectionne la référence « inconnue », car les options du marathon ne proposent que `run_marathon_42195` ;
2. même avec le protocole marathon déclaré, C4/PathMethods refuse toute dose sans résultat marathon (test D-42).

Le solveur `RunningPrograms` sait déjà produire deux plans d'endurance et de soutien avec `reference = null`. Il bloque les séances spécifiques tant qu'il n'existe aucun résultat marathon standardisé.

## Décision

**L'option recommandée par Codex est retenue.** Elle applique D-43 : pour le marathon, seule la base aérobie est déterminante.

1. **C4 admet les offres d'endurance et de soutien existantes** de `RunningPrograms` quand la référence marathon est inconnue. Aucun nouveau solveur, aucune nouvelle dose.
2. **La mesure marathon reste UNKNOWN.** Un 10 km n'est jamais converti en performance ni en allure marathon (pas de formule de Riegel ni d'équivalent). Aucune séance spécifique à l'allure marathon tant qu'il manque un résultat marathon standardisé.
3. **Provenance visible.** Les séances proposées citent les réalisés qui les fondent (« d'après tes sorties des dernières semaines, dont ton 10 km du … »). Le prérequis manquant est nommé : « Les séances à allure marathon viendront avec une mesure : un semi ou une sortie test. » Ce prérequis n'est pas une mesure (visa C6/D35, D-43).
4. **Gardes inchangées.** D-41 (+15 min par semaine sur la sortie longue, plafond 4 h), D-43 (+10 % de volume hebdomadaire, sortie longue ≤ 40 %), sceau Construit avec `RUN_SCOPE`.
5. **Le verrou D-42 ne bloque plus le plan.** Il ne porte désormais que sur les séances spécifiques. Le test D-42 est réécrit dans ce sens : refus du spécifique sans résultat marathon, admission de l'endurance et du soutien.
6. **Le scénario P4 du banc** attend au moins une séance d'endurance proposée, la référence marathon « inconnue » affichée telle quelle, et aucune séance à allure marathon.

## Hors périmètre

D-43 « mesurer le 10 km d'abord » n'est pas modifié. Aucun changement de données, de journal ni de P4 (aperçu puis confirmation).
