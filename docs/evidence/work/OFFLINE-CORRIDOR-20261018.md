# Longs parcours : reprise et couverture par sections — 18 octobre 2026

Base distante vérifiée : `1e126ae860140425baacab6d27b05bee7e13ea1e`, PR #95,
`work/substantial-convergence-20261017`. Aucun changement Samsung ni workflow déclenché.

## Travail retrouvé et éléments manquants

Le dossier local avait été ramené à un état ancien du 17 octobre. Son dépôt Git local
était une initialisation synthétique, sans les commits publiés récents. Les copies locales
ont été conservées avant remise en place des seuls fichiers produit différents du HEAD réel,
avec contrôle des SHA de blobs Git. Le HEAD distant constitue la référence, pas le Git local.

Les fichiers de cartographie locale disponibles étaient identiques à ceux de `1e126ae8`.
Les reflogs, sauvegardes accessibles, références Work et commentaires de la PR consultés
n'ont fourni ni code supplémentaire ni SHA pour le lot annoncé. La continuité retrouvée
mentionnait un découpage suivant le parcours plutôt que son grand rectangle, sans preuve
ni fichier récupérable. Aucun résultat de cette mission annoncée n'est revendiqué ici.
Le raccord manquant a donc été complété sur le socle publié, sans refaire les autres lots.

## Capacité raccordée

Le service IGN existant estime puis télécharge les couches WFS dans des sections successives
le long du tracé, au lieu d'envoyer le grand rectangle englobant un parcours long ou coudé.
Le tracé original n'est pas modifié. Les ruptures GPX et l'antiméridien sont respectés.
Chaque section suit au plus environ 5 km de tracé, plus la marge volontaire de 250 m à 5 km.
Limite explicite de 128 sections : un refus n'annonce aucune carte disponible.

Le manifeste v2 conserve les sections réellement demandées. Les v1 restent lisibles sans
migration ni réécriture. Le stockage privé AES-GCM, les empreintes de pages et le manifeste
publié en dernier sont conservés. Une erreur, un changement de source ou une annulation ne
remplace pas l'ancien paquet prêt. Les fragments d'un même objet dans plusieurs sections
sont conservés : supprimer ces répétitions par identifiant ferait disparaître des géométries.
Les compteurs représentent donc des extraits, pas des objets uniques.

Pagination stable et détection de page répétée dans chaque couche/section ; plafonds globaux
inchangés : 30 000 extraits, 2 000 pages, 256 Mio de transfert, 64 Mio par paquet, 256 Mio
privés au total. L'estimation est aussi bornée et s'arrête dès le dépassement. Les requêtes
par section peuvent prendre du temps ; progression et annulation existantes restent actives.

MapLibre et le rendu de secours dessinent les bordures des sections. La disponibilité d'une
vue se calcule sur leur union réelle, y compris les trous ; l'enveloppe de métadonnées ne
constitue jamais une preuve de couverture. La disponibilité reste conditionnée à la lecture
et vérification des pages chiffrées, sans certificat implicite pour des tuiles ou un routage.
Pas de routage/recalcul hors ligne, de relief ombré ni de garantie sur l'état actuel du terrain.

## Qualification

**33 tests JVM ciblés réussis, aucun échec ni ignoré** : géométrie corridor (6),
antiméridien (10), service IGN (5), stockage chiffré et reprise (12).

Les reçus ciblés finaux sont conservés dans `offline-corridor-20261018/`. Les tests historiques d'autres lots ne sont pas
comptés ici. La compilation du rendu Android et les sept contrôles de style/couverture sont confirmés
dans le [lot Experience](OUTDOOR-EXPERIENCE-20261018.md) qui suit ce checkpoint. Aucun téléchargement IGN réel de 200 km, GPU, mode avion
sur Galaxy, GPS, instrumentation ou acceptation utilisateur n'est revendiqué.
