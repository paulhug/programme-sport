# Revue visuelle de la version 0.4.0

15 septembre 2026 — rendus locaux Android Compose / Robolectric, API 36, affichage français 411 × 891 dp.

## Couverture

Les 200 identifiants du catalogue sont reliés à une séquence de croquis explicite. Le test `everyCatalogueExerciseHasAllItsIllustratedPhases` ouvre chaque position, vérifie la légende correspondante et capture le dessin effectivement rendu par Compose. Aucune pose générique de secours ne remplace une illustration absente.

650 positions ont été rendues et examinées sur 16 planches de contact. Après les corrections, les positions concernées ont été rendues de nouveau et revues séparément. Les PNG individuels `croquis-<id>-<phase>.png` constituent la preuve finale ; les numéros de phase correspondent aux contrôles de la fiche.

## Points vérifiés et corrigés

- Silhouette principale contrastée, membre opposé différencié, articulations visibles ; lecture à la taille de la fiche et agrandissement disponible.
- Accessoires associés à la variante : haltères, barres, bancs, support de montée, poulies, machines, anneaux, box et corde. Correction du support absent sur la traction en supination et la montée avec haltères.
- Tractions scapulaires : mains fixes sur la barre, coudes allongés et repères numérotés pour les épaules, les omoplates et le léger déplacement du corps.
- Dos rond / dos creux : courbure du tronc visible dans la silhouette ; la forme du dos ne repose plus sur une flèche isolée.
- Écartés et pec deck : bras rapprochés devant le thorax, distinction du point de vue et raccourcissement de perspective explicités dans la légende.
- Développés inclinés et extensions de hanche au banc : orientation du banc, appuis et position des charges corrigés.
- Élévation à la poulie : câble relié au côté opposé ; distinction des paumes dans les flexions/extensions du poignet accompagnée d’une consigne écrite.
- Burpees : passage au sol distinct du regroupement et du saut ; matériel hors champ annoncé dans les premières phases pour éviter un chevauchement trompeur avec le corps.
- Appuis au mur et wall walk : mur du même côté sur toute la séquence ; appuis conservés. Les exercices inversés restent identifiés comme avancés dans leur fiche.
- Mouvements complexes : phases supplémentaires pour la réception, le front rack, la transition ou le retour. Arrêt sur chaque position, lecture de la légende et animation par étapes disponibles.

## Interface

Les captures `11-lexique.png` et `12-modes-carte.png` montrent le lexique recherché, les liens vers les gestes et les trois sélecteurs Course / Marche / Vélo. Texte français lisible et boutons distincts du titre de l’exercice. Le test de navigation vérifie l’aller-retour en conservant la recherche et la saisie de séance.

Le test de pincement exécute un rapprochement et un écartement de deux contacts sur la carte dans un conteneur défilant. Il vérifie aussi que ces gestes ne placent pas accidentellement un départ, et qu’un appui volontaire reste possible ensuite. Les captures de carte hors ligne peuvent présenter un fond vide lorsque les tuiles ne sont pas en cache ; elles ne prétendent pas montrer un chargement réseau.

## Limites de cette revue

Ces croquis originaux sont des positions clés schématiques accompagnées d’instructions ; ils ne représentent pas une vidéo filmée, une simulation biomécanique ou une validation de la posture de l’utilisateur. Les variantes partagent une illustration uniquement lorsque le mouvement représenté reste pertinent ; les prises et précisions difficiles à distinguer à cette échelle sont nommées dans la légende et la fiche. La lisibilité avec grande police et la fluidité des gestes sur le Galaxy S25+ physique restent à recetter.

## Revue complémentaire 0.4.1

Les croquis et le catalogue sont conservés. Les captures `13-allure-minutes.png` et `14-velo-200km.png` montrent la saisie en minutes/km et la limite vélo à 200 km. La conversion est rattachée au champ par son texte d’aide ; clavier décimal et virgule française acceptés. La recette de préférences vérifie la sauvegarde, la fermeture puis la réouverture de la même allure.

Les anciennes preuves réseau datées de 0.3/0.4 restent identifiées. Les fichiers `network-v041-*.json` consignent les essais réseau infructueux de cette version, y compris le contrôle sur une courte boucle publique. Ils ne sont pas une preuve de calcul réel de 200 km.
