# Illustrations V2 — guides animés des exercices

*Brief de Claude pour MiniMax (ou tout agent d'illustration). À suivre à la lettre.*

## Le but
Donner un **guide animé** (positions clés de profil, consignes, erreurs types) aux exercices qui n'en ont pas. La V1 en compte 16. Environ 190 exercices n'ont qu'une fiche essentielle.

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
3. **Lots suivants** : les exercices les plus fréquents dans les séances proposées par l'application, 5 par lot. Claude te donne la liste de chaque lot.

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

## Ce que Claude vérifie sur les images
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

## Règle de refus
Un guide refusé se corrige **une fois**. S'il est encore faux, il passe à la fin de la liste, et on continue.
