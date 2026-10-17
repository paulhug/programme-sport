# Checkpoint L-CL-23 — Guides corrigés : tractions, squat arrière, soulevé de terre (17 octobre 2026)

## Mission et périmètre

- La revue 0.47 (L-CL-22) avait jugé **trompeurs** trois des cinq guides 2027 :
  - `pullup` : tête renversée, coudes devant la poitrine, barre en anneau ;
  - `back_squat` : barre sur la nuque, disque masquant la tête ;
  - `deadlift` : ordre des phases inversé, départ en squat, genoux devant la barre.
  `pullup` et `back_squat` étaient retirés, `deadlift` montrait sa planche d'origine.
- **L-CL-23** : corriger ces trois guides (postures, erreurs dessinées, 3D, matériel), les faire relire jusqu'à admission,
  puis transmettre l'ensemble à Work, intégrateur Android depuis le 17 octobre 2026.
- **Hors périmètre** (non modifiés) :
  - moteurs (SPORT, GEO, Santé), persistance, `SessionReducer`, `ActivityFacts` ;
  - branches Work, Cursor, Mistral, Grok et Samsung.
  Aucune APK.
- **Revue** : visuelle (relecteurs indépendants et contradicteurs), **pas une validation biomécanique professionnelle**.

## Résultat

| Registre | L-CL-22 | L-CL-23 |
| --- | --- | --- |
| `AUTHORED` | 36 | 36 |
| `GUIDE` | 2 | **5** |
| `LEGACY` | 41 | 40 (`deadlift` passe en guide) |
| `NONE` | 122 | **120** (`pullup`, `back_squat` passent en guide) |

Raisons dans `illustration-review-2027.json` ; décision de chaque guide dans [guides.json](guides.json) ; inventaire
régénéré : [INVENTAIRE-ILLUSTRATIONS-047](../../design/INVENTAIRE-ILLUSTRATIONS-047.md).

## Relectures (preuves : [reviews/](reviews/))

| Tour | Images | Relecteurs | Soulevé de terre | Squat arrière | Tractions |
| --- | --- | --- | --- | --- | --- |
| 1 | première correction | A, B (grille complète, défauts 0.47 vérifiés un par un) | MINOR, MINOR | MINOR, MINOR | **MISLEADING**, **MISLEADING** |
| 2 | après corrections du tour 1 | les mêmes A, B | MINOR, MINOR | MINOR, MINOR | MINOR, MINOR |
| 3 | après corrections du tour 2 | **relecteurs neufs** (entraîneur, dessinateur anatomiste) puis **contradicteur** sur chaque verdict favorable | MINOR, MINOR ; contradicteurs : non réfuté × 2 | MINOR, MINOR ; non réfuté × 2 | MINOR, MINOR ; non réfuté × 2 |
| 4 | une seule image changée (erreur « menton tendu », 34 autres identiques au pixel) | relecteurs neufs puis contradicteur | — | — | MINOR, MINOR ; non réfuté × 2 |

Critère d'admission : deux verdicts CORRECT ou MINOR au même tour, sur exactement les images livrées, et aucun
contradicteur qui réfute.

## Défauts trouvés par la revue, et corrigés

**Tractions**
- **Erreur « menton tendu » (tour 1)** : elle dessinait une tête renversée vers le mur, l'inverse de sa légende. Elle a été
  redessinée en trois temps :
  - même corps à mi-tirage, poitrine basse ;
  - ensuite, seuls la tête et le cou en rouge ;
  - enfin (tour 4), le menton monte d'environ 5 cm vers la barre, et la phrase décrit le geste réel (le cou avance, la
    tête bascule en arrière).
- **Coudes en 3D**, écartés à l'horizontale, avant-bras à 35° : la prise passe à ≈ 77 cm et le coude est choisi pour
  garder l'avant-bras proche de la verticale (≈ 13°), sur le côté du buste. Avec ces longueurs de bras, un avant-bras
  parfaitement vertical menton au-dessus de la barre porterait les coudes devant la poitrine, le défaut de 0.47.
- Visage qui touchait la barre au tirage : le corps recule tôt. Dégagement mesuré sur toute la répétition : ≥ 1,4 cm.
- Potence derrière le cou : on fait face à la barre murale, en 2D comme en 3D.
- Jambes en arrière, menton au ras de la barre, référence grise trop basse dans deux erreurs.

**Soulevé de terre**
- Ordre du geste partout : frise, description TalkBack, puces 3D, captures.
- Barre dans l'épaisseur des cuisses au verrouillage : la barre glisse contre l'avant des cuisses (contrainte de contact).
- « Barre qui s'éloigne » : bras tendu depuis l'épaule, ≈ 11 cm, au passage des genoux.
- « Hanches qui montent seules » : montrée au décollage (champ `moment` des erreurs du guide), plafonnée par l'allonge
  de la jambe.
- « Verrouillage en arrière » : moins caricatural, la barre reste au-dessus du pied.

**Squat arrière**
- Barre posée sur le dos, ≈ 6 cm sous C7 : elle flottait derrière le dos.
- Genoux qui semblaient pliés debout : buste à 10°.
- Main sur la barre.
- « Talons levés » : la barre passe sur l'avant du pied.
- « Buste qui plonge » : les hanches remontent avant les épaules, et la barre ne traverse plus les sécurités.
- Rack ajouté : crochet en J vide, sécurités ≈ 5 cm sous la barre en bas.

## Tests exécutés

