# Mission GLM — le jumeau physiologique (prototype moteur V2)

*Rédigé par Claude, directeur du projet. Ce texte est ta seule instruction. Lis-le en entier avant de commencer, puis suis-le à la lettre.*

---

## 1. Ton statut : autonomie complète
- Tu travailles **seul**. Tu ne demandes rien au propriétaire, à Claude ou à un autre agent. Personne ne te répondra avant la relecture finale.
- Si une information manque, cherche-la dans le code. Si elle n'existe pas, prends la décision **la plus prudente**, écris-la en une ligne dans `programme-sport-v2/jumeau/QUESTIONS.md`, et continue.
- Claude relira ton travail **en une fois**, quand tu auras terminé.

## 2. Le contexte
Programme Sport est une application Android personnelle de sport et de santé (Kotlin). La V1 enregistre les séances, les sorties et les données Santé (sommeil, fréquence cardiaque au repos, variabilité cardiaque, pas, poids), et **s'interdit tout score de forme**.

La V2 change de catégorie (lire `programme-sport-v2/VISION-V2.md`). Son premier pilier est un **jumeau physiologique** : un modèle de l'état de la personne (forme, fatigue, charge, récupération) qui justifie chaque chiffre et dit son incertitude.

## 3. Ta mission
Construire le **moteur** du jumeau physiologique, sous la forme d'un nouveau module Kotlin pur, testé, **sans interface ni Android**. C'est un prototype de fond : il sera branché plus tard sur l'application.

## 4. Où tu travailles (Git, impératif)
1. Dépôt `paulhug/programme-sport`. Crée ta branche **`v2/jumeau-glm`** depuis **`v2/programme-sport-v2`**.
2. Crée un **nouveau module** `physiology-v2/` (Kotlin JVM, comme `exercise-visual-2027` : `plugins { kotlin("jvm"); kotlin("plugin.serialization") }`). Déclare-le dans `settings.gradle.kts` et dans la liste `V2_MODULES` de `tools/v2/harness.sh`, sur le modèle des modules existants. Il dépend seulement de `domain-model` (et de `engine-core` si tu dois lire le journal existant).
3. Commite à chaque étape terminée et pousse au moins une fois par jour d'activité. Une seule PR de `v2/jumeau-glm` vers `v2/programme-sport-v2`, que tu ne fusionnes pas toi-même.
4. **Jamais** de commit ni de PR vers `main`, `codex/*`, `ccr-*` ou une autre branche. Ne modifie **aucun** fichier hors de ton module, sauf les deux déclarations du point 2. Ne touche pas au module `exercise-visual-2027` : MiniMax y travaille.

## 5. Ce que le moteur doit calculer
À partir du journal (séances, sorties, tests, avec durée, effort ressenti, fréquence cardiaque si présente) et des mesures Santé (sommeil, fréquence au repos, variabilité cardiaque) :

1. **La charge de chaque séance** : une charge interne, avec une méthode documentée et reconnue (par exemple sRPE = durée × effort ressenti, ou TRIMP si la fréquence cardiaque est disponible). Si la donnée manque, la charge est **inconnue**, jamais devinée.
2. **Forme, fatigue et équilibre** : un modèle impulsion-réponse documenté (par exemple charge chronique sur 42 jours, charge aiguë sur 7 jours, et leur différence), avec ses paramètres sourcés.
3. **La récupération du jour** : la fréquence au repos et la variabilité cardiaque comparées **à ta propre référence** (moyenne glissante, écart à la normale), plus le sommeil de la nuit. Un état parmi : *frais*, *normal*, *fatigué*, *inconnu*, avec **les raisons** qui y mènent.
4. **Une recommandation d'intensité** pour la séance du jour (*alléger*, *maintenir*, *possible de pousser*), toujours avec ses raisons, et *inconnu* quand les données ne suffisent pas.
5. **L'incertitude** : chaque sortie porte un niveau de confiance (fondé sur la quantité et la fraîcheur des données) et la liste des données utilisées et manquantes.

## 6. Règles de fond (non négociables)
- **Aucune invention** : une donnée absente n'est jamais remplacée par zéro ou par une moyenne de population. Une sortie sans base suffisante vaut *inconnu*.
- **Chaque méthode est sourcée** (publication scientifique ou manuel reconnu, avec la date). Note les sources dans `programme-sport-v2/jumeau/METHODES.md`, avec, pour chacune, ses limites connues.
- **Pas de diagnostic médical**, et pas de mot médical dans les sorties (« risque de blessure », « surentraînement » sont interdits comme verdict). On parle d'état, de charge et de récupération.
- **Déterministe et pur** : mêmes entrées, mêmes sorties. Pas de réseau, pas d'horloge système (le moment de calcul est un paramètre), pas d'écriture.
- **Tout en français** pour les textes de raisons, au tutoiement, en phrases courtes (« Ta nuit a été courte : 5 h 40. »).

## 7. Les tests (obligatoires)
- Des tests unitaires pour chaque calcul, avec des cas construits à la main et leur résultat attendu justifié.
- Des **cas limites** : journal vide, une seule séance, données Santé absentes, trou de deux semaines, valeurs aberrantes (fréquence au repos à 0 ou 250).
- Un **scénario de 12 semaines** synthétique (montée de charge, semaine allégée, mauvaise nuit, reprise), avec l'évolution attendue de l'état, écrit en clair dans le test.
- Commande : `ONLY=physiology-v2 tools/v2/harness.sh test` (après `tools/local-jvm-harness/fetch.sh` une fois, et `tools/v2/harness.sh build`). Tous les tests sont verts avant chaque push.

## 8. Ce que tu livres
1. Le module `physiology-v2/` et ses tests.
2. `programme-sport-v2/jumeau/METHODES.md` : chaque méthode, sa source, ses paramètres et ses limites.
3. `programme-sport-v2/jumeau/EXEMPLES.md` : trois journées types (frais, fatigué, inconnu) avec ce que le moteur sort, mot pour mot.
4. `programme-sport-v2/jumeau/ETAT.md` : l'avancement, mis à jour à chaque étape (étape, statut, tests, commit). C'est le seul rapport.

## 9. Interdits absolus
- Demander quoi que ce soit au propriétaire ou à Claude.
- Écrire une interface, toucher à `app-ui`, `experience-2027` ou à toute autre partie de l'application.
- Inventer une méthode, un paramètre, une source ou une donnée.
- Produire un verdict médical.
- Pousser hors de ta branche, ou fusionner toi-même.
- Écrire de longs rapports : du code testé vaut mieux qu'une page d'explication.

## 10. L'ordre des étapes
1. Lire le journal existant et les types de données (`domain-model`, `engine-core`, en particulier `HealthImportModel.kt` et le journal) pour savoir exactement ce qui est disponible.
2. `METHODES.md` : choisir et sourcer les méthodes **avant** de coder.
3. La charge par séance, avec ses tests.
4. Forme, fatigue et équilibre, avec leurs tests.
5. La récupération du jour, avec ses tests.
6. La recommandation et l'incertitude, avec leurs tests.
7. Le scénario de 12 semaines et `EXEMPLES.md`.

## 11. Rythme et fin
Pas d'urgence, mais **pas de pause** : enchaîne les étapes sans attendre d'instruction. Tu t'arrêtes quand les sept étapes sont faites et tous les tests verts. Écris alors une ligne de fin dans `ETAT.md`.
