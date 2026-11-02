> **SUPERSEDED le 02/11/2026 :** le C4 de référence est celui de Codex (`codex/chemin-c4-multiagents-20261102`), construit en parallèle. Mon code C4 est retiré. Mes 12 scénarios sont conservés dans [C4-SCENARIOS-ACCEPTATION.kt.txt](C4-SCENARIOS-ACCEPTATION.kt.txt) comme tests de validation proposés pour son C4. L'outil `composer_chemin` sera rebranché sur son C4 à la réception.

# Le Chemin — C4 « Composer et vérifier », version 1 (02/11/2026)

Auteur : Claude. Code : `engine-core/.../chemin/CheminComposer.kt`. Tests : `CheminC4ComposerTest` (12).

## Ce que fait C4

`CheminComposer.compose(AmbitionSpec, Situation)` produit un **chemin** à partir d'une ambition comprise (C2) et de la situation connue de la personne (journal des 28 derniers jours, tests des 90 derniers jours, douleurs actives).

1. **Couverture, capacité par capacité.**
   - **Solveur** : un programme existant du moteur calcule les doses à chaque séance (course, endurance à la demande, natation, HYROX et enchaînements, préhension, force, gainage, mobilité).
   - **Méthode documentée** : les dossiers C5 sont « NON_PRESCRIPTIF ». Elle mène à « mesurer d'abord », jamais à un volume.
   - **Accompagné** : apnée, escalade, combat et disciplines inconnues (kitesurf…). Le corps est préparé, la technique s'apprend avec un encadrement qualifié.
   - **En pause** : une douleur active touche la capacité.
   - **Lacune** : la capacité n'est couverte par rien, et c'est dit.
2. **Chapitres.**
   - Pour un résultat : Situer (si des mesures manquent), Construire, Spécifique, Atteindre.
   - Pour une habitude ou une découverte : Démarrer, Installer, Tenir.
   - Chaque chapitre a ses critères d'entrée et de sortie, et sa durée tirée de l'échéance dite.
3. **D'abord.** Les tests du pack à faire pour situer le point de départ (aucune valeur supposée), les mesures des méthodes documentées, et les renvois vers un encadrement.
4. **Rythme et répartition.** Le rythme vient de ce que la personne dit (« 3 fois par semaine »), sinon de son rythme récent, sinon d'un rythme prudent, toujours marqué « à confirmer ». **Seuls les solveurs reçoivent des séances.**
5. **Sceau.**
   - **Couvert** : tout est couvert par un solveur ;
   - **Partiel** : une méthode documentée ou une lacune ;
   - **Accompagné** : une pratique encadrée ;
   - **Refusé** : la garde de C2 a refusé.
6. **Négociation.** Si l'échéance est plus courte que le repère général de préparation de l'archétype (par exemple 16 semaines pour un marathon), le chemin propose des options au lieu de forcer :
   - repousser l'échéance ;
   - viser de terminer plutôt qu'un chrono ;
   - passer par un objectif intermédiaire.

## Le vérificateur (`CheminVerifier`)

Il est indépendant du compositeur. Il refuse :
- une capacité sans couverture déclarée ;
- une dose sans solveur ;
- un budget dépassé ;
- une capacité en pause qui reçoit des séances ;
- un sceau trop haut (« Couvert » avec une méthode ou une lacune, pratique encadrée sans « Accompagné ») ;
- des chapitres qui dépassent l'échéance.

L'outil `composer_chemin` de l'Assistant ne rend rien si le vérificateur refuse.

## Démonstration « cinq ambitions, une seule machine » (plan directeur §8)

| Ambition | Résultat |
| --- | --- |
| Marathon de Paris en 3 h 15 l'an prochain | 52 semaines, programme de course du moteur, chapitre final « viser 3 h 15 » |
| Réussir le grand écart | Mobilité de hanche par axe : méthode documentée, mesurer d'abord, aucune dose |
| Terminer la Diagonale des Fous dans deux ans | 104 semaines, sceau Partiel. Ultra, dénivelé et excentrique documentés ; descente technique, nuit et portage en lacunes dites. Les séances vont à l'endurance couverte. |
| Tenir une minute en apnée | Accompagné : préparation sèche, jamais seul dans l'eau |
| Me mettre au kitesurf cet été | Accompagné : gainage, préhension, équilibre et endurance couverts ; technique en école |

Cas de contrôle :
- marathon dans 3 semaines : négocié ;
- douleur au genou : capacités d'impact en pause, sans séance ;
- perte de 6 kg en 10 jours : refusé par la garde ;
- plan falsifié : refusé par le vérificateur.

**Aucune ligne de code n'est propre à une ambition :** les cinq passent par la même table de couverture.

## Ce qui reste (C5 à C7)

- **C5 :** qualifier des méthodes (doses bornées, critère de passage) pour que « méthode documentée » devienne « solveur ».
- **C6 :** l'expérience Ambition (entrée par l'orbe, page Ambition, sceau, chemin sur le Fil).
- **C7 :** la révision du chemin à partir des faits.
- **Branchement de C3 :** le lecteur des capacités de Codex (`codex/chemin-c3-capacity-state-20261030`) remplacera la lecture simple de la situation.
