# Verdict de Claude — les 14 guides en réserve

*7 novembre 2026. Rendus avec l'outil existant `GuideCandidateThemePreviews` (thème clair), sur le HEAD `e09b91a4`. Planches jointes : un PNG par exercice. Règle du propriétaire : **ce qui ne passe pas va en V2**, sans retouche maintenant.*

## Admis pour la V1 (6)
| Exercice | Pourquoi |
|---|---|
| `burpee` | Les six étapes sont justes : debout, accroupi, planche, pompe, retour, saut. |
| `box_jump` | Appel, envol au-dessus de la boîte, réception et redressement sur la boîte. |
| `front_plank` | Gainage sur les avant-bras, alignement épaules-bassin-chevilles. Statique, donc des étapes identiques : c'est normal. |
| `goblet_squat` | La charge reste contre la poitrine, la descente est progressive, le buste droit. |
| `hip_thrust` | Les épaules sur le banc, la barre sur les hanches, une extension de hanche visible. |
| `reverse_lunge` | Pas arrière, genou arrière qui descend, tibia avant vertical. |

## Refusés, en V2 (8)
| Exercice | Défaut visible |
|---|---|
| `bear_crawl` | Les genoux sont posés au sol (ils doivent rester juste au-dessus), et les trois étapes sont identiques : aucun déplacement. |
| `hanging_knee` | Au départ, les pieds touchent le sol alors qu'on est suspendu à la barre. |
| `dead_hang` | Les genoux sont pliés et les pieds posés sur un plot : ce n'est pas une suspension. |
| `dips` | La position basse est déformée (buste replié, jambes projetées). |
| `bulgarian_split` | Amplitude presque nulle d'une étape à l'autre, et un appui du pied arrière ambigu. |
| `sled_pull` | Corde illisible (deux lignes) et aucune progression entre les étapes. |
| `sled_push` | Les trois étapes sont identiques : aucune foulée. |
| `strict_press` | La barre sort du cadre en haut et masque le visage en bas. |

## Pour Work
- Ajouter les **6 admis** à `Guides.IDS` et déplacer leurs fichiers de la réserve vers `exercise-visual-2027/src/main/resources/guides/`, à l'octet près.
- Faire passer les tests d'admission existants du module. Les textes de ces six guides suivent D-58 (tutoiement, pas de jargon).
- Les 8 refusés restent dans la réserve, pour la V2.
- Résultat : **17 guides animés en V1** (11 + 6).
