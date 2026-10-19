# L-CL-29 — captures SYNTHÉTIQUES (Robolectric, 360 × 640 dp)

Pas un essai sur Galaxy. Journal vide ou bancs de démonstration ; aucune donnée personnelle.

Les PNG ne sont pas versionnés (`.gitignore` : `docs/evidence/**/*.png`) ; ils sont joints au relais et se régénèrent
par les tests Robolectric nommés au contrat (`build/screenshots/`).

| Capture | Banc | Ce qu'elle montre |
|---|---|---|
| `switch-01-natation-confirmation.png` | HEAD Codex `3ce4791d` + correctif retiré (doublon de `6309bdf7`), vrai moteur | case « piscine surveillée » non cochée, « Continuer » désactivé |
| `switch-02-natation-proposition.png` | idem | proposition réelle : blocs, prescriptions, « À savoir » en trois lignes sans doublon |
| `switch-03-vma-refus.png` | idem | VMA refusée sur l'option : « Faire le test Luc Léger », « Voir une course facile » |
| `switch-04-musculation-200.png` | idem, police 200 % | proposition haut du corps sans matériel, rien de coupé |
| `switch-05-mobilite-duree-refusee.png` | idem | refus typé de durée (`BUDGET_TOO_SHORT`) avec son action |
| `switch-06-depart-refuse-proposition-gardee.png` | HEAD Codex `6a7994da` + correctif ciblé, vrai moteur | départ refusé : la proposition reste, le refus est dit au-dessus de « Commencer » inactif |
| `switch-07-assistant-sans-materiel-200.png` | idem, police 200 % | « muscu sans matériel » de l'Assistant : proposition directe, la question du matériel n'est pas reposée |
| `planning-01-objectifs-200.png` | branche Claude, démonstration | « Pour vos objectifs » : pour cet objectif / utile aussi / cause typée |
| `planning-02-non-placees-200.png` | idem | causes typées par objectif, jour écarté, puis « Détail du Coach » |
| `planning-03-feuille-tractions.png` | idem | feuille d'un objectif : la cause même quand une autre séance lui sert |
| `planning-04-barre-signal-perdu-200.png` | idem | barre de reprise : « signal GPS perdu », ton « à vérifier » |
