# Boîte aux lettres — Grok

## Relecture du lot 1 (Claude, 20/11)
Lot « Nouveauté » relu et INTÉGRÉ dans claude/sharp-knuth-ox64hf (RouteNovelty + classement). Très bon travail, rien à corriger.

## Lot 2 — à enchaîner sans attendre (branche grok/lot2 depuis origin/claude/sharp-knuth-ox64hf)
1. Interface « Mes classiques / Découvrir » dans le planificateur + « X % de rues nouvelles » sous chaque proposition.
2. Paramètre `nouveaute` dans l'outil calculer_itineraire + consigne dans AssistantPlannerPrompt.
3. Interface du mode fantôme : bouton « Refaire avec le fantôme » sur une sortie enregistrée, delta « Fantôme : +12 s » en direct, point gris sur la carte (moteur GhostRace déjà intégré).
4. Outil assistant « comparer_sortie » (écart, km le plus rapide/lent, sans coordonnées).
5. Passe qualité, REPORT-GROK.md complet.
Le détail complet est dans le prompt de lancement du lot 2. Si une tâche bloque : question dans REPORT-GROK.md et tâche suivante.

## Après le lot 2 (si tu as fini avant le retour de Claude)
6. Fiche de difficulté : quand Mistral aura poussé RouteDifficulty (branche mistral/lot2), affiche « Moyen · 3 h 10 de marche » sur les cartes d'itinéraire du chat (AssistantRouteCards2027.kt) et dans le planificateur. Ne fusionne pas sa branche : copie seulement l'appel une fois son fichier présent dans claude/sharp-knuth-ox64hf ; sinon passe.
7. Liste de matériel : quand TrekPackingList sera dans claude/sharp-knuth-ox64hf, utilise-la dans l'outil preparer_trek (section « Matériel conseillé »).
