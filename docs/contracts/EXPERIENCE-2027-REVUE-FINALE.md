# Revue finale Experience 2027 — candidate pré-bêta

Revue Claude du 24 octobre 2026 sur `codex/studio-coach-20261020` **`eac42dd1`** (code candidat `5a589b5a`), PR #146.
Lus : `docs/evidence/experience-reception-20261023/RECEPTION.md`, HANDOFF de la branche Codex.

## Ce qui a été regardé

- Fournies par Codex : 18 captures de fiches (artefact 12552089611, SHA-256 `62867cdf…`, clair/sombre/200 %).
  Les réceptions finales `5a589b5a` (40086662233, 40086662230) ne publient aucune capture d'écran.
- Rendues par Claude depuis le code exact de `eac42dd1`, sans modification du produit : une visite de l'application
  réelle (`MainActivity`, journal vide, 360 × 800 dp, clair et sombre) de Aujourd'hui, Santé, Entraînement, Progrès,
  Assistant, Programmes, Outdoor, Bibliothèque et Données et sources (62 captures), plus les six suites de captures du
  dépôt (Santé mesures, Sources, Studio, Outdoor, Natation, dernière passe) : 31 cas, zéro échec.
- Code : les fichiers Experience de la candidate sont identiques aux livraisons Claude, à trois raccords près, tous
  conformes : raison D3 affichée sur les anciennes planches et sur les fiches sans démonstration, message de
  restauration Outdoor plus exact.

Ce sont des rendus Robolectric : ils prouvent la composition, la hiérarchie, les textes et les thèmes. Ils ne
prouvent ni les transitions, ni la fluidité, ni le rendu GPU, ni les données réelles.

## Écarts qui nuisent à la Bêta Révélation

### R1 — Outdoor sombre : « Démarrer une sortie » illisible sur la carte (P1)

En thème sombre, le bouton secondaire flotte sur le fond clair de la carte avec un texte clair, sans fond :
**contraste mesuré ≈ 2,0:1** (4,9:1 en clair). C'est l'entrée de la sortie enregistrée.
- **Intention** : toute commande posée sur la carte porte sa propre surface, dans les deux thèmes.
- **Critères** : texte et icônes des commandes flottantes ≥ 4,5:1 sur le fond de carte clair et sur un fond
  sombre (vue satellite ou relief sombre) ; le bouton secondaire reçoit le fond `surface` (ou `surfaceContainerHigh`)
  du thème avec une ombre, comme « Tracer un parcours » et le bouton de recentrage ; libellés, ordre et cibles
  tactiles inchangés ; capture sombre, fond désactivé et fond IGN, jointe à la réception.

### R2 — Grand texte : la barre de navigation passe sur deux lignes (P1 accessibilité)

À 200 %, la barre des cinq destinations s'empile (trois puis deux) et occupe ≈ 20 % de l'écran sur chaque page ;
elle masque la fin des listes et réduit la zone utile au moment où le texte agrandi en demande le plus.
- **Intention** : la navigation reste une seule rangée, quelle que soit la taille du texte.
- **Critères** : à `fontScale` 2 et 360 dp, une seule rangée de cinq destinations, hauteur ≤ 88 dp ; l'étiquette
  ne dépasse pas une ligne (taille plafonnée à ≈ 1,3× ou étiquette réservée à l'onglet actif, au choix de Codex),
  le nom complet reste annoncé par TalkBack ; aucune page ne perd son dernier élément derrière la barre (marge
  basse égale à la hauteur réelle de la barre).

### R3 — Entraînement : deux actions pleines dans le héros (P2 hiérarchie)

Le héros d'Entraînement montre « Voir la séance complète » et « Changer ma séance » en deux boutons pleins de même
poids ; Aujourd'hui, pour la même séance, hiérarchise correctement (action pleine, puis « Changer ma séance » en
tonal). L'utilisateur lit deux décisions concurrentes et deux langages pour un même geste.
- **Intention** : un seul geste principal par héros ; « Changer ma séance » a la même forme partout.
- **Critères** : un seul bouton plein dans le héros d'Entraînement ; « Changer ma séance » rendu comme sur
  Aujourd'hui (tonal, icône crayon) ; tags, ordre de lecture et destinations inchangés.

