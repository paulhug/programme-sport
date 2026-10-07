# Contrat MEDIA-FACTORY-V2 — illustrations originales depuis les postures de Work (chantier H)

> Branche `claude/v2-specialized-systems`, module `:media-factory-v2` (paquet
> `com.programmesport.media.factory`) et `tools/v2/media/extract_poses.sh`. Postures lues à
> `3d66b68` (HEAD Work observé). Niveaux (loi IV) : codé, compilé, **testé localement** (9 tests sur
> les 201 séquences réelles). **Aucune illustration n'est pédagogiquement validée** : toutes sont
> marquées « non relue » ou « poses à reprendre ».

![Planche : principale claire/sombre et vignettes, dont un cas à reprendre et un appui non dessiné](previews/media-factory-sheet.png)

## 1. Ce que produit la fabrique

Pour chacun des 201 exercices du catalogue, en **thème clair et sombre** :

| Média | Rôle (`MediaRole`) | Contenu | Taille mesurée (médiane / max) |
| --- | --- | --- | --- |
| Illustration principale | `HERO` | départ en transparence, arrivée pleine, trajectoire du point suivi, muscles principaux / secondaires / stabilisateurs, matériel tenu | 8,6 / 10,1 Ko |
| Étapes | `START_POSTURE`, `END_POSTURE`, `MOVEMENT` | une image par posture distincte de la séquence (3 à 6 étapes chez Work) | 6,0 / 7,0 Ko |
| Vignette | `THUMBNAIL` | posture d'arrivée cadrée serré, 96 px | 5,9 / 6,9 Ko |

Total : **875 médias, 1 750 SVG, 11,3 Mo** pour tout le catalogue ; production **≈ 3,3 s** (JVM de
développement), soit ≈ 16 ms par exercice. Budgets du contrat B respectés (96 Ko / 60 Ko) avec
une marge d'un facteur 9.

Chaque média porte : licence `LicenseRef-ProgrammeSport-Generated`, origine `GENERATED`,
provenance (`media-factory-v2 1.0.0, poses Work 3d66b68`), niveau de qualité mesuré, texte
alternatif français (nom de l'exercice, consigne de départ et d'arrivée, muscles principaux,
matériel non représenté, appui non dessiné), légende « Illustration synthétique générée depuis les
postures du croquis, non relue par un professionnel », et la nouvelle relecture pédagogique
(`PedagogicalReview` : `NOT_REVIEWED`, `POSES_TO_REWORK`, `APPROVED` — ce dernier exige `reviewedBy`).

## 2. Chaîne

1. **Extraction** (`tools/v2/media/extract_poses.sh <ref>`) : les croquis de Work sont du code ; ils
   sont **compilés tels quels** à la référence demandée avec un substitut minimal d'`Offset`, puis
   chaque `ExerciseSketch.sequence` est écrite en JSON. Aucune pose retapée ni retouchée.
   Instantané versionné : `media-factory-v2/src/test/resources/work-poses.json` (`3d66b68`).
2. **Contrôle des poses** (`PoseQuality`), calibré sur les 201 séquences réelles :
   - longueur d'un segment entre étapes **en vue de profil** (le plus long des deux côtés à chaque
     étape, car la perspective ne peut que raccourcir) : × 1,5 → variable, × 2 → à reprendre ;
   - écart gauche/droite dans une même posture de profil : × 1,8 → variable, × 2 → à reprendre ;
   - proportion de chaque segment au tronc (p1–p99 des croquis de Work, élargis) ;
   - posture hors cadre ou tronc nul → données insuffisantes, **non produite** ;
   - départ ≈ arrivée → signalé (maintien ou mouvement non représenté).
3. **Production** (`IllustrationFactory`) : figure volumique de `PosedFigure` (module B), surbrillance
   musculaire d'ANATOMY-V2, écriture SVG compacte (contours simplifiés à 0,8 unité sur 1 000,
   coordonnées entières relatives, surbrillance pré-mélangée : un élément par partie).
4. **Validation** : `MediaValidator` (licence, budget, empreinte, texte alternatif, thèmes),
   `SvgSafety` (aucun script, lien externe ni contenu embarqué) : **0 erreur** sur 875 médias.

## 3. Résultat sur les postures réelles de Work (`3d66b68`)

Rapport complet : [`media-factory-report-3d66b68.md`](media-factory-report-3d66b68.md).

| Niveau | Exercices | Relecture |
| --- | --- | --- |
| Proportions constantes | 123 | non relue |
| Proportions variables entre étapes | 57 | non relue |
| **Poses à reprendre** | **21** | `POSES_TO_REWORK` |
| Données insuffisantes | 0 | — |

