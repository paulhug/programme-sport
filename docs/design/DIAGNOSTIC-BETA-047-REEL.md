# Diagnostic visuel de la bêta réelle 0.47.0 — illustrations et Outdoor (17 octobre 2026)

Auteur : Claude (Experience Layer). Lot L-CL-22, correctif CL-23. Suite de
[DIAGNOSTIC-BETA-046-REEL](DIAGNOSTIC-BETA-046-REEL.md).

## 0. Ce qui a été examiné, et ce qu'une capture ne prouve pas

- **Programme Sport 0.47.0 installée sur Galaxy S25+** : 8 photos du propriétaire.
  - Fiches d'exercice montrant les figures 2027 converties.
  - Accueil Outdoor.
- Les photos d'Outdoor montrent une position réelle : elles ne sont ni recopiées ni publiées. Les preuves comparatives
  publiées sont des rendus synthétiques (carte de test, mannequin).
- Une photo ne prouve ni un geste, ni la fluidité, ni TalkBack. Ces points restent « appareil ».
- La revue des illustrations est **visuelle**, pas une validation biomécanique professionnelle.

## 1. Illustrations

### 1.1 Constat

Les figures 2027 converties des anciennes planches (L-CL-17) passaient leurs tests de rendu et de coordonnées. Sur
l'appareil, elles enseignaient pourtant des gestes faux :
- des genoux pliaient à l'envers (fentes, gainages, quadrupédies) ;
- la course était une marche aux jambes tendues ;
- des mouvements qui ne se lisent que de face étaient dessinés de profil (cercles de bras, fente cosaque, fente
  latérale) ;
- les proportions fausses des planches étaient agrandies.

### 1.2 Causes (code de la conversion, `SketchRig2027`)

| # | Cause | Effet |
| --- | --- | --- |
| C1 | La cinématique inverse choisissait le côté du genou ou du coude le plus proche du point de l'ancienne planche | genoux inversés dès que la planche plaçait le genou derrière la ligne hanche–cheville |
| C2 | L'échelle reprenait les proportions des planches | cuisses courtes, bras longs, tête détachée |
| C3 | `covers()` ignorait la vue annoncée | vues de face converties de profil |
| C4 | La planche « course » est elle-même une marche | la conversion fidèle d'une planche fausse reste fausse |

Les tests vérifiaient des coordonnées, pas un geste : **un test qui passe ne valide jamais une image**.

### 1.3 Réponse

1. **La conversion n'est plus montrée.**
2. **Registre de revue** (`illustration-review-2027.json`) : chaque exercice ne montre que ce qu'une revue visuelle a
   admis, étape par étape.
   - Un relecteur par exercice, puis un contradicteur pour chaque verdict favorable.
   - Sinon, aucune image : les consignes écrites restent et la fiche dit « Démonstration retirée ».
   - L'ancienne planche n'est réintroduite que si elle est juste.
3. **Postures rédigées en angles articulaires** (`AuthoredPose2027`), pour les exercices montrables de profil au sol,
   sur un tapis ou contre un mur :
   - cinématique directe depuis le tronc : un genou ne peut plier que dans son sens ;
   - longueurs d'os canoniques ;
   - appuis posés sur le contour dessiné ;
   - limites humaines refusées, jamais corrigées en silence ;
   - appuis qui flottent et parties sous le sol rapportés.
   - Deux relecteurs indépendants, l'auteur ne compte pas.
4. **Ce qui est gardé du travail graphique 2027** :
   - le mannequin, sa peau et ses articulations ;
   - les muscles colorés depuis l'anatomie par rôle ;
   - le sol, le tapis, le mur et l'ombre portée ;
   - le fantôme du départ dans l'image du geste ;
   - les cinq guides et leurs vignettes.
   Seule la source des poses change.

### 1.4 Résultat de la revue (201 exercices)

