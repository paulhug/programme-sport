# D47 — anticipation de navigation, contrat et limites

Le SDK MapLibre 13.6.1 expose `setPrefetchesTiles`, `setPrefetchZoomDelta`,
`easeCamera` et `cancelTransitions` (classes de l'AAR vérifiées avec javap).
Le renderer active déjà le parent au delta 1 et utilise `easeCamera(..., 280)`
pour les déplacements, y compris le suivi, lorsque les animations sont autorisées.
La préférence de réduction des animations conserve son comportement. Le point
GNSS affiché reste la mesure réelle ; aucune position synthétique n'est publiée.
La fluidité effective reste à mesurer sur téléphone.

L'anticipation ajoutée prépare un working set vectoriel OpenFreeMap exclusivement :

- priorité aux requêtes visibles : aucune anticipation avant une frame complète,
  ni pendant une animation ou un geste caméra ; une seule requête anticipée à la fois ;
- position courante (ou centre visible sans position), grille 3×3 au zoom courant
  plafonné à 13, puis grilles des deux zooms voisins ;
- puis couloir de largeur 1 km sur les sections du parcours préparé, échantillonné
  tous les 500 m au maximum, au zoom 12, sans joindre les sections disjointes ;
- maximum 64 tuiles distinctes par plan, 256 points inspectés et 256 échantillons
  de parcours ; un parcours long peut donc n'être préparé que partiellement ;
- maximum 64 tentatives et 32 Mio de représentations par vie du renderer visible.
  Une réservation de 2 Mio précède chaque requête. La différence est rendue après
  succès ; erreur ou annulation conserve la réservation maximale. Les lectures
  de cache sont aussi débitées conservativement ; aucun budget mobile n'est proposé ;
- réseau par défaut Wi-Fi validé, connecté et non mesuré uniquement. Perte du
  réseau, pause du lifecycle, fermeture de la vue, changement de source ou de plan
  annulent l'exécuteur. Le suivi de connectivité est réactif : ce mécanisme n'est
  pas un verrouillage du socket sur une interface réseau. Même lors d'une transition
  de réseau, les tailles et le budget restent bornés ;
- même propriétaire de vue, admission, cache persistant et transport SDK que les
  requêtes visibles. Aucun moteur GPS ou vue cachée supplémentaire. Aucun téléchargement
  anticipé depuis les serveurs raster OSM publics, aucune région hors ligne SDK ;
- les échecs d'anticipation n'altèrent pas le message de chargement de la carte déjà
  visible. Les diagnostics HTTP réels restent comptés, sans URL ni coordonnée.

Ce working set de navigation est distinct d'un téléchargement explicite de région.
Les plafonds OpenFreeMap de préparation explicite (3000 tuiles, 50 Mo, parallélisme 4)
restent un contrat séparé et ne sont pas revendiqués comme implémentés par ce lot.

Les tests `MapNavigationPrefetchTest` et `MapNavigationAdmissionTest` sont synthétiques.
Ils vérifient priorité, bornes, réservation, annulation et isolation de l'état UI.
Le temps de planification d'une fixture de 20 000 points est imprimé sans seuil lié
à la vitesse de la machine. Aucun téléchargement réel, pixel GPU ou essai physique
n'est effectué par ces tests. Leur exécution est confiée à qualification ; ce fichier
ne constitue pas un reçu de succès.
