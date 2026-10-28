# Compréhension P0 — 28 octobre 2026

Base : convergence #209 `9c22eb238c1b6f8767d3581edc170373c8a02927` (HEAD Codex vérifié plus tard dans la passation). Branche isolée `grokbot/p0-cerveau-local-2027`. Aucun push sur la convergence. Aucun écran, aucune transaction P4, aucun poids de modèle.

## Lecture

`ConversationUnderstanding` normalise avec `AssistantSignals.flatten`, puis sépare modalité, intention, cible et temps. Ce n'est pas un catalogue de phrases. Les demandes déjà bien lues par le journal (records via `read_history`, dernières sorties, calcul d'allure, déclaration d'objectif) ne sont pas détournées vers une écriture.

Une négation ne prépare rien. « Et si » / « si je la déplaçais » est une hypothèse, pas un déplacement. Une confirmation dans la conversation n'écrit rien. Une cible sans identifiant sélectionné reste non ouverte. Deux tours précédents qui ne parlent pas du même objet, ou une comparaison sans cible unique, demandent une précision : aucun identifiant n'est deviné. Un objet choisi qui n'est plus dans le journal ne prépare aucune modification.

« Prépare-moi ma semaine prochaine » et « Prépare une semaine moins chargée » lisent `read_week` et rappellent que l'adoption est la confirmation « Prépare ma semaine proposée ». Moins de temps sans minutes, préférence d'endurance, autre possibilité / trajectoires P6 sans deux hypothèses nommées, pause sans nom, annulation sans activité unique : le manque est dit, rien n'est écrit.

« Pourquoi cette séance ? » (avec ou sans sport nommé) et « Est-ce que je progresse en course ? » lisent la revue et en reprennent la réponse, la raison, les limites et le suivi. « Qu'est-ce que j'ai travaillé cette semaine ? » et « Pourquoi mes performances stagnent ? » lisent aussi la revue / mémoire analytique P8, sans cause inventée. « Montre les preuves de cette conclusion » reprend les faits du tour précédent (topic WHY), sans nouvelle écriture. Une question de savoir (« Pourquoi la cadence est importante en course ? ») et une comparaison de saison nommée restent au planificateur existant. « Compare mes deux dernières sorties » lit `read_history`. « Montre le coach » navigue. « Montre mes programmes » lit `read_programs`.

Le JSON de sélection invalide ou à deux outils est refusé en entier par `CapabilityCatalog.fromModel`. Une proposition n'est jamais présentée comme un programme modifié. « Intègre ces exercices » reste `INTEGRATE` (indisponible), sans être confondu avec l'ouverture d'exercices.

## Garde-fou

`390 s/km` est la même allure que `6:30/km`. Une réponse qui reformule l'allure du moteur n'est plus retirée. Une allure différente, un diagnostic certain, un médicament, une minimisation de douleur et un faux reçu d'écriture le restent.

## Banc

`BANC_CORPUS=p0-20261028` ajoute des scénarios synthétiques dans `tools/assistant-bench/BancAssistant.kt` : revue, préférence, négation, santé sans autorisation, savoir, saison, hypothèse/déplacement, séance, travail hebdo, stagnation, semaine allégée, comparaison ambiguë, preuves multitour, navigation coach. Ce lot n'exécute Gemma que si des poids officiels vérifiables sont chargés. Les tests JVM `ConversationUnderstandingTest` sont le pipeline déterministe. Le rejeu enregistré reste `LocalBrain167ReplayTest`. Un backend de test n'est pas Gemma. La latence Galaxy reste à qualifier par Codex.

## Qualification

SHA de code à mettre à jour après la suite complète `:engine-core:test --offline`. Module `engine-core` uniquement. Pas de Robolectric dans ce module. Aucun module Android lancé pour cette qualification.

## Réception Codex

Les cartes lisent `AssistantTurnPlan.capability` comme avant. Aucune nouvelle capacité générique. Aucune nouvelle permission. L'écran n'est pas modifié. Ne pas interrompre la campagne native #209.
