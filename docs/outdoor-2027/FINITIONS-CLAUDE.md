# Finitions pour Claude

La direction artistique reste ouverte. Les moteurs et l'état sont séparés des composables (`OutdoorUniverse2027.kt`). On peut restyler sans recalculer une expédition, un maillage ou une chronologie.

À reprendre, sans changer le sens des phrases ni les règles de données :

- L'hôte est une colonne Material3 qui défile, espacement 12 dp, marges 16 dp. Pas de rythme visuel propre à l'Outdoor.
- Le relief 3D est un aplat primaire à 28 % et un trait de 4 px. Pas de lumière, pas d'ombre portée, pas de légende d'altitude. Le rouge du repère est un `Color.Red` provisoire. Les zones sans altitude sourcée sont l'absence de face : ne pas les peindre comme un sol estimé. La phrase de trous et la mention « relief ombré : non inclus » restent vraies.
- La projection est mémorisée avec le modèle et la caméra. Un restyle du canvas ne doit pas recalculer la maille à chaque frame.
- Les commandes 2D, 3D, rotation, inclinaison, zoom et déplacement sont des boutons qui passent à la ligne (`FlowRow`) pour le grand texte. Un geste à deux doigts existe encore sur le canvas 3D. Les libellés lus par TalkBack sont les phrases déjà affichées (orientation, inclinaison, zoom, déplacement, explication du canvas). Un restyle peut changer la forme, pas le fait qu'un bouton existe pour chaque mouvement.
- Le passage carte classique vers 3D quitte l'univers et rouvre le parcours dans le planificateur. Le retour visuel n'est pas conçu.
- Les puces de type d'expédition et d'arrêt sont des `FilterChip` par défaut.
- Le carnet de route est une suite de textes. Pas de page, pas de minute de marche dessinée.
- Une photo n'a pas de miniature. Seuls la légende vide et le bouton de suppression apparaissent.
- Les titres utilisent `headlineSmall` et `titleMedium`. Plusieurs boutons répètent « Retour » selon la page.
- Le mot de passe de copie est masqué par le composant standard. Les deux boutons sont des `OutlinedButton` pleine largeur, sans fiche dédiée.
- Le contraste, le focus clavier et le mode sombre héritent du thème sport déjà en place. Rien n'a été revu pour cet écran.
- Les phrases sont volontairement techniques (provenance, paquet non revérifié, trace non recréée). On peut les raccourcir si l'information reste vraie.

Ne pas ajouter d'altitude, de lieu ou de durée pour rendre un écran plus plein.
