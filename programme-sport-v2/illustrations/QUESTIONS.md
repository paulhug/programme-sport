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

## 13. Les codes d'articulation dans l'anatomie : une fausse alerte

Une version précédente de cette section annonçait une « correction appliquée » de
`anatomy-v2/.../ExerciseAnatomy.kt` : 36 entrées auraient eu leurs codes d'articulation
remplacés par des muscles (`cat_cow`, `ankle`, `wall_slide`, `hip90`, `arm_circle`,
`broad_jump`…). **Cette modification a été annulée et le dépôt est revenu à son état d'origine** :
le diagnostic était faux.

**Ce que le code fait réellement.** Chaque entrée d'exercice porte deux champs : les muscles
(`pt(...)`, codes de muscles) et les articulations (`j = "..."`). Les codes du champ `j =` sont
bien des **articulations** — `hip`, `shoulder`, `thoracic_spine`, `ankle`… — et c'est
exactement leur rôle : ils désignent les articulations que l'exercice sollicite. Le moteur les
résout avec la **table J** (articulations), pas avec la table des muscles : rien ne lève
d'exception, et les entrées d'origine sont correctes.

**Pourquoi la modification avait été faite, et pourquoi elle a été annulée.** La piste initiale
était que des codes d'articulation « resolus comme des muscles » cassaient 45 exercices. Le
changement a été écrit puis vérifié : il a créé des **muscules fictifs**, modifié 26 postures
rédigées (les postes à pixels verrouillés) et rendu le solveur de posture nettement plus lent.
Le test du module (`ExerciseAnatomyTest`, 43 tests) passe sur le fichier d'origine ; il passait
aussi sur le fichier modifié, ce qui montrait que la correction ne corrigeait rien de réel.

