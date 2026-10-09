# Rapport d'intégration — cycle Experience 2027 (branche Claude)

> Branche `claude/v2-specialized-systems`, 9 octobre 2026. HEAD Work fusionné : `5f28f61`
> (quatre fusions contrôlées, toutes à blanc sans conflit, aucun fichier Claude modifié par Work).
> Aucun APK, aucune Release, aucune CI complète dans ce lot (CLAUDE.md) ; rien n'est mesuré sur Galaxy.

## 1. Niveaux de preuve (loi IV)

| Niveau | Contenu |
| --- | --- |
| **Codé, compilé, testé localement** | Modules Kotlin purs `:editorial-2027`, `:experience-2027`, `:exercise-visual-2027`, `:anatomy-v2` et voisins : **182 tests JUnit verts** (`tools/v2/harness.sh test`) ; contrôles statiques `tools/check_*.py` verts. |
| **Écrit pour Android, non compilé ici** | Écrans et composants Compose de `app-ui` (Google Maven refusé par la politique réseau de cet environnement). Compilés et éprouvés par Work sur ses snapshots ; le HEAD actuel reste à compiler (§4). |
| **Prototypes vivants** | Aujourd'hui 2027 et explorateur : pages HTML produites par les vrais moteurs Kotlin (`tools/v2/today2027`, `ExplorerPrototype`). |
| **Non prouvé** | Fluidité et mémoire sur Galaxy, TalkBack parlé, rendu GPU, mort réelle de processus. Contenu pédagogique : synthèse non relue par un professionnel (dit dans l'app). Corpus éditorial : références primaires non relues ici. |

## 2. Ce que l'utilisateur voit de nouveau

| Surface | Livré | Contrat |
| --- | --- | --- |
| **Aujourd'hui** | Page vivante : épigraphe du jour et titre de semaine, objet principal (séance) qui s'enfonce sous le doigt, structure de séance parcourable au doigt, carte « fait travailler », traversée des jours par balayage (passé, aujourd'hui, « Ensuite » sans date inventée), rythme de 14 jours aux durées vérifiées, signaux reçus protégés des captures pendant leur affichage. État restauré après recréation, retours seulement au premier plan, actions TalkBack sur les frises. | [TODAY-2027](TODAY-2027.md) |
| **Phrases** | Bibliothèque de 563 entrées à provenance explicite ; phrase du jour et titre de semaine engagés une fois dans le journal chiffré (gagnant renvoyé) ; fiche complète (original, source, fiabilité, partage avec attribution) ; **« Mes phrases »** : historique trié, favoris, recherche (déjà vues / favoris / bibliothèque), phrases retirées listées comme telles. | [EDITORIAL-2027](EDITORIAL-2027.md) |
| **Entraînement** | Fiche des cinq exercices guidés (développé couché, soulevé de terre, traction, pompe, squat) : **explorateur interactif** — lecture, frise de tempo et respiration, étapes, couches, rôles musculaires, pastilles numérotées et leur légende, erreurs avec posture fautive, zoom/pan, équivalents TalkBack ; sensations, sécurité, variantes, provenance. Ouverte depuis la séance en cours, elle suit le **tempo prescrit**. Autres exercices : planche de poses inchangée. | [EXERCISE-VISUALS-2027](EXERCISE-VISUALS-2027.md) §9–10 |
| **Assistant** | Reprise : lecture en cours si ≤ 30 min ou même journée ; bas du fil avec repère « Jeudi 9 octobre · Dernier échange hier » après une nouvelle journée ou plus de 6 h. | [ASSISTANT-RESUME-2027](ASSISTANT-RESUME-2027.md) |
| **Graphes (Santé, Progrès)** | Une absence de mesure n'est plus tracée comme une pente : ligne coupée, bande neutre, phrase lue par TalkBack. Semaines sans activité comptées zéro. | [DATAVIZ-TRUTH-2027](DATAVIZ-TRUTH-2027.md) |

## 3. Préparations Work : arbitrage

Tableau complet et raisons : [CLAUDE-WORK-ALIGNMENT § Préparations Work — statuts](CLAUDE-WORK-ALIGNMENT.md).
En bref : persistance éditoriale, binding, dessin natif gardé, restauration de l'explorateur sans
scène **adoptés** ; patch Today et runtime de l'explorateur **adaptés** ; pont `accessibleSelect`,
politique de sélection, viewport compensé **supplantés** (`SelectTarget`, carte de toucher filtrée à
la source, cadre stable) ; hôte candidat **non retenu** comme écran.

## 4. Liste précise pour Work

Ordre conseillé ; chaque point dit où regarder.

1. **Compiler `app-ui` au HEAD Claude** et exécuter les tests ciblés nouveaux :
   `ExerciseExplorer2027Test` (4), `ProductChartGapsTest` (2), puis les parcours Aujourd'hui
   existants (`today-2027`, `today-rhythm`…) et `AssistantLifecyclePlatformTest`. Corriger ici tout
   écart de compilation signalé (je reprends les retours au prochain alignement).
2. **Fichiers Compose écrits sans compilateur** (à relire en priorité) : `ExerciseExplorer2027.kt`
   (gestes `awaitEachGesture`, `snapshotFlow…conflate`), `EditorialLibrary2027.kt` (Dialog plein
   écran, `LazyColumn`), `Today2027.kt` (bibliothèque ouverte depuis la fiche), `AssistantScreen.kt`
   (plan de reprise, ligne `assistant-resume-day`), `ProductComponents.kt` (lacunes),
   `ProgressHomeScreen.kt` (semaines à zéro), `ExerciseDetails.kt` / `MainActivity.kt` (tempo).
3. **Mesures Galaxy** (aucune promesse faite) : préparation d'image de l'explorateur pendant la
   lecture (conflation : fréquence réellement atteinte), `prepareFrame` (≈ 13 rendus légers à
   l'ouverture, sur worker), chargement éditorial d'Aujourd'hui avec un long historique
   (`select` + `references`), construction de l'index de recherche à l'ouverture de « Mes
   phrases », `TimeGaps.of` sur une fenêtre Santé « Tout » volumineuse.
4. **TalkBack physique** : actions de l'explorateur (« Voir : … », étapes, zoom), frises
   d'Aujourd'hui, légende des pastilles, « Mes phrases ».
5. **Assistant** (relais déjà reçus par Work) : joindre `AssistantResume.Plan.contextNoteFr` au
   contexte du modèle à la reprise ; point d'entrée de défilement pour « Revenir à ma lecture » ;
   aligner la reprise ON_RESUME sur la règle de journée. P46-05 (Assistant trop orienté sport) :
   mesure sur modèle réel.
6. **Typographie de l'explorateur** : rejouer sur l'hôte Claude la batterie de Work (5 guides ×
   2 thèmes × 280/600 dp × police 1/1,5/2). Les libellés dessinés suivent l'échelle de la figure ;
   la légende sous la figure porte la taille de police système — écart à signaler s'il gêne.
7. **Convergence** : fusion sélective de la branche Claude dans Work quand Work le décide (aucune
   fusion automatique) ; les modules purs n'ont aucune dépendance réseau ni donnée personnelle.

## 5. Ce que je n'ai pas fait, et pourquoi

- Santé n'est pas reconstruite en « page vivante » : l'espace de données de Work (lecture paginée,
  sources, corrections, confidentialité) est dense et déjà par nature de donnée (hypnogramme,
  inspection exacte, couverture) ; j'y ai corrigé le défaut de vérité trouvé (lacunes). Une refonte
  visuelle passera par un prototype vivant d'abord.
- Éditeur d'étapes Outdoor (P46-03) : l'interface de Work existe (modifier, monter/descendre,
  glisser, retirer, annuler) ; la praticabilité physique reste à éprouver sur appareil.
- Guides pédagogiques au-delà des cinq références : contenu à produire au même standard, avec la
  même honnêteté de provenance.
