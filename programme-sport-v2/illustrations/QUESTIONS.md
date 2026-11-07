# Questions et décisions prises en autonomie

*Le mission dit : « Si une information manque, tu la cherches dans le code. Si elle n'existe pas,
tu prends la décision la plus prudente et tu l'écris ici, puis tu continues. » Ce fichier est donc
le journal des décisions prises sans pouvoir demander. Aucune question n'est bloquante : rien
n'attend de réponse.*

## 1. Enregistrement : les guides restent candidats, ils ne passent pas dans `Guides.IDS`

`PROMPT-MINIMAX.md` §5 demande d'ajouter un guide terminé à `ExerciseMotions.ALL` et à
`Guides.IDS`. Le module `exercise-visual-2027` s'y oppose, par ses propres tests d'admission :

- `Lcl46GuidesTest.allCandidatesRemainCandidatesWithJsonAndThumbChoice` exige que
  `ExerciseMotions.CANDIDATE_IDS` et `Motions3D.CANDIDATES` contiennent exactement les 18 ids
  « candidats », et que les 9 reçus soient dans `Guides.IDS` ;
- `Lcl45GuidesTest.twoGuidesAreCandidatesNotOfficial` exige `assertNull(ExerciseMotions.of(id))`
  et `assertTrue(id !in Guides.IDS)` pour `sled_push` et `sled_pull` ;
- `Lcl37GuideMotionsTest.candidatesAreRegisteredAndBlockedAreDocumented` exige la même chose pour
  tous les candidats ;
- `ReceivedGuideCohort.assertReceivedGuideStatus` distingue explicitement « reçu » (dans
  `Guides.IDS`) et « candidat » (hors `Guides.IDS`).

Passer les guides en `Guides.IDS` rendrait ces quatre tests rouges, et la mission interdit
d'assouplir ou de désactiver un test pour faire passer un guide. Le code dit aussi que
« l'admission publique = Codex ».

**Décision : les 9 guides sont livrés dans `src/main/resources/guides/<id>.json` et restent
candidats.** Ils sont malgré tout entièrement contrôlés : `ExerciseGuideTest` s'applique aux
guides de `Guides.IDS`, mais `Lcl37GuideMotionsTest.candidateDrawingObeysItsOwnCues`,
`candidateDeclaredFaultsAreDrawableAndDiffer`, `Lcl42/Lcl44/Lcl45GuidesTest` et
`Lcl46GuidesTest` contrôlent les miens, avec les mêmes règles (mesures dans les bornes, fautes
dessinables et visibles, muscles et articulations du moteur). L'admission reste une décision de
Claude ; ce lot lui fournit des guides prêts à être admis.

## 2. La barre des exercices suspendus est remontée à ≈ 2 m

`dead_hang` et `hanging_knee` se lisaient comme une position assise, les pieds sur le sol ou sur
un plot (défaut noté au lot L-CL-44). La barre était à 100 unités sous le haut du cadre, ce qui
mettait les pieds sous la ligne de sol. Je l'ai remontée à −200 (≈ 2 m au-dessus du sol dans
l'échelle du rig) : les pieds restent alors à ≈ 19 cm du sol et la suspension se lit. Le repère
`levelGuide` et le décor de barre suivent automatiquement.

## 3. La marche d'accès de `dead_hang` n'est plus dessinée

Le bloc de marche d'accès sous la barre se lisait comme un appui des pieds. Il est retiré du
décor ; le guide explique l'accès en une phrase (treneau), sans objet dessiné.

## 4. `bulgarian_split` : le dessus du pied arrière est sur le banc

Il flottait 40 unités derrière le bord du banc (appui ambigu, défaut L-CL-44). Il est posé
maintenant sur le plateau. L'amplitude a été revue aussi : le bassin partait déjà fléchi, les
trois images se ressemblaient. Le bassin part maintenant de la jambe avant presque droite et
descend d'environ 30 cm.

## 5. `bear_crawl` : les trois images étaient identiques