**Décision : rien n'est changé dans l'anatomie.** Les guides se contentent d'utiliser les muscles
réels de chaque exercice (via `anat_api.py`, qui lit `ExerciseAnatomy.kt` et n'invente rien).
L'état du dépôt est celui d'origine : `ExerciseAnatomy.kt`, les deux fichiers d'or et l'empreinte
SHA attendue sont inchangés, et les rendus de réception ont été restaurés.

## 14. `arnold_press` : animer la posture existante ou créer un guide ?

`arnold_press` fait partie de la cohorte de réception (7 exercices) : il a déjà une posture
rédigée (`poses2027/arnold_press.json`), **assise sur un banc, vue de face**, avec trois
images et une rotation d'avant-bras. Les six autres de la cohorte sont dans le même cas.

Deux voies possibles, pas compatibles :

1. **animer les postures rédigées** (une cinématique 2D + 3D par exercice, cohérente avec la
   posture de face) — c'est la voie que prennent les guides de réception ;
2. **créer un second guide** `arnold_press` de profil, comme cela a été tenté au lot 4 — mais
   il fait doublon avec la posture existante, et le profil ne peut pas montrer la rotation
   d'avant-bras qui fait l'intérêt de l'exercice.

Dans ce lot, aucune des deux voies n'a été engagée : `arnold_press` a été retiré du lot et
aucun candidat n'a été enregistré sous son identifiant. La décision revient ici.

## 15. Lots 7 et 8 : trois exercices remplacés, un par un

En relisant le catalogue (`content/src/main/resources/base-fr.json`) après avoir écrit les mouvements,
trois exercices du plan ne **`correspondaient pas à leur description** — ils n'étaient pas de
simples approximations de posture, mais d'autres exercices :

| Exercice | Description du catalogue | Ce que le brouillon faisait | Décision |
|---|---|---|---|
| `hip90` | « Rotations de hanche assises » — les deux genoux basculent d'un côté puis de l'autre | une montée de genou debout | **sorti du lot** : le geste est dans le plan frontal, invisible de profil (la revue de l'illustration avait déjà refusé cette pose : « jambes occultées et bascule des deux genoux encore insuffisamment lisible ») |
| `thoracic` | « Couché sur le côté, genoux fléchis et superposés, bras devant » — rotation du haut du dos | une rotation de buste allongé sur le dos | **sorti du lot** : le geste est dans le plan transverse, invisible de profil (même refus de la revue) |
| `chest_press` | « Développé à la machine » — siège réglé, poignées autour de la poitrine, dos en appui | un développé couché sur un banc | **sorti du lot** : la version du catalogue est une **machine** (assise, dossier, poignées), pas un banc ; un développé couché est l'exercice `bench`, déjà admis |

**Ce qui les remplace** (mêmes lots, mêmes cinq exercices, la règle de fréquence de `ORDRE.md`
respectée) :

- lot 7 (L-CL-52) : `ankle`, `breathing`, `wall_slide`, **`leg_swing`** (`leg_swing` remplace `hip90`) ;
- lot 8 (L-CL-53) : `hip_stretch`, `dead_bug`, `bridge`, **`sit_stand`** et **`kb_swing`**
  (remplacent `thoracic` et `chest_press`).

`leg_swing`, `sit_stand` et `kb_swing` sont des exercices **de profil** (le balancement se fait
dans le plan sagittal), sans matériel exotic, et leur description de catalogue se lit exactement
comme le mouvement dessiné.

## 16. `wall_slide` : dos au mur, pas face au mur

La source de l'exercice (ACE, *Five Ways to Improve Posture and Mobility at the Office*) est explicite :
« pressing your back and head flat against a wall », les bras glissent **le long du mur, vers le
haut**. Le catalogue dit de même « Debout dos près du mur ». Le premier rendu montrait la personne
**face** au mur, avant-bras contre le mur — un autre exercice.

La correction porte sur trois points : le personnage regarde à droite et son **dos** est contre le
mur (dessiné derrière lui) ; les avant-bras montent le long du mur ; le guide JSON dit désormais
« Dos au mur » partout. Le kit de matériel n'ayant pas de « mur », le panneau est dessiné par le
mouvement lui-même.


## 17. Lot 9 : deux exercices que le catalogue décrit mieux que le premier rendu

Deux des cinq exercices du lot 9 (L-CL-54) sont revenus parce que **la planche ne disait pas
l'exercice du catalogue**. Les tests passaient dans les deux cas : ils vérifient les invariants du
gréement et la cohérence interne des consignes, pas la fidélité au texte de l'exercice.

### `arch_hold` : sur le ventre, membres allongés

Le catalogue dit « Sur le ventre, bras devant et jambes allongées, nuque dans l'axe ». Le premier
rendu montrait une personne **sur le dos**, les **jambes pliées** — c'est-à-dire un autre
exercice, et non une posture de départ approximative.

La correction porte sur deux points du modèle :

- **l'orientation** : `facing = -1` place le ventral (le ventre) vers le tapis, le dos vers le
  plafond. C'est le même paramètre qui sert aux figures allongées sur le dos, en sens inverse ;
- **les membres** : la cheville est à la longueur du membre dans l'axe du corps (genou à 178°) et
  le poignet à 294 u de l'épaule, dans l'axe de la tête.

Un réglage a dû suivre : le pied passe de 8° à **28°** de l'axe du tibia. En dessous, la flexion
dorsale de cheville sortait de sa plage (-72,5°, puis -63,3° pour une limite à -60°). Le seuil du
moteur n'a pas été relâché.

### `chest_bar` : une traction à la barre est un problème de géométrie, pas de dessin

Les mains sont **sur** la barre et les bras sont **tendus** en suspension. Ces deux faits
contraignent le modèle :

- l'épaule en suspension est à la **longueur exacte des deux os** sous la prise, et l'écart
  latéral main–épaule doit être **nul** : un écart latéral soit allonge l'os au-delà de sa
  longueur, soit casse le coude de 36 mm au lieu de le tendre ;
- le point suivi est le **haut du sternum** (le même repère que la traction admise), et non un
  point arbitraire sous l'épaule : le sternum arrive à **61 mm** de la barre, contre 736 mm en
  dessous dans le premier modèle.

La course est une **répétition complète** (suspension → poitrine à la barre → retour en
suspension), pas une montée qui finit en haut : les repères du guide (départ 0,0 ; tirage 0,4 ;
haut 0,65 ; descente 0,85 ; suspension 1,0) tombent tous sur cette course.

### Les fautes déclarées sans posture

`broad_jump`, `burpee_step` et `chest_bar` déclaraient dans leurs guides des erreurs « avec faute »
pour lesquelles **aucune posture n'était dessinée** : `HIPS_SHOOT_UP` pour le premier, cinq
fautes pour le deuxième, trois pour le troisième. Elles sont maintenant dessinées, chacune
déplaçant un repère suivi de plus de 12 unités (de 23,4 u pour la tête qui tombe à 334,9 u pour le
buste qui s'effondre).

### Une consigne doit mesurer ce que le dessin montre

Sur `arch_hold`, la consigne « le buste décolle légèrement » ne mesurait plus rien une fois la
figure remise sur le ventre : le ventre est **au sol**, par construction. La consigne mesure
désormais la hauteur du **poignet** (les bras qui décollent), le bassin et la tête ont chacun
leur borne.

**Décision : les seuils du moteur sont inchangés ; ce sont les bornes des guides et les postures
qui ont été reprises sur le rendu réel.**

## 18. Lot 10 : une contrainte impossible, et ce qu'on fait des bras repliés

### `scap_pushup` : mains plantées, bras tendus, thorax qui descend — les trois à la fois

Le catalogue est exigeant : « Prenez appui sur les mains, sous les épaules, et les genoux au
sol », « Laissez le thorax descendre très légèrement entre les épaules **sans plier les bras** ».

Dans ce rig, l'épaule est déduite de la hanche et du tronc, la main est une cible posée au sol,
et le coude est résolu par cinématique inverse. Si la main ne bouge pas et que l'épaule descend,
la distance épaule–main diminue : le bras de 300 u doit alors se casser. Une descente de 22 u
(42 mm) fait passer le coude de 0° à environ 40° de flexion — exactement le « on fait une pompe »
que le catalogue interdit. **Les trois contraintes ne sont pas simultanées** dans une posture
segmentée comme celle-ci.

**Décision : le corps pivote autour des mains.** La main est le pivot, l'épaule se déplace **sur le
cercle du bras** (la longueur de bras reste constante, le coude reste à 179,7°), le bassin suit,
et les genoux comme les tibias **glissent sur le tapis** pour rester au sol. Le thorax descend de
42 mm, les bras ne plient jamais, les quatre appuis restent au sol. La planche montre donc un
corps qui bascule en arrière autour des mains, et non un buste qui s'affaisse.

C'est le même arbitrage que sur `arch_hold` au lot 9 : quand le catalogue et le rig se
contredisent, on change la construction du dessin, **pas** la borne du moteur.

### `single_bridge` : le talon trop près des fesses rendait le genou droit

Le catalogue demande « un pied à plat **près des fesses** ». EnCollant le talon aux fesses, la
distance hanche–cheville tombe sous 60 u : le genou se retrouve en **hyperextension** (170,9° pour
une limite à 155°). Le talon est donc à 170 u (≈ 32 cm) au départ et 140 u au sommet — la même
convention que le pont fessier à deux jambes déjà livré au lot 8 — et la cuisse porteuse est
dans le prolongement du tronc au sommet, comme le demande le texte (« jusqu'à aligner cuisse
porteuse et tronc »).

### Bras repliés : le défaut invisible des figures allongées

Sur `hollow_hold` et `hollow_rock`, le poignet était placé à la taille. La distance
épaule–poignet tombait alors à 240 u pour un bras de 300 u : le coude sortait du corps et le
bras se lisait **replié**, alors que le catalogue dit « bras **allongés** le long du corps ». Le
poignet est passé à 630 u (à plat à côté des fesses) : le bras est tendu le long du tronc.

Le même réglage a dû être **recalé après mesure** : la consigne « les jambes s'éloignent du sol »
mesurait la hauteur du genou, qui **descend** quand la jambe s'allonge (351 mm → 197 mm). Elle
mesure maintenant la cheville (237,2 mm), c'est-à-dire ce que le dessin montre vraiment.

**Décision : une consigne de guide se calibre sur le rendu, et se formule sur le repère que le
dessin montre — pas sur l'idée qu'on se fait de l'exercice.**

## 19. Lot 11 : un geste qu'on ne sait pas dessiner, et un banc qu'il faut garder dans le cadre

### `shrug` : les épaules ne peuvent pas monter

Le haussement d'épaules est un geste simple et le catalogue le décrit bien (« Montez les épaules
verticalement puis abaissez-les lentement, sans faire de cercle »). Mais dans ce rig, **l'épaule
est un point fixe du tronc** : `shoulder = hip + dir(trunc) × 262`. Le tronc ne pivote qu'autour de
la hanche, donc une rotation de 6,6° (ce qu'il faut pour monter les épaules) déplace l'épaule de
30 u **sur le côté** et de 1,7 u en hauteur. Les épaules ne peuvent pas monter vers les oreilles.

Les trois portes possibles étaient toutes fermées : monter le bassin (les jambes sont déjà
tendues, la hanche ne peut pas monter), allonger le tronc (la longueur est fixe), ou desserrer la
borne (interdit). **Le geste n'est pas représentable dans un profil segmenté.**

**Décision : `shrug` quitte le lot 11 et est remplacé par `calf_seated`**, où le mouvement est une
**plantarflexion** (le talon se soulève, le pied pivote sur les orteils) — exactement ce que le
rig sait dessiner, et le catalogue le décrit de la même façon (« Levez les talons puis descendez
dans une amplitude contrôlée sans rebond »).

### Le tirage d'haltère avec appui : le buste descend, la main d'appui est devant

Le premier modèle de `db_row` avait le tronc à -32° : l'épaule se retrouvait **au-dessus** du
bassin (la position « downward dog »), et la main d'appui ne pouvait pas atteindre un banc placé
sous le corps. Le bon tracé est celui du catalogue (« buste incliné **depuis les hanches** ») : le
tronc descend de 20° **sous** l'horizontale, l'épaule est à 0,61 m du sol (le bras chargé pend
juste au-dessus du sol, tendu), et la main d'appui est **en avant** de l'épaule, sur le banc.

Le repère a été vérifié au millimètre : la distance épaule–main d'appui vaut celle du bras tendu
(300 u), le buste garde son angle pendant tout le tirage (57,6° de la verticale), et le bassin ne
monte pas (785 mm du sol).

### Le matériel qui dépasse du corps sort du cadre

Le banc du développé couché, le siège et le repose-pieds du mollet assis, le banc d'appui du
tirage : ces props sont dessinés par le `setting()` mais **le cadre est calculé sur le corps
seul** (`ExerciseVisual2027.viewBox`), donc la planche les coupait. Le crochet `extraBounds()`
(déjà utilisé pour la barre du développé strict) les remet dans le cadre.

### La symétrie 3D se déclare par articulation

Le tirage et la montée de genou sont **unilatéraux** : un bras tire pendant que l'autre s'appuie,
une jambe avance pendant que l'autre reste tendue. Le `mirrored` par défaut étant « toutes les
articulations », le contrôle de symétrie échouait (316 mm d'écart sur le tirage). Les
articulations réellement asymétriques sont retirées de la liste ; les autres restent symétriques et
vérifiées.

**Décision : un exercice unilatéral déclare explicitement ce qui est symétrique ; un geste qui
n'est pas représentable est remplacé, pas dessiné de travers.**

## 20. Lot 12 : le pôle du genou, et les cercles de bras

### Le genou : le pôle de cinématique inverse décide de la posture

Sur la pompe sur les genoux, le premier rendu mettait le genou **168 u au-dessus** du tapis : la
figure était à genoux *en l'air*. La cause n'était pas la géométrie mais le **pôle** passé à la
cinématique inverse : « le genou le plus en avant » (le score est l'abscisse du genou) choisit
l'autre branche de la solution. Le pôle « le genou le plus **bas** » donne la branche d'appui ✓.

C'est un rappel des lots 8 et 10 : dans ce rig, `knee = { … }` ne sert pas à poser le genou, il
serve à **choisir la branche** de la cinématique inverse.

### Les cercles de bras : un grand cercle passe derrière le tronc

Le catalogue demande « de petits cercles réguliers ». Un cercle de bras de rayon 250 u (un bras
tendu) centré sur l'épaule fait passer le bras **derrière** le tronc : +52,2° pour une limite à
+50°. Deux corrections : le cercle est **petit (70 u) et centré devant l'épaule** (150 u en
avant), et le coude pointe **vers le bas** — la règle « bras le long du corps » (des lots 10 et 11)
envoie le coude vers l'arrière, ce qui suffit à faire sortir le bras derrière le tronc.

### La pompe sur les genoux : c'est le genou qui est le pivot

La première version portait le genou par la cinématique inverse (le pôle choisit une branche,
pas une position) : le genou flottait à 168 u du sol avec un pôle, et **passait sous le tapis**
(y = 961) avec l'autre, dès que le buste descendait — parce que la hanche descendait pendant que
la cheville restait au sol, et que la jambe ne peut pas se replier indéfiniment.

La bonne construction est celle de la vraie pompe : **le genou est le pivot**, au sol ; la hanche
monte un peu ; le tronc se redresse (de -10° à +2°) ; la poitrine descend entre les mains et le
coude part **en arrière** (124,9 mm derrière l'épaule). Le genou ne bouge plus (127 → 126 mm du
tapis) et le bas du dos ne force plus.

**Décision : quand une contrainte de posture et une borne 3D se contredisent, on change la
construction du geste (ici : un plus petit cercle, plus haut dans le catalogue) ; on ne touche
jamais à la borne. Et une posture portée par la cinématique inverse doit être vérifiée sur tout
le cycle, pas seulement à une phase : le défaut n'apparaissait qu'à 0,6 et 0,7.**

## 21. Lot 13 : radians, degrés, et le pôle partagé

### `asin` rend des radians — et `Vec.dir` attend des radians

La pompe inclinée est partie du mauvais côté du cadre : la cheville se retrouvait à y = −280 pour
un sol à 930. La cause n'était pas la géométrie mais une **conversion oubliée** : `asin(...)`
rend un angle en **radians**, alors que j'écrivais `Vec.dir(180f - a)` en supposant des degrés.
Le rig stocke tous ses angles en radians (`trunk = PI.toFloat()`, `Vec.dir(trunk)`) ; il n'y a
qu'une seule conversion à faire, `deg()`, et encore faut-il ne pas mélanger les deux.

**Décision : dans un mouvement, l'angle du corps est calculé et manipulé en radians du début à la
fin ; `deg()` n'intervient que pour l'affichage.**

### Un pôle de cinématique inverse est un choix de branche, pas une position

Sur la montée sur marche, les deux jambes n'obtiennent pas la même branche avec le pôle partagé
(`knee = { it.x }` : « le genou le plus en avant »). La jambe qui monte veut la branche avant, la
jambe libre veut l'autre : son genou tombait **sous le tapis** (y = 927 pour un sol à 930). La
géométrie a été reprise (le pied libre sous la hanche, la marche à 17 cm) pour que les deux
branches restent au-dessus du sol, plutôt que d'ajouter un pôle par jambe — que le rig n'a pas.

### Les mains trop près des épaules

Le squat avant plaçait les mains à 60 u de l'épaule : le coude ne pouvait pas être droit (il
s'hyperextendait, +167,3° pour une limite à +150°) et la barre aurait dû être dans le cou. Les
mains sont désormais à 116 u devant l'épaule, la barre est dessinée à leur hauteur.

**Décision : quand une borne 3D est franchie par une posture que le catalogue impose, on regarde
d'abord si la construction est complète (ici : la barre, les mains, la distance main–épaule)
avant de considérer la posture comme fautive.**

## 22. Lot 14 : le pôle du genou, le `mirrored`, et les figures penchées

### Le pôle « le plus en avant » n'est pas « le genou de l'appui »

La pompe en V a demandé plusieurs itérations. Le premier modèle plaçait le genou **devant** la
hanche (pôle `knee = { it.x }`, « le genou le plus en avant ») : l'angle tronc–cuisse sortait de sa
plage (**160,2°** pour une limite à 140°) et la figure ne ressemblait à rien. Le pôle correct
est « le genou le plus **en arrière** », c'est-à-dire **sous la hanche** : la jambe est alors tendue
et le « V » se lit.

**Décision : le pôle de cinématique inverse se choisit par la posture voulue, pas par une intuition
du geste ; il faut le mesurer sur le rendu (le repère `angle tronc-cuisse` est fait pour ça).**

### `mirrored` : seulement des articulations latérales

Le contrôle de symétrie 3D plante (`NoSuchElementException`) quand `mirrored` ne contient que
`PELVIS`, `NECK` et `HEAD` : ces trois-là sont indexées **sans côté** dans le gréement, donc le
filtre `k in kinds && j.containsKey(Joint3(k, Side.RIGHT))` ne retient rien et `maxOf` lève
l'exception. Un `mirrored` doit donc ne contenir que des articulations **latérales** (HIP, KNEE,
ANKLE, HEEL, TOE, SHOULDER, ELBOW, WRIST, HAND).

### La règle de coude change selon la posture

La règle « bras le long du corps » (coude vers l'arrière du tronc) convient aux figures debout
(montée de genou, cercles de bras à l'envers). Sur une figure **penchée** — tirage avec appui,
extension de triceps — elle envoie le coude derrière le tronc : **+51,8°** pour une limite à +50°.
Il faut alors une règle « coude vers le bas », qui est le comportement réel d'un coude qui
traverse une charge pendante.

**Décision : une règle de coude par famille de posture, mesurée sur le rendu.**

## 23. Lot 15 : un guide officiel ne se réécrit pas, et l'équerre est une position assise

### Le premier jet du lot a écrasé un guide officiel

Le cinquième emplacement du lot 15 était `hip_thrust`. Le générateur a écrit
`guides/hip_thrust.json` **et** un objet `HipThrust` dans `Lcl60GuideMotions` — alors que
`hip_thrust` a déjà son guide officiel (`ExerciseMotions.ALL` + `guides/hip_thrust.json`). Deux
conséquences :

1. le fichier du guide officiel a été **réécrit** avec une version de candidat (consignes et
   erreurs différentes) : trois tests du guide officiel sont tombés (une consigne hors borne —
   393,0 mm pour une plage de 420..760 ; la faute `ROUNDED_BACK` non dessinable ; la liste de
   fautes vide au lieu de `[err-arch, err-lift, err-knee]`) ;
2. l'objet `HipThrust` en double déclarait la classe, ce qui a fait échouer la compilation.

Le fichier a été **restauré depuis la branche** (`gh2.blob_text` sur
`refs/heads/v2/illustrations-minimax`) et l'exercice remplacé par `l_sit`.

**Décision : avant d'écrire un guide JSON, on vérifie que l'exercice n'a pas déjà de guide
(`Guides.IDS`, `ExerciseMotions.ALL`). Un exercice qui a déjà son guide n'est pas re-candidé.**

### L'équerre : la position assise, pas la position suspendue

La première équerre faisait pendre le corps **au-dessus** des mains (tronc à +90°) : on obtenait
une traction, pas une L-sit — et la flexion de hanche sortait de sa plage (**-117,6°** pour une
plage de -25..140°).

L'équerre est une position **assise** : le tronc vertical comme une figure debout (-90°), les mains
au sol de part et d'autre du bassin, la hanche 103 mm au-dessus du sol, les jambes tendues devant
à l'horizontale. Le tronc à +90° (le bassin au-dessus des épaules) n'est lisible que pour une
figure suspendue.

Deux garde-fous de cheville ont dû être réglés :

- le tibia ne se replie pas au-delà de **40°** (à 60°, la flexion dorsale sortait à **-66,0°**
  pour une limite à -60°) ;
- le pied est en **flexion (-70°)** : à 90° (pied perpendiculaire au tibia) l'orteil passait sous la
  ligne de sol.

**Décision : dans une figure au sol, on part de la position de référence du catalogue (assise,
debout, allongé, à quatre pattes) et on vérifie l'angle de cheville avant de regarder la planche.**
