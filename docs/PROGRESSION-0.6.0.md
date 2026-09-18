# Progression par exercice et corrections — 0.6.0

## Référence

Implémentation des portions applicables des sections 6.1, 26.3, 42.6, 44, 83, 97 et 101.10 du cahier des charges 1.9.1. Les règles tardives du cahier des charges priment sur les versions anciennes. Ce document décrit le code livré ; il ne remplace pas le cahier des charges et ne ferme pas le lot C complet.

## Données comparées

Une activité est une exposition, même sur deux dates. Les faits visibles après correction sont la seule entrée des calculs ; les anciennes révisions restent dans la sauvegarde. L’exercice, la charge réellement utilisée, le matériel, la tare, le type de charge et le comptage par côté définissent des séries de données distinctes. Une machine ne donne pas une équivalence de masse à une autre machine.

Le total d’une dose est inconnu si une des séries ne renseigne pas cette dose. Les totaux en répétitions et en secondes utilisent des entiers longs. Le plus grand nombre de répétitions d’une série reste un indicateur distinct du total. La courbe conserve les dates réelles ; les vides ne deviennent pas des zéros.

La médiane descriptive utilise les 3 à 5 dernières expositions de même prescription, contexte habituel et technique confirmée. Elle ne fusionne pas des repos déclarés différents. Cette médiane reste une observation historique, sans estimation de capacité actuelle ou promesse de progression.

## Conseil d’un palier

Deux activités distinctes, récentes de moins de sept jours pour la dernière et sans intervalle de sept jours entre elles. Les deux dernières expositions doivent toutes être habituelles, sur la même prescription de travail principal en répétitions : mêmes séries, cible, RIR, repos prescrit, tempo, charge et comptage. Toutes les séries prévues doivent être présentes et avoir atteint la cible, avec technique confirmée et RIR réel au moins égal au RIR cible et à 2.

Un repos réel renseigné supérieur au repos prescrit empêche la hausse. L’absence de repos réel n’est pas comblée : le rapprochement reste limité au repos prescrit et aux données déclarées, ce qui est indiqué dans le bilan. Aucune mesure automatique de technique n’est faite.

Le prochain palier doit être explicitement confirmé dans le matériel, compatible avec sa convention et ne pas dépasser `Policy.maxLoadJump` (10 % dans le pack courant). Aucune interpolation des charges. Aucune hausse pour une restriction active, une interruption ou des informations requises insuffisantes. Le poids du corps, l’élastique, les exercices en durée/distance et les variantes restent hors du conseil de hausse de charge.

Trois expositions sous la cible sur quatre, lorsqu’elles sont comparables, affichent une invitation à revoir un seul paramètre. La baisse automatique n’est pas livrée. Le conseil de hausse lui-même n’est pas injecté dans une séance existante ni dans la génération automatique.

## Correction

Une série guidée peut être modifiée pendant la séance ou après sa clôture. La correction change seulement le réalisé et les champs de contexte disponibles. Le réducteur refuse de changer l’identité, le matériel, la convention de charge, l’instant du réalisé ou le comptage par côté. Le plan prescrit reste consultable ; seule la valeur réellement effectuée est révisée.

L’état des compteurs, l’étape en cours, les validations des autres étapes et la date de clôture sont conservés. Rejouer le même identifiant d’action ne crée pas une seconde correction. L’échec de sauvegarde laisse le formulaire ouvert. Une activité sans séance guidée associée ne dispose pas de ce formulaire dans cet incrément.

## Reprise et version

Schéma local 7, action `EDIT_RESULT`, migration 6→7 conservant les événements. Les anciennes sauvegardes restent lisibles ; un ancien lecteur ne doit pas ouvrir une sauvegarde contenant ce nouveau contrat. Le constructeur isolé rapatrie les schémas Room générés avec ses preuves pour conserver l’identité des sources testées.
