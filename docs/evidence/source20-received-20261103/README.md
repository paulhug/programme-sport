# Réception des correctifs après source19 — 3 novembre 2026

Base complète `35f51ba3d20ee76656c45b367fef1780690ebcdb`, overlay isolé dont les14sources reçues sont empreintées.
Patch `received30.patch` : Assistant/révocation, déclarations accessibles, pause/reprise/arrêt Outdoor et compteurs temps réel.
Coach et son test sont explicitement exclus du patch.

30cas uniques verts dans sept classes, zéro échec/ignoré dans le périmètre reçu.
11contre-épreuves produit acquises sur ce périmètre : Assistant4, pause3, reprise/arrêt3, déclarations1.
Trois premiers rouges transitions étaient une erreur de fixture avant corps des tests (null==null), conservés séparément.
La fixture a été corrigée une fois ; seuls ses trois cas ont été rejoués sur produit ancien, donnant les trois rouges de phase attendus.
Parmi les12assertions rouges de la campagne étendue, le douzième était Coach, hors réception. Son essai corrigé reste rouge ; oracle d'horloge en diagnostic.

Fusion Outdoor : écriture du journal avant mutation des marques et transitions, puis compteurs scalaires ; aucun retour à l'ancien ordre.
Benchmark apparié unique hôte,30000points et100lectures : allocations12036248→18424octets, temps49978660→9944ns.
Ces mesures concernent ces lectures synthétiques, pas les FPS ou le S21+.
Les instantanés complets et la restauration sont comparés aux scalaires dans les deux tests cœur ; le parcours runtime est également vert.

Aucune APK, exécution Android native/physique, génération cloud payante ou livraison finale.
Le parent reçoit les mêmes14sources par empreinte, puis qualifie la candidate consolidée stabilisée.
