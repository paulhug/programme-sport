# Compréhension P0 — 28 octobre 2026

Base : convergence #209 `9c22eb238c1b6f8767d3581edc170373c8a02927`. Branche isolée `grokbot/p0-cerveau-local-2027`. Aucun push sur la convergence. Aucun écran, aucune transaction P4, aucun poids de modèle.

## Lecture

`ConversationUnderstanding` normalise avec `AssistantSignals.flatten`, puis sépare modalité, intention, cible et temps. Ce n'est pas un catalogue de phrases. Les demandes déjà bien lues par le journal (records, dernières sorties, calcul d'allure, déclaration d'objectif) ne sont pas détournées.

Une négation ne prépare rien. « Et si » est une hypothèse, pas un déplacement. Une confirmation dans la conversation n'écrit rien. Une cible sans identifiant sélectionné reste non ouverte. Deux tours précédents qui ne parlent pas du même objet, ou une comparaison sans cible unique, demandent une précision : aucun identifiant n'est deviné. Un objet choisi qui n'est plus dans le journal ne prépare aucune modification.

« Prépare-moi ma semaine prochaine » lit `read_week` et rappelle que l'adoption est la confirmation « Prépare ma semaine proposée ». Moins de temps sans minutes, préférence d'endurance, autre possibilité, pause sans nom, annulation sans activité unique : le manque est dit, rien n'est écrit. « Pourquoi cette séance de course ? » et « Est-ce que je progresse en course ? » lisent la revue et en reprennent la réponse, la raison, les limites et le suivi. Une question de savoir (« Pourquoi la cadence est importante en course ? ») et une comparaison de saison nommée restent au planificateur existant. « Compare mes deux dernières sorties » lit `read_history`.

Le JSON de sélection invalide ou à deux outils est refusé en entier par `CapabilityCatalog.fromModel`. Une proposition n'est jamais présentée comme un programme modifié.

## Garde-fou

`390 s/km` est la même allure que `6:30/km`. Une réponse qui reformule l'allure du moteur n'est plus retirée. Une allure différente, un diagnostic certain, un médicament, une minimisation de douleur et un faux reçu d'écriture le restent.

## Banc

`BANC_CORPUS=p0-20261028` ajoute des scénarios synthétiques dans `tools/assistant-bench/BancAssistant.kt` : revue, préférence, négation, santé sans autorisation, savoir, saison, hypothèse. Ce lot n'a pas exécuté Gemma : aucun poids officiel vérifiable n'a été chargé. Les tests JVM `ConversationUnderstandingTest` sont le pipeline déterministe. Le rejeu enregistré reste `LocalBrain167ReplayTest`. Un backend de test n'est pas Gemma. La latence Galaxy reste à qualifier par Codex.

## Qualification

SHA de code `f492e0a53fc82a2bc8ac0366442a9472c8227491`. Module `engine-core` uniquement.

- Compilation Kotlin JVM : à jour sur cet arbre, JDK 17.0.20.1, Gradle 9.6.0.
- Suite `:engine-core:test --offline` : 226 classes, 1938 tests, 0 échec, 0 ignoré, 1 min 4 s. Pas de Robolectric dans ce module. Aucun module Android n'a été lancé.
- Avant le resserrement, la même suite s'arrêtait sur 3 tests de `AssistantIntelligenceTest` : la cadence en course et « courir lentement pour progresser » partaient en revue, et la comparaison été/printemps partait en historique.
- `ConversationUnderstandingTest` est le pipeline déterministe. `LocalBrain167ReplayTest`, inclus dans la suite, rejoue des sorties déjà enregistrées : ce n'est pas une inférence Gemma. `BancAssistant` n'a pas été exécuté. Aucun poids n'a été chargé.

## Réception Codex

Les cartes lisent `AssistantTurnPlan.capability` comme avant. Aucune nouvelle capacité générique. Aucune nouvelle permission. L'écran n'est pas modifié.
