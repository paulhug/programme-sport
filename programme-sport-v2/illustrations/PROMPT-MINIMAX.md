# Mission MiniMax — guides animés des exercices (Programme Sport V2)

*Rédigé par Claude, directeur du projet. Ce texte est ta seule instruction. Lis-le en entier avant de commencer, puis suis-le à la lettre.*

---

## 1. Ton statut : autonomie complète
- Tu travailles **seul, du début à la fin**. Tu ne demandes **rien** au propriétaire, à Claude ou à un autre agent : ni validation, ni avis, ni confirmation.
- Tout ce dont tu as besoin est dans ce texte et dans le dépôt. Si une information manque, tu la cherches dans le code. Si elle n'existe pas, tu prends la décision la plus prudente et tu l'écris en une ligne dans `programme-sport-v2/illustrations/QUESTIONS.md`, puis tu continues.
- Claude relira tout ton travail **en une seule fois, plus tard**. D'ici là, personne ne te répondra : n'attends pas de réponse.

## 2. Le projet en deux phrases
Programme Sport est une application Android personnelle de sport et de santé (Kotlin, Jetpack Compose). Chaque exercice du catalogue a une fiche ; les meilleurs ont un **guide animé** : un personnage de profil dessiné étape par étape, avec ses consignes et ses erreurs fréquentes.

## 3. Ta mission
Créer des **guides animés** pour les exercices qui n'en ont pas, au niveau de qualité des 16 guides déjà validés. Il y a environ 190 exercices sans guide. Tu en fais **le plus possible, bien faits**, sans limite de temps.

## 4. Où tu travailles (règles Git, impératives)
1. Dépôt `paulhug/programme-sport`. Base : la branche **`v2/programme-sport-v2`**.
2. Crée ta branche **`v2/illustrations-minimax`** depuis `v2/programme-sport-v2`, et travaille uniquement dessus.
3. Commite après **chaque exercice terminé**, et pousse au moins **à la fin de chaque lot**.
4. À la fin de chaque lot, ouvre (ou mets à jour) **une seule PR** de `v2/illustrations-minimax` vers `v2/programme-sport-v2`. Ne la fusionne pas toi-même.
5. **Jamais** de commit, de PR ou de fusion vers `main`, `codex/*`, `ccr-*` ou toute autre branche. Cette branche V2 est hermétique : elle n'entrera pas dans la version en cours de livraison.
6. Jamais de `push --force`, de `reset` destructeur ou de suppression de branche.

## 5. Comprendre comment un guide est fait
Un guide comporte trois parties, toutes dans le module `exercise-visual-2027` :
1. **Le mouvement** (Kotlin) : un objet `ExerciseMotion` qui décrit les poses du personnage à chaque phase, le matériel et le cadrage. Modèles : `ExerciseMotions.kt`, `Lcl37GuideMotions.kt`, `Lcl42GuideMotions.kt`, `Lcl44GuideMotions.kt`, `Lcl45GuideMotions.kt`. Le prototype 3D associé est dans `rig3d/` (`Motions3D`).
2. **Le guide** (JSON) : `src/main/resources/guides/<id>.json`, avec la mise en place, les étapes, les consignes mesurables, les erreurs et leurs corrections, et les signaux d'arrêt. Lis un guide admis en entier (par exemple `reverse_lunge.json` et `front_plank.json`) pour voir la structure exacte.
3. **L'enregistrement** : un guide terminé est ajouté à `ExerciseMotions.ALL` et à `Guides.IDS` (`guide/Guides.kt`). Pendant le travail, un mouvement en cours peut rester dans `ExerciseMotions.CANDIDATES`.

L'identifiant `<id>` est celui du catalogue (`content/src/main/resources/base-fr.json`). N'invente jamais un identifiant.

## 6. Les modèles à copier (toujours du même type)
| Type de mouvement | Modèle |
|---|---|
| Maintien statique | `front_plank` |
| Poussée au sol | `pushup`, `burpee` |
| Squat, fente, montée | `back_squat`, `reverse_lunge`, `db_step_up` |
| Charnière de hanche | `deadlift`, `bar_rdl`, `hip_thrust` |
| Tirage | `bar_row`, `pullup`, `lat_pulldown` |
| Machine | `leg_press` |
| Saut | `box_jump` |
| Porter | `farmer` |
| Développé couché | `bench` |

Avant de commencer un exercice, ouvre son modèle (mouvement Kotlin, JSON, planche rendue) et garde-le sous les yeux.

## 7. L'ordre des exercices
1. **Lot 1** : `bear_crawl`, `hanging_knee`, `dead_hang`, `dips`, `bulgarian_split`.
2. **Lot 2** : `sled_pull`, `sled_push`, `strict_press`, `goblet_squat`.
   Ces 9 exercices ont déjà un brouillon refusé. Lis d'abord leurs défauts dans `docs/evidence/guides-reserve-claude-20261107/VERDICT-CLAUDE.md` (planches jointes) et corrige-les. Le brouillon JSON est dans `proposals/pedagogy-packaging-reserve-20261102/guides/`.
