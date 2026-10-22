# Studio multisport 2027 — réception Codex

22 octobre 2026. Branche Claude `claude/bold-bardeen-dq1fup`, à la suite de `66d06f53` (lot Outdoor/Natation déjà reçu
en relais, [EXPERIENCE-N5-N9-RECEPTION](EXPERIENCE-N5-N9-RECEPTION.md)). Base Codex inchangée : `codex/studio-coach-20261020`
@ `ab48cf4c`, revérifiée avant et après le lot. Rien n'a été écrit sur Codex, GrokBot, Samsung ni `main`.

Périmètre : présentation du Studio et de trois panneaux voisins. **Aucun changement** de `WorkoutStudio` (engine-core),
`WorkoutDraft`/`WorkoutTemplate`/`WorkoutBlock`/`WorkoutGuidedPart` (domain-model), du dépôt, des limites (100 entrées,
20 séries, repos 0–86 400 s, blocs 2–6, phases 10–180 min et 180 min au total, 12 phases), des confirmations, de
`prepareWorkout`, de `saveWorkoutTemplate`, de la suppression/annulation des modèles, ni de `RunningOpponentEngine`,
`SessionVoicePolicy` ou des batteries. `FormDialog` n'est pas modifié.

## 1. Fichiers à reprendre

| Fichier | Nature | Conflit attendu |
| --- | --- | --- |
| `app-ui/.../Screens.kt` (`Builder`) | état, persistance et validations **inchangés** (lignes d'état, `persist`, `load`, sauvegarde différée de 600 ms, vidage à `ON_STOP`) ; la présentation (`FormDialog` → `StudioFrame`) est réécrite | si `Builder` a bougé côté Codex : reprendre le bloc entre `// Studio 2027` et `replacementDraft?.let` |
| `app-ui/.../Studio2027.kt` | nouveau : cadre, onglets, carte de séance, carte d'élément, retrait annulable, sections | — |
| `app-ui/.../WorkoutStudioLibrary.kt` | bibliothèque toujours ouverte dans son onglet, modèle courant marqué, `currentId` ajouté à la signature ; blocs en panneaux | appelants : `Builder` seulement |
| `app-ui/.../WorkoutStudioGuided.kt` | discipline en tuiles (tags `studio-guided-*`), notes discrètes | — |
| `experience-2027/.../studio/StudioScene2027.kt` | nouveau : résumé du brouillon, raison d'attente, confirmations requises | — |
| `app-ui/.../SessionVoiceCoach.kt` | contrôles en interrupteur (`voice-coach-switch`) ; mêmes appels `enable`/`disable`/`update` | — |
| `app-ui/.../RunningOpponentPanel.kt` | panneau en carte, écart en tête, passages en lignes, annonces en interrupteur (`running-opponent-voice`), `running-opponent-choose` | — |
| `app-ui/.../AssessmentBatteryScreen.kt` | lecture échouée : phrase au lieu d'une barre infinie ; reçu et « Annuler » en bande | — |
| Tests | `WorkoutStudioJourneyTest`, `WorkoutStudioAdvancedJourneyTest`, `RunningOpponentJourneyTest` adaptés à la navigation ; nouveau `StudioScene2027Test` (JVM), banc `StudioCaptureTest` (remplace `StudioReviewCaptureTest`) | — |

## 2. Le nouveau Studio

**Cadre propre au Studio.** Plein écran, titre d'une ligne (« Studio » en grand texte), état du brouillon sous le titre
(conservé, en attente, enregistrement, non enregistré + « Réessayer »), « Fermer » qui enregistre puis ferme comme
avant. En bas, fixe : la raison pour laquelle on attend (rien de composé, modification en cours, confirmation du jour
manquante, avec « Confirmer » qui mène au bon endroit), l'erreur de vérification, et **« Vérifier la séance complète »**.

**Carte de la séance**, toujours en tête : nom, comptes réels du brouillon (« 2 mouvements · 6 séries », « 2 phases
guidées · 50 min demandées », « 1 superset »), disciplines, « Enregistrer mon modèle » / « Mettre à jour mon modèle »,
séance de prise de repères. Aucune durée estimée n'y est inventée : l'aperçu reste le seul à construire la séance.

**Trois lieux, sans assistant linéaire** (segments égaux, empilés en grand texte) :
- **Séance** : l'ordre réel en cartes numérotées (dose telle que saisie, bloc éventuel, modification en cours
  signalée) ; « Modifier la dose » / « Modifier la phase guidée », « Grouper », monter, descendre, retirer (boutons
  nommés). Un retrait se **rétablit** tant que la séance n'a pas changé depuis. Blocs et supersets ; « Avant de partir »
  regroupe les confirmations du jour (piscine surveillée, autonomie en natation, vélo d'intérieur, sans contact — mêmes
  libellés, non mémorisées) et « Prévoir un créneau dans mon planning ».