| Ce que montrait la 0.47 | Nombre |
| --- | --- |
| Correct | 0 |
| Défauts mineurs (n'apprend rien de faux) | 46 |
| Trompeur | 79 |
| Incorrect (impossible ou cassé) | 76 |

| Ce que l'app montre désormais (L-CL-23) | Nombre |
| --- | --- |
| Posture rédigée, admise par deux relecteurs indépendants | 36 |
| Guide 2027 (`bench`, `pushup` ; `pullup`, `back_squat`, `deadlift` corrigés dans L-CL-23) | 5 |
| Planche d'origine, admise après le contradicteur | 40 |
| Aucune image : étapes écrites et « Démonstration retirée » | 120 |

- Sur les 35 figures converties de la 0.47, 29 sont remplacées par une posture rédigée, 3 rendent la main à leur
  planche (`cossack`, `lateral_lunge`, `scap_pushup`) et 2 sont retirées (`arm_circle`, `leg_swing`).
- Trois des cinq guides étaient jugés trompeurs : `pullup` et `back_squat` ont d'abord été retirés et `deadlift` a
  montré sa planche. Corrigés dans L-CL-23, ils sont admis après trois tours de relecture et une relecture finale
  par des relecteurs neufs et leur contradicteur ([checkpoint](../evidence/claude-l-cl-23/README.md)).
- La plupart des exercices sans image demandent du matériel (barre, haltères, machines, anneaux) que la figure rédigée
  ne dessine pas encore, ou une vue de face.

Inventaire exercice par exercice : [INVENTAIRE-ILLUSTRATIONS-047](INVENTAIRE-ILLUSTRATIONS-047.md). Processus :
[ILLUSTRATIONS-2027-VALIDATION](ILLUSTRATIONS-2027-VALIDATION.md). Contrat Cursor :
[HANDOFF-CLAUDE-ILLUSTRATIONS-V2](../cursor/HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md).

## 2. Outdoor : la carte d'abord

### 2.1 Constat

- La carte n'était pas en plein écran : la coque recevait l'ancienne carte entière, avec :
  - ses puces de fonds ;
  - « Topo 25 » ;
  - un cadre à coins ronds et « Agrandir ».
- Des commandes se recouvraient :
  - le retour sur « Plan IGN » ;
  - la boussole native sous « Ma position » ;
  - la flèche sur les crédits ;
  - le zoom coupé par le panneau.
- Le panneau ouvrait à moitié par défaut, avec « Choisissez votre horizon. » et une phrase qui décrivait le panneau.

### 2.2 Réponse (`OutdoorMap2027`)

- La carte nue occupe tout l'écran. Les ornements natifs de MapLibre sont coupés.
- Une disposition mesurée place, dans cet ordre :
  1. la rangée du haut (retour, recherche, fonds) ;
  2. l'avis ;
  3. le panneau ;
  4. « Ma position » ;
  5. l'action principale ;
  6. la précision GPS ;
  7. les crédits ;
  8. la boussole (seulement si la carte est tournée) ;
  9. le zoom (seulement s'il tient ; sinon offert à TalkBack).
- Une commande qui ne tient pas est retirée sans laisser de nœud fantôme, jamais posée sur une autre.
- Le panneau n'apparaît qu'à la demande (tracer, parcours choisi, lieu trouvé).
- Les phrases qui décrivaient l'interface sont supprimées.
- Contrat : [HANDOFF-CLAUDE-OUTDOOR-V2](../cursor/HANDOFF-CLAUDE-OUTDOOR-V2.md), avec l'inventaire de chaque élément
  de 0.47 et sa nouvelle place.

## 3. Ce qui reste

- **Galaxy** :
  - captures de chaque figure admise et de l'Outdoor, comparées à la planche de contrôle et aux rendus du banc, avant
    d'annoncer une intégration terminée ;
  - TalkBack.
- **Relecture professionnelle** des figures admises.
- **Guides** `pullup`, `back_squat`, `deadlift` : corrigés et admis (L-CL-23). Reste un défaut commun du gréement :
  environ 6° de flexion dans les bras et jambes « tendus », à corriger à la source puis à faire relire sur les cinq guides.
- **Matériel** : barre, haltères, machines et anneaux ne sont pas encore dessinés par la figure rédigée.
- **Vues de face et de dessus** : non dessinées.