### R4 — Progrès vide : « aucun » en chiffre géant (P2, premier écran de chaque testeur)

Au premier lancement, la régularité affiche le mot « aucun » dans la taille réservée aux chiffres
(« RÉGULARITÉ — aucun jour actif »). Tous les testeurs commencent avec un journal vide : c'est leur première image
de Progrès.
- **Intention** : un état vide se dit en phrase, pas en faux chiffre.
- **Critères** : sans jour actif, pas de valeur en grand corps ; « Votre histoire commence ici. » reste le titre,
  suivi d'une seule phrase (« Aucun jour actif sur cette période. ») ; dès un jour actif, le chiffre reprend sa
  place ; rien d'autre ne change sur la page.

## Corrections Claude de R3 et R4 (24 octobre 2026)

Faites sur `claude/sante-sources-2027`, sans changement de moteur, de tag ni de destination :
- **R3** : `TrainingHome2027` — « Changer ma séance » rendu en `FilledTonalButton` avec l'icône crayon, comme sur
  Aujourd'hui ; « Voir la séance complète » reste le seul bouton plein du héros (tag `training-home-choose-session`
  conservé).
- **R4** : `ProgressFacts.activeDays` (nombre de jours actifs, 0 par défaut) ; `Progress2027` n'affiche la mesure
  « Régularité » qu'au-delà de zéro jour, sinon la phrase « Aucun jour actif sur cette période. »
  (tag `progress-no-active-day`).

