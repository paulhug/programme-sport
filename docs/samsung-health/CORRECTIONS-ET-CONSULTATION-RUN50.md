# Consolidation des fiches après run49 — checkpoint de développement

Le mandat reste la directive Run49. Ce document décrit le travail après le socle P0
`be02600e337e3e040122a64803c484028a3a9d9f`, pas une livraison Galaxy. Aucun nouvel APK
n'est encore signé ; la sauvegarde portable et le balayage transversal restent à terminer.

## Parcours raccordés

Samsung et Health Connect ouvrent les mêmes fiches, à partir de `HealthDataWorkspace`.
« Mes corrections » permet de confirmer un rapprochement temporel, de déclarer deux
observations distinctes et de choisir une source pour une métrique dans cet événement.
Chaque action demande une confirmation locale. « Revenir au choix automatique » ajoute
une décision inverse ; sélectionner à nouveau la source rétablit le choix. Les observations
fournisseur ne sont jamais modifiées. L'historique affiche les 20 dernières commandes
concernant la fiche, avec un compte explicite des commandes conservées.

Les choix se réfèrent à SHA-256 de la clé source canonique, pas à l'identifiant volatile
de l'épisode ni à une révision. La préférence métrique suit la même clé et le même chemin
de champ lors d'une révision. Une source absente, un champ disparu/non interprétable ou
deux préférences concurrentes après une réunion de sources donnent une valeur indisponible
avec une explication. Aucun transfert implicite à une autre source. Une réapparition
compatible de la source réactive la préférence, qui n'a pas été effacée.

Le moteur d'identité existant reste unique et applique les décisions personnelles dans sa
comparaison complète des paires. Il ne réalise pas de fermeture transitive de A~B~C. Les
intervalles disjoints ne sont pas fusionnés ; une correction visant une source déplacée hors
de la fenêtre reste historique. Un groupe concurrent peut rester ambigu malgré une paire
confirmée : le texte décrit cette limite. Le rapprochement personnel a un libellé distinct
d'une déduction automatique, et chaque règle est conservée dans l'audit reconstructible.

## Stockage et portée

Journal de commandes borné (2 000 commandes, 900 000 octets) dans `settings.personal_corrections`
du stockage SQLCipher existant. Transaction, idempotence par identifiant de commande et refus
d'un contenu différent sous le même identifiant. Aucune migration destructive, schéma 2
inchangé. Une limite atteinte refuse la nouvelle décision sans supprimer l'historique.
La purge autorisée des données santé purge aussi ces décisions. Les commandes/points ne
vont ni dans les logs ni dans SavedState ; les flags d'ouverture et numéros de page seulement.
Les protections existantes des écrans et dialogues restent actives.

Portée livrée à ce checkpoint : paire d'observations pour l'identité et événement/métrique
pour le choix de source. La saisie d'une valeur personnelle remplaçante, le changement de
type déclaré et l'exclusion arbitraire d'un point ne sont pas présentés comme livrés ici.
La restauration des commandes reste à raccorder au parcours portable du même cycle.

## Graphiques et tableaux

Un toucher sur une courbe choisit le point source réel le plus proche, même s'il a été omis
du dessin min/max. L'instant choisi est partagé entre les courbes ; les valeurs voisines
conservent leur propre horodatage. Au-delà de cinq minutes, l'absence est affichée sans
interpolation. Nanosecondes, décalage local, valeur et accès au record original sont disponibles.
Le repère reste en mémoire d'écran ; il n'est pas sérialisé comme donnée de santé dans SavedState.

Les séries possèdent un tableau de 25 points par page, tri chronologique ou par valeur,
croissant/décroissant. Ces tris portent sur la vue et ne mutent pas l'ordre archivé. Les
conversions d'affichage sont celles du présentateur exact existant. Les phases de sommeil
possèdent un tableau de 20 intervalles par page, avec bornes et fuseau, même si les phases
se chevauchent. Les comptes et bornes d'affichage ne réduisent pas l'import.

## Vérification locale

77 tests de domaine ciblés santé/identité/métriques passent, dont 7 nouveaux tests de
corrections. Les 3 nouveaux tests de stockage SQLite natif et le parcours Compose de correction
360 × 640, police 130 %, passent. Ils couvrent révision, relecture dix fois, absence/réapparition,
préférences concurrentes, retour automatique, absence de pont transitif, rollback et purge.
Les deux parcours supplémentaires de tableau trié/paginé et d’inspection d’un point original
non dessiné par la décimation passent aussi (nanosecondes conservées). Captures synthétiques
360 × 640 / 130 % produites pour contrôle visuel ; pas des captures Galaxy.

Ces tests sont synthétiques. SQLite natif Robolectric vérifie les transactions utilisées par
le magasin ; il ne prouve pas le chargement de SQLCipher sur Galaxy. Aucun retour physique,
aucune sauvegarde personnelle et aucune modification de l'Assistant dans ce checkpoint.
