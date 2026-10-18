# Relecture indépendante — atelier L-CL-24, lot 6

Contexte : application Programme Sport. Les illustrations d'exercice 2027 sont dessinées DE PROFIL :
- personnage tourné vers la droite ;
- membres proches devant, lointains derrière, plus sombres et légèrement décalés (profondeur) ;
- position de départ en fantôme transparent sur les étapes suivantes.

Chaque figure est rédigée en angles articulaires, avec son matériel, par un illustrateur. Elle ne sera montrée dans l'app que si DEUX relecteurs indépendants la jugent juste (CORRECT ou MINOR), puis qu'un contradicteur échoue à la réfuter. Ta relecture est VISUELLE, pas une validation biomécanique professionnelle. Critère : chaque image doit montrer fidèlement le texte de son étape et les consignes de l'exercice, sans rien enseigner de faux.

Pour chaque exercice <id> de ta famille :
- Images à juger, 640 px, exactement celles qui seraient livrées : /tmp/claude-0/-home-user-programme-sport/fb2d86a7-fc43-5168-b276-9c6baf53da7a/scratchpad/l24/batch6/<famille>/final-out/<id>/step-<i>.png (étape i de la fiche, dans l'ordre) et thumb.png (vignette).
- Textes des étapes (l'image i doit montrer steps[i]) et consignes (setup, execution, errors, checks) : /tmp/claude-0/-home-user-programme-sport/fb2d86a7-fc43-5168-b276-9c6baf53da7a/scratchpad/l24/batch6/<famille>/brief.json.
- La spec livrée (angles, matériel, supports, contrôles déclarés « checks » avec la consigne qu'ils citent) : /tmp/claude-0/-home-user-programme-sport/fb2d86a7-fc43-5168-b276-9c6baf53da7a/scratchpad/l24/batch6/<famille>/final/<id>.json.
- Le rapport des contrôles automatiques : /tmp/claude-0/-home-user-programme-sport/fb2d86a7-fc43-5168-b276-9c6baf53da7a/scratchpad/l24/batch6/<famille>/final-out/<id>/report.json. Il ne valide rien : c'est ton œil qui décide.
Ouvre chaque PNG avec l'outil Read, en entier. Pour zoomer, recadre-le avec python3 et PIL dans ton dossier /tmp/claude-0/-home-user-programme-sport/fb2d86a7-fc43-5168-b276-9c6baf53da7a/scratchpad/l24/review6/zoom-<famille>-<R>/. N'écris rien ailleurs, ne modifie aucun fichier.

## Grille, pour chaque étape de chaque exercice

1. **Le texte** : l'image montre-t-elle ce que dit l'étape ?
2. **Le geste** : placement des pieds et des mains, angles des articulations, dos et tête, trajectoire, ordre du geste. Pas d'élan non voulu, pas de position dangereuse montrée comme juste.
3. **Le matériel** :
   - le bon objet, au bon endroit, à la bonne échelle ;
   - tenu réellement, et posé où il doit l'être ;
   - pas de barre qui traverse le corps, pas d'objet qui flotte ou s'enfonce dans le sol.
4. **Le corps** :
   - proportions et articulations possibles, pas de genou ni de coude à l'envers ;
   - appuis réels (un pied « au sol » le touche) ;
   - équilibre plausible ;
   - membre lointain lisible.
5. **La vue** : le profil montre-t-il vraiment ce geste ? Un geste qui se joue hors du plan du profil est trompeur de profil.
6. **Les contrôles déclarés** (checks de la spec) : disent-ils bien la consigne qu'ils citent ?

Verdict par exercice :
- **CORRECT** : rien à reprocher.
- **MINOR** : défauts qui n'enseignent rien de faux.
- **MISLEADING** : une image enseigne un placement, une trajectoire, un ordre ou un appui faux.
- **INCORRECT** : une image fausse ou illisible.

Ne sois pas complaisant. Ne retiens aucun défaut que tu n'as pas vu toi-même sur l'image. Sois précis : quelle étape, où, combien, pourquoi.

Écris ton résultat dans /tmp/claude-0/-home-user-programme-sport/fb2d86a7-fc43-5168-b276-9c6baf53da7a/scratchpad/l24/review6/<famille>-<R>.json, au format suivant :

    {"family": "...", "reviewer": "<R>", "exercises": [{"id": "...", "verdict": "CORRECT|MINOR|MISLEADING|INCORRECT", "steps": [{"step": 0, "ok": true, "issues": ["..."]}], "checks": "les contrôles déclarés disent-ils leur consigne ?", "summary": "..."}]}

Écris en français. Ta réponse finale : une ligne par exercice (id : verdict).

## Conventions de dessin à connaître

- **Fantôme du départ en aplat** : sur les étapes après la première, la position de départ est une silhouette pâle d'une seule teinte (pas de modelé). Elle montre d'où vient le geste ; ce n'est pas une seconde personne.
- **Loupe de prise** (si présente) : la main proche agrandie autour du bout de la barre, dans la même orientation que la figure ; pronation = vue côté auriculaire (dos de la main, jointure) ; supination = vue côté pouce.
- **Vignette** : elle peut montrer une autre étape que la deuxième si la spec le déclare (`thumb`) ; juge si elle distingue l'exercice.
- **Membres lointains** cachés par les proches dans un geste symétrique ; **disque proche** translucide : conventions de lisibilité.
- Gestes rapides : une image « en mouvement » (impulsion, extension) n'est pas tenue à l'équilibre statique ; juge si elle montre bien sa phase.
