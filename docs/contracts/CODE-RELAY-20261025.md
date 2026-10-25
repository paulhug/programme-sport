# Relais Code → Codex, Grokbot — 25 octobre 2026

Branche : `claude/assistant-figures-20261025`, partie de `cac04f18` (`claude/ux-refonte-20261025`). Rien n'est poussé sur
`claude/ux-refonte-20261025`. Ce relais est une demande d'intégration et de validation, pas une décision produit.

| Commit | Contenu |
| --- | --- |
| `8b5b7bcc` | Point de départ : cherry-pick de `20e2ac27` (`codex/studio-coach-20261020`), `AssistantAppInventory`. |
| `dda45199` | **Lot A** : Assistant, réponses courtes et lectures directes du journal. |
| `77db4312` | **Lot B** : moteur de figure, vues de face, de dos et de flanc, et tronc courbé. |

Note de réception : `59d50638` sur `claude/ux-refonte-20261025` annule l'inventaire. Ce lot le reprend en entier, avec la
limite à 3 lignes. Pour Codex, la reprise se fait donc en une fois : `8b5b7bcc` puis `dda45199`.

## Lot A — Assistant (§3.3, §7.7)

### Fichiers touchés (engine-core uniquement)

- `AssistantBrevity.kt` (nouveau) :
  - 3 phrases ou 3 éléments par défaut ;
  - le détail seulement sur demande : « détaille », « explique », « pourquoi », « développe », « en détail », « tout »
    seul ou demandé (« montre-moi tout »), « tous mes ». Pas « pas du tout », pas « tout à l'heure ».
- `AssistantReplyComposer.kt` : `brief(answer, userText)`. La réponse du modèle est raccourcie et se termine par
  « Dites « détaille » pour la suite. » si un élément a été retiré. `describe()` n'est jamais raccourci, car il dit ce qui
  sera écrit après confirmation.
- `AssistantPromptBudget.kt` : `BRIEF_OUTPUT_TOKENS = 192` et `outputTokens(budget, detail)`.
- `AssistantTurnRunner.kt` :
  - consigne de longueur ajoutée au message ;
  - `ChatConversation.outputTokens`, un plafond souhaité : `null` si le détail est demandé ou pour un résultat Santé ;
  - le texte est borné après coup.

  Ne sont jamais raccourcis : un résultat Santé, une douleur, un triage (`Consigne — niveau`) ou une prescription exacte.
- `AssistantAppInventory.kt` :
  - 3 lignes, actifs d'abord, puis « … et N autres programmes, dites « tout » pour la liste. » ;
  - « tout » juste après une liste rend la liste entière (20 au plus) ;
  - formulations reconnues : « j'ai quels programmes », « quels programmes j'ai », « mes objectifs ? », « c'est quoi
    mes objectifs », « qu'est-ce que j'ai comme programmes », « combien d'objectifs », « tous mes objectifs ».
- `AssistantJournalReads.kt` (nouveau) : lectures en lecture seule, branchées dans `AssistantTurnPlanner` juste après
  l'inventaire.
- `AssistantTurnPlanner.kt` :
  - `AssistantWorld.engagements` (optionnel, vide par défaut) ;
  - le repli de l'historique est limité à 3 segments.
- `AssistantQuestionRegressionTest.kt` (nouveau, 7 tests) : 42 questions types. Pour chacune, une longueur maximale
  (unités et caractères), le fait attendu, et aucune intention d'écriture, aucune carte « Enregistrer » et aucune action
  acceptée.

### Inventaire des accès de l'Assistant

Tout passe par l'instantané `AssistantWorld`, filtré par `AssistantModelPrivacy` selon `Settings.assistantHealthAccess`.

