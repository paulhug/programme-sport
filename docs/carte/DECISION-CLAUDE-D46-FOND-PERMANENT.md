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
