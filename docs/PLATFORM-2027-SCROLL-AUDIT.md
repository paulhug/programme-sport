# Scroll global — audit Work, lot plateforme 2027 n°2

Base Work `fa68e0aa4b5b1c56f1c691d25f273cd54c754921`, 8 octobre 2026. Audit du code Android
réel, pas de la sensation Galaxy. Le retour P46-02 concerne toute l’application ; la correction
Assistant du premier lot n’était pas une explication générale. **P46-02 reste ouvert physiquement.**

## Inventaire ciblé

Recherche dans tous les Kotlin de production Android : `animateScrollTo/scrollTo/scrollBy`,
variantes LazyList, `animateScrollBy`, `requestScrollToItem`, `BringIntoView`, `nestedScroll`,
fling/velocity, `dispatchRawDelta`, interception native, pointer inputs et effets Compose.
Lecture des sites d’appel et du shell `SportApp`, pas seulement comptage des noms.

| Univers | Mécanisme réel et déclencheurs | Constat / décision |
| --- | --- | --- |
| Aujourd’hui | `Today` → `Page` → `verticalScroll(rememberScrollState())`. Recalcul des repères/minute et chargement `TodayHealthSignals` sans commande de scroll | Aucun multiplicateur, fling custom ou saut programmatique trouvé. Ne pas modifier Today ni la physique standard |
| Entraînement | `TrainingHome2027` / `TrainingLive2027` / `Programs2027` : Page ou défilement vertical du moment présent, rail horizontal. L'action principale reste fixe ; les ticks de séance ne commandent pas le scroll | Anciennes surfaces superseded à la convergence n°2. Rail vers l'étape courante uniquement quand le mouvement est autorisé ; aucun déplacement artificiel lié au timer |
| Santé | `HealthHomeScreen`/archive/couverture : Page, horizontalScroll pour filtres. Graphiques : tap et `detectHorizontalDragGestures` ; chargement/correction change le contenu sans scrollTo | Absence de commandes programmatiques de page. Réduction de contenu peut borner naturellement la position ; pas une amplification. Pas de correction arbitraire de friction |
| Progrès | `Progress2027` / `ProgressDetail2027`, observations/exercices/endurance : Page, graphe-instrument à inspection horizontale ; radar au tap | `ProgressHomeScreen` supprimé. Le graphe reconnaît l'axe horizontal, le défilement vertical reste à Page ; aucun scroll commandé par les statistiques |
| Outdoor | Page + six `animateScrollTo(0)` depuis **actions explicites** : ajouter/éditer étape, ouvrir parcours enregistré, rechercher terrain, choisir terrain sur carte, revoir étapes. Aucun de ces appels n’est dans un effet de calcul/drag | Retours annoncés vers recherche/carte conservés. Profil altimétrique : `detectDragGestures` capturait aussi l’axe vertical ; remplacé par reconnaissance **horizontale**. Drag vertical transmis au scroll parent |
| Assistant | LazyColumn avec clés de tours ; seek initial, longue reprise, suivi du bas sur total/stream/IME. Dialogues/accueil Page standard | Lot 1 conservé. Offset restauré borné à l’item mesuré, en-tête de pagination exclu de l’ancre ; SavedState ne rejoue plus un ancien seek au-dessus d’une lecture volontaire ; longue fermeture reste prioritaire sur l’état gardé par la navigation ; suivi suspendu durant drag/layout |

Le shell garde des espaces SavedState distincts (`tab-*`, planner, assistant, détails), sans
commande de scroll lors d’un changement d’onglet. `Page` anime l’opacité uniquement. Aucun
`BringIntoViewRequester`, `NestedScrollConnection`, `FlingBehavior` custom, `animateScrollBy`
ou facteur de vitesse vertical n’a été trouvé dans la production Android. Le focus/IME standard
Compose peut rendre un champ visible ; aucune surcouche de distance n’y est ajoutée.

## Arbitrages gestes

- Graphes Santé/Progrès : axes horizontaux déjà distingués ; conservés.
- Étapes : long press avant drag consommé, centres mesurés ; alternatives Monter/Descendre.
  Aucun auto-scroll non borné. Primitive `RouteWaypointEdits` conservée.
- MapLibre : host natif lot 1 et événements Android inchangés ; interception renouvelée au
  DOWN, multi-doigts séparés du pick. Le secours Canvas pan/zoom garde sa conversion densité.
- Outdoor : le profil n’a besoin que de l’abscisse ; capturer l’axe vertical empêchait la page
  de défiler. La contre-épreuve vérifie un geste lent de 60 px : déplacement parent borné par
  le geste, aucune sélection ; l’inspection horizontale fonctionne encore.

## Preuves et limites

`RouteProfileInspectionTest`, `AssistantThreadPlatformTest`, `AssistantLifecyclePlatformTest`,
`AssistantActivityRecreationTest`, `AssistantViewportStoreTest`, `NativeMapGestureHostTest` :
sélection locale documentée dans [lot 2](PLATFORM-2027-LOT2-VALIDATION.md).
Robolectric prouve l’arbitrage/les états déterministes, **pas la sensation finale de scroll,
les FPS ou l’inertie Galaxy**. L’audit ne démontre pas que les deux lacunes expliquent à elles
seules le retour global 0.46. Aucun réglage Android de friction/vitesse/décélération changé.