| Source | Reçu avant ce lot | Ajouté |
| --- | --- | --- |
| Objectifs et programmes | `world.goals`, `world.programs` | Inventaire court, actifs d'abord |
| Séances passées | `world.activities` (journal, historique `JournalLookup` à la demande) | « Ma dernière séance », « mon dernier footing », « ma dernière séance de muscu » (carte « Voir la séance », navigation seule) |
| Plan de la semaine | Rien en lecture : seule la séance du jour (`Coach.build`) | Activités `PLANNED` et `PROPOSED` sur 7 jours, engagements via `SportPlanner.plan` **si l'app remplit `AssistantWorld.engagements`**, « fait depuis lundi », proposition du jour s'il n'y a rien de planifié |
| Records | Rien | Tests standardisés (meilleur par protocole), meilleure charge enregistrée par mouvement (présentée comme telle, pas comme un maximum testé), plus longue sortie (une distance, pas un chrono) |
| Santé (sommeil, FC de repos, VFC, pas, poids) | `observations` du journal (si consentement) ; archive Samsung et Health Connect par `AssistantHealthPort`, uniquement quand l'app fournit `healthAnswer` | Moyenne, minimum et maximum, nombre de mesures et dernière valeur sur 7 jours (30 pour « ce mois »). **Sans consentement : « accès désactivé », aucune valeur.** Les tendances sur plusieurs mois restent au chemin historique. |
| Sorties Outdoor | Activités du journal, sans distinction | Sorties enregistrées par Outdoor (`outdoor:` ou source « Outdoor GPS ») sur 30 jours ; à défaut, les séances extérieures du journal |
| Contexte choisi | `AssistantSelectedContext` (activité ou mesure touchée) | Inchangé |
| Passerelle | `AssistantGateway` : lecture locale permise, écriture soumise à revue, export et suppression soumis à l'authentification, cloud désactivé | Inchangée |

Garanties :

- Aucune écriture : `proposal.intents` est vidé et aucune carte « Enregistrer » n'est créée.
- Aucune action sensible sur simple instruction : un message qui contient « enregistre », « ajoute », « crée »,
  « supprime » ou « modifie » n'est pas intercepté par les lectures.
- Douleur, triage cardiaque, demandes de plan et adaptations gardent leur chemin.
- Rien ne quitte l'appareil : les faits vont au modèle local ou au repli déterministe.
- `JournalLookup.OFFERED_TO_MODEL` n'est pas modifié. Les résumés `Recherche —` ajoutés aux records sont choisis par le
  moteur, comme pour l'historique.

### Ce qui reste ouvert (lot A)

1. **Codex** : remplir `AssistantWorld.engagements` depuis l'instantané Sport 53. Sans cela, « cette semaine » ne montre
   que les activités planifiées du journal.
2. **Codex** : brancher `ChatConversation.outputTokens` dans le backend LiteRT, avec
   `min(profil, outputTokens)`. L'ignorer reste sûr, car le texte est borné après coup.
3. **Sorties Outdoor sans consentement Santé** : `AssistantModelPrivacy` retire les activités `Origin.MEASURED`, donc les
   sorties GPS, quand l'accès Santé est désactivé. La réponse le dit (« les sorties mesurées ne me sont pas transmises »).
   Décider si une trace Outdoor de l'app relève de la Santé est une question de garantie de données (Work). Elle n'est
   pas tranchée ici.
4. `AssistantViewportPolicy` ne règle que la restauration du défilement : la longueur ne s'y décide pas, et le fichier
   est inchangé.
5. Les consignes système (`content/…/assistant-*-fr.txt`) sont hors périmètre et inchangées. La consigne de longueur
   part avec chaque message.

## Lot B — Moteur de figure (§4)

### Fichiers touchés (exercise-visual-2027 uniquement)

- `ProfileRig.kt` : `Pose.lumbar` et `Pose.thoracic`, `SpineCurve`, `Pose.torsoFrame()`. `SegmentFrame` prend un
  paramètre `spine` optionnel. Avec `spine` nul, le calcul d'avant est inchangé.
- `AuthoredPose2027.kt` :
  - champs optionnels du format ;
  - `fk` : le thorax porte le cou et les bras ;
  - limites de colonne ; `change()` compte la colonne ; angles libres `lumbar` et `thoracic` ;
  - aiguillage `build` et `scene` vers `FrontRig2027` quand `view` n'est pas absente ou « profile » ;
  - `AuthoredFigure.front`.
- `FrontRig2027.kt` (nouveau) : `FigureView`, `FrontPose`, `FrontBody` (largeurs et muscles de face et de dos),
  `FrontRig2027` (pose 3D puis projection, appuis, ajustement latéral, dessin, scène).
