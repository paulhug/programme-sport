# Programme Sport 0.8.0 · essai 2

Cette version ajoute un parcours de prise de repères par exercice et relie son bilan à la préparation d’une séance habituelle. Les exigences initiales et tous les compléments restent applicables ; la V1 complète reste à terminer.

## Nouveautés

- **Aujourd’hui → Prendre des repères sur un exercice** : 22 mouvements courants, au poids du corps, avec charges libres ou sur machines. Choisir une difficulté facile aujourd’hui, confirmer le matériel et sélectionner explicitement les charges de travail et d’échauffement.
- **Séance détaillée** : préparation générale et spécifique, 2 séries sous-maximales, tronc, mobilité et retour au calme. Le format propose 6 répétitions, 90 s de repos et un RIR cible de 4 ; répétitions et repos sont ajustables dans les limites affichées. Les anciennes charges ne remplissent pas le formulaire.
- **Fiche et retour sans perte des champs** : les valeurs restent présentes après consultation du mouvement, confirmation du matériel et aller-retour dans l’aperçu.
- **Bilan dans le journal** : distingue une référence exploitable d’une série manquante, d’un RIR inconnu, d’une technique à confirmer ou de conditions différentes. Un résultat incomplet reste conservé ; aucune donnée absente n’est inventée.
- **Passage à une séance habituelle** : « Préparer la suite de cette séance » conserve la charge lorsque les repères sont complets. La calibration d’origine reste intacte. Deux réussites habituelles comparables restent nécessaires avant une hausse de charge.
- **Recalcul après correction** : retirer un RIR auparavant saisi retire aussi la validation dérivée du repère. Les règles de reprise après interruption restent actives.

## Vérifications

**198 tests réussis**, sans échec ni test ignoré : 129 tests moteur, 19 tests des services/cartes et 50 tests Android locaux. Android Lint ne signale aucune anomalie. La dernière vérification complète s’est terminée en 82.9 secondes (construction incrémentale). Signature identique à celle des versions précédentes de l’essai 2.

Contrôles : 22 séances complètes, charges et tares, dosage explicite, séries partielles, échauffements seuls, données inconnues/futures/anciennes, contextes spéciaux, passage calibration → séance habituelle, corrections, retour depuis une fiche, absence d’activité avant démarrage et export/restauration.

Moteur 0.8.0, base 8, pack 1.3.0. La structure des sauvegardes reste inchangée. Les règles détaillées sont dans `docs/REPERES-0.8.0.md`. Les captures utilisent uniquement des données synthétiques, absentes de l’application installée.

## Installation

Exporter le journal JSON depuis Profil, puis installer **Programme-Sport-0.8.0-essai2.apk** par-dessus **Programme Sport · essai 2**, sans désinstaller. Même identité et même certificat que les versions 0.4.2 à 0.7.0 ; code de version 11.

Pour 0.4.1 ou un brouillon antérieur, conserver l’ancienne application, exporter son JSON et le restaurer dans l’essai 2 installé à côté.

## Limites et suite

Ce parcours est une prise de repères sous-maximale déclarée, pas un test maximal réglementaire ni une mesure de capacité physiologique. Les mouvements balistiques, les variantes complexes, les mesures séparées gauche/droite et les calibrations course/ruck restent à traiter. Le choix d’une charge facile et l’exécution correcte ne sont pas vérifiés par une caméra ou un capteur.

La progression par variantes, les cycles course/ruck, la gestion anatomique avancée de la fatigue et les intégrations Health Connect/Strava restent à terminer. La recette physique de cette version sur le Galaxy S25+ reste à faire.

Les cartes et leurs correctifs précédents, le GPX, les 200 fiches, le lexique, les corrections de séries et le suivi par exercice restent inclus. Aucun nouvel essai réseau d’une boucle de 200 km n’est revendiqué. La liste des exigences encore ouvertes est conservée dans `docs/COUVERTURE.md`.
