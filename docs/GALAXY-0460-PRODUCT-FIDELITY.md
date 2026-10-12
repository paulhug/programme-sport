# Matrice de fidélité produit — Galaxy 0.46.0

10 octobre 2026. Référence : contrats Claude intégrés jusqu’à `21cc301`, code livré Run65,
retour physique récent du propriétaire. Les nouveaux commits Editorial sont exclus.
**Présence/compilation, fidélité visuelle et preuve physique sont trois niveaux distincts.**

| Univers / vision Claude | Composants réellement intégrés | Absences / reports | Adaptations Work | Différences constatées | Contraintes Android | Arbitrage Claude encore nécessaire | Preuves / tests physiques ouverts |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Aujourd’hui — [TODAY-2027](contracts/TODAY-2027.md), [EDITORIAL-2027](contracts/EDITORIAL-2027.md) : objet de séance vivant, épigraphe, semaine, anatomie et sens | `Today2027`, binding éditorial durable, favoris/historique, structure de séance, anatomie, raisons, jours et rythme | accueil normal inaccessible sur l’onglet Today lorsqu’une séance active prend sa place ; pas de nouveau brief Santé | binding transactionnel, lectures hors main, restauration ; ce lot adapte seulement le retour à la ligne des actions | **haut apprécié physiquement** : date/semaine, typographie, citation, héros/dégradés, dose/intensité, blocs/anatomie/raisons. Bas jugé plat/vide ; raisons comprimées | petit écran, police 200 %, scroll imbriqué ; mémoire SavedState | rythme/hiérarchie du bas, densité utile et accueil pendant séance ; aucun quota de cartes/hauteur imposé | retour Galaxy positif = preuve réelle qualitative, pas mesure exhaustive. Test responsive hôte ; clair/sombre, TalkBack, cadence/scroll physiques ouverts |
| Entraînement / séance — [TRAINING-2027](contracts/TRAINING-2027.md) : effort, commandes et temps durables | `TrainingHomeHost`, `TrainingLiveHost`, `Training2027`, runtime de séance unique et bilan | retour libre à Today avec séance conservée ; pas de présentation legacy arbitrée | horloge monotone/owners/révisions/notifications privées, signaux selon politique Claude | observation Galaxy : durée inconnue, `LEGACY_N…` tronqué et commandes secondaires au même niveau ; attribution exacte de l’ID encore à instrumenter | reprise/mort du processus, service, notification, restrictions ; une durée inconnue ne doit pas devenir un temps inventé | hiérarchie active, nom humain des états legacy, reprise/accueil ; règles sportives préservées | stabilité globale rapportée ; tests durabilité historiques et reprises ciblées ; dose/temps/rotation/TalkBack physique ouverts |
| Carte / parcours — [OUTDOOR-2027](contracts/OUTDOOR-2027.md) : carte centrale, géométrie/relief inspectables | `RoutePlanner`, `OutdoorRoute2027`, `OutdoorOuting2027`, MapLibre natif en slot, étapes et profil partagé | confiance par segment V2 non raccordée par décision Claude ; inclinaison/3D non adoptées | carte native/lifecycle/HTTP autorisé, relief source/gaps, route controller borné ; rotation/boussole et durée honnête dans ce lot | pinch validé physiquement ; routes automobiles excessives, écart position apparent, tuiles irrégulières/pixellisées ; pas de reproduction instrumentée du décalage | raster/zoom, GPU, réseau/cache, consentement GPS éphémère, disponibilité des données techniques | présentation des inconnus/exposition et confiance segmentée ; éventuel relief incliné ; pas de remplacement de la carte par un accueil générique | fixtures réelles publiques + tests hôte ≠ praticabilité terrain. Banc natif et comparaison fixe/rendu, retour nord, offline/plein soleil ouverts |
| Bibliothèque / exercices — [PEDAGOGY-2027](contracts/PEDAGOGY-2027.md), [EXERCISE-VISUALS-2027](contracts/EXERCISE-VISUALS-2027.md) | catalogue `Screens`, `ExerciseSheet2027`, cinq `ExerciseExplorer2027` ; 196 fiches essentielles embarquées | catalogue/sélecteurs utilisent encore le sketch ; 3D temporelle librement manipulable pas livrée | moteur/temps/alias, phases et retour/restauration ; recherche tolérante ajoutée sans remplacer les dessins | vignette du développé couché legacy vs fiche avancée Claude : écart réel d’intégration, pas disparition des guides | coût de préparation/rendu, taille des vignettes, hit-testing/gestes ; annotations petites en vue entière | phase/vue/couches de vignette, fallback des autres fiches, standard de nouveaux guides et vraie 3D | corpus/points d’entrée présents ; cinq guides préservés ; preuve téléphone annotations/TalkBack/mémoire encore ouverte |
| Santé — [HEALTH-2027](contracts/HEALTH-2027.md), [DATAVIZ-TRUTH-2027](contracts/DATAVIZ-TRUTH-2027.md) : analyses exactes, absence/source/révision visibles | `Health2027`, navigation familles/métriques/jours/sources/archives, graphiques avec lacunes, couverture et originals | brief écrit contextuel non conçu ; synthèses générales très denses encore limitées ; import confirmé automatique non adopté | SQLCipher/staging/corrections, projections bornées ; agrégations longues source/unité spécifiques et reçu de révision | Galaxy : « fenêtre trop dense » dès ~3 mois ; pas de preuve d’une refonte Santé manquante à déduire de la seule densité | volumétrie, IO, index/cancellation, SDK/permissions/capture ; source publiée ≠ import confirmé | présentation des résolutions/progression d’une lecture, brief daté proportionné, éventuelle synthèse discrète Today ; politique de confirmation | tests 20 160 observations/90 jours et 12 ans synthétiques ; archive privée, dates/fuseaux, coût de lecture et source réelle ouverts |
| Progrès / programmes — [PROGRESS-2027](contracts/PROGRESS-2027.md), [PROGRAMS-2027](contracts/PROGRAMS-2027.md) | `Progress2027Host`, `Progress2027`, programmes, trajectoires et objets canoniques ; anciennes surfaces remplacées à la convergence | aucun nouveau chapitre imposé ; audit esthétique contextualisé à poursuivre | calculs hors main, IDs après tri, navigation/runtimes réels ; pas de refonte dans ce lot | cohérence globale demandée ; pas de nouveau défaut visuel précis prouvé sur ces pages par ce retour | grand journal, comparabilité/source, thèmes/accessibilité | cohérence propre à l’univers, sans copier la disposition Today | raccords et contrôles anciens disponibles ; vraie compréhension graphique/scroll/temps Galaxy à mesurer |
| Assistant — [ASSISTANT-2027](contracts/ASSISTANT-2027.md), [ASSISTANT-RESUME-2027](contracts/ASSISTANT-RESUME-2027.md) : conversation libre au centre | fil, reprise temporelle, historique, sélection locale, contexte volontaire, streaming et runtime isolé | Gemma réellement opérationnel sur ce Galaxy non prouvé ; brouillon chiffré persistant après mort du processus reste optionnel | consentement typé, commit gate contre réponse après purge ; attente préparation et cinq états de preuve ajoutés | fichier « installé » et modèle sélectionné, mais repli local sur question ordinaire ; affichage était plus affirmatif que la preuve runtime | LiteRT-LM/JNI, KV, GPU/CPU, mémoire/chaleur/lifecycle ; aucun poids réel sur ce banc | présentation finale des états et reprise, conversation généraliste ; aucun recentrage sportif forcé | contre-test concurrence + distinction des preuves hôte ; conversation Gemma généraliste, fil long, reprise et Galaxy encore ouverts ; SEC-O2 propriétaire |
| Recherche / réglages — direction transversale [EXPERIENCE-2027](EXPERIENCE-2027.md) | Finder destinations, recherche catalogue/material/objets séparées ; réglages Assistant/Santé | recherche globale transversale, classement et groupes non adoptés | matcher public borné, pas d’index privé ajouté ; états install/runtime et rayon Android rendus honnêtes | « traction » n’a aucun exercice dans Finder ; « développé coucher » manquait au catalogue ; filtres cachent le sens du zéro | périmètre autorisé, index stable/invalidations, grand texte et clavier | classement/navigation/résultats masqués, périmètres personnels consentis ; nombre d’onglets selon besoins réels | exercice retrouvé par recherche réelle vers guide ; recherche globale ouverte, aucun faux résultat créé |

