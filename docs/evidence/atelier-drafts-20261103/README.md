# Atelier — brouillons conservés à la navigation

Lot `8afff28491b2b489b0c5e4974b8e804663c58a34`, deux fichiers. Les conditions non validées restent présentes quand la personne quitte l'étape puis revient, y compris après recréation pendant que le formulaire est caché. Une modification du choix canonique invalide son ancien brouillon, même pour une séquence A→B→A. Une nouvelle phrase possède ses propres saisies ; aucune donnée n'est appliquée par la navigation.

Deux causes sont reproduites dans les preuves rouges : perte à la navigation, puis résurrection d'un brouillon antérieur. Compilation finale réussie avec empreintes des deux sources. Les trois XML finaux contiennent **14 cas complets, 0 échec, 0 ignoré** (4 nouveaux, 6 protocoles, 4 Atelier), sur le runtime16 avec overlays explicitement tracés.

La perte de l'environnement est survenue après l'écriture des résultats et du journal de fin. À la reprise, fichiers, provenance et empreintes ont été vérifiés sans relancer ces tests. Le code de sortie du processus historique n'a pas été récupéré ; ne pas lui attribuer un exit0. Ces preuves hôtes ne sont pas des essais S21+ et précèdent la compilation intégrée suivante.