- `FigurePainter.kt` : `palette`, `segment` et `skin` passent de `private` à `internal`, pour être réutilisés. Le dessin
  ne change pas.
- `AuthoredWorld2027.kt` et `MachineKit2027.kt` : `p.torsoFrame()` remplace la construction du repère du tronc.
- Tests :
  - `AuthoredPixelLock2027Test.kt` et `authored-pixel-baseline.txt` : 1 486 empreintes ;
  - `FrontRig2027Test.kt` : 7 tests.

### Nouveaux champs (tous optionnels)

Une posture qui ne les écrit pas se dessine **octet pour octet** comme avant. Pour le prouver, la référence
`authored-pixel-baseline.txt` a été calculée avec le moteur d'avant, avant toute modification. Elle couvre les 174
postures, chaque étape et la vignette, en thème clair et en thème sombre. Après l'extension, les 1 486 SVG sont
identiques, donc l'image est la même au pixel près.

| Champ | Où | Sens | Bornes |
| --- | --- | --- | --- |
| `view` | `AuthoredSpec` | absent ou `"profile"` : profil, comme avant ; `"front"` : de face ; `"back"` : de dos ; `"flank"` : de face, corps sur le flanc | autre valeur refusée |
| `lumbar`, `thoracic` | `FrameSpec` | Flexion de la colonne en degrés. Positive, le dos s'arrondit (chat, crunch à la poulie) ; négative, il se creuse (vache). `trunk` devient l'orientation du **bassin** ; épaules, cou et bras suivent le thorax. Profil, face et dos. | lombaires −30..50, thorax −25..40 |
| `trunkSide` | `FrameSpec` | Face, dos et flanc : inclinaison latérale du tronc dans le plan de l'image. Positive vers la droite de l'image ; ±70 à 90 : corps sur le flanc. Avec `solveTrunk`, ajustée de ±45° pour que les appuis touchent. | −95..95 |
| `shoulderAbduction` | `LimbSpec` | Face et dos : 0 le bras le long du corps, 90 à l'horizontale sur le côté, 180 au-dessus de la tête, négatif croisé devant | −40..185 |
| `hipAbduction` | `LimbSpec` | Face et dos : positif la cuisse écartée, négatif croisée | −30..55 |
| `shoulderRotation`, `hipRotation` | `LimbSpec` | Face et dos : rotation du segment sur son axe, positive externe (avant-bras d'un « chandelier », pied qui rentre quand on est assis en rotation externe) | −90..95 et −45..60 |

En vue de face, de dos ou de flanc, les flexions (`shoulder`, `elbow`, `hip`, `knee`, `trunk`) gardent leur sens : elles
portent le segment vers l'avant, donc vers le spectateur de face, qui le voit raccourci. L'os ne s'allonge jamais. Les
limites de flexion du profil s'appliquent aussi.

Appuis en vue de face : `near_foot`, `far_foot`, `near_toes`, `far_toes`, `near_knee`, `far_knee`, `near_hand`,
`far_hand`, `near_forearm`, `far_forearm`, `seat`, `back`, `chest`, `head`. `near` désigne le côté gauche du sujet : à
droite de l'image de face, à gauche de dos, en dessous sur le flanc avec `trunkSide` positif.

**Exemples minimaux**

```json
{"id":"lateral_raise","view":"front","frames":[
  {"near":{"shoulderAbduction":12},"contacts":["near_foot","far_foot"]},
  {"near":{"shoulderAbduction":88,"elbow":8},"contacts":["near_foot","far_foot"]}]}
```

```json
{"id":"side_plank","view":"flank","setting":"mat","frames":[
  {"trunkSide":72,"near":{"shoulderAbduction":72,"elbow":90},"far":{"shoulderAbduction":4},
   "contacts":["near_forearm","near_foot"],"solveTrunk":true}]}
```

```json
{"id":"cat_cow","setting":"mat","frames":[
  {"trunk":64,"lumbar":22,"thoracic":18,"near":{"hip":64,"knee":95,"ankle":-70,"shoulder":104},
   "contacts":["near_hand","far_hand","near_knee","far_knee"],"flatHands":true,"free":["trunk:-12..12","near.shoulder:-12..12"]}]}
```

Règles pratiques pour Grokbot :

- **Tronc courbé.** Pour garder les cuisses verticales, `hip` = `trunk`. Pour garder les bras verticaux, `shoulder` =
  `trunk + lumbar + thoracic`. Le bassin bascule avec la colonne : rétroversion du chat (`trunk` plus petit), antéversion
  de la vache.
- **Flanc.** Pour un bras d'appui vertical, `shoulderAbduction` = `trunkSide`.
- **Vue de dos.** Elle montre trapèzes, dorsaux, fessiers et ischio-jambiers ; la vue de face montre pectoraux,
  abdominaux, quadriceps et adducteurs. Les couleurs viennent du catalogue d'anatomie de l'exercice.

### Ce qui reste ouvert (lot B)

1. **Matériel en vue de face** : haltères, câbles, banc, machines `pecdeck`, `abduction` et `adduction`. Une spec de
   face qui en déclare est **refusée** (DECLARATION), pas devinée. `pec_deck`, `reverse_pec_deck`, `hip_abduction`,
   `hip_adduction`, `pallof`, `woodchop` et `db_fly` en dépendent.
   Dessinables dès maintenant :
   - `arm_circle`, de face, positions clés ;
   - `hip90`, de face, assis au sol avec `hipRotation` ;
   - `reverse_fly`, de face ou de dos, buste penché, sans haltères ;
   - `side_plank`, en flanc ;
   - `cat_cow`, de profil, tronc courbé ;
   - `cable_crunch`, tronc courbé (la poulie est déjà au profil).
2. **Vue de dessus** (`thoracic`, `db_fly`) et **vues par étape** (`turkish_getup`, `woodchop`) : non demandées dans ce
   lot, non faites.
3. **Équilibre** : il n'est pas vérifié en vue de face (les appuis et l'enfoncement le sont). La revue visuelle reste
   juge.