## Inventaire technique des deux systèmes d’exercice

`ExerciseSketchPreview` : catalogue et sélection dans `Screens`, blocs/remplacements/recherche de
`LiveSessionEditor`, `BenchmarkScreens`, `ExerciseGoalForm`, `GoalProgramComposer`, `CalibrationScreen`.
`ExerciseDetails` définit le composant ; les détails des cinq guides montent l’explorateur avancé.
Les autres exercices gardent leurs fiches essentielles, instructions et fallback graphique.

Chemins envisageables **à arbitrer** : vignette dérivée d’une frame/phase de guide avec cache partagé ;
poster pré-rendu par guide et variante thématique ; fallback cohérent pour une fiche sans guide.
Comparer lisibilité des mains/angles/trajectoire et coût de rendu plutôt que miniaturiser toutes les
annotations. Aucun de ces chemins n’est une réduction autorisée de l’ambition 3D.

Pour une expérience 3D manipulable : scènes/modèles articulés, caméra libre/hit-testing, phases
temporelles et trajectoires, conventions anatomiques et repères pédagogiques, renderer mobile,
assets/provenance et licences, cache/mémoire, alternative TalkBack/mouvement réduit, revue technique
professionnelle. Work prépare des capacités mesurables **après** le choix de conception de Claude.

## Critère d’adoption

La prochaine revue compare contrat/prototype Claude et chemin Android vivant : synthèse → détail →
source → action → retour, reprise, erreur/manque, petit écran/grand texte, geste annulé. Une adaptation
ou un report est nommé ; une compilation et des balises présentes ne donnent pas le statut « fidèle ».
Le haut de Today est une référence de **qualité**, sans devenir une grille de mise en page universelle.

## Complément technique issue #2 — lot 2

Le [lot 2](GALAXY-0460-LOT2.md) apporte des primitives de lecture Santé, preuves runtime Assistant,
transport/projection cartographiques et banc terrain. La synthèse Santé multirésolution est une
**préparation plateforme non raccordée**, pas un composant Experience adopté. Le diagnostic local
Outdoor ne prouve pas la fidélité visuelle de la carte ni son alignement physique.
Aucune ligne de cette matrice ne devient « fidèle » par compilation ou par les 74 tests hôte.
Les arbitrages Claude et observations physiques de la matrice restent ouverts.


## Mise à jour de preuve — lot 3 Work

[Lot 3](GALAXY-0460-LOT3.md) précise la classification des fonctionnalités déjà présentes et les
écarts ouverts. Correctifs de concurrence/performance seulement, pas de refonte artistique :
Today apprécié intact, même carte/gestes/slot, Conversation au centre, 201 fiches/5 guides.
OsmTopologyEvidence et synthèses globales Santé restent des capacités candidates à adopter.
Finder conserve sa présentation de fonctions, avec matcher technique tolérant. Aucune fidélité
physique supplémentaire affirmée, aucune décision WC-G46 adoptée par simple test/compilation.
