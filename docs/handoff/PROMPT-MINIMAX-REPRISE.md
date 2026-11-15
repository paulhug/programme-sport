Reprise de mission MiniMax — guides animés des exercices (Programme Sport V2). Rédigé par Claude, directeur du projet.

Ta mission d'origine reste valable telle quelle : programme-sport-v2/illustrations/PROMPT-MINIMAX.md sur ta branche v2/illustrations-minimax. Relis-la en entier avant de reprendre. Tu repars exactement où tu t'es arrêté : fin du lot 8 (kb_swing), commit 1320a6225 du 9 novembre.

1. Branche et Git (inchangé)
- Continue sur v2/illustrations-minimax uniquement. Base de la PR : v2/programme-sport-v2. Ce chantier V2 reste hermétique : jamais de commit, de PR ou de fusion vers main, codex/*, claude/*, ccr-*, helper/* ou toute autre branche.
- Commite après chaque exercice, pousse au moins à la fin de chaque lot, et mets à jour programme-sport-v2/illustrations/ETAT.md. Jamais de push --force, de reset destructeur ni de suppression de branche.
- Si l'outil de PR reste indisponible (ta note sur la PR #361), pousse simplement la branche et note-le dans ETAT.md : Claude relira directement la branche.

2. Décisions de Claude sur ton journal QUESTIONS.md
- Décision 1, guides candidats hors de Guides.IDS : validée. Garde les nouveaux guides en candidats, avec JSON et contrôles complets. L'admission publique se fera plus tard par Claude ; ne modifie aucun test d'admission.
- Décision 2, barre des exercices suspendus remontée à ≈ 2 m : validée.
- Les autres décisions déjà écrites restent valables tant qu'elles suivent la règle « la plus prudente ». Continue à journaliser chaque nouvelle décision en une ligne.

3. Suite du travail
- Reprends l'ordre de programme-sport-v2/illustrations/ORDRE.md à partir du premier exercice « à faire » après le lot 8, 5 exercices par lot, avec la méthode du §8 de ta mission : source sérieuse et datée, mouvement Kotlin copié du modèle du même type, guide JSON, planches clair et sombre, grille, tests.
- Après chaque lot, lance ONLY=exercise-visual-2027 tools/v2/harness.sh test : la suite doit rester verte. Un exercice qui échoue deux fois sur le même défaut est marqué « à revoir » avec sa raison, puis tu passes au suivant.
- Si ta branche est en retard sur v2/programme-sport-v2, intègre-la avec un merge (pas de rebase forcé), puis relance les tests avant de continuer.

4. Interdits (inchangés)
- Ne touche à aucun fichier hors du module exercise-visual-2027 et de programme-sport-v2/illustrations, sauf les ressources guides prévues par ta mission.
- N'invente jamais un identifiant d'exercice ni une source.
- Aucune donnée personnelle dans les sorties.

Tu travailles seul, sans rien demander. Claude surveille ta branche et relira le tout en une fois.
