# P — cycle de vie et preuve native restante

Base Work O `ce9270b94819c14306418820991fa6246c69a123`. Claude intégré reste a6a2326 ; HEAD ff7987e lu, complément graphes Santé à reporter séparément. Mistral82e4312 et Grok64aaee4 candidats, branches intactes.

## Correctif transversal Work

`startFromVisibleUi` publie STARTING à chaque demande. Un service déjà foreground ne publiait RUNNING que lors de sa première promotion ; une seconde demande visible pouvait laisser STARTING indéfiniment. RUNNING est maintenant acquitté après le contrôle d'identité, sans seconde promotion/observateur/deadline et sans écriture de séance. Ce défaut est confirmé par lecture du code ; **l'attente précise en échec dans K reste inconnue**, jusqu'aux phases ART.

Le nouveau cas Robolectric livre réellement deux START au même service et vérifie l'état, les ressources et la séance inchangés. Il sera exécuté sur SDK34/36. Les deux cas pause ordinaire et reprise froide seront aussi réexécutés sur ces SDK : ils couvrent les autres chemins affectés du même onStartCommand. Les anciennes assertions notification/chrono non concernées ne sont pas rejouées.

## Campagne interne bornée

Profil `pending-K`, API34 x86_64/KVM, renderer logiciel, rétention1jour et rapports seuls. Gardes supply-chain/refs/anti-boucle, histoire complète, six GiB libres, AVD possédé et deux preflights conservés. Aucun TCG, build utilisateur, Release, signature Preview, poids, permission sensible ou fournisseur nouveau. Limite globale job35min inchangée. Les prérequis/quota ont une preuve d'accès dans les campagnes récentes ; les gardes doivent encore passer dans P, aucun dépassement payant demandé.

| Cas | Budget instrumentation | Motif |
| --- | ---: | --- |
| Service |180s|Échec K, phases START/pause/notification obsolète/arrêt|
| JNI sans poids |90s|Non commencé K, aucune inférence prétendue|
| Raster/consentement |180s|Non commencé K, caméra et annulation|
| MapLibre/fix/lifecycle |180s|Non commencé K, fix injecté ≠ satellite/Galaxy|
| Activity/draft |180s|Non commencé K, puis checkpoint UI force-stop séparé|
| Santé dense |300s|K interrompu ; phase CORRECTED_READ a commencé à145800ms, ce chiffre est le temps de début de phase, pas une durée de blocage|

Chaque cas est une invocation indépendante, après échec on poursuit la suivante ; bilan conservé après chaque cas. Les budgets de l'hôte ajoutent uniquement le nettoyage/collecte bornés. Pas de replay des 9 bibliothèque+1 lecteur data-local, du million de points, du Binder missing-weights ou du stockage offline acquis. Le writer arrêté n'est jamais compté comme test réussi.

Le listener écrit la case active avant toute attente et chaque phase typée via AtomicFile. L'hôte collecte en finally après réussite/échec/timeout, refuse champs privés/messages/sélection étrangère, garde complete=false. Un rapport partiel, même avec ses cas terminés verts, n'est jamais qualifiant.

Validation avant publication : **15 Python hôte verts** (12 accélérateur,3 progression), trois gardes CI verts sur13 workflows. Ces tests n'exécutent aucun Android. Compilation/instrumentation P non revendiquées avant les reçus.
