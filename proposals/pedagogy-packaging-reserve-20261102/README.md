# Réserve de ressources pédagogiques hors production

Ces vingt fichiers sont conservés à l'octet près depuis `0dea7886f769bd7f0673958c0323e9fce002e3ad`.
Le manifeste donne leurs chemins antérieurs, blobs Git, tailles et empreintes SHA-256.
Aucun texte, croquis, golden, contenu pédagogique ou verdict d'admission n'est modifié.

Les six anciennes fiches essentielles ont été retirées délibérément de l'index à la réception
de leur guide complet : `bar_rdl` et `bar_row` dans `102086e06`, `lat_pulldown` et `leg_press`
dans `6b4956904`, `farmer` et `db_step_up` dans `60955d214`. `EssentialGuides.of` refuse un
identifiant absent de l'index avant tout chargement. Les onze guides complets admis, dont ces
six, restent dans les ressources de production sans changement.

Les quatorze autres guides ne figurent pas dans `Guides.IDS`. `Guides.of` les refuse également
avant toute lecture ; les usages runtime passent par ce chargeur. Leur fiche essentielle
indexée reste disponible. Les fixtures historiques de qualification du module visuel continuent
à lire ces candidats sous `/guides/` grâce à une ressource de test distincte, jamais embarquée
dans l'application. Cette réserve n'accorde aucune nouvelle admission.

Le packaging de production retrouve donc exactement 191 fiches essentielles, onze guides
admis et une entrée uniquement catalogue (`swim_freestyle`) pour les 203 exercices.
Le vérificateur APK reste inchangé. Les APK natifs déjà assemblés sur `0dea7886f` restent figés
avec leurs empreintes initiales ; ils ne qualifient pas le nouveau packaging par anticipation.
