# Consolidation des fiches après run49 — lot Run50

Le mandat reste la directive Run49. Ce document décrit le travail après le socle P0
`be02600e337e3e040122a64803c484028a3a9d9f`. Le lot est livré dans l’APK signé Run50,
source `1e0c66c`, après gate local/CI et contrôle des octets ; voir GATE-FINAL-RUN50 et HANDOFF.
Les résultats de checkpoints ci-dessous sont historiques. Aucune validation Galaxy revendiquée.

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

Portée raccordée : paire d'observations pour l'identité, événement/métrique pour le choix de
source, type personnel d'une activité et exclusion/réintégration d'une observation ponctuelle.
Le type personnel agit sur la fiche, les filtres et la classe de comparaison ; il reste distinct
du type fournisseur et ne force pas un rapprochement. Des types personnels concurrents après
fusion empêchent la comparaison jusqu'à un nouveau choix. Le retour au type source est journalisé.

Une exclusion vise la clé source et l'empreinte canonique de l'instant, de la fin, de la métrique
et de sa quantité brute (valeur/unité). Une révision de métadonnées ou un changement d'ordre ne
l'efface pas ; une mesure corrigée, une unité ou une date différente n'est pas exclue implicitement.
Les observations identiques dans la même source partagent cette portée. Les points exclus restent
dans l'archive et dans la section paginée « Points exclus » avec accès à l'original et réintégration.
Ils sont écartés des séries/moyennes locales, des indices de contexte et des inférences de séance.
Les résumés fournis par le fournisseur ne sont pas recalculés ni falsifiés. La saisie d'une valeur
personnelle remplaçant un original n'est pas proposée.

Le parcours portable conserve ces commandes ; une décision plus récente sur l'appareil cible
reste prioritaire. Moteur de contexte `health-context-5`, comparabilité `episode-evidence-query-3`.
Les données brutes et le schéma SQLCipher restent inchangés.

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

Extension type/point : **95 tests ciblés passent** (82 domaine, 13 UI/stockage), sans échec
ni cas ignoré. Le parcours natif exclut puis réintègre une observation isolée après confirmation,
change le type et vérifie les originaux. La restauration chiffrée sur une base distincte garde
ces décisions et n'écrase pas une réintégration locale plus récente. Les tests de révision
vérifient séparément métadonnée modifiée et valeur corrigée. Preuve :
`docs/evidence/samsung-run50/personal-scope-tests.json`.

Historique du premier checkpoint :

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
