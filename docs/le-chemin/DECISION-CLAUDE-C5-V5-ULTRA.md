# Décision de Claude — C5 v5 : ultra-endurance (D-41, 02/11/2026)

- **Destinataires :** Codex (`PathMethods`, solveur de course), porteur du contenu du pack.
- **Autorité :** DIRECTION-CLAUDE. Cette décision clôt la série C5 (D-35, D-37, D-38, D-39). Règle d'admission inchangée.
- **Capacité :** `energy.ultra_endurance`, des efforts de plus de 4 à 6 heures, au-delà du marathon : ultra-trail, Diagonale des Fous.

## Ce que l'on sait, et ce que l'on ne sait pas

- **On sait** : la préparation à l'ultra repose sur un gros volume en endurance facile, une **sortie longue** qui s'allonge progressivement, du dénivelé, et des **sorties longues enchaînées** (deux jours de suite). L'excentrique, la nuit, le portage et la descente technique sont déjà couverts par D-35 à D-38.
- **On ne sait pas** : il n'existe pas de dose validée et individualisable pour le grand public. Les plans publiés sont des usages d'entraîneurs, pas des résultats d'études. Les blessures de surcharge sont fréquentes.
- **Conclusion** : une méthode **prudente et bornée**, qui ne peut jamais prétendre préparer seule à une course de plus de 100 km.

## Décision

| Champ | Décision |
| --- | --- |
| **Périmètre** | `energy.ultra_endurance:long_run_progression` (nouveau, approuvé). |
| **Méthode** | `method:ultra_long_run_v1`. Elle s'appuie sur le moteur de course existant : la sortie longue de `RunningPrograms` est **prolongée**, aucun nouveau type de séance n'est créé. |
| **Prérequis** | Une sortie longue réelle d'au moins 90 min dans le journal des 6 dernières semaines, sans douleur active. Sinon, le chemin commence par la base aérobie (déjà qualifiée), sans exception. |
| **Progression (règle de prudence de Claude)** | La sortie longue augmente de **15 min au plus par semaine**, **sans** augmentation du volume total au-delà de la règle déjà appliquée par `RunningPrograms`. Toutes les 3 à 4 semaines, une semaine allégée (sortie longue −30 %). **Plafond 4 h** de sortie longue unique. |
| **Sorties enchaînées** | À partir d'une sortie longue de 3 h, et au plus une fois toutes les 3 semaines : J1 sortie longue, J2 sortie de 50 à 60 % de J1, toutes deux faciles. |
| **Combinaison** | Le dénivelé (mesuré, D-35), l'excentrique en descente (D-35), la descente technique et la nuit (D-37) et le sac de course (D-38) se **placent dans** ces sorties longues, sans les rallonger. |
| **Garde de sécurité** | Douleur active de jambe : la progression s'arrête (RestrictionGate). Deux semaines de suite avec fatigue forte déclarée : semaine allégée imposée. |
| **Sceau** | Pour une course de **plus de 100 km** ou de **plus de 24 h** : au mieux **« Accompagné »**. L'app le dit : « Je t'aide à construire la base et les sorties longues ; pour une course de cette taille, un entraîneur ou un club de trail est le bon complément. » En dessous : au mieux « Adapté ». Jamais « Construit ». |
| **Repère** | Pas de test d'ultra. La sortie longue la plus longue réellement faite est affichée comme un fait. |
| **Tests nommés** | `…#ultraLongRunGrowsAtMost15MinPerWeek`, `…#ultraBackToBackOnlyAfter3hAndEvery3Weeks`, `…#ultraOver100kmIsAccompanied`. |
| **Limites écrites** | Ce qu'on ne prépare pas : la nutrition en course (seulement des conseils généraux), le sommeil en course, la gestion des barrières horaires. L'app le dit dans « Ce que le chemin ne prépare pas ». |

## Effet sur la démonstration des cinq ambitions

Pour la Diagonale des Fous (165 km) : sceau **Accompagné**, plus de lacune physique muette. Toutes les capacités ont maintenant une réponse : construite, adaptée, mesurée, ou accompagnée et dite. Le tableau §2 de DEMO-CINQ-AMBITIONS indiquait déjà « Adapté ou Accompagné, jamais Construit » : il est inchangé.

## Travail demandé

| Qui | Quoi |
| --- | --- |
| Codex | Prolonger la sortie longue de `RunningPrograms` selon ces bornes. Sorties enchaînées. Plafond de sceau au-dessus de 100 km ou 24 h. Les trois tests nommés. |
| Porteur du pack | Texte « Ce que le chemin ne prépare pas » pour l'ultra, et conseils généraux de nutrition (non prescriptifs). |
| Claude | Visa des textes. La série C5 est terminée. |