Constats pour Work (données de ses croquis, rien n'est corrigé ici) :

- **Recette squat partagée** : la cuisse change de longueur × 1,93 entre debout et bas en vue de
  profil ; 16 exercices en héritent (`back_squat`, `front_squat`, `thruster`, `wall_ball`…).
- **21 séquences à reprendre**, chacune avec le segment et l'étape en cause, par exemple
  `bird_dog` (cuisse d'appui 2,8 fois plus courte que l'autre), `pike_pushup` (un bras 3,2 fois plus
  court), `handstand` et `wall_walk` (cuisse × 2,6), `box_jump`, `broad_jump`, `burpee` (× 2,5).
- **48 exercices reposent sur un appui non dessiné** (banc, siège, machine, box…) : la figure semble
  flotter. La position de ces appareils n'est pas dans les données ; la fabrique ne l'invente pas
  et le dit dans le texte alternatif.
- Plusieurs séquences ne déclarent pas le matériel principal (le développé couché `bench` n'indique
  que le banc, pas la barre) : la barre n'est donc pas dessinée.

## 4. Ce qui est dessiné, et ce qui ne l'est pas

Dessiné seulement quand la position découle des postures : barre (disque de profil, barre et
disques de face), haltère(s), kettlebell, haltère en goblet, barre fixe, anneaux. **Non dessiné**,
cité en français dans le texte alternatif : bancs, sièges, machines, poulies, murs, box, rameur,
vélo, cordes, traîneau, etc. Les repères d'annotation de Work (supination, omoplates…) ne sont pas
du matériel et ne sont pas cités.

## 5. Ce que ce n'est pas

- Pas une illustration premium dessinée par un illustrateur : un mannequin anatomique stylisé et
  cohérent, sans visage ni mains articulées, fidèle aux postures de Work **y compris à leurs défauts**.
- Pas une validation pédagogique : amplitudes, angles et trajectoires sont ceux des croquis.
- Pas d'asset tiers, pas de capture d'application, pas de modèle génératif d'image.

## 6. Intégration proposée

1. Court terme : Work affiche les SVG produits (ou rend la même géométrie en Compose avec
   l'adaptateur `VectorPath.toComposePath()` d'ANATOMY-V2) **pour les 180 exercices non marqués
   « à reprendre »**, avec la mention « illustration synthétique ».
2. Les 21 séquences à reprendre et la recette squat : corriger les postures dans les croquis de
   Work, puis relancer `extract_poses.sh` et la fabrique ; le rapport doit tomber à 0.
3. Ajouter les appuis (banc, box, machines) aux données des croquis (position et dimensions) pour
   que la fabrique puisse les dessiner sans les deviner.
4. Relecture par une personne qualifiée → `APPROVED` + `reviewedBy`, exercice par exercice.

## 7. API

```kotlin
val set = WorkStoryboards.parse(json)                       // séquences extraites
val report = PoseQuality.assess(set.boards["squat"], "squat") // niveau + constats mesurés
val bundle = IllustrationFactory(AnatomyV2.default).produce(IllustrationFactory.Input(board, "Squat", set.sourceCommit, "2026-10-07"))
bundle.files       // SVG (chemin, thème, octets)
bundle.assets      // MediaAsset prêts pour le manifeste du module B
bundle.supportNotDrawn
```

Exécution complète : `tools/v2/harness.sh run com.programmesport.media.factory.FactoryRun <poses.json> <sortie> <date>`.

## 8. Tests (9)

Instantané issu de `3d66b68` couvrant tout le catalogue ; 201 exercices produits et manifeste
valide (0 erreur, seuls avertissements = poses à reprendre) ; rien d'approuvé, légende « non
relue », relecture conforme au niveau ; budgets, paire clair/sombre, nom dans chaque texte
alternatif, vignettes ≤ 16 Ko ; **figures volumiques** (chaque membre est une surface fermée de
largeur ≥ 4 % du tronc, aucun membre tracé au trait) ; défauts réels trouvés (`bird_dog`,
`pike_pushup` à reprendre, `back_squat` variable, `pullup` constant, décomptes exacts) ; règles
sur postures synthétiques (longueur, asymétrie, perspective de face, maintien, hors cadre, refus) ;
matériel dessiné seulement quand sa position est connue ; déterminisme.

## 9. Dépendances, confidentialité

`:exercise-media-v2`, `:anatomy-v2`, `:domain-model` ; tests : `:content`. Aucune donnée
personnelle, aucun réseau. L'extraction compile du code de Work en lecture seule, hors dépôt
(`tools/v2/.out`).
