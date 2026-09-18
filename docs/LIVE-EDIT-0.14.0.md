# Adaptation d’une séance en cours — 0.14.0

Étape du cahier des charges §83 et contrats §82, §96 et §101.10. Baseline 0.13.0 conservée. 415 tests réussis ; construction stricte complète et analyse Android terminées. Recette physique distincte.

## Décisions

- Ajouter, remplacer, retirer le travail restant et modifier l’ordre sur demande explicite, avec aperçu et confirmation. Les imports Health ne modifient toujours pas une séance active.
- Les anciennes étapes et leurs cibles ne sont pas réécrites. Une étape remplacée ou retirée reste dans le plan enregistré, marquée abandonnée pour la suite. Ses séries réelles sont conservées. Les nouveaux exercices reçoivent des identifiants distincts.
- Contrôle du matériel, de la charge, des doses, des allures, des restrictions et de la reprise. Pas de transfert automatique de charge entre mouvements ; pas d’équivalence physiologique inventée.
- Échauffement et retour au calme restent protégés. Les prérequis sont vérifiés. Une étape servant encore de prérequis ne peut pas être remplacée ou retirée par cet éditeur ; les étapes déjà réalisées conservent leur place lors du réordonnancement.
- Repos commencé conservé si l’étape change. Un nouveau mouvement passe par une transition d’installation. Une séance en pause le reste. Aucun minuteur ne valide le réalisé.
- Annulation immédiate de la dernière adaptation avant une autre action de séance. Les versions antérieures demeurent dans le journal. Les formulaires ne se ferment qu’après succès de la transaction.
- Une garde sur les révisions refuse un aperçu périmé. La validation est refaite avec le journal actuel puis vérifiée de nouveau au commit.
- Référence de volume par exercice fixée avant ses adaptations : ajouter des séries non réalisées ne réduit pas rétroactivement le crédit de celles déjà validées. Le référentiel reste un paramètre logiciel explicite, pas une mesure physiologique.
- La préparation d’une séance suivante et la réinitialisation complète utilisent la prescription encore active ; elles ne réintroduisent pas les étapes abandonnées lors d’un remplacement.

## Format et sécurité

VersionCode 21, moteur 0.14.0, schéma 10 pour protéger les nouveaux champs du journal contre un lecteur plus ancien. Migration SQLite 9→10 sans transformation des lignes ; anciennes migrations conservées. Permissions, identité, signature, réseau, dépendances et pack inchangés. Aucune connexion externe ajoutée. Les nouvelles références de volume et les instantanés d’annulation sont contrôlés lors de la lecture des sauvegardes ; un volume nul, négatif ou attribué à un exercice absent est refusée.

## Limites

L’éditeur ajoute les blocs de travail principal, tronc et mobilité ; il ne crée pas une nouvelle batterie de tests ni un échauffement spécialisé automatique. L’utilisateur choisit le mouvement et sa dose. Le réalisé non validé doit être ressaisi si l’adaptation change effectivement d’étape ; fermer sans appliquer conserve la saisie courante. Le déplacement de blocs comportant déjà du réalisé et le remplacement de prérequis nécessitent encore un parcours plus spécialisé. Recette physique Galaxy distincte des tests Android locaux.
