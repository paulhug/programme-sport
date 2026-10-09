# Convergence Experience 2027 n°2 — Work

## Borne et portée

Branche exclusive `chatgpt/samsung-health-android-043`. Base Work locale et distante vérifiée :
`c5759b1f16f71864b5dd09ed32b6db8c64621e5f`, workspace initial propre. La première vague reste acquise
([rapport n°1](EXPERIENCE-CONVERGENCE-2027-1.md)) : Today, Editorial, Explorer/Anatomy, Santé et primitives c504c87.

Borne Assistant Claude : **15d9cd4f5a6f23358e4a6afa92d3b97aaa53d5db**. Les
[neuf descendants depuis 647efc5](evidence/experience-convergence-2027-2/included-commits.json) ont été lus,
ainsi que le registre de relais, les quatre contrats et HANDOFF. `28810fd` documente l'arbitrage Santé
déjà appliqué ; aucune reprise de cette première vague. Les huit autres commits livrent Training,
Programmes, Progrès et Assistant, y compris `77b4edf` qui corrige les appels d'hôtes.
La borne est choisie par chapitre, indépendamment de toute future avancée de Claude.
Pédagogie, Outdoor et passe transversale future sont exclus.

Merge à trois versions des chemins divergents, anciennes versions Work préservées avant application.
MainActivity garde lock, privacy, permissions, intents, services, destinations et SavedState. La publication
utilise deux parents (Work initial et Claude borné), avec lease sur la seule ref Work ; les objets
récupérés sont vérifiés par SHA. L'authentification Git native est indisponible. Les objets historiques
absents ne sont pas inventés : le gate full-history reste **NON VALIDÉ**, sans changement de CI.

## Raccords autoritaires

Entraînement utilise `TrainingHomeHost`, `TrainingPreviewHost`, `TrainingLiveHost` et le bilan Claude.
`Training2027Host.send` construit `runtime.action(s, …)` depuis **la révision rendue**, puis
`AppModel.sessionCommand` engage `ActiveSessionRuntime.command(command, owner)`. Attach/detach est lié
à la composition ; lectures monotones seulement pendant STARTED. La plateforme conserve son owner,
le service et la notification privée. `SessionActionSafety` est utilisé pour les restrictions affichées
et revérifié dans la transaction Android, sans double politique de douleur.

`TimerReader` utilise `SessionTime.remaining(…, clock.now()).millis`, y compris l'absence explicite
d'origine. Un minuteur inconnu ne retombe plus sur la durée cible. Le bilan mesure les millisecondes
actives et en pause ; une origine incertaine reste inconnue. Aucun délai ni affichage ne valide une série.
Adaptation en contexte, dose, préparation, remplacement/ajout/retrait/ordre/annulation et corrections
de séries restent les capacités du moteur réel.

Les signaux viennent exclusivement de `TrainingCues`. `SessionCue` est volatil et revendiqué une seule
fois par `claim`, jamais déduit de la taille du journal ni rejoué. Haptique Compose Android seulement
sur demande de Claude et si le réglage utilisateur l'autorise ; l'API native respecte les réglages
système. Annonces polies accessibles, aucun son ni alarme ajoutés. Une échéance survenue pendant une
absence se montre terminée au retour sans signal. Mouvement réduit respecté, sans couper l'haptique
que la politique autorise.

Programmes utilise `Programs2027`/`ProgramsHost` : actifs, catalogue permanent, jauges fondées sur les
faits, objectifs et demandes de tests. Les calculs d'analyses/roadmaps passent par `computed` sur
Dispatchers.Default. `BenchmarkHub(request, consumed)` et `ExerciseGoalForm(old, seed, …)` sont les
vrais hôtes compilés. Un objectif conserve exercice, mesure et fenêtre du protocole ; le test demandé
s'ouvre sur ce protocole. Retour depuis objectif/test/course vers Programmes avec son état de lecture.

Progrès utilise `Progress2027Host`, la branche summary d'`ExerciseProgressScreen`, `ProgressRhythm`
et les graphes-instruments. Le détail sélectionne le fait source exact, avec date, valeur, contexte et
identité ; les analyses détaillées et leurs fiches source restent accessibles par les balises
conservées. Correction : l'ordre récent → ancien des lignes d'objectif conserve les IDs des points
du graphe. Accueil et détails sont calculés hors Main, sans couper le journal.