Le facteur de foulure était un sinus : il valait zéro aux trois phases dessinées. Il est
maintenant un cosinus (diag 1 en début de cycle, diag 2 au milieu), et le corps avance de 78
unités sur le cycle. Le bassin est remonté de 5 unités pour que l'épaule tombe juste au-dessus
du poignet et que les bras se lisent presque tendus.

## 6. `dips` : le bas de répétition était déformé

Le buste partait à 55° de la verticale et les jambes se projetaient en arrière, pieds vers le
haut. Le bas est reconstruit sur les angles publiés (McKenzie 2022) : torse ≈ 35° de la
verticale, bassin passé sous les genoux, pieds en avant et au-dessus du sol. Un garde-fou
empêche l'avant-pied de toucher le sol.

## 7. `hanging_knee` : les genoux doivent monter au-dessus du bassin

La consigne « les genoux devant » n'était pas vérifiable sur le dessin : les cuisses restaient
horizontales. La cuisse monte maintenant devant (flexion de hanche ≈ 120°, Escamilla 2006) et le
genou passe au-dessus du bassin, avec un contrôle mesuré dans le guide.

## 8. Le rendu des planches

Les planches `<id>-clair.png` / `<id>-sombre.png` sont composées à partir des SVG d'étapes et
d'erreurs produits par le moteur (`MinimaxSheet`), rendues par le Chromium local comme le fait
`tools/v2/visual2027/render_guides.sh`. La vignette `<id>-vignette.png` est la dernière étape en
200 px.

## 9. Tone des textes

Les textes de la réserve parlaient au « vous ». L'application s'adresse au « tu » (D-58) : les
textes des guides que j'ai repris ont été mis au tutoiement, et les guides que j'ai écrits
suivent la forme imperative courte des guides admis.


## 10. Lot 3 : la cohorte de candidats s'allonge

Les tests du module énumèrent **explicitement** la cohorte des candidats
(`Lcl37GuideMotionsTest.candidatesAreRegisteredAndBlockedAreDocumented`,
`Lcl46GuidesTest.allCandidatesRemainCandidatesWithJsonAndThumbChoice`). Pour livrer de nouveaux
exercices, j'ai **ajouté** les nouveaux identifiants à ces deux listes — je n'ai ni relâché un seuil,
ni désactivé un test, ni déplacé la frontière « reçu / candidat » : la propriété que ces tests
protègent (un guide candidat n'est pas admis, il reste vérifié par les mêmes règles) est intacte.

Pour le lot 3, la cohorte passe de 9 à 12 candidats : `squat`, `scap_pull`, `walk` entrent ;
`wall_pushup` et `side_plank` sont **écrits mais non enregistrés** (cf. ETAT.md) : leurs
 invariants 3D ne tiennent pas, et un candidat qui échoue aux invariants du moteur n'a rien à faire
 dans la cohorte — le module le refuse.

## 11. Pourquoi `wall_pushup` et `side_plank` ne sont pas livrés

Les deux mouvements 2D sont corrects et lisibles sur la planche. Ce sont leurs **grillages 3D** qui
ne tiennent pas :

- `wall_pushup` : la plaque du corps force l'angle tronc–cuisse hors de sa plage (-30° pour un
  minimum de -25°) ou, selon la version, la cheville sort de la sienne (74° pour un maximum de 45°) ;
- `side_plank` : le contact de l'avant-bras n'est pas stable au millimètre près en 3D, et la cheville
  descend sous la limite de dorsiflexion.

Les seuils sont ceux du moteur et je ne les ai pas relâchés : ces deux exercices sont marqués
« à revoir » avec la raison, et leurs mouvements restent dans le dépôt pour être repris.

## 12. La symétrie 3D : `mirrored` liste les articulations symétriques

Le paramètre `mirrored` d'un gréement 3D liste les articulations qui **doivent** être symétriques,
pas celles qui ont le droit de ne pas l'être. La marche alterne les appuis : seules les hanches,
la base du cou et la tête le restent (`mirrored = setOf(HIP, NECK, HEAD)`).
