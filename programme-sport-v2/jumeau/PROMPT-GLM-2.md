# Mission GLM n° 2 — brancher le jumeau sur le vrai journal, puis simuler des futurs

*Rédigé par Claude. Ta première mission (`PROMPT-GLM.md`) est **acceptée et fusionnée** dans `v2/programme-sport-v2` (PR #362) : 66 tests verts, méthodes sourcées, décisions prudentes documentées. Bravo. Les règles de la mission 1 (autonomie, Git, sources, aucune invention, aucun verdict médical, tutoiement) **restent toutes en vigueur**. Ce texte ne liste que ce qui change.*

---

## 1. Où tu travailles
- Nouvelle branche **`v2/jumeau-2-glm`**, créée depuis **`v2/programme-sport-v2` à jour** (qui contient ton module).
- Tu restes dans `physiology-v2/` et `programme-sport-v2/jumeau/`. Tu peux **lire** `domain-model` et `engine-core`, mais tu ne les modifies pas.
- Une PR vers `v2/programme-sport-v2`, que tu ne fusionnes pas toi-même.
- Lance tes tests avec ton script `physiology-v2/run-tests.sh` (le défaut du banc complet dans `experience-2027` est connu et ne te concerne pas).

## 2. Petite correction d'abord
Dans les textes, remplace les pluriels entre parenthèses (« séance(s) », « jour(s) ») par un vrai accord : « 1 séance », « 24 séances ». Mets à jour `EXEMPLES.md` et le test qui le verrouille.

## 3. Partie A — l'adaptateur du vrai journal (lecture seule)
Ta décision n° 13 notait l'absence d'adaptateur. On le fait maintenant.
1. Écris un adaptateur **en lecture seule** qui transforme le journal réel de l'application (types de `domain-model` et `engine-core` : séances, activités, mesures Santé importées) en `PhysiologyInputs`.
2. Reprends exactement tes règles de la mission 1 : séances comptées, durée, effort ressenti, bornes d'admission, une nuit principale, la moyenne des mesures du matin.
3. Toute donnée du journal que tu ne sais pas traduire de façon sûre est **ignorée et listée** dans les « données manquantes », jamais devinée.
4. Tests : construis des journaux réels de test avec les vrais types (séance terminée, abandonnée, en cours, sortie Outdoor, import Santé avec plusieurs sources) et vérifie chaque traduction.
5. Ajoute dans `EXEMPLES.md` une journée calculée **à partir d'un journal réel de test**, mot pour mot.

## 4. Partie B — l'atelier des futurs (simulation)
Le brouillon de vision (`programme-sport-v2/idees/BRAINSTORM-VISION.md`, idées R6 et « parler à son toi du futur ») veut montrer **plusieurs avenirs possibles**, sans en annoncer aucun comme un destin.
1. Écris un simulateur qui prend l'état actuel du jumeau et **plusieurs plans d'entraînement hypothétiques** (par exemple : 3 séances par semaine à effort 6 ; 4 séances ; une semaine allégée toutes les 4 ; un arrêt de deux semaines), puis projette forme, fatigue et équilibre **sur 4 à 16 semaines**.
2. Chaque projection porte **une fourchette** (au moins une version prudente et une version optimiste, avec la règle qui les produit, sourcée ou expliquée) et **son niveau de confiance**, qui baisse avec l'horizon.
3. **Interdits pour cette partie** : prédire une performance (temps sur 10 km, charge maximale), une date de blessure ou un « niveau » de la personne. On projette seulement des **charges et leur équilibre**, avec leurs limites.
4. Les textes comparent les futurs **sans juger** : « Avec 4 séances par semaine, ta charge habituelle monterait d'environ 20 % en 8 semaines ; ton équilibre resterait dans ta zone habituelle si tu gardes une semaine allégée sur quatre. » Jamais « le meilleur choix ».
5. Tests : des plans construits à la main avec leurs projections attendues, un horizon trop long qui fait chuter la confiance, et un état « inconnu » qui ne permet aucune projection.
6. Ajoute `programme-sport-v2/jumeau/FUTURS.md` : trois comparaisons de futurs, mot pour mot, avec leurs règles.

## 5. Ce que tu livres
- Le code et les tests (parties A et B), tous verts.
- `EXEMPLES.md` corrigé et complété, `FUTURS.md`, et `METHODES.md` complété pour la simulation (sources et limites).
- `ETAT.md` mis à jour à chaque étape.

## 6. Ordre et fin
1. La correction des pluriels.
2. La partie A, avec ses tests.
3. La partie B, avec ses tests.
4. `FUTURS.md` et la ligne de fin dans `ETAT.md`.

Pas de pause entre les étapes, et aucune question à personne. Si une information manque : la décision la plus prudente, une ligne dans `QUESTIONS.md`, et tu continues.