- **Ajouter** : « Un mouvement » ou « Une phase guidée ». Mouvement : recherche, « Course et tests », exercice,
  mouvement choisi, puis trois panneaux **Dose** (bloc, séries ou rounds, répétitions ou durée, repos), **Exécution**
  (tempo, RIR), **Matériel et charge** (convention, charge disponible en kg). Après un ajout : « ajouté en position N »
  et « Voir la séance ». En modification : « Enregistrer cet exercice » ramène à la séance, « Annuler la modification »
  quitte sans rien changer. Phase guidée : discipline en tuiles, budget, type de course, objectif de natation, longueur
  du bassin ; « Mon parcours aquatique » reste accessible (N7 garde aussi son entrée directe d'Entraînement).
- **Modèles** : recherche, pages de dix, modèle ouvert marqué, ouvrir (remplacement confirmé), supprimer (confirmé,
  annulable), nouveau modèle, copie indépendante.

**États préservés.** Le lieu et le type d'ajout sont `rememberSaveable` ; ouvrir une modification (dose ou phase) mène
d'office au lieu « Ajouter ». Aucun champ n'est réinitialisé par un changement de lieu, aucun enregistrement nouveau
n'est déclenché : seules les écritures d'avant existent (brouillon différé, modèle, vérification).

## 3. Panneaux voisins

- **Coach vocal** : un interrupteur « Activer le coach vocal pour cette séance » et l'état réel de la voix locale
  (prête, préparation, indisponible en couleur d'erreur) ; « Relire la consigne actuelle » quand la voix est prête.
- **Adversaire fantôme** : l'écart et l'allure cible (« ce n'est pas une vitesse mesurée ») en tête, passages en lignes
  alignées, annonces kilométriques en interrupteur, choix en deux parties (une cible / une course antérieure, « aucune
  course enregistrée » quand il n'y en a pas).
- **Batteries** : une lecture qui échoue affichait la barre « Lecture… » sans fin à côté du message ; la phrase la
  remplace. Le reçu d'une écriture et son « Annuler » sont une bande lisible.
- Accès : les batteries restent dans Programmes, l'adversaire dans l'enregistrement Outdoor, la voix dans les outils de
  la séance ; aucune entrée nouvelle n'a été ajoutée au Studio.

## 4. Preuves

| Nature | Résultat |
| --- | --- |
| JVM `experience-2027` | 383/383, dont `StudioScene2027Test` (4) |
| Robolectric ciblés (`*WorkoutStudio*`, `*StudioCapture*`, `*RunningOpponent*`, `*Batter*`, `*Voice*`, `*Training*`, `*Aquatic*`, `*Native*`, `*Navigation*`, `*Programs*`, `*Multisport*`, `*Outdoor*`) | 392 tests / 100 classes, zéro échec |
| Rendus synthétiques (`StudioCaptureTest`) | vide, élément ajouté, erreur de dose, séance complète (ordre, superset, phases, avant de partir), ajout, dose, modèles ; clair, sombre, 360 dp à 200 % |
| Instrumentation Android | non exécutée |
| Galaxy, TalkBack réel | non effectués |

PNG non versionnés (`.gitignore`) ; régénérés dans `build/screenshots/studio`.

## 5. Réserves

- L'auto-enregistrement différé du brouillon rend un bouton brièvement inactif pendant l'écriture (comportement
  antérieur) ; un test qui défile longtemps doit attendre la fin de l'écriture, ce que fait désormais
  `WorkoutStudioJourneyTest`.
- Le Studio ne montre aucune durée totale : seule la vérification connaît la séance réelle (préparation, retour au
  calme, allures). Un résumé chiffré demanderait une estimation moteur, à fournir par Codex si souhaité.
- Réordonner par glisser n'est pas proposé : monter/descendre gardent l'ordre exact de `WorkoutStudio.move`, blocs
  compris.
- N8 : le raccourci « Gestes déjà appris » et la confirmation sans contact sont conservés tels quels ; rien d'ajouté.
- « Mon parcours aquatique · préparer et faire le bilan » reste visible dès l'ouverture du Studio (bas des lieux Séance
  et Ajouter) : le test natif `NativeFunctionalConvergenceTest` l'utilise sans autre navigation.