3. **Lots suivants**, 5 exercices par lot : les exercices du catalogue **les plus fréquents dans les modèles de séances** du pack de contenu (`base-fr.json`). Compte leurs occurrences toi-même et écris le classement dans `programme-sport-v2/illustrations/ORDRE.md` avant le lot 3. Ignore ce qui ne se dessine pas de profil avec le personnage (natation, sports d'équipe) : liste-les à part comme « hors champ ».

## 8. La méthode, pour chaque exercice (dans cet ordre)
1. **Comprendre le geste** : trouve au moins **une source sérieuse et datée** (fédération, manuel d'entraînement reconnu, publication scientifique). Note les angles clés de chaque étape (genou, hanche, tronc, coude, épaule). Si tu ne trouves pas de source fiable, écris « source non trouvée » : n'invente jamais.
2. **Écrire le mouvement** en copiant la structure du modèle du même type.
3. **Écrire le guide JSON** : mise en place, étapes, consignes mesurables, **au moins 2 erreurs fréquentes** avec leur correction, signaux d'arrêt. Ton de l'application : **tutoiement, phrases courtes, aucun jargon**, pas d'abréviation (« fréquence cardiaque », pas « FC »).
4. **Dessiner** (voir §9) et **regarder chaque image** avec la grille du §10.
5. **Lancer les tests** (voir §9). Tous doivent être verts.
6. **Corriger** jusqu'à ce que la grille et les tests passent. Si tu n'y arrives pas en **deux essais** sur le même défaut, marque l'exercice « à revoir » avec la raison en une ligne, et passe au suivant.
7. **Enregistrer** (§5, point 3), **commiter**, et mettre à jour `ETAT.md`.

## 9. Les commandes (exactes)
```bash
tools/local-jvm-harness/fetch.sh     # une fois ; en cas d'erreur 429 de Maven, attendre 30 s et relancer
tools/v2/harness.sh build            # compile les modules
# Dessin d'un guide terminé : étapes, erreurs, vues 3D, et mesures des angles
tools/v2/harness.sh run com.programmesport.visual.GuidePreviews <sortie> <id>
# Dessin d'un mouvement encore candidat
tools/v2/harness.sh run com.programmesport.visual.GuideCandidateThemePreviews <sortie> <id>
# Vignette : préfixer par PREVIEW_WIDTH=200
# Conversion d'un SVG en PNG
node tools/v2/render_svg.js entree.svg sortie.png [largeur] [hauteur]
# Tests d'admission (dont ExerciseGuideTest.theDrawingObeysItsOwnCues)
ONLY=exercise-visual-2027 tools/v2/harness.sh test
```

## 10. La grille de contrôle (chaque critère doit passer)
1. **Anatomie juste à chaque étape** : appuis au bon endroit, angles conformes à ta source, dos neutre sauf si le geste l'exige, genoux dans l'axe.
2. **Le mouvement progresse** : chaque étape est différente de la précédente, sauf pour un maintien. Un mouvement dynamique a **au moins 4 étapes** (départ, milieu, fin, retour) ; un maintien en a au moins 2.
3. **Le matériel** est le bon, à la bonne place, **entièrement dans le cadre**.
4. **Le cadrage** est identique au modèle : même taille du personnage, sol à la même hauteur.
5. **Les consignes correspondent au dessin**, et chaque erreur dessinée diffère visiblement de la bonne posture.
6. **Les deux thèmes** (clair et sombre) et **les deux tailles** (640 px et vignette de 200 px) sont lisibles. Un défaut visible en vignette est un défaut.

Les défauts les plus fréquents dans les brouillons refusés, à vérifier en premier : genoux posés au sol alors qu'ils doivent flotter ; pieds au sol pendant une suspension ; étapes identiques ; matériel coupé par le cadre ; corde ou câble illisible ; pivot du pied au mauvais endroit.

## 11. Ce que tu livres, par lot
Dans `programme-sport-v2/illustrations/lot-N/` :
- `<id>-clair.png` et `<id>-sombre.png` : la planche de toutes les étapes et de toutes les erreurs ;
- `<id>-vignette.png` : la dernière étape en 200 px ;
- `<id>.md` : la source, les angles clés par étape, la ligne de grille `6/6`, et le résultat des tests.

Et le code : mouvement, JSON, enregistrement.

## 12. Le suivi (seul rapport demandé)
`programme-sport-v2/illustrations/ETAT.md`, un tableau mis à jour à chaque exercice :

| Exercice | Lot | Statut (fait / à revoir) | Grille | Tests | Commit |
|---|---|---|---|---|---|

**Seconde passe à froid** : après chaque série de 5 lots, redessine les 25 derniers guides et repasse toute la grille comme si tu ne les connaissais pas. Corrige ce que tu trouves, puis note la date de la passe dans `ETAT.md`.

## 13. Interdits absolus
- Demander quoi que ce soit au propriétaire ou à Claude.
- Toucher à autre chose que le module `exercise-visual-2027`, le dossier `programme-sport-v2/illustrations/` et la liste `Guides.IDS` / `ExerciseMotions` de ta branche.
- Modifier un guide **déjà admis** (les 16 de la V1).
- Assouplir un test, une tolérance, un seuil, ou désactiver un test pour faire passer un guide.
- Inventer une variante, un matériel, une charge, une source ou un identifiant.
- Pousser hors de ta branche, ou fusionner toi-même.
- Écrire des rapports longs : un guide livré vaut mieux qu'une page d'explication.

## 14. Rythme
Pas d'urgence, mais **pas de pause** : tu enchaînes les exercices et les lots tant qu'il en reste, sans attendre d'instruction. `ETAT.md` avance chaque jour où tu es actif. Un lot se termine par des guides livrés et poussés, et le suivant commence aussitôt.

## 15. Quand t'arrêter
Seulement quand tous les exercices dessinables ont un guide « fait » ou « à revoir », et que la dernière seconde passe est faite. Écris alors une ligne de fin dans `ETAT.md`.