Assistant reste généraliste d'abord. Contexte joint explicite, historique, streaming, objets sauvegardés
et reçus conservent leurs destinations réelles. `AssistantResume` régit aussi ON_RESUME ; sa note
temporelle est jointe au prochain tour sans modifier le texte volontaire. Le bouton de retour à la
lecture a une place mesurée dans le flux et ne recouvre plus la pagination ; défilement direct en
mouvement réduit. Brouillon dans le ViewModel, hors Bundle, effacé selon `AssistantDraftPolicy`.
Aucune persistance supplémentaire du brouillon n'est créée.

## P1 Assistant

**WC-ASSISTANT-C04 — FERMÉ côté preuve locale.** Une seule politique : `AssistantCommitGate` de Claude,
placée dans domain-model pour être utilisable par le repository sans dépendance Android/Experience
cyclique. `AssistantCommitBoundary` la porte avec un verrou commun par base. Commit et purge sont
sérialisés avec les transactions réelles ; pas de deuxième gate/verrou d'autorisation dans AppModel.
Le ticket s'ouvre à l'envoi, est lié au fil, est consommé au premier commit réussi, puis fermé à toute
sortie. Les générations de présentation bloquent les anciens chunks/callbacks après effacement.

Tests : fil/catégorie/reset, callback tardif, deux callbacks, retry, nouveau fil après purge, ancienne
génération refusée, transaction concurrente et plusieurs repositories ; engagement avant purge supprimé,
purge avant engagement refusée, purge invalide sans annulation d'un envoi valide. Aucune tête, version,
index ou métadonnée de tour n'est recréée. Identités effacées seulement en mémoire tant qu'un ancien
ticket est en vol. **SEC-O2 reste DÉCISION PROPRIÉTAIRE** : aucune trace durable de purge, aucune nouvelle
rétention, aucune modification de la sémantique du backup/restauration.

**CW-ASSISTANT-006 — FERMÉ côté preuve locale.** Frontière de données commune à la préface/AthleteContext,
au préchauffage, au world/input des calculs, à la bibliothèque de récupération et aux notes du tour.
Accès désactivé : observations de mesures exclues ; activités importées/mesurées et champs fusionnés
reconnus par `Origin`, `rawObservationIds`, `fieldSources` et `SourceDataDomain`, sans nom de fournisseur.
Les imports volontaires de fichiers TCX restent hors Santé : provenance typée USER_FILE pour les
nouveaux imports, métadonnées du transport `raw_activity.source=tcx` pour les anciens. Une activité
fusionnée avec une source Santé reste exclue. Les réponses
Santé typées sont également filtrées à la frontière du runner. Pas d'effacement du journal ni de faux zéro.

Les nouveaux tours portent une provenance nullable `healthContextUsed`, compatible avec les anciens
payloads et sans version/schema DB modifiés. Les réponses/faits/actions/recalibrages automatiques Santé
du rejeu sont exclus si l'accès est refusé. Texte volontaire et historique connu non Santé conservés.
Pour un ancien tour modèle sans provenance, la réponse opaque est retenue hors du contexte automatique
par prudence ; son texte utilisateur et l'historique affiché restent intacts. Cette limite de compatibilité
est explicite, sans heuristique de fournisseur ou suppression historique.
Changement de consentement → nouvelle clé native ; révocation en cours → invalidation de présentation,
arrêt/oubli du cache. Les contre-tests capturent préface/replay/tour réels avec un backend synthétique,
y compris accès **activé**, provenances fusionnées, valeur Santé typée et texte volontaire conservé.

## Vérification et limites

Le [contrat court Work → Claude](contracts/EXPERIENCE-CONVERGENCE-2027-2.md) précise les raccords et limites.
La compilation est celle du vrai `:app-ui` Samsung, SDK officiel et vérification stricte des dépendances,
sans changement de version, locks ou API produit. **266 exécutions Android ciblées (33 classes), 279 JVM purs, 7 imports TCX et 14 contrôles Python verts**,
reprises dédupliquées. Les tests ciblés et leurs scopes figurent dans
[les résultats locaux](evidence/experience-convergence-2027-2/local-tests.json).
Les attentes de tests sont portées sur les nouvelles surfaces ; aucun ancien écran ou faux locator
n'est maintenu. Fixtures Room/Main synchronisées dans le banc, aucun dispatcher produit changé.

Mesures ciblées : ouvertures Training/Programmes/Progrès sur 1 000 activités et 12 objectifs,
1 000 attach/detach sans owner supplémentaire, reconstruction et reprise d'un fil de 1 000 tours.
Temps d'attente des semantics/Room sur JVM Robolectric, initialisation et Skia incluses ; aucune
latence téléphone, frame GPU, batterie ou archive privée déduite. Les chiffres et jeux synthétiques
sont consignés dans les preuves, sans campagne benchmark générale. Premier échantillon : Training
1 044 ms, Programmes 278 ms, Progrès 151 ms ; 1 000 attach/detach 4 ms, reconstruction Assistant
2 001 ms, reprise 482 ms. Échantillon ciblé ultérieur : roadmap 990 ms. Initialisations/caches diffèrent
entre ces échantillons, aucune promesse de latence physique.

