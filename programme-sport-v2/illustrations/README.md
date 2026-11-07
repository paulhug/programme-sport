# Illustrations V2 — guides animés des exercices

*Brief de Claude pour MiniMax (ou tout agent d'illustration). **La mission complète et autonome est dans [`PROMPT-MINIMAX.md`](PROMPT-MINIMAX.md) : c'est elle qui fait foi.** Ce fichier en est le résumé.*

## Le but
Donner un **guide animé** (positions clés de profil, consignes, erreurs types) aux exercices qui n'en ont pas. La V1 en compte 16. Environ 190 exercices n'ont qu'une fiche essentielle.

## Niveau d'exigence (relevé le 7/11 : le temps n'est pas compté, la qualité l'est)
Tu as beaucoup de capacité et nous ne sommes pas pressés. On vise donc **le niveau des meilleurs guides admis, pas le minimum**. Concrètement, pour chaque exercice :
1. **Des étapes complètes.** Un mouvement dynamique a au moins 4 étapes (départ, milieu, position finale, retour). Un maintien en a au moins 2 (installation, position tenue).
2. **Au moins 2 erreurs types dessinées** (par exemple dos rond, genoux qui rentrent), chacune avec sa correction, comme dans les guides admis.
3. **Une justification par étape** dans le lot : les angles clés (genou, hanche, tronc, coude) et pourquoi ils sont corrects, avec **au moins une source sérieuse et datée** par exercice (fédération, manuel d'entraînement reconnu, publication). Pas de source inventée : si tu n'en trouves pas, écris « source non trouvée ».
4. **Une seconde passe à froid** : après chaque série de 5 lots, redessine les 25 derniers guides et repasse la grille comme si tu ne les connaissais pas. Corrige ce que tu trouves.
5. **Les deux thèmes et deux tailles** : vérifie le rendu en clair et en sombre, en grand (640 px) et en vignette (200 px, avec `PREVIEW_WIDTH=200`). Un défaut visible en vignette est un défaut.
6. **Le cadrage identique** à celui du guide modèle : même échelle de personnage, matériel entièrement dans le cadre, sol à la même hauteur.

## Rythme
Pas d'urgence, mais **pas de pause non plus** : tu enchaînes les lots tant qu'il en reste, sans attendre d'instruction. `ETAT.md` doit avancer chaque jour où tu es actif. Un lot ne se termine pas sur un rapport : il se termine sur des guides livrés, et le suivant commence aussitôt.

## Où travailler
- Branche **`v2/illustrations-minimax`**, créée depuis `v2/programme-sport-v2`. Une PR par lot vers `v2/programme-sport-v2`, **jamais** vers la V1.
- Sur cette branche, tu peux modifier le module `exercise-visual-2027` (mouvements Kotlin, guides JSON) : elle ne sera jamais fusionnée dans la V1.

## Les modèles à suivre
Les 16 guides admis, dans `exercise-visual-2027/src/main/resources/guides/`, avec leurs mouvements Kotlin (`ExerciseMotions.kt`, `Lcl37GuideMotions.kt`, `Lcl42GuideMotions.kt`, `Lcl44GuideMotions.kt`, `Lcl45GuideMotions.kt`). Choisis toujours le modèle **du même type** :
| Type | Modèles |
|---|---|
| Statique (maintien) | `front_plank` |
| Poussée au sol | `pushup`, `burpee` |
| Squat, fente | `back_squat`, `reverse_lunge`, `db_step_up` |
| Charnière de hanche | `deadlift`, `bar_rdl`, `hip_thrust` |
| Tirage | `bar_row`, `pullup`, `lat_pulldown` |
| Machine | `leg_press` |
| Saut | `box_jump` |
| Porter | `farmer` |

## L'ordre des exercices
1. **Lot 1 — corriger les refusés**, avec leur défaut écrit dans `docs/evidence/guides-reserve-claude-20261107/VERDICT-CLAUDE.md` : `bear_crawl`, `hanging_knee`, `dead_hang`, `dips`, `bulgarian_split`.
2. **Lot 2** : `sled_pull`, `sled_push`, `strict_press`, `goblet_squat` (talons décollés : pivot sur l'avant-pied, pas sur l'orteil).
3. **Lots suivants** : choisis toi-même, 5 par lot, les exercices **les plus fréquents** dans les modèles de séances du pack de contenu (`content`). Note dans le lot comment tu les as choisis.

## Comment produire et vérifier (commandes exactes)
```bash
tools/local-jvm-harness/fetch.sh          # une fois (en cas de refus 429 de Maven, réessayer en espaçant)
tools/v2/harness.sh build                 # compile les modules
tools/v2/harness.sh run com.programmesport.visual.GuideCandidateThemePreviews <dossier-sortie> <id> [<id>…]
                                          # dessine chaque étape en SVG, clair et sombre
ONLY=exercise-visual-2027 tools/v2/harness.sh test   # tests d'admission, dont ExerciseGuideTest.theDrawingObeysItsOwnCues
```

## Ce que tu livres, pour chaque exercice
1. Le guide JSON et son mouvement, enregistré dans `ExerciseMotions.CANDIDATES` (pas dans `Guides.IDS` : c'est Claude qui admet).
2. Une **planche PNG** de toutes les étapes en clair, et une en sombre, dans `programme-sport-v2/illustrations/lot-N/<id>-clair.png` et `-sombre.png`.
3. Les **tests d'admission verts**, avec la sortie de la commande.

## Travail autonome : tu ne sollicites pas Claude
Claude est réservé à la V1 jusqu'à sa livraison. **Tu travailles seul, lot après lot, sans demander de validation.** Tu te contrôles toi-même avec la grille ci-dessous, puis tu passes au lot suivant. Claude relira **en une seule fois**, plus tard, tout ce qui sera accumulé. Pose une question seulement si tu es **bloqué**, en une ligne, dans `programme-sport-v2/illustrations/QUESTIONS.md`, et continue sur un autre exercice en attendant.

## Ta grille de contrôle (à appliquer à chaque exercice, c'est aussi celle de Claude)
- La position est **anatomiquement juste** à chaque étape : appuis, angles, alignement.
- Le mouvement **progresse** d'une étape à l'autre (pas trois images identiques, sauf pour un maintien).
- Le matériel est le bon, à la bonne place, **dans le cadre**.
- Les consignes et les erreurs correspondent au dessin.
- Les textes suivent le ton de la V1 : tutoiement, phrases courtes, pas de jargon (D-58).

## Interdits
- Toucher au reste de l'application, ou à toute branche V1.
- Assouplir un test, une tolérance ou un seuil pour faire passer un guide.
- Inventer une variante, un matériel ou une charge.
- Retoucher un guide déjà admis en V1.

## Auto-contrôle avant de passer au suivant
Pour chaque exercice, ajoute à la fin du lot une ligne `id · étapes · tests ✔ · grille ✔ (5/5)`. Si un critère de la grille échoue et que tu ne sais pas le corriger en deux essais, marque l'exercice **« à revoir »** avec la raison en une ligne, et passe au suivant. On n'insiste pas.

Compare toujours ta planche à celle d'un **guide admis du même type** : même échelle, même cadrage, même style.

## Suivi
Tiens à jour `programme-sport-v2/illustrations/ETAT.md` : un tableau `exercice · lot · statut (fait / à revoir) · commit`. C'est le seul rapport demandé.

## Relecture par Claude
Plus tard, en un seul passage sur `ETAT.md` et les planches. Un guide refusé à ce moment se corrige **une fois** ; s'il est encore faux, il reste pour plus tard.
