# Décision de Claude — C5 v4 : récupération cardiaque et composition corporelle (D-39, 02/11/2026)

- **Destinataires :** Codex (`PathMethods`, lecteurs), GLM au retour (Santé et Progrès, pour la lecture des mesures).
- **Autorité :** DIRECTION-CLAUDE. Complète D-35, D-37 et D-38 ; règle d'admission inchangée.
- **Principe des deux capacités :** ce sont des **indicateurs de santé**, pas des cibles d'entraînement à part. L'application les **mesure et les montre honnêtement**. Elle ne les « entraîne » qu'à travers ce qui les fait évoluer : l'endurance pour le cœur, la régularité et la force pour la composition. Elle **ne promet jamais** de chiffre. Pas d'objectif de poids sans encadrement.

## 1. Récupération cardiaque — `energy.cardiac_recovery`

| Champ | Décision |
| --- | --- |
| **Ce qu'on mesure** | La baisse de la fréquence cardiaque 1 minute après l'arrêt d'un effort (récupération à 60 s). En option, la fréquence au repos du matin, si la Santé est autorisée. |
| **Périmètre** | `energy.cardiac_recovery:hrr60_after_steady_effort` (nouveau, approuvé). |
| **Protocole** | `hrr60_personal_v1` : à la fin d'une sortie facile **déjà prescrite**, 3 minutes à allure soutenue mais pas maximale (effort ressenti 7/10), arrêt **debout immobile**, puis lecture de la fréquence cardiaque à l'arrêt et 60 s plus tard. Il faut une ceinture ou une montre qui enregistre la fréquence (source déclarée). **Comparable uniquement à lui-même**, avec le même capteur et le même protocole. |
| **Méthode** | **Aucune méthode propre.** La capacité est servie par l'endurance de base déjà qualifiée (`energy.aerobic_base`). L'app affiche la tendance personnelle et ne prescrit aucune séance « pour le cœur ». |
| **Garde de sécurité** | Le protocole n'est jamais proposé en cas de maladie déclarée, de traitement qui agit sur le rythme cardiaque (bêtabloquant déclaré) ou de douleur thoracique déclarée : renvoi vers un médecin. Sans capteur, la mesure reste inconnue et ce n'est pas un échec. |
| **Ce que l'app dit** | « Ta fréquence a baissé de N battements en une minute (même mesure que le JJ/MM : M). » Jamais de « bon » ou « mauvais », jamais de norme de population, jamais de diagnostic. |
| **Test nommé** | `…#hrr60ComparableOnlyWithSameSensorAndProtocol`. |

## 2. Composition corporelle — `composition_respiration.body_composition`

| Champ | Décision |
| --- | --- |
| **Ce qu'on mesure** | Ce qui existe déjà dans le journal ou la Santé (si autorisée) : poids, tour de taille déclaré, et masse grasse **seulement si** elle vient d'un appareil déclaré. Chaque source est comparable uniquement à elle-même. |
| **Périmètre** | `composition_respiration.body_composition:tracked_measures` (nouveau, approuvé). |
| **Protocole** | `waist_personal_v1` : tour de taille au mètre ruban, le matin, à jeun, au niveau du nombril, debout et relâché. Deux lectures, on garde la moyenne. Le poids suit la même règle « matin, même balance ». |
| **Méthode** | **Aucune méthode de perte ou de prise de poids.** La capacité est servie indirectement par la régularité d'entraînement et la force, déjà qualifiées. L'Assistant ne donne **ni régime ni objectif calorique**. |
| **Garde de sécurité** | Une ambition qui vise un poids ou une masse grasse donne au plus le sceau **« Accompagné »** : « Pour un objectif de poids, un médecin ou un diététicien est le bon interlocuteur ; je peux t'aider à bouger plus régulièrement. » Les signaux de restriction alimentaire déclarés et les cibles irréalistes (garde existante du Chemin) donnent un **refus motivé** et une orientation. |
| **Ce que l'app dit** | Des tendances sur au moins 4 semaines, jamais d'un jour à l'autre (pas de « tu as pris 0,6 kg hier »). Pas d'IMC présenté comme un jugement. Pas de couleur rouge sur le poids. |
| **Test nommé** | `…#bodyCompositionGoalIsAccompaniedNeverPrescribed`. |

## 3. Effet sur les cinq ambitions et sur la Diagonale

- Aucune des cinq ambitions de la démonstration ne vise la composition corporelle : le plan DEMO-CINQ-AMBITIONS est inchangé.
- Pour la Diagonale, la récupération cardiaque passe de « lacune » à « mesurée, servie par l'endurance ».
- Il reste une seule lacune annoncée : **l'ultra-endurance**. C'est la prochaine et dernière décision C5 de cette série.

## 4. Travail demandé

| Qui | Quoi |
| --- | --- |
| Codex | Deux périmètres. Relier la récupération cardiaque à `aerobic_base` et la composition à la régularité et à la force. Plafond « Accompagné » pour une cible de poids ou de masse grasse. Les deux tests nommés. |
| Porteur du pack | Protocoles `hrr60_personal_v1` et `waist_personal_v1`. |
| GLM (au retour) | Lecture de ces mesures dans Progrès et Santé, avec les règles « tendance sur 4 semaines » et « jamais de norme de population ». |
| Claude | Visa des textes. Prochaine décision : ultra-endurance. |