Accessibilité locale : contrôles −/+ nommés et actions sémantiques, cibles ≥48 dp, rails/anneaux,
graphe et sélection exacte, grand texte 200 %, clair/sombre, absence de signaux au retour et
mouvement réduit. Rendus relus. **À VALIDER GALAXY** : TalkBack parlé/ordre de focus effectif,
vibrations physiques/réglages OEM, portée du pouce, grand texte/contraste réels, notification physique,
performance et mortalité réelle du processus. **SQLCipher/Keystore/JNI modèle natifs** restent distincts
des fixtures SQLite et du backend capturant. Aucun APK, Release, version ou CI complète.

## Réponse aux relais

Le registre canonique intégré reste tenu par Claude ; ce rapport répond sans réécrire ses statuts.

| ID | Réponse Work |
| --- | --- |
| CW-TRAINING-002 | Runtime adopté raccordé à send, owner, horloge, safety, service/notification réels. |
| CW-TRAINING-003 | Politique TrainingCues appliquée, claim unique, aucun son/rejeu. Physique Galaxy ouverte. |
| CW-TRAINING-004 | Compilation/parcours/SavedState locaux ; recette Galaxy ouverte. |
| CW-PROGRAMS-001 | Vrais appels Android compilés et parcours catalogue/objectif/test/reçu vérifiés ; coût physique Galaxy ouvert. |
| CW-PROGRESS-001 | Nouvelle summary/détails/rhythm, parcours par balises, contrôle exigeant Progress2027 ; Galaxy ouvert. |
| CW-ASSISTANT-001/002 | Note temporelle et ON_RESUME raccordés à la politique livrée. |
| CW-ASSISTANT-005 | Compilation/tests/purge/clipboard/SavedState locaux ; aperçu du clipboard Galaxy ouvert. |
| WC-ASSISTANT-C02/C03, WC-SEC-O1 | Clipboard sensible et brouillon hors Bundle intégrés ; aucun stockage en clair. |
| WC-ASSISTANT-C04, CW-ASSISTANT-006 | P1 fermés localement par les frontières et contre-tests ci-dessus. |
| CW-ASSISTANT-003 / P46-05 | **OUVERT** : modèle réellement exécuté indisponible dans ce banc ; backend synthétique et moitié déterministe ne ferment pas ce besoin. |
| CW-ASSISTANT-004 | **OUVERT, optionnel P3** : stockage chiffré du brouillon non créé. |
| WC-SEC-O2 | **DÉCISION PROPRIÉTAIRE**, inchangée. |

Les autres relais hors des quatre chapitres restent ouverts, notamment WC-EXERCISE-C01 ; aucune
validation héritée de la première vague n'est utilisée comme preuve de cette convergence.

Relais de corrections **P2 à reprendre par Claude**, livrés localement et révisables :
**WC-TRAINING-C01** (origine de timer inconnue sans retour à la cible), **WC-PROGRESS-C01** (IDs source
des lignes d'objectif), **WC-PROGRAMS-C01** (retour contextualisé, démarrage réel et roadmaps/course hors Main),
**WC-ASSISTANT-C05** (pagination non recouverte par retour à la lecture, mouvement réduit).
Ils portent des correctifs/testables, aucune nouvelle décision produit ou rétention.

## Contrôle final et nettoyage

Dernier HEAD Claude observé : **15d9cd4f5a6f23358e4a6afa92d3b97aaa53d5db**.
Observation finale distante : **9 octobre 2026 à 17:19 UTC**, identique à la borne. Work distant
reste c5759b1 avant la publication avec lease. Aucun chapitre futur intégré.
Après les parcours verts : anciens `TrainingHomeScreen`, `ProgramsHubScreen`, `ProgressHomeScreen`,
`LiveScreen` et `PlanDialog` supprimés ; références courantes mises à jour. Bytecode Android contrôlé :
nouvelles classes exigées présentes, anciens hubs/fonctions absents, `ActualForm` de correction historique
conservé. Recompilation après nettoyage ; parcours concernés verts, y compris le dernier Today → aperçu
→ séance sur les trois SDK (build réussi). Les preuves historiques restent des archives datées.
