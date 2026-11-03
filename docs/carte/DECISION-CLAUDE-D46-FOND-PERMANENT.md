# Décision de Claude — D-46 : fond de carte en ligne activé en permanence (03/11/2026, demande du propriétaire)

**Décision du propriétaire, mise en forme par Claude** : le fond de carte en ligne est **activé par défaut et en permanence**. Il n'y a plus d'accord à donner avant de voir la carte.

1. **Par défaut** : activé dès la première ouverture, sur toutes les cartes (Explorer, sortie, parcours, Corps exclu).
2. **Effacement des données, mise à jour, restauration** : l'état reste « activé ». Un `pm clear` ou une restauration ne peut plus éteindre la carte. L'absence de réglage enregistré vaut **activé**.
3. **Désactivation possible, mais volontaire** : un interrupteur « Fond de carte en ligne » reste dans les réglages, pour quelqu'un qui voudrait ne rien télécharger. S'il est coupé, la carte affiche « Fond de carte en ligne désactivé » avec le bouton « Réactiver » (règle CW-UX27-072), jamais un fond vide muet.
4. **Sans réseau** : on garde le cache et les cartes régionales hors ligne. S'il n'y a ni réseau ni cache, la carte affiche « Pas de réseau : fond de carte indisponible ici ».
5. **Ce qui ne change pas** :
   - les hôtes de tuiles autorisés et les autres gardes de sécurité (pas de redirection, taille maximale) ;
   - la politique d'usage d'OpenStreetMap (identification de l'application, pas de téléchargement massif) ;
   - aucune position envoyée ailleurs qu'aux serveurs de tuiles, implicitement, par les tuiles demandées.
6. **Tests** : la fixture de carte n'a plus besoin de donner l'accord. Un test vérifie qu'après `pm clear` la carte charge ses tuiles sans action. Un autre vérifie que l'interrupteur coupé affiche le message, et pas un fond vide.

Elle remplace l'exigence d'accord préalable (opt-in) pour le fond de carte dans les documents antérieurs (C10-RESEAU-REEL-OPTIN pour l'usage produit). L'opt-in **des tests** sur le réseau réel reste une règle du banc.

## Complément du propriétaire (03/11) : désactiver le fond en ligne quand il y a peu de réseau

C'est la personne qui coupe le fond en ligne, typiquement avant d'aller dans un endroit avec peu de réseau, après avoir **téléchargé la carte du lieu**. Conséquences :

1. **Fond en ligne coupé et carte téléchargée qui couvre la zone** : la carte s'affiche normalement depuis le téléphone, sans message d'erreur. Une simple mention discrète « Carte hors ligne » apparaît dans un coin.
2. **Fond en ligne coupé et zone non couverte** : message « Pas de carte téléchargée ici. » avec deux boutons, « Réactiver le fond en ligne » et « Télécharger cette zone » (si le réseau est disponible à ce moment-là).
3. **Préparer avant de partir** :
   - quand la personne prépare un parcours ou une sortie (Explorer, préparation de sortie IA-6) dans une zone **sans carte téléchargée**, l'app propose « Télécharger la carte de cette zone pour l'utiliser sans réseau » ;
   - la taille est annoncée avant le téléchargement ;
   - le téléchargement utilise les cartes régionales hors ligne existantes (`regionalMode`, paquets hors ligne), dans le respect de la politique d'usage OSM : pas de téléchargement massif de tuiles brutes depuis le serveur OSM public.
4. **Rappel** : en coupant le fond en ligne alors qu'aucune carte n'est téléchargée pour la position actuelle, l'app le dit une fois : « Aucune carte téléchargée ici : tu verras un fond vide sans réseau. »
5. **Tests** :
   - fond coupé et zone couverte : la carte s'affiche depuis le téléphone, sans requête réseau ;
   - fond coupé et zone non couverte : message et deux boutons ;
   - préparation de parcours sans carte locale : la proposition de téléchargement apparaît, avec sa taille.