4. **Raccourcis** : la projection est simple. Un segment dirigé vers le spectateur garde sa largeur et sa longueur
   diminue, ce qui le fait lire comme un moignon arrondi. Main et pied suivent ce raccourci.
5. **Légende « non visible de profil »** : `FigurePainter.drawn` liste les structures du profil. Pour une figure de face,
   cette liste ne vaut pas (adducteurs, vastes médiaux, rhomboïdes, etc.).
6. **Branchements Grokbot non traités** (`NOTE-CODE-LCL34.md` et `NOTE-CODE-LCL35.md` sur `grokbot/croquis-20261025`) :
   `CHAINED_ADMISSIONS`, `Guides.IDS` et `GuideThumbnails.CHOICES`. Ils dépendent de ressources absentes de cette
   branche et ne font pas partie de ce mandat. À faire par Codex à la réception des deux branches, ou par Code sur
   demande.

## Commandes de test

Exécutées sur cette branche (JDK 17, `--continue`) :

```bash
./gradlew :engine-core:test :exercise-visual-2027:test --continue
./gradlew :app-ui:testDebugUnitTest --tests '*Assistant*'   # lot A, Robolectric
```

| Suite | Résultat |
| --- | --- |
| engine-core (après les lots A et B) | 1 705 tests, 0 échec |
| exercise-visual-2027 (après le lot B) | 83 tests, 0 échec, dont `AuthoredPixelLock2027Test` (1 486 SVG identiques), `AuthoredRenderLock2027Test` et `FrontRig2027Test` |
| app-ui `*Assistant*` (après le lot A) | 120 tests, 0 échec |

Le plugin Android a été téléchargé dans cet environnement : rien n'est « non compilé ». Codex relance la même commande à
la réception. Aucune CI complète, aucun APK, aucune Release, aucune signature, aucun secret, aucun schéma et aucun format
de sauvegarde n'ont été touchés.

Relecture visuelle : les captures de démonstration sont générées par `FrontRig2027Test` dans `build/front-views/`, en SVG
clair et sombre. Ce sont des planches d'essai du moteur, pas des postures admises.