| Contrôle | Niveau | Résultat |
| --- | --- | --- |
| `harness.sh test`, module `exercise-visual-2027` (dont `ExerciseVisualsTest`, `Rig3DTest`, `FaultStudyTest`, `ExerciseGuideTest`, `IllustrationRegister2027Test` avec le registre L-CL-23) | JVM | 63 / 63 |
| Contrôles du guide (`deadlift` 6, `pullup` 3, `back_squat` 3 : barre / milieu du pied, épaules, bras, hauteur du bassin, menton, profondeur, talons) | JVM | tous dans leurs bornes |
| `ExerciseIllustration2027JourneyTest`, `Movement3D2027JourneyTest`, `ExerciseExplorer2027Test`, `ExerciseSheet2027JourneyTest`, `ExerciseAnatomyFigure2027Test`, `Pedagogy2027JourneyTest`, `VisualComponentsTest` | Robolectric SDK 34 | 34 / 34 |
| Non-régression `*2027*`, `*Exercise*`, `*Pedagogy*`, `*Library*`, `*Today*`, `*Sketch*`, `*UiJourney*` | Robolectric | 192 cas, 38 ignorés. **25 échecs** au premier passage, attribués par rejeu ; **aucun dû au lot** : <ul><li>`UiJourneyTest` (23 : séance vivante, progrès par exercice, journal vide, profil et préférences) : la classe seule donne 19 échecs sur ce lot et 21 sur la base L-CL-22 `e99f13f2`. Les 19 échecs du lot sont tous rouges sur la base : ils sont **préexistants**. Le journal vide, l'équipement et les préférences varient d'un passage à l'autre ;</li><li>`PerformanceReviewJourneyTest` (2) : 8 / 8 seul. Échec d'ordre ou de charge, comme en L-CL-22.</li></ul> |
| `IllustrationAudit2027Capture` (cinq guides) | Robolectric | rendus natifs identiques aux aperçus relus |
| Compilation `:app-ui:compileDebugUnitTestKotlin` | Gradle | OK |

## Contrôles visuels

| Contrôle | Niveau | Résultat |
| --- | --- | --- |
| Chaque étape, chaque erreur, la 3D (face et trois quarts) des trois guides, aperçus SVG à 1280 px | relecture Claude puis relecteurs | relus à chaque tour |
| Rendu natif des étapes (`guide-<i>.png`) | Robolectric | relu, conforme aux aperçus |
| [Planche de contrôle](https://claude.ai/artifact/57rK7DxSaPrzX8tceQ8R7E), version 2 | page publiée | trois fiches de guide relues à l'écran (vue, légendes du guide dans l'ordre du geste) |
| Galaxy, police Samsung, TalkBack parlé | — | **non exécuté** |

Images et captures non versionnées (synthétiques ; régénérables par `GuidePreviews` et `IllustrationAudit2027Capture`).

## Outils produits pour la suite

- `GuidePreviews` (test, sans Android), par guide :
  - images : chaque étape dans l'ordre du geste, chaque erreur au moment où l'app la montre, la 3D ;
  - mesures : contacts barre–dos et barre–cuisses, dégagement tête–barre sur toute la répétition, raccourci des bras,
    angles 3D.
- `tools/v2/illustration_register.py --guides` : admet un guide corrigé seulement avec deux verdicts favorables.
- Planche de contrôle : bandes et légendes propres des guides corrigés.

## Branches relues (sans fusion)

- Work :
  - `work/convergence-preview-20261017` (`7880572d`) a gelé une Preview 0.48 qui contient L-CL-22 ; `pullup` et
    `back_squat` y sont donc retirés ;
  - `f1d8e327` y a fait le même verrou de la 3D et de « guide complet » que ce lot ;
  - son test `aWithdrawnGuideCannotReappear…` suppose `pullup` retiré : à adapter
    ([HANDOFF illustrations §5.3](../../cursor/HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md)).
- `work/preview048-native-owner-barrier-20261017` (`37fa0136`), `chatgpt/samsung-health-android-043` (`ac7ff70f`) :
  Preview 0.48 et Santé ; aucun fichier de ce lot.
- `cursor/health-backfill-bf5f` (`7578a941`) : Santé, sans rapport.
- `work/substantial-convergence-20261017` (`f5786606`, relu avant ce checkpoint) : Work note que L-CL-23 n'est pas
  livré et ne l'admet pas d'office. Il touche `ExerciseDetails.kt`, `Movement3D2027.kt` et `Movement3D2027JourneyTest.kt`
  sur d'autres lignes que ce lot ; la marche à suivre est en [§5.3](../../cursor/HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md). Aucun
  relais nouveau adressé à Claude.

## Limites et suites

- **Membres « tendus »** : le gréement garde un jeu de 0,5 unité (≈ 6° de flexion au coude et au genou), commun à tous
  les guides. Les relecteurs l'ont vu (genoux souples, bras « cassés » dans « barre qui s'éloigne »). Il sera corrigé à la
  source au lot suivant (atelier), puis les cinq guides seront relus.
- Prise en pronation illisible (main en moufle) ; cou du fantôme en quadrilatère rigide ; prise large et absence de
  rack dans la 3D du squat ; tibias à 1–2 cm de la barre au départ du soulevé de terre.
- Relecture biomécanique professionnelle : à demander.
- Galaxy :
  - captures des trois guides (étapes, erreurs, 3D) comparées à la planche ;
  - TalkBack.
