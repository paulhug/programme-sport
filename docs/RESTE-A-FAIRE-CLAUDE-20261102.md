# Ce qui reste à faire — vue de Claude (02/11/2026), pour la répartition par Work

Sans bêta : tout ce qui reste pour une application finie. Work compare avec son propre registre et répartit les agents Codex. **Claude = point 10, puis 4.** Le reste est libre pour Codex, sauf mention contraire.

| # | Tâche | Porteur proposé | Dépend de | Taille |
| --- | --- | --- | --- | --- |
| **A1** | Assembler #285 : CW040, CW045, CW047 (9 titres Révisions), #321 (9 reformulations), #322, #314, raccord IA CW044 | Codex | — | M |
| **A2** | Démonstration « Cinq ambitions » ([plan](le-chemin/DEMO-CINQ-AMBITIONS.md)) : émulateur → S21+ → verdict Claude → propriétaire | Codex (sous-agents), Claude juge | A1 | M |
| **A3** | Fusion de la convergence vers `main` (rien depuis le 31/10) | Work | A2 | S |
| **B4** | C5 suivant : ultra, nuit, descente technique, portage chargé, récupération cardiaque, composition corporelle | **Claude** (décisions), puis Codex (code) | — | L |
| **B5** | HYROX, enchaînements vélo-course, natation : de déclaratif à préparé | Codex | décisions D-35 existantes | M |
| **B6** | Petits trous : `pushup_submax`, Cooper → zones, 4 croquis manquants | Codex / porteur des guides | — | S |
| **C7** | Mort de processus, Keystore matériel, restauration de sauvegarde sur appareil réel | Codex | — | M |
| **C8** | Samsung Santé avec autorisation réelle, J+2 (saisie et autorisation), Nano et GPU sur téléphone | Codex | — | M |
| **C9** | LiteRT 0.19 (#270, #272) : qualifier ou abandonner | Codex | — | M |
| **C10** | **Carte lente et saccadée** (constat du propriétaire sur S25+, 01/11). Personne ne la porte : #281 n'a rien changé « sans cause démontrée » et son protocole de mesure n'a jamais été exécuté. Mesurer d'abord sur S21+/S25+ (première carte utilisable, premières tuiles, glisser et zoomer, images par seconde), puis corriger la cause mesurée | **Codex (performance, Work)** | — | M |
| **D10** | **IA en ligne réelle** : jamais une réponse effective (0,00 € au test S25+ du 01/11). Diagnostic et test S21+ | **Claude** (diagnostic, protocole), Codex (exécution appareil) | — | S |
| **D11** | Mesure de la qualité de l'IA : corpus de questions réelles, grille, taux d'erreur | Claude (après D10), Codex (exécution) | D10 | M |
| **E12** | Progrès et Santé : #307, #279, #283 | GLM (au repos) — Codex peut prendre les contre-épreuves | — | M |

Tailles : S < 1 jour d'agent, M = 1 à 3, L = plusieurs lots.

**Parallélisable tout de suite** : A1, B5, B6, C7, C8, C9, **C10** et D10 (Claude). A2 attend A1, A3 attend A2, D11 attend D10.