Preuves : JVM `experience-2027` 398/398 (dont l'assertion `activeDays` de `ProgressUniverseTest`) ; Robolectric
`Training2027JourneyTest` 9, `Progress2027JourneyTest` 5, `ProgressGoalLifecycleJourneyTest` 3,
`ProgressRhythm2027JourneyTest` 2, `TodayFunctionalConvergenceTest` 3, `UsabilityControlSheetTest` 7,
`FinishingPassCaptureTest` 6 : zéro échec. Captures temporaires clair, sombre et 200 % (application réelle, journal
vide) inspectées : un seul bouton plein, aucun « aucun » en chiffre. R1 et R2 restent à Codex.

## R1 et R2 sur la branche Claude (24 octobre 2026)

Codex a livré R1 et R2 dans `5ed4e0fc` pendant la revue. Plutôt que d'écrire une seconde version concurrente, la
branche Claude reçoit ce commit par fusion (`f3c3b327`, conflit de test de captures résolu avec la version Codex) et
le vérifie contre les critères :
- **R1** : bouton secondaire sur surface opaque ; contraste mesuré **17,5:1** en sombre (2,0:1 avant), 14,4:1 en
  clair, y compris à 200 %.
- **R2** : barre d'une seule rangée, 64 dp en clair, sombre, 200 % et 200 % sombre ; chaque onglet porte son nom
  complet (`contentDescription`) pour TalkBack ; étiquettes plafonnées à 130 %. Lecture TalkBack (pas de double
  annonce) à confirmer sur Galaxy.

**Défaut trouvé en vérifiant R2, corrigé par Claude** : à 200 %, le titre de la semaine d'Aujourd'hui se coupait au
milieu des mots (« L'espri / t meut ») parce que la mention « titre de la semaine » restait à côté. En grand texte
(`largeText()`), la mention passe sous le titre ; rien ne change en dessous de 130 %. Tag `today-week-title`
conservé.

Preuves : Robolectric `UiJourneyTest` 36, `LargeText2027IntegrationTest` 3, `NavigationLabels2027Test` 1,
`TodayFunctionalConvergenceTest` 3, `TodayResponsiveRecipeTest` 1, `FirstUse2027JourneyTest` 1, `DesignSystemJourneyTest`
1, journeys Outdoor (carte, tracé, enregistrement, univers, journal, étapes…) tous verts. **Un échec non lié** :
`Run52ProductShellTest.populatedDarkPhone…` attend l'ancien calendrier `progress-calendar` ; il échoue à l'identique
sur Codex `5ed4e0fc` et avant R1–R4 (`9adf4af7`) — test à mettre à jour côté Codex (la régularité dessinée remplace ce
calendrier), aucun contrôle retiré ici.

**Mis à jour ensuite par Claude** : `Run52ProductShellTest` vérifie désormais la régularité dessinée à la place de
l'ancien calendrier — la grille est affichée, le résumé compte les jours actifs, le dernier jour actif s'ouvre lu
avec son détail, le jour actif précédent en donne un autre, aucun n'est présenté comme vide. Le reste du test (thème
sombre, rythme d'Aujourd'hui, Entraînement, étiquettes de navigation à 130 %) est inchangé. 4/4 verts.

## Conformes — à ne pas retoucher

Aujourd'hui (hiérarchie date → titre → premier pas → citation → séance, muscles en deux temps), Données et sources
(état non relu dit inconnu, sources distinctes, diagnostic replié), Santé mesures (valeur et nature avant le
graphe, partiel et observé distingués, retour unifié), Studio (cadre, onglets, dose, erreurs dites), Programmes
(fiche avant actions), Outdoor expéditions/journées/relief/carnet, Natation, Assistant (tutoiement voulu, bannière
« aucun modèle » honnête) et fiches d'exercice (rythmes, schéma dit comme tel, 174 postures, raisons D3) : fidèles
aux décisions Experience, en clair, sombre et 200 %.

## Réserves sans correction demandée

- **Fiches, sombre** : le matériel sombre (médecine-ball, disques) reste lisible mais peu contrasté sur la vignette ;
  à regarder sur l'écran OLED du Galaxy avant d'y toucher.
- **Santé indisponible** : si l'archive ne s'ouvre pas, la page Santé n'offre que « Réessayer ». Rendu ici parce que
  le banc n'a pas la bibliothèque native ; à confirmer sur Galaxy que ce cas n'apparaît pas à l'ouverture normale.
- **Aujourd'hui sans Health Connect** : « Réessayer la lecture de mes signaux » apparaît au premier lancement du banc ;
  sur Galaxy, sans permission accordée, le lien doit inviter à connecter, pas à réessayer.

## À tester physiquement sur Galaxy

Transitions et animations (Crossfade des étapes, ouverture des fiches, feuilles modales), fluidité du défilement
avec historique dense, rendu des cartes réelles (IGN, régions, relief) dans les deux thèmes, contraste OLED en
plein soleil, police et taille d'affichage maximales, TalkBack sur Aujourd'hui, Santé et la séance, voix de séance
audible, Health Connect et Samsung réels, Assistant avec poids Gemma.

## Verdict

**Fidélité Experience satisfaisante avec réserves.** Aucun écart critique. Mise à jour : R1 à R4 corrigés et vérifiés ; restent les réserves et le test physique Galaxy. R1 et R2 sont à corriger avant la Bêta
Révélation (lisibilité et accessibilité d'éléments permanents), R3 et R4 sont de petites corrections de hiérarchie
à faire dans le même passage ; aucune n'appelle de refonte.

## Visa final Experience pour la Bêta Révélation (24 octobre 2026)

**Visa Experience : FAVORABLE**, sur la candidate Codex `c6b9a253` complétée des deux fichiers Claude encore non
reçus de `claude/sante-sources-2027` (`d38804e4`) :
- `app-ui/…/Today2027.kt` — titre de la semaine entier en grand texte (`9d00646c`) ;
- `app-ui/…/Run52ProductShellTest.kt` — test aligné sur la régularité dessinée (`d38804e4`).

Ce visa couvre : la fidélité de l'intégration aux décisions Experience (écrans, hiérarchies, textes, thèmes clair et
sombre, grand texte), les quatre écarts R1–R4 corrigés et vérifiés, les illustrations closes (174 postures, 5 guides,
7 anciennes planches, 15 absences motivées). Il ne couvre pas, et ne remplace pas, la recette physique Galaxy :
transitions et fluidité, cartes réelles et OLED, TalkBack, voix, Health Connect et Samsung réels, Assistant avec poids
Gemma ; ni les réserves techniques tenues par Codex (PHANTOM-02, SEC-O2, coût initial Santé dense). Une régression
visible sur Galaxy dans les domaines visés suspend ce visa jusqu'à sa revue. Les retours visuels de la bêta reviennent
à Claude ; les nouvelles citations sont traitées après leur correction, avant la publication officielle.
