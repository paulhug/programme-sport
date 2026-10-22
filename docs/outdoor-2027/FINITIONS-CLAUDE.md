# Finitions pour Claude

La direction artistique reste ouverte. Les moteurs et l'état sont séparés des composables (`OutdoorUniverse2027.kt`). On peut restyler sans recalculer une expédition, un maillage ou une chronologie.

À reprendre, sans changer le sens des phrases ni les règles de données :

- L'hôte est une colonne Material3 qui défile, espacement 12 dp, marges 16 dp. Pas de rythme visuel propre à l'Outdoor.
- Le relief 3D pose les faces dont l'altitude est réelle. Leur opacité suit la moyenne des trois altitudes reçues, entre le plus bas et le plus haut du modèle. Ce n'est pas un relief ombré : pas de lumière, pas d'ombre portée, pas de légende. Le rouge du repère est un `Color.Red` provisoire. Les zones sans altitude sourcée sont l'absence de face : ne pas les peindre comme un sol estimé. La phrase de trous et la mention « relief ombré : non inclus » restent vraies. On peut restyler l'opacité. On ne comble pas un trou.
- La projection est mémorisée avec le modèle et la caméra. Un restyle du canvas ne doit pas recalculer la maille à chaque frame.
- Les commandes 2D, 3D, rotation, inclinaison, zoom et déplacement sont des boutons qui passent à la ligne (`FlowRow`) pour le grand texte. Le canvas 3D accepte en plus un pincement et un glissement. La rotation reste un bouton : le geste ne tourne pas la vue. Les libellés lus par TalkBack sont les phrases déjà affichées (orientation, inclinaison, zoom, déplacement, explication du canvas). Un restyle peut changer la forme, pas le fait qu'un bouton existe pour chaque mouvement.
- Le passage carte classique vers 3D quitte l'univers et rouvre le parcours dans le planificateur. Le retour visuel n'est pas conçu.
- Les puces de type d'expédition et d'arrêt sont des `FilterChip` par défaut.
- Le carnet de route est une suite de textes. Pas de page, pas de minute de marche dessinée.
- Les photos ont une miniature (côté 160) et un plein écran (côté 800), douze par page. Le décodage est échantillonné. On peut changer le cadre. On ne charge pas l'image d'origine en mémoire, et on ne réécrit pas l'EXIF.
- Les titres utilisent `headlineSmall` et `titleMedium`. Plusieurs boutons répètent « Retour » selon la page.
- Le mot de passe de copie est masqué par le composant standard. Les deux boutons sont des `OutlinedButton` pleine largeur, sans fiche dédiée.
- Le contraste, le focus clavier et le mode sombre héritent du thème sport déjà en place. Rien n'a été revu pour cet écran.
- Les phrases sont volontairement techniques (provenance, paquet non revérifié, trace non recréée). On peut les raccourcir si l'information reste vraie.
- Le bloc « Lieux utiles OpenStreetMap » est un bouton lancé par la personne, puis des puces Tous, Eau, Hébergement, Ravitaillement, Pratique. On peut changer la forme des puces. On ne lance pas la recherche tout seul, on n'écrit pas « potable » sans le tag `drinking_water`, et on ne transforme pas un abri cartographié en lieu ouvert.
- La phrase de consentement du planificateur et celle de la préparation hors ligne nomment IGN, BRouter, Copernicus, les tuiles terrain AWS et Overpass. Un restyle ne les retire pas et ne les fusionne pas en une source unique.
- Le résumé d'altitude dit « Sources distinctes par cellule » quand deux phrases coexistent. Ne pas les remplacer par une seule attribution.

Ne pas ajouter d'altitude, de lieu ou de durée pour rendre un écran plus plein.

Qualification du 20 octobre 2026, code produit `b74a07ed`, chiffres dans `ETAT.md`. Les phrases rejouées restent : source par cellule, trou conservé, « Potabilité inconnue. », abri cartographié non ouvert, échec de recherche qui n'est pas une absence. Un restyle ne les contredit pas et ne fusionne pas IGN, Copernicus et Terrarium.

## Traitement Claude — 22 octobre 2026 (branche `claude/bold-bardeen-dq1fup`)

Détail et fichiers : [EXPERIENCE-N5-N9-RECEPTION](../contracts/EXPERIENCE-N5-N9-RECEPTION.md). Point par point :

- Rythme propre : barre de retour fixe qui nomme sa destination, pages en sections, surfaces arrondies, prévu (secondaire) et vécu (tertiaire) distingués partout. Fait.
- Relief : rampe d'altitude entre min et max reçus, légende chiffrée, faces ordonnées en profondeur, maillage cadré dans la scène, repère primaire cerclé (plus de `Color.Red`). Toujours sans lumière ni ombre ; trous laissés vides. Fait.
- Projection mémorisée avec modèle et caméra ; le cadrage est pris une fois par modèle sans projection supplémentaire. Conservé.
- Commandes : un bouton nommé par mouvement, regroupés avec leur valeur ; pincement et glissement inchangés ; rotation toujours par bouton. Fait.
- Passage carte classique → relief : inchangé (sortie vers le planificateur). Ouvert.
- Puces : tuiles sélectionnables à icônes, lues comme boutons radio. Fait.
- Carnet de route : une carte par journée, nœud d'état et rôle, tête (état, rôle, date) puis lignes du moteur. Fait ; aucune minute de marche dessinée (rien de tel n'est fourni).
- Photos : grille, miniature 160 et plein écran 800 inchangés, douze par page, suppression confirmée. Fait.
- Titres et « Retour » répétés : un seul retour par page, titres sans mot coupé. Fait.
- Copie chiffrée : bloc dédié replié, mêmes phrases et contrôles. Fait.
- Contraste, sombre, 360 dp à 200 % : revus sur captures synthétiques ; TalkBack réel non vérifié.
- Phrases techniques : conservées mot pour mot ; les détails du relief sont un geste plus bas (« Sources et limites du relief »), toujours lus sur la scène. Fait.
- Lieux utiles OSM, consentements, résumé d'altitude « Sources distinctes par cellule » : inchangés, restylés.
