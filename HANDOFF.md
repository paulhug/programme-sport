# Reprise — 20/11/2026 (état de passation avant pause longue)

**Branche de référence** : `claude/sharp-knuth-ox64hf`. Livraison APK : procédure CI ci-dessous (Fil 1 ou Fil 2), poussée vers `codex/convergence-experience-20261102`.

**Organisation multi-agents** (docs/agents/) : chaque agent a une boîte aux lettres `INBOX-<AGENT>.md` (sur la branche de référence, écrite par Claude) et un rapport `REPORT-<AGENT>.md` (sur sa branche). Mistral n'a pas de JDK : GLM compile et relit son travail (`glm/revue-mistral`, `glm/revue-grok`, fichiers `REVIEW-*.md`). Rien n'est fusionné sans « VALIDÉ » ou « PRÊT À INTÉGRER » plus tests ciblés et gate à 0.

**Livré du 18 au 20/11** (détails : KNOWN_ISSUES, section du 20/11) :
- Assistant planificateur : cartes d'itinéraire dans le fil (RouteProposal, mémoire de session), outils calculer_itineraire (arrivée, pays, nouveauté, sans bitume, éclairé), trouver_lieux, preparer_trek (par tronçons, en parallèle, vigilance eau/hébergement/nuit, eau et matériel), parcours_balises, comparer_sortie, chercher_conversations, recherche web (Claude et Mistral, liens filtrés), allure personnelle (PersonalPace : 3 sorties récentes minimum, sinon générique).
- Routage : Auto = Gemma d'abord (outils locaux LocalToolRouter, planificateur sans IA), relais vers l'IA en ligne en cas de refus, d'échec ou de rejet du garde-fou ; Mistral toujours avant Claude ; « qui parle » toujours affiché ; mémoire en ligne 24 échanges ; champ « Ce que l'assistant doit savoir de moi » (réglage chiffré, rétrocompatible).
- Carte : calques complets cumulables sans rechargement (visibilité sur le style en place), satellite mondial (Sentinel-2 et orthophotos ouvertes US/ES/NL/NRW/AT/CH), Rando bascule sur OpenStreetMap hors de France, tuiles fines dès z14 seulement, 60 images/s, recherche mondiale (photon.komoot.io ajouté à la politique réseau), légende, fiches de lieu, pistes et terrains, parcs de sport, campings.
- Cartes téléchargées : module « Données détaillées » (Geofabrik PBF → base SQLite locale, lue par l'IA avant Overpass), module « Relief et 3D » (PMTiles Terrarium), budget 25 Go, traitement suspendu quand la carte est à l'écran.
- Mode fantôme, option « Nouveauté » (rues jamais parcourues), service de premier plan court pour terminer une réponse en arrière-plan.

**Limites connues à ne pas oublier** :
- **⚠ SAUVEGARDE (22/11) : la sauvegarde ne produit pas de fichier utilisable : ne pas s'y fier.** Sur le S21+, après la préparation (≈ 6 min) et le choix du fichier, « authentication requested=true » mais aucune fenêtre biométrique n'apparaît ; rien n'est écrit (0 octet). Reporté par le propriétaire après l'APK. Piste : UnifiedBackupAuthentication.request → authentication.request(…) ne présente pas l'invite (activité non visible au retour du sélecteur, ou invite annulée par hidden()).
- (Fil 1, 22/11) Flash à l'ouverture d'« Activité libre » : non diagnostiqué. ActivityFormWithReceipt s'ouvre dans un FormDialog plein écran (decorFitsSystemWindows=false) ; pas de bascule FLAG_SECURE vue. Piste : la création de la fenêtre du dialogue. Il faut une capture image par image.
- (Fil 1, 22/11) Yoyo au défilement dans « Créer » (AmbitionCreation2027) : non diagnostiqué. Suspects : LaunchedEffect(ready, action?.phase) { scroll.scrollTo(0) }, qui se relancerait si ces valeurs basculent pendant le défilement ; le FitText de l'en-tête. Il faut un journal de ready et de phase pendant le défilement.
- (Fil 1, 21/11) Après une sortie, le menu « Partir » propose « Voir le bilan » au lieu de « Démarrer une sortie » tant que l'enregistrement reste en phase FINISHED (RoutePlanner `retainedRecap`). OutdoorRecordingRuntime n'a aucune opération pour libérer un bilan déjà enregistré : il faut l'ajouter (libérer `metadata` à la fermeture du bilan une fois la sortie publiée au journal), sans toucher à la protection d'une sortie non encore enregistrée.
- (Fil 1, 21/11) Boucle de l'Assistant : cadrée et panneau ouvert réduit, mais le cadrage est calculé avant que la hauteur du panneau réduit soit mesurée ; la boucle peut toucher la barre de navigation. Un recadrage déclenché par le changement d'encart casse `RoutePlannerMapContinuityJourneyTest` (vue après rotation écrasée) : il faut un recadrage déclenché par la fin du transfert seulement (RoutePlanner, consommation de `pendingAssistantRequest`) avec l'encart système de la barre de navigation.
- (Fil 1, 21/11) Course du 28 oct. vue par l'Assistant mais absente du Fil : non diagnostiquée. Piste : le Fil ne lit que le journal confirmé, l'Assistant lit aussi l'archive Santé ; vérifier si cette séance est dans l'aperçu D-61 en attente de confirmation.
- (Fil 1, 21/11) Tracé GPS (ExerciseRoute) des séances Health Connect : non rattaché, `Activity` n'a pas de champ de tracé (changement de format reporté après l'APK).
- (Fil 1, 21/11) Contention du verrou `HealthDataStore` (1,5 à 7,5 s pendant un import) : non traitée ; piste sûre : relâcher le moniteur entre deux pages d'import, plutôt que d'ouvrir les lectures.
- Geofabrik est injoignable depuis les conteneurs de développement : téléchargement, traitement et mesures réelles des « Données détaillées » non vérifiés hors téléphone.
- Le fond de carte n'est PAS encore dessiné hors ligne depuis les régions téléchargées (elles servent à l'IA, aux fiches et au relief).
- Satellite net seulement là où un État publie ses orthophotos ; ailleurs, Sentinel-2 (environ 10 m par pixel).
- Choix du modèle local : comparatif dans Réglages › Avancé › « Comparer les modèles locaux » ; Gemma 4 E4B reste le défaut tant que les chiffres du téléphone n'ont pas tranché.
- Import GPX par « Partager » : fait le 21/11 (accord du propriétaire). Seul filtre SEND GPX/XML sur MainActivity, vérifié exactement par `tools/audit_apk_security.py` (`gpx_share_filter_exact`).

**Recette sur téléphone réel (S21+ de test, 20-21/11)** : `docs/agents/REPORT-DEVICE.md` sur la branche `device/recette-20261120`, conduite par une session Claude Code locale branchée en USB. Corrigé depuis : redirection Geofabrik 301 suivie et revérifiée ; bouton Réessayer toujours proposé ; pause « carte utilisée » levée hors de la carte, reprise toutes les 2 min ; frappe rapide sans perte de lettres ; marge d'1 Go d'espace libre pour les données et le relief ; écran protégé seulement pendant l'affichage des signaux santé ; message après « Synchroniser » sans permission ; fiches locales VMA et autres notions ; « plus court » ou « plus long » après une boucle ; ligne d'explication hors de France ; doublons de recherche supprimés. Encore ouverts : boucle de l'assistant invisible après « Voir Boucle » (D4) et fluidité de la carte avec 5 calques (B3).
**Santé → journal (D-61, accord du propriétaire)** : les séances de l'archive Health Connect sont proposées en aperçu à confirmer, avec distance de la même application. Reporté : le tracé GPS des séances importées (Activity n'a pas de champ de tracé, il faudrait changer le format des données et des sauvegardes, avec l'accord du propriétaire).
**Montre + appli (propriétaire, 21/11)** : une sortie enregistrée par l'appli et la même séance arrivée de Samsung Health (démarrage auto rétroactif, ou arrêt décalé) sont signalées « doublon possible » (départ à moins de 5 min, ou même sport recouvert à 60 %) ; la personne relie. Référence : l'enregistrement GPS de l'appli (tracé, distance, allure en mouvement, dénivelé). À faire à la reprise : rapatrier FC et calories de la montre sur la sortie reliée (aujourd'hui relier évite le doublon sans fusionner les mesures).
**Bivouac et van (21/11)** : catégorie VAN (aires de camping-car, campings basiques ou de pleine nature, bornes de vidange, parkings motorhome=yes) dans trouver_lieux et les cartes téléchargées (régions retéléchargées après le 21/11). À faire : un calque carte dédié (le schéma OMT ne distingue pas ces lieux). Non intégrable : iOverlander, Park4night, Campendium (données non libres). Catalogue : 243 zones, pliables par zone.
**Vidéo du propriétaire (22/11), reporté** : bref flash en changeant de fond (Rando/Satellite/Routes) : le style est réinstallé et les tuiles du nouveau fond rechargées. Piste : tous les fonds dans le style, bascule de visibilité comme pour les calques. Texte doublé pendant la transition de « Qu'est-ce que tu veux accomplir ? ».
**Budget IA** : plafond Mistral par défaut 30 €/mois (25 € de crédit inclus dans l'abonnement du propriétaire, plus 5 €), Claude 2 €. Refus 429/5xx dits en clair. Risques en cas de pause longue : `docs/RISQUES-FUTURS.md`.

# Reprise — 18/11/2026

**Organisation.** Fil 1 : refonte de l'interface et livraison APK, sur `claude/sharp-knuth-ox64hf` (seul à pousser vers `codex/convergence-experience-20261102`, qui déclenche la CI quand `docs/evidence/private-final/claude-review.json` change). Fil 2 : soupçons moteur de l'audit Fable, sur sa propre branche, intégrée après relecture. MiniMax : guides V2 candidats sur `v2/illustrations-minimax`.

**Procédure de livraison CI.** Commit S → `python3 tools/claude_repin_d58.py <racine> S` → note dans `claude-review.json` → commit `[d56-preview-acceptance]` H → `tools/verify_private_final_review.py --expected-sha H …` (« admitted ») et `tools/v2/quality/gate.py --strict` (0) → pousser. Écrans épinglés (Ask, Brief, Chapters, Surfaces, Health2027) : après modification, `python3 tools/v2/quality/refresh_motion_pins.py --write` (autorisé par `.claude/settings.json`).

**Livré depuis le 17/11.** Peau 2026-11 (bleu nuit, Figtree, icône famille Health, boutons pleins, champs sans cadre, univers en une teinte, plus de dégradés ni de contours décoratifs) ; Séance libre en 3 gestes ; Accueil séance d'abord ; carte rando (Plan IGN + relief + courbes par défaut, fond toujours clair, terrain 3D Terrarium, contour et cadrage de commune, calques cyclables / chemins / points d'eau / limites, pastille compacte, plus de boutons de zoom) ; intégrations Fable (audit et cerveau de coaching). Détails et réserves : `KNOWN_ISSUES.md`, section du 18/11.

# V1 — consolidation opérationnelle du 5 novembre 2026

Réception Studio supplémentaire : `fa92dfed` rouge causal (reprise autosave après correction bloquée), `1e2b6938` trois PASS/OS0 ; texte corrigé durable, dose appliquée inchangée. Full neuf des neuf modules réellement lancé sur `1e2b6938` à16:44:48UTC, sans filtre et avec compilation AndroidTest/Lint frais ; verdict en attente. Les sources ciblées antérieures restent distinctes, pas un Full composite.

## État courant — correctifs locaux et qualifications distinctes

Candidate locale issue de `615ac5b1` et de la garde de requête Assistant reçue ensuite, non publiée : correctifs de propriété des brouillons Studio/Planning, admission/contexte Assistant et confirmation Santé reçus ; leur présence ne constitue pas une qualification verte.
Source `264f` close : 15 PASS / 1 FAIL, compilation AndroidTest/Lint exécutées, 0 erreur / 98 Warning / 8 Hint ; verdicts conservés séparément.
Confirmation Santé baseline C8 : 1 FAIL causal ; Studio `420` : 1 FAIL causal ; Planning `23e` : 1 FAIL causal après cours canonique20h, deux révisions et zéro activité.
Contexte Assistant même fil `e197` : échec NON CAUSAL reclassé après lecture du bytecode ; l’action sémantique après idle appelle le handler courant. Sur `81748e34`, 9 PASS/1 FAIL de ce témoin, OS1 ; AndroidTest/Lint frais0/98/8. Le protocole corrigé `f27169dc` atteint la frontière effet R2→R3 et échoue causalement ; `36df76c2` passe ensuite1cas/OS0 avec la garde. Production suivie identique817/36df ; native/Lint non sélectionnés sur ce seul supplément.
Les neuf PASS de817 restent ciblés dans leur parent OS1, pas un succès global. [Réception brève et XML bruts](docs/evidence/v1-async-owners-20261105/RESULTS.md) ; les originaux et l’ancien témoin restent inchangés. Une qualification neuve des neuf modules est préparée après les changements de production.
f220 : présence de la vue APP au décor implique par ordre du code retour de onCreate et de l’appel APP getMapAsync pour cette instance ; génération et callback livré non attestés. D52, SDK/GL, FullBE et livraison finale restent non déduits de ces ciblés.
Tout le contenu ci-dessous est conservé ; les résultats récents précisent l’état courant sans réécrire les originaux historiques.

## Réception D52 focus/retrait — sources distinctes

`5c2de9f1` / `removingTheActualComponentCancelsItsTimerAndReinsertionStartsAFreshCounter` : retrait/réinsertion PASS dans parent OS1 (précondition du cas focus FAIL). `c898ce1f` / `actualWindowFocusLossExcludesHiddenTimeAndResumeUsesOnlyVisibleTime` : PASS/OS0 à14:01 UTC, vraie propagation ViewRoot Android/WindowInfo. Native/Lint non sélectionnés ; aucun SDK/GL/S21 acquis.

Présentation sans observateur `2ace2d73` : PASS/OS0 distinct. P4 `fe020d65` : PASS dans parent OS1 ; contrelecture produit STOP → revue → confirmation → activité MEASURED unique, sans écriture avant confirmation ni dépendance à mapReady. JNI/S21 inconnu ; aucun quatre-PASS composite.

Précision Claude #6659357438 et contrôle propriétaire #6659995584 reçus : aucun nouveau manifeste, revue d'archive ou rejeu de présentation. Originaux déjà produits conservés hors publication supplémentaire. f220 reste UNKNOWN : MapView trouvée à313ms, étapes APP onCreate/getMapAsync/callback indiscernables dans les traces existantes.

Candidat `81ec7ac3` isolé/non fusionné, retry FALSE : cinq cas contrôleur/lifecycle et compilation AndroidTest/Lint en cours, verdict non anticipé. Aucun banc/signature/clé le5novembre.

Source du parcours reçu : `756308124e8da658c8f954c9f6e4ee395481a5d0` (arbre `7c6010a4b426632844da92239beed9edb5ec17b2`). Réception documentaire Root intégrée ensuite dans `e6343a768fe5929f7a01b36ebab5352fb3c80241`. Les verdicts ci-dessous appartiennent à leurs SHA ; ils ne forment pas un Full composite. Aucune campagne physique aujourd’hui, aucun nouveau verdict S21.

| Sujet | Source et preuve reçue | Verdict actuel / limite |
|---|---|---|
| Full global hôte | `bebf2b700fa544c26ff2e3dd288fbe87246a60f0`, [originaux FullBE](docs/evidence/full-bebf-red-20261105/README.md) | 6798 cas frais : 6797 PASS, 1 FAIL Grid.large, zéro skip ; gate FALSE conservé. Aucun Full global vert sur la source actuelle déduit des ciblés. |
| Coach pause | RED `5067cd95…` puis GREEN `d842c7c424648ecd5a27eeb7544ce07910ae1042`, [Coach13](docs/evidence/coach-pause-green13-qualified-20261105/README.md) | 13 PASS : saisie 9 conservée après pause/minimisation/reprise et bilan, TrainingEngine12 ; nativecompile/Lint exécutés, 0 erreur / 98 avertissements / 8 Hint. Ce résultat n’est plus « attendu ». |
| D51 précision et cinq textes Claude | RED `2699f44c…`, GREEN `4c141a410df8c176c0b6b70511b799c6d15ac7a6`, [D51 GREEN13](docs/evidence/d51-combined-green13-qualified-20261105/README.md) | UI1 + formats5 + moteur7 PASS, test UI inchangé ; callback SAVE exact, pas preuve Room reopen. Nativecompile/Lint exécutés, 0/98/8. |
| D51 formulaire accessible | `75630812…`, archive `43fc00910358c10514fd3c74b93cc0bac07384943b4f97536b31498d808cbb8d`, contre-reçu D `d51-accessibility-archive-independent-review-20261105.json` | 1 PASS : largeur Compose 360dp, LocalDensity2, palette sombre + qualifier night ; texte sans overflow, actions défilées/48dp, callback unique 2401/720/respect true/FC null. Native/Lint NON SÉLECTIONNÉS ; pas Room reopen, IME, TalkBack, HC physique ni PNG inventé. |
| D51 vraie persistance | `31d4e0dbdd484707dca0e868577a26883b66077b`, [Room1](docs/evidence/d51-room-reopen-qualified-20261105/README.md) | 1 PASS, OS0 réel 11:31:04.773296 UTC, gate TRUE et contre-réception D. Vrai formulaire → AppModel → Repository → fichier Room fermé puis rouvert : valeur2640.123456/historique exacts. Révocation simulée avant confirmation : aucune écriture. Provider et clé fixtures, pas HC physique ni mort de processus ; native/Lint non sélectionnés. |
| Qualification AndroidTest/Lint | `e6343a768fe5929f7a01b36ebab5352fb3c80241`, [rapport](docs/evidence/native-lint-e634-qualified-20261105/README.md) | Compilation AndroidTest et Lint exécutés, OS0/gate TRUE, 0 erreur/98 Warning/8 Hint ; aucune exécution GL, APP native, appareil ou JUnit. |
| Export Grid | [Grid3](docs/evidence/grid3-qualified-20261105/README.md), [sombre200](docs/evidence/grid-dark200-qualified-20261105/README.md), [original.large](docs/evidence/grid-original-large-nonreproduction-20261105/README.md) sur `e3e82cf7…` | Original.large : 1 PASS, 15 paires, une tentative06 stable, zéro mutation/rejet ; NON-REPRODUCTION instrumentée. Cause historique FullBE UNKNOWN, aucune branche de retry déclarée exécutée. |
| D52 initial | `70e74b08d8548f823a075572a86e3bced504b5d5`, [52 originaux](docs/evidence/d52-initial-failed-20261105/README.md) | OS1 réel12:00:30.600926 UTC, 0 PASS/2 FAIL, gate FALSE. Compilation AndroidTest/Lint exécutées sur cette source changeant la production, rapport frais0 erreur/98 Warning/8 Hint, résultats séparés. Le premier assert ne distinguait pas absence et visibilité du texte ; aucune cause native déduite. |
| D52 second ciblé | `16b1941431951711c919a73306be372545ff0996`, [61 originaux](docs/evidence/d52-second-failed-20261105/README.md) | OS1 réel12:15:21.322184 UTC, 0 PASS/2 FAIL, gate FALSE ; native/Lint NON SÉLECTIONNÉS. Diagnostic : overlay absent à frame45312, viewport360×380 ; GPS3fixes/20s/statistiques/trace/STOP atteints, mais confirmation P4 absente : invariance complète NOT_PROVEN. Aucun succès composite. |
| D52 diagnostic réel | `fe020d65f82bed0dea4aa0a5dd4d25a79e0d6bfa`, [77 originaux](docs/evidence/d52-third-mixed-20261105/README.md) | OS1 réel12:51:23.513382 UTC, 1 PASS(C service→P4 canonique) / 1 FAIL(B timer), gate FALSE ; nativecompile/Lint frais0/98/8. Vrai compteur3.728s, segment de visibilité1.5s non appliqué avant l’avance virtuelle. Probe peut perturber ; aucune réparation S21 déduite. |
| D52 présentation sans observateur | `2ace2d73acddc0973ddf8460dd81377e87ad8b10`, [59 originaux](docs/evidence/d52-default-null-qualified-20261105/README.md) | 1 PASS SDK34, OS0 réel13:15:48.685247 UTC, gate TRUE : observateur réellement NULL, entrées composées avant budgets,5s visibles cumulées/pause/masquage/font2/sombre/360×380/contenu maintenu/rappel logique courant. Native/Lint non sélectionnés, Main identiquefe020. Focus et retrait reçus séparément ci-dessus ; pas de2PASS recomposés avec C. |
| Carte native / S21 | SDK API34, Compose API34 et API35 : trois campagnes distinctes, chacune 4 PASS ; dernier appareil installé `f220864f…` | Smokes HARNESS : NON_REPRODUCTION_NO_CULPRIT, pas budget physique 1s ni pixels/offline. S21 f220 : writer FAIL avant callback, reader NON EXÉCUTÉ. Blocage produit non résolu par ces smokes ; A/B reprennent l’attente UI et les preuves disponibles sans cause SDK inventée. |
| Publication Git | [rétablissement et originaux](docs/evidence/git-401-recovery-20261105/README.md), push normal central/intégration vérifié jusqu’à `98facb3312b9dcf064575ca0599805118886f705` | Transport rétabli ; cause du 401 UNKNOWN. Les mentions «401 actif/publication bloquée» ci-dessous sont historiques, pas l’état courant. L’admission fonctionnelle d’une source n’implique pas sa publication. |

[Archive a11y et deux contre-reçus D](docs/evidence/d51-accessibility-qualified-20261105/README.md) intégrés dans le commit documentaire `e6343a76…`, paquet SHA256 ci-dessus. Les originaux hors dépôt restent conservés sans écrasement.

Bloquants et risques encore séparés : réception carte physique/offline sur une source corrigée ; cause de l’ancien export Grid inconnue ; qualification globale actuelle non acquise par addition des ciblés. Les réceptions CW0818+2/visa, C14 scène/région selon oracle et mesure de latence HC restent des réceptions distinctes tant que leurs originaux ne sont pas reçus. Les protections cloud restent actives ; le plafond local n’est pas présenté comme une garantie de facturation fournisseur. Aucun arbitrage Claude n’est modifié ici. Wear/direct restent V2.

Revues complémentaires en lecture seule : F maintient Grid UNKNOWN sans nouveau rejeu causal utile ni nouveau blocage V1 inventé ; D ne trouve pas de défaut causal supplémentaire à la jonction Coach ; B relie les protections de confidentialité aux preuves existantes. Le test Room final sur `31d4e0dbdd484707dca0e868577a26883b66077b` est clos 1 PASS/OS0, avec contre-réception indépendante ; la portée et les fixtures figurent dans sa ligne propre ci-dessus. Compilation AndroidTest/Lint sur `e6343a768fe5929f7a01b36ebab5352fb3c80241` close OS0 à 11:25:49.615441 UTC, gate TRUE, source/SDK/helpers inchangés : tâches exécutées et rapport frais, 0 erreur / 98 Warning / 8 Hint. [Reçu et première tentative infrastructure séparée](docs/evidence/native-lint-e634-qualified-20261105/README.md). Aucun test JUnit sélectionné, GL/APP/appareil non exécutés. La première tentative arrêtée avant toute tâche par l’isolation réseau reste OS1/gate FALSE. Claude a répondu au relais UX par [D-52](docs/carte/DECISION-CLAUDE-D52-CARTE-QUI-NE-S-OUVRE-PAS.md), reçu intact dans `bc3cbd4ae42cfa742890c2d4446025cf0b9109a0`. Message seul après 5 s intégré localement ; deux ciblés rouges conservés dans leurs lignes propres, continuité désormais reçue sur le seul cas C PASS de fe020 (parent OS1), sans verdict global vert. Le contrôle sans observateur2ace est reçu séparément ; ses transitions de snapshot sont synchronisées avant chronométrage, sans changer le compteur de production ni ses durées. Focus Android et retrait réel sont reçus séparément ci-dessus. Le retry reste différé jusqu’à qualification des rappels tardifs.

Les [sept places observées à 11:41:45 UTC](docs/evidence/v1-seven-place-matrix-20261105/MATRIX.md) détaillent mission, branche, livrable, statut et suite à cet instant seulement. Le [préflight signing](docs/evidence/surface-signing-preflight-20261105/README.md) bloque la recette surface avant SDK/build faute de provision admissible ;16tests Python réussis, aucun assemble, clé ou verdict natif. Les trois premières campagnes D52 gardent leurs verdicts0/2,0/2 puis1/1 et OS1 ; le contrôle default-null est un autre ciblé1PASS/OS0. Aucun résultat ne réécrit les autres. [Matrice de réception actualisée](docs/evidence/v1-delivery-matrix-default-null-20261105/README.md) ; [discriminant natif et témoin encore manquant](docs/evidence/native-generation-discriminant-20261105/DISCRIMINANT.md).

Livraison privée : consolider code et preuves sur la branche privée/PR285 ; traiter les blocages réellement reproduits et figer un SHA avec sa matrice de réception ; préparer ensuite le dossier de livraison au propriétaire avec verdicts et limites explicites. Les exigences de qualification de la voie choisie restent applicables : aucun composite ne remplace ses rapports originaux. Ce document ne lance ni campagne, ni publication Release, ni opération main, ni signature ou clé nouvelle.

Instant des sept places observé par `list_agents` le 5 novembre à 11:13:12 UTC, juste après réaffectation des six agents par Root :

| Place | Agent | État observé |
|---|---|---|
| Intégrateur | Root | RUNNING |
| A | outdoor_repair | RUNNING |
| B | assistant | RUNNING |
| C | health | RUNNING |
| D | journeys | RUNNING |
| E | delivery_intake | RUNNING — ce patch documentaire |
| F | qualification | RUNNING |

Ce tableau décrit cet instant seulement, sans garantir des processus futurs ni une activité en arrière-plan. Les périmètres détaillés relèvent des réaffectations Root du relais propriétaire #6656364116.

---

<details>
<summary>Tout l’historique antérieur — preuves et verdicts conservés sur leurs sources, pas l’état courant</summary>

<details>
<summary>Historique conservé — états antérieurs, dont transport 401 et Coach encore attendu ; ne pas les lire comme état courant</summary>

# V1 — réception du 5 novembre 2026, publication restaurée et ciblés Coach/D51 reçus

**Code D51 corrigé et visa documentaire Claude publiés surb8ad ; Coach13 et D51 GREEN13 reçus sur leurs sources propres. Aucun nouveau correctif MapLibre S21 démontré.** Les corrections Santé89ff (index browse) et Planningdcda (propriétaire du formulaire) restent inchangées. Les preuves suivantes gardent leurs SHA/scopes propres ; elles ne constituent pas une somme globale.

**[FullBE clos](docs/evidence/full-bebf-red-20261105/README.md)** :6798cas frais/6797PASS/1FAIL/0SKIP, OS1 à03:21:19, sourcebebf2b70, AndroidTest/Lint EXECUTED0erreur/98warnings/8hints, source/SDK/helpers inchangés. SeulGridFinishTourCaptureTest.large refuse une paire PNG/arbre dont la racine a changé ; les deux arbres de cet échec n’étaient pas enregistrés, donc cause exacteUNKNOWN. Les quatre rouges Santé/Raster du full21ea ne sont plus présents, mais ce fullBE reste rouge. Cinq opt-ins réussissent, un échoue ; les cinq groupes d’exports présents ne valent pas45pairesGrid admises.

**[Grid3ec5 clos vert](docs/evidence/grid3-qualified-20261105/README.md)** :3cas frais PASS,45PNG+45arbres réellement inclus et vérifiés, OS0 à03:35:53, native/Lint EXECUTED0/98/8. Le helper refuse toujours l’instabilité, garde les rejets et admet uniquement même racine/arbre/bounds ; trois essais maximum et contrôle final d’admission10s, pas arrêt dur des APIsCompose bloquantes. ZÉRO rejet est survenu dans ce ciblé : la branche de réacquisition n’est pas déclarée exécutée. Les anciens exports sont conservés séparément.

**[Trust4 sur4d89759e clos vert](docs/evidence/trust4-qualified-20261105/README.md)** :4nouveaux cas frais PASS, OS0 à03:50:02, source/SDK/helpers identiques. Deux contrôles DataStore/FrameworkSQLite établissent rollbackSQLpartiel et annulationpage2 avec reprise/stamp stable/refus canonique ; deux parcours AppModel/Room établissent refus tardif sans contamination du nouveau formulaire et vraiUndo de l’ancien commit. Aucune nouvelle modification produit. Compilation AndroidTest/Lint NON SÉLECTIONNÉES, aucun rapport hérité admis ; pas de preuveGalaxyWatch.

**Natif : trois campagnes distinctes réellement reçues.** [SDK419511/a174](docs/evidence/native-sdk-a174-four-pass-20261105/README.md), [ComposeAPI34419588/0f](docs/evidence/native-compose-0f-api34-four-pass-20261105/README.md) et [ComposeAPI35419646/188](docs/evidence/native-compose-188-api35-four-pass-20261105/README.md) ont chacune02a×2/f220×2 et donnentNON_REPRODUCTION_NO_CULPRIT. API35 est clos SUCCESS à04:44:27 ; callbacks02a2125,50/1476,82ms etf2201851,40/1979,52ms, sous le seuil diagnostique5s, pas le budget physique1s. Root a vérifié directement APIs/source/ref/workflow/artifact13388647859 et digest44776d6f…, puis reclassé les bruts avec le parseurGit188 ; C/F authentifiés. CallbackHARNESS seulement pourCompose ; productionCallbackSeparatelyObserved=false, aucunpixel/cache/S21 réparé. OriginauxZIP horsGit intacts, dérivéeAPI35 à36payloads byte-exacts et chemins normalisés documentés. Pas de replay des campagnes acquises.

**Écart restant investigué :** [table des transitions](docs/evidence/map-transition-matrix-20261105/README.md) et [source officielle3359](docs/evidence/maplibre-upstream-ready-review-20261105/REVIEW.md). Un réattachement rapide TextureView sousAndroid15 est une hypothèse, pas la cause f220 : anciensSDKupstream, aucundetach effectif niSurfaceLost f220 établi. Prérequis quatrePASSAPI35 désormais reçu ; harnais/recette réceptionnés localement, compilationAndroidTest en cours dans le ciblé7e6. Quatre perturbations nouvelles0/25ms×02a/f220 sont prévues, sans nouvelle calibration ni bisection ; aucun ref diagnostic poussé ni exécution surface acquise. Parser corrigé après contre-exemple de setup invalide,13testsPythonPASS ; APPD20 protégé, variante publiqueHARNESS seulement, aucune clé/permission/lock/backend modifié.

**[Sombre200% réellement reçu](docs/evidence/grid-dark200-qualified-20261105/README.md)** : source61fa2c61, OS0 à04:34:45.556850UTC, un cas frais PASS,15PNG+15arbres et quatre probes originaux vérifiés ; zéro rejet, aucun rejeu des45 anciens exports. Activity fontScale2/night33/360dp ; Studio«Ajouter» atteint après scroll6, Paramètres passe de1014 à6976/max6976 et08c montre son véritable pied. Compilation AndroidTest/Lint NON SÉLECTIONNÉES. Relecture indépendante des15PNG : aucune action inaccessible démontrée, aucun visa esthétique/physique déduit. Le libellé Health/Planning résiduel dans un champ du SUMMARY ne décrit pas la sélection réelle largeDark. Les15 captures claires200% restent attachées àec5 et sa configuration2f, sans scalar runtime inventé. Le clamp attribution Outdoor1.3 est explicite et inchangé.

**Corrections utiles en qualification séparée** : source tests seuls6b1f8495, OS1 et deux FAIL réellement authentifiés dans les XML : arrêt Assistant sans ContentDescription (ligne39, bouton/clic présents) et intervalle HC inconnu finissant àfrom effectivement admis au preview (ligne134). La sélection prévoyait trois cas ; le filtre de méthode exacte a omis la variante Assistant[34]. SUMMARY original garde expectedRedPatternConfirmed=false/gatePassed=false ; complément uniquementSDK34 prévu, aucun rejeu des deux rouges acquis. Les deux correctifs de production sont appliqués sur la branche de développement et attendent leur qualification verte : libellé accessible existant«Arrêter l’attente», intersection stricte des intervalles avec point instantané àfrom conservé. Données connues/en attente, suppressions, confirmation et protections cloud restent inchangées. Aucune réussite verte anticipée.

**Suites réellement closes** : le complément uniqueAssistant[34] reproduit le rouge à04:47:34.475134UTC, sans rejeu des deux acquis. Le cibléef7 est clos OS1 :1PASSHC et2FAILAssistant plus loin àligne43, après réussite des assertions ContentDescription/Role/OnClick. CompilationAndroidTest/Lint EXECUTED0erreur/98warnings/8hints, source/SDK/helpers identiques ; gatePassed=false conservé. Le supplément TESTSEUL aprèsclic garde toutes les assertions : les deuxSDK Assistant passent entièrement sur7e6. Ce mixte reste OS1/2PASS/1FAIL, car le test Coach demande un ScrollTo sur son en-tête fixe avant pause ; aucune causalité du brouillon n'est attribuée à cet échec. Native/Lint y sont également EXECUTED0/98/8 et sources identiques.

**Coach : vrai rouge séparé sur5067cd95** après correction d'une seule action de fixture. Une saisie9répétitions, pause/minimisation/reprise réelles puis validation produisent8répétitions canoniques : FAIL assertion52, OS1, source/SDK/helpers inchangés. AndroidTest/Lint NON SÉLECTIONNÉS et aucun rejeu Assistant/HC. Correctif de production reçu ensuite : la projectionRAM de pause conserve le Work précédent pour la seule clé/seed du brouillon ; commandes/rendu pause, repos/transition et réinitialisation d'une nouvelle série restent inchangés. Aucun schéma persistant modifié. Qualification CoachUI1 + TrainingEngine12 préparée avec nativecompile/Lint frais, résultat encore attendu.

**[Publication rétablie et vérifiée](docs/evidence/git-401-recovery-20261105/README.md)** : lecture Git officielle de nouveau valide, cause du 401 et de son rétablissement UNKNOWN. Sauvegarde complète refs/WIP importée et contrôlée avant les vrais push : secours d'abord, puis central/intégration/PR285 exactementd842 avec les parents et l'arbre d'origine. Aucun nouveau runtime, secret, force-push ou commit de code recréé par API. Les96worktrees/45sales restent intacts. Le scénario natif surface est compilé7e6/Lint0, mais aucun nouveau ref diagnostic poussé ni run exécuté ; priorité au discriminant upgrade/cache demandé par Claude, actuellement conditionné aux APK/certificats/sondeAPP admissibles.

**[Coach GREEN13 réellement reçu](docs/evidence/coach-pause-green13-qualified-20261105/README.md)** : d842, OS0 à05:38:19.522036UTC,13PASS sans ignoré, CoachUI1+TrainingEngine12, mêmes tests que le rouge causal. Bilan et relecture Repo contiennent9répétitions et une seule activité ; rotation/processdeath ne sont pas revendiqués. Nativecompile/Lint EXECUTED0erreur/98warnings/8hints, source/SDK/helpers inchangés. Les anciens rouges de fixture et du produit restent séparés.

**[D51 précision et visa cinq textes](docs/evidence/d51-combined-green13-qualified-20261105/README.md)** : vrai rouge UI2699, OS1/1FAIL, champ2640,12 au lieu de2640,123456 après utilisation explicite, assertion79. SAVE après cette assertion non exécuté dans le rouge. Quatre préremplissages corrigés par le formatter exact existant ; cinq reformulations Claude0c927 reçues sans toucher P4/origine/manuel/prorata. GREEN4c141 clos OS0 à10:32:10.939700UTC :13PASS/0ignoré, UI1+formats5+mesures7, AndroidTest/Lint EXECUTED0erreur/98warnings/8hints, source/SDK/helpers identiques. Même test UI que le rouge ; champ exact et callback SAVE2640.123456 désormais vérifiés, sans prétendre une réouverture Room ou un fournisseur HC physique. C contre-réception close. Mergeb8ad incorpore le commit documentaireClaude0c927 intact avec deux seuls fichiers docs ; code production byte-identique au GREEN. Central/intégration/PR285b8ad contrôlés par API indépendante.

**[Grid original.large instrumenté](docs/evidence/grid-original-large-nonreproduction-20261105/README.md)** : sourcee3e82, OS0/1PASS,15paires PNG/arbre admises, native/Lint NON SÉLECTIONNÉS. Une seule tentative06, zéro mutation/rejet ; arbres avant/après/final SHA963f1011… identiques, même racine1/bounds360×800, PNG réel31954107… vérifié. Contexte et horodatages du clic/dernier scroll conservés ; marqueurs sémantiques observés ne prouvent pas l'état interne du chargement. Fenêtre observée34,653ms, capture30,705ms, pas une mesure du coût total ni de performance non instrumentée. Verdict NON_REPRODUCTION instrumentée ; cause historique FullBEUNKNOWN et son gate rouge conservés, branche de réacquisition non déclarée exercée. Aucun nouvel assouplissement ni correctif produit pour une cause non démontrée.

**[Upgrade carte demandé par Claude](docs/evidence/native-upgrade-feasibility-20261105/FEASIBILITY.json)** : sources02a/f220/package/version59 et formatPSM1 compatibles, mais zéro APK dans le périmètre borné de119dossiers diagnostiques inspectés. Aucune paire source/certificats déjà autorisée établie ; APP reste inobservable hors D20 protégé et cache géographique peuplé non attesté. Recette conditionnelle contre-revueF, NON_EXÉCUTABLE avec les provisions actuellement prouvées ; aucune clé, signature, sonde de contournement, matrice AVD frais ou exécution inventée. L'absence d'APK n'est pas une preuve d'absence globale sur d'autres machines.

**P0 physique et livraison :** f220 reste le pin installé, writer sansgetMapAsync, reader avion NON EXÉCUTÉ. Aucun appel au banc le5novembre. CW0818+2, C14premièrelectureutile, latence fournisseurHC, arbitrage plafondcloud avantenvoi et véritable visa final restent ouverts. D51minimumHC ; Wear/SamsungdirectV2. Aucun nouvelAPKsigné, keystore, effacement, main/Release ou livraison finale. PR32927532inchangée déjà reçue, PR307fermée sans fusion.

Les sections ci-dessous conservent les états historiques sur leurs sources.


</details>

---


# V1 — réception du 5 novembre 2026 (Paris)

**Dernière source qualifiée : `aa713cc04c8182a8a2d0eb7a98b7b7f936ce0c48`**, arbre `8f6d10243bdc14e92d0f1caf188f795fa151b1d4` : **15 tests frais PASS**, cinq classes exactes, compilation AndroidTest et Lint exécutés, zéro erreur / 98 warnings / 8 hints, sources et SDK inchangés. [Preuves brutes et limites](docs/evidence/map-lifecycle-gateway-aa713-20261104/README.md). Les tests couvrent le nettoyage après exception, le vrai LifecycleRegistry sous SDK34/36, la sonde RAM et le gateway Android Health Connect avec un client SDK contrôlé. Les smokes SDK de88 et Compose83d ainsi que le harnais APP/HARNESS sont compilés ; aucune exécution GL ou fournisseur physique n’est acquise ici.

**Pin réellement installé : f220** `f220864f5f3cea81e64e2f42c48843a61ff28fa2`, arbre `269be7a83cb3309a49aa027e701030f321323c1b`. [Reçu physique](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6643049378) : writer FAIL après66,774s, première MapView à+313ms mais map_async_ready=0, aucun PixelCopy ; reader avion NON EXÉCUTÉ. Aucun verdict sur le cache. Les acquis02a froid915ms/en ligne868ms/chaud89ms restent distincts. **Aucun appel au banc le5novembre**, selon [6644397394](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6644397394) ; continuer les travaux indépendants sans changement de clé, signature ou données.

**D51 minimal reçu** :55 tests frais PASS sur2d164460, processus initial rouge pour deux erreurs Lint, corrigées exclusivement par indentation2c96. La réception04fb exécute AndroidTest/Lint sans erreur et trois tests de diagnostic frais ; aa713 ajoute les trois tests directs du gateway réel, tous PASS. [Original55/Lint2 et parité](docs/evidence/d51-minimum-20261104/README.md). HC propose des mesures sur intervalle exact/même origine avec aperçu et confirmation ; aucune saisie écrasée ni score automatique. Wear et Samsung direct restent V2, WIP conservés hors intégration.

**Chemin/formulaires** :14 cas frais PASS surc26 avec AndroidTest/Lint0erreur ; trois vrais rouges préalables et archives conservés (deux adoptions commitées annoncées REFUSED, un brouillon suivant effacé). [Preuves](docs/evidence/chemin-form-c26-20261104/README.md). [PR329](docs/evidence/minimax329-selective-reception-20261104/README.md) examinée avec contrôle indépendant : ses dix fichiers sont déjà reçus/adaptés, aucun ancien HEAD à réimporter. Le full6692 E07 reste attaché à sa propre source ; aucun total composite n’est fabriqué.

**Diagnostic natif CI375a clos en INFRA** : le build strict02a a réussi en17m1, puis l’émulateur a refusé de créer userdata (4122Mo libres pour7373Mo requis), avant tout guest, installation ou callback. [Original et reçus](docs/evidence/native-ci-375a-infra-20261104/README.md). La reprise exacte `diagnostic/native-ready-v1-recovery-20261105` corrige l’espace du runner éphémère et réutilise les mêmes APK sur deux AVD frais ; aucune baisse des seuils, ancien run intact. Tests et revue indépendants favorables, exécution à recevoir. Le complément Compose reste fermé faute du vrai reçu SDK quatre PASS. [Relais courant](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6645187281).

**Réserves actives** : création native et reader D50, CW081 (huit cartes et deux attributions), C14 scène/région selon première lecture utile, latence fournisseur D51 et véritable visa privé final Claude. Une APK, un run CI ou une campagne hôte ne clôt pas la livraison. Les sections suivantes sont historiques sur leurs propres sources.

---

# État actuel — 4 novembre 2026, après le full E07

**Qualification complète reçue sur `e07da8e4f65636fec6c68123c439e226a371013f` :6692 cas frais,6692PASS/0FAIL/0ERROR/0SKIP.** Neuf tâches JUnit exécutées, six méthodes opt-in et cinq groupes d’exports reçus réussis ; compilation AndroidTest et Lint EXECUTED,0erreur/98avertissements, source3871entrées et SDK inchangés. [SUMMARY avec `gatePassed=true`](docs/evidence/final-e07-full-20261104/SUMMARY.json), [réception](docs/evidence/final-e07-full-20261104/README.md). Archive brute1261fichiers/2170682octets SHA256 `c062bba5c8929ac1e6be7ed62fac066e211a6382db7c1638b48e79c363ab1de2`. Les anciens rouges restent archivés ; ils ne sont ni effacés ni additionnés à ces6692cas.

**Le premier lot de la nouvelle intégration est distinct : `7a0ae6767d083db0eb3bd19fe81cd813fcc3bdc0`, avec un WIP réseau à trois états.** Son code cache/fraîcheur et les modifications suivantes ne bénéficient pas par transfert du full E07. La contre-épreuve CLOCK indépendante a réellement échoué : après attente3,115s pour une politique3s, le SDK reçoit `max-age=0` tandis que mémoire et disque déclarent encore frais. L’âge est évalué avant la file d’attente, les instants de rétention après celle-ci. Le supplément CLOCK2 (`ab8ea3ca…`) ferme cette fenêtre : les deux sondes indépendantes inchangées passent après2112ms/2s et3111ms/3s, avec SDKmax-age0 et aucune fraîcheur mémoire/disque. Cette réception hôte est distincte de la qualification Gradle du lot intégré, encore à exécuter ; aucun nouveau GO physique. La réutilisation vieillie attend ses contrôles finaux de politique et d’état OS au callback. Le nettoyage natif après exceptionSDK et le contrôle génération Santé après accès suspendant sont également reçus en tests hôte isolés, sans promesse d’atomicité globale consentement/écriture.

**Dernière paire installée : source02a9** `02a9f791cd0153d42258afa4032842a6c8d0e43a`, arbre `1f96a0b01fc83f35e417c9cc97ca8d3d5a11d8ec`. [Reçu physique6640275158](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6640275158) :4JUnit/3PASS/1FAIL/0ignoré ; froid915ms, reader en ligne868ms et chaud89ms acquis. Hors ligne après mort :0géographie/44témoins/10008ms,0hitcache et0tentativeSDK valide, aucun réseau actif. Ce rouge reste ouvert, aucun FPS mesuré.

La paire02a exacte est admise avec les dix départs antérieurs, signature historique, Room18, UID/permissions/provider/autorités/marqueur/données/caches conservés. [Admission](docs/operations/D20-CONTROLLED-UPGRADE.md), [ordre minimal E07](docs/carte/CW065-BANC-DYNAMIQUE.md). Après correction qualifiée et GO sur un nouveau SHA/arbre exacts seulement : préparation indispensable d’une nouvelle référence → mort du seul paquet D20 → mode avion extérieur → reader hors ligne indépendant, même SHA/run. Aucun rejeu des campagnes en ligne/chaud acquises, C18, suivi, KeyInfo ou32captures ; aucun effacement ni nouvelle clé. Le banc Windows existant reste détenteur de la signature historique ; aucune nouvelle paire n’est présumée construite.

Ce full hôte n’est ni une APK, ni un résultat appareil de la nouvelle intégration, ni un visa final ou une livraison privée finale. Les états de processus doivent être relus dans les sorties root persistées ; aucune exécution n’est annoncée en arrière-plan par cette passation. Les sections suivantes sont l’historique de leurs sources, supplanté pour l’état courant.

---

# Reprise exécutable — 4 novembre 2026

Code courant qualifié7ea36f63436ccc5e84d1dc1f86722dd4f4334ece, arbrecf628514737281610da3e7179146369a3b33dd23.8cas fraisPASS/0SKIP, compilations AndroidTest/Lint exécutées0erreur106warnings,3316entrées/SDK inchangés. [Preuves complètes et passation](docs/evidence/cw082-final-reception-20261104/README.md). Défaut de notification corrigé après contre-épreuve réellement rouge ; fixtureLifecycle synchronisée sans modifier garde/journal. Full29 conserve6631PASS/2FAIL/0SKIPsur6633, preuves intactes ;26cas parent séparés. Aucun full global frais7ea revendiqué.

Pin bancaire inchangé980fd149, preuves/relaisB52 et GO6635638543 ;depuis834, carte puisCW0818+2. Dernier banc idle faute de paire APK sur PC, signature D20 historique disponible sur Windows et absente du cloud. [Clarification de préparation](https://github.com/paulhug/programme-sport/issues/347#issuecomment-6636547154). Aucun nouveau build/binaire980 présumé ; C18 acquis non rejoué.

La qualification8 est fermée et collectée ; aucun Gradle nécessairement actif après cette clôture. Prochaines actions : actualiser la demande CIvalidation seule sur le HEAD documentaire publié (source/workflow identiques), réceptionner assemblage/mesures980 et nouveaux visasClaude, corriger toute défaillance réelle. APIActions du cloud Forbidden et pas de commande pour réveiller la sessionWindows ;pas de clé nouvelle/transférée ni détourADB. [Arbitrage privé/caméra](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6636074508) reste ouvert ;gate et horloge protégés.

---

# Qualification980 et prochaine paire de banc — 4 novembre2026

Source980fd149f591acd345a5bdc1fe7d1f59c6942fea, arbre5aded5e2ca933aa86712d4aad986157de521a51c :28cas fraisPASS, AndroidTest compile/Lint exécutés0erreur106warnings,3314entrées/SDK inchangés. [Preuves et relais prêt](docs/evidence/cw082-980-qualified-20261104/README.md). Départ834 installé ; carte writer/reader puis8cartes+2bandeauxCW081, C18 acquis exclu. Aucun nouvel APK ou résultat physique980 encore reçu.

Le full6ba conserve son rouge Phantom ; sa correction passe dans les28cas980, sans transformer cette provenance en full frais global. L’anticipation caméra CW082read-only après déverrouillage est maintenant intégrée séparément ;26cas, compilation AndroidTest et Lint restent à exécuter sur son nouveau commit. [Réception](docs/evidence/cw082-camera-read-ahead-20261104/README.txt). Elle ne fait pas partie de980.

---

# État courant — 4 novembre 2026

Le banc a installé83415aad sans effacement : C18 acquis (163,4ms pour10k,430FrameMetrics/0perte/cleanup), carte baseline refusée premièrePixelCopy1088ms, reader non exécuté. [Reçu](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6633950724). Aucun FPS mesuré.

Développement : CW0816ba qualifié32cas/native/Lint0erreur106warnings ; full6ba6623cas/6622PASS/1PhantomFAIL/0SKIP, original conservé. Correctifs intégrés : footways sous les rues, collecte sans attente idle avec diagnostics, baseline834 exacte et helper Phantom stabilisé. Qualification28/native/Lint à lancer sur le prochain commit propre. [Preuves](docs/evidence/cw082-integration-20261104/README.md). Aucun nouveau GO ni APK revendiqué.

Claude e6597 (CW082) reçu documentairement ; C18 acquis et ordre carte puis8captures+2attributions. L’anticipation de lecture caméra production avance isolément ; elle doit préserver verrouillage, contexte privé et absence de lecture hors chrono du banc. C14 scène/région et véritables visas finaux restent ouverts.

---

# Réception active — 3 novembre 2026

Convergence unique : `codex/convergence-experience-20261102`, [PR285](https://github.com/paulhug/programme-sport/pull/285). Le mandat de direction continue du propriétaire est en tête de PROJECT-LAWS ; les sections antérieures ci-dessous sont historiques dans les points remplacés.

Candidate de banc figée : source16 `9df4092461a2496aa23cfeb12f6dea148ebe00b6`, SDK Samsung officiel et signature existante, [artefacts et recette](docs/evidence/candidate16-private-20261103/README.md). Qualification hôte :114cas uniques,110PASS+4SKIP, [preuves et limites](docs/evidence/mandate16-integrated-20261103/README.md). AppModel1/1 et Five8/8 physiques source12 restent acquis, reconnus par Claude CW070 ; ce verdict ne vaut pas visa final.

Le développement continue séparément de cette candidate : arrêt natif LiteRT0.16 reçu dans source17 `0c5639c3b833effb4ad19f27f505603a1b827236`, puis corrections de restauration, guidage et formulaires. L'interruption Windows et les WIP ont été consignés dans [le checkpoint](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6609215397) ; [reprise effective et préservation](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6609644952). Codex Test Local porte les essais S21+ ; Work ne les exécute pas. Le vrai visa final reste à recevoir.

---

# Convergence Experience #249 - 31 octobre 2026

[PR brouillon #249](https://github.com/paulhug/programme-sport/pull/249), branche `codex/experience-convergence-batch-20261031`, issue de #246 `e549c3b6`. Source compilée/testée `202c059d972d81082bc48b58e48aaac7368b14bb` ; suivi de workflow/proofs au HEAD final. Reçus sélectifs : #245 `f1875316`, #244 `d83c5da1`, #248 `fe9526ec`. Pas de copie massive des archives ; aucune branche source ni convergence/main modifiée.

**128 cas ciblés réussis, zéro échec/ignoré : 70 JVM, 58 Robolectric. Compilation Kotlin principale et AndroidTest réussie ; Lint zéro erreur (74 avertissements/7 hints), 120 tests du banc, gardes CI stricts.** Retour Copilote, cache remplaçable, clé Santé au jour civil et origine D-10 réunis. Contre-épreuve rouge du bilan : une série faite puis report/arrêt doit rester PARTIAL, avec résultats conservés ; corrigé et reçu aussi en parcours UI. Nouveaux états aux couleurs neutres existantes. D-14, Fermer/détail déplié, Paramètres unifiés et tutoiement de Claude conservés ; Jour/Studio inchangés.

**Natif non exécuté** : run 41147264127 échoué avant toute étape, sans runner ; aucun rejeu identique. **DEX/packaging non exécuté** : assemblage des APK internes refusé par le contrôle automatique, y compris après réexamen des garanties privées. Aucun contournement. Le job natif exige désormais un accord explicite avant application du label `native-fixtures-approved` ; label absent. [Reçu, preuves et reprise](docs/evidence/experience-convergence-batch-20261031/RECEPTION.md).

Nouveaux grands lots MiniMax/GLM non reçus ; réception ultérieure par delta sur cette candidate. Aucune APK livrée, Release, signature, clé, permission sensible, schéma, sauvegarde ou activation du Chemin modifié. Galaxy/TalkBack physiques non qualifiés. PHANTOM-02 et SEC-O2 ouverts ; aucune fusion autorisée. Historique ci-dessous conservé.

---

# Candidate croisée — Outdoor, MiniMax et GLM — 30 octobre 2026

PR brouillon [#243](https://github.com/paulhug/programme-sport/pull/243), issue de la centrale `21e629fe`, source combinée figée `1d8d3c152cc48a761240db81b50279e9d75745b6`. Réception par deltas publiés Outdoor `1e074e34`, MiniMax `731429d8`, GLM `4dc973e8` ; aucune branche source modifiée ni historique fusionné. Aucune réception de modifications locales non publiées.

**3 129 cas hôte distincts réussis, zéro échec ni ignoré** : six modules complets et 75 classes app-ui, dont 278 Robolectric. L'ancien échec de route partielle est résolu par le correctif MiniMax exact, avec budgets/refus conservés. L'oracle GLM inchangé a révélé un contre-exemple au recul de minuit de Goose Bay (2009) ; le repli historique conditionnel corrige la répartition mensuelle. Les faux positifs du garde d'import sont traités sans exemption générale. 119 tests du banc natif et 24 du garde d'import réussis. **Cinq parcours natifs API34/KVM réussis dès la première campagne combinée**, zéro échec/incomplet/ignoré. Lint passe avec zéro erreur après le complément uniquement unitaire `8459bcb9` (assertions conservées, main/AndroidTest inchangés). Candidate réceptionnable avec ces correctifs, sans autorisation de fusion. La réception native combinée et ses limites sont dans le [reçu](docs/evidence/cross-integration-20261030/RECEPTION.md).

Candidate technique, pas autorisation de fusion. Aucune APK utilisateur/Release, signature, clé, permission, schéma ou sécurité modifiés. Galaxy physique non testé ; PHANTOM-02 ouvert, SEC-O2 inchangée. Les sections antérieures ci-dessous restent des réceptions historiques liées à leurs propres sources.

---

# Outdoor — fiabilité GPS, caméra et raster — 30 octobre 2026

PR brouillon [#241](https://github.com/paulhug/programme-sport/pull/241), cible centrale #209, base `21e629feeecd71e37036f60b94690ab37b106e4e`. Production finale `175632e585542e5865b8ce546e92ec6de70429b0`, pilote/banc `2b344acaa2c79a8300cdc79ca8cc7e6d4169139b` ; commit documentaire portant le reçu = HEAD final, sans modification des sources qualifiées. Dix fichiers main modifiés/ajoutés, 1 366 identiques ; branche indépendante, C3/PR239 non importée et inchangée.

Causes reproduites réparées : fraîcheur/directives et validateurs du cache raster, prolongation indéfinie par hits, invalidation après conditionnel no-store, résultat annulé attribué au nouvel essai, 304 compté comme image, 408 perdu, choix explicite du mode libre oublié à reconnexion/restauration. Diagnostic volontaire existant enrichi, mesures consultation/service non confondues ; préparation de trace GeoJSON hors Main, publication gardée par identité du style. Aucun offset ou géométrie inventée, pas de changement de sélection GPS, densité/zoom, fournisseur, consentement ou algorithme de route.

22 nouveaux cas hôte. Réception hôte : **686/687 cas distincts réussis** (428 JVM réussis/un échec, 258 Robolectric réussis), zéro ignoré. Échec connectors de route partielle reproduit à l'identique sur la centrale isolée, conservé hors périmètre. 117 tests Python du banc et trois gardes CI passent. **Quatre parcours Android natifs réussissent sur la même source `2b344aca` (API34/KVM/GPU logiciel), zéro échec/incomplet/ignoré** : pixels raster/no-store, caméra libre/marqueur, annulation/reprise et injection LocationManager. Les preuves Android natives et mesures sont séparées dans le [reçu](docs/evidence/outdoor-gps-map-reliability-20261030/RECEPTION.md), avec [validation](docs/evidence/outdoor-gps-map-reliability-20261030/VALIDATION.json), contre-épreuves rouges, inventaire et limites.

**Galaxy physique NON TESTÉ.** L'écart historique ~200 m/rayon ~4 m n'est pas remesuré ; acquisition lente et attente de recentrage ne sont pas attribuées artificiellement au cache ou à la caméra. [Sept scénarios Galaxy observables](docs/evidence/outdoor-gps-map-reliability-20261030/RECETTE-GALAXY.md), sans export de localisation privée. Aucune APK utilisateur, Release, clé, signature, permission nouvelle ni fusion. C0/C3, P6, entraînements MiniMax, moteurs Grok et stockage sensible inchangés. PHANTOM-02 ouvert ; SEC-O2 inchangée.

---

# P6 — « Et si… » raccordé et qualifié — 30 octobre 2026

**Code qualifié f5d7c0064d4000f8b63b00ae37b44ef4a30821c3**, base reçue 9ae7b0b984a6a0432fc5ff32d46d32361fac8cb7. Complément de test d9bf39ae77243e61dcab6a5ad4b3e249b26b839a : production et AndroidTest identiques ; le HEAD de réception est le commit documentaire portant ce texte. Quinze fichiers main, dont trois nouveaux, 1 360 identiques à la base. LocalStore.kt, AssistantScreen.kt, lecteurs Santé, schémas, archives, chiffrement, permissions et signature inchangés.

Fil et Planning partagent la commande « Et si… », neuf choix typés compatibles avec les moteurs existants, trois lectures indépendantes, sources/causes/refus/inconnus, choix conservé à la navigation/recréation, calculs hors thread principal. Pas de nouvelle comparaison graphique ni de moteur reconstruit. Résultat périmé retiré, y compris lors d'une première émission tardive ou d'une modification pendant calcul ; cache privé borné, aucune persistance ou écriture/adoption P4. Annulation du noyau synchrone par rejet de publication et sérialisation, pas préemption interne.

Rouges démontrés corrigés : cible déplacée omise de l'empreinte de faits d'adoption ; même somme hebdomadaire sur d'autres jours faussement identique. Les jours validés sont exposés comme métadonnées, sans règle de prescription nouvelle. Budget/échéance visibles sans fausse barre, fuseau propre au bras, semaines absentes conservées dans l'axe. Tous les rouges de développement et les corrections de pilote sont conservés.

**94 cas hôte distincts réussis : 69 JVM, 25 Robolectric** (93 dans la CI f5d7c006 + un nouveau cas cinq ans au SHA d9bf39ae). **Une instrumentation native P6 réussie**, API34/KVM/ART/SQLCipher, clavier réel du formulaire, trois hypothèses, horizon 2 000 jours, Fil/Planning, texte 200 %, paysage/recréation, identité du journal puis invalidation après correction. 36 activités dans ce cas natif, pas cinq ans. Les autres AndroidTest sont compilés ; les huit anciennes instrumentations ne sont pas rejouées. Python : C0 82, C1 20, C5 preuves 26, protocoles 52, banc 110, tous verts, aucune simulation prise pour du matériel.

Banc JVM17 : 10 000 activités, 397,06 ms/une hypothèse, 551,81 ms/trois ; huit échantillons vide/36/2 000/10 000. Natif froid, 36 activités/horizon 2 000 jours/trois hypothèses : calcul+adaptateur+comparaisons 1 598 ms, demande→résultat observé 2 939 ms. Complément Robo cinq ans/2 000 activités : huit sélections des quatre échelles, même lecture, 11,47–61,03 ms avec synchronisation de test. Aucune mesure FPS, pic RAM ou objectif Galaxy atteints déduits. Douze captures de l'application rendue par Robolectric, synthétiques, 360dp clair/sombre/200 %, identifiées comme telles.

[Reçu, inventaire, empreintes, résultats et réserves](docs/evidence/p6-functional-20261030/RECEPTION.md) · [Validation non dupliquée](docs/evidence/p6-functional-20261030/VALIDATION.json) · [Recette Galaxy : lectures et écritures isolées](docs/evidence/p6-functional-20261030/RECETTE-PHYSIQUE.md). Campagne reçue : [41004870441](https://github.com/paulhug/programme-sport/actions/runs/41004870441). Aucune nouvelle APK utilisateur ; Debug privé de laboratoire identifié par SHA seulement.

C0/C1/C5 documentaires, 47 M4 PROPOSED, relation candidate, cinq M6 PROXY, runtime/dispatch false, adaptateurs NOT_IMPLEMENTED, **C2 fermé, C4 non ouvert**. Anciennes propositions et reçus intacts ; le propriétaire documentaire du simulateur reste historique, son delta P6 est scellé séparément sans transfert de qualification. Aucun programme préfabriqué, nouvelle clé manuelle, Release, merge main ou modification des branches sources. PHANTOM-02 ouvert, SEC-O2 inchangée. Galaxy/TalkBack réel/fournisseurs propriétaires/FPS/pic RAM et kill de processus restent non qualifiés. L'adoption n'est pas proposée dans ce panneau ; aucun arbitrage Claude nouveau requis pour le fonctionnement livré. L'ancienne question P5 Santé seule et les admissions du Chemin restent réservées à Claude.

---

# P5 — Santé et engagements raccordés — 30 octobre 2026

**Code qualifié `ee9e1ccb0af04599081319e18e4fcdd3c7a2345c`**, base reçue `1c5c8d429a2cf3338a528d8d8c6e7c2735119e45`. Onze fichiers main modifiés, 1 361 identiques ; aucune modification de production depuis `a634ee96`. LocalStore.kt et AssistantScreen.kt inchangés. La bande Santé lit la période civile sélectionnée des quatre échelles, avec les moteurs et projections chiffrés existants ; sommeil, repos, pas et VFC interprétable, sources séparées, inconnus distincts de zéro. Invalidation sur mutations validées, exclusions, consentement local et cycle de vie de l’archive ; aucune ouverture passive sans autorisation locale.

Lecture indépendante des engagements déclarés jusqu’à 1 096 jours, bornée à 32 actifs/1 024 exceptions ; refus entier au dépassement, aucune proposition Coach prolongée ni écriture du journal. Dates effectives des cours déplacés corrigées ; exceptions, échéances et DST restent au moteur. Une courte durée de sommeil exposait un axe négatif : correction de la marge graphique seulement, originaux et formateur préservés.

**68 hôte réussis (37 JVM/31 Robolectric), 78 contrats C0, 108 simulations du banc et 1/1 parcours natif P5 API34/KVM réussi**, au SHA ci-dessus. Trois invocations natives rouges conservées : deux sur l’axe, une sur le pilote Compose corrigé sans retirer d’assertion. Les huit anciennes instrumentations ne sont pas rejouées. AndroidTest compilés, simulation et exécution native distingués ; aucune qualification Galaxy/TalkBack réel déduite.

Santé hôte, 1 827 jours/deux sources : 3 412 ms initiale, 406 ms chaude, 1 441 ms nouvelle instance de lecteur, sans relecture de chunks sources. Préparation des 2 000 événements : 45,373 ms ; scènes jours/semaines/mois/années : 128,880/46,028/33,878/30,947 ms. Framework SQLite/HotSpot seulement, aucun pourcentage comparant sept jours à cinq ans ni reprise du benchmark million de points comme preuve actuelle. Les temps natifs de lecture par phase ne sont pas exportés ; le temps total du cas comprend sa préparation. Pic RAM et cibles S21+ non mesurés.

**Limite conservée pour Claude :** l’étendue navigable reste liée aux faits sportifs et au passé minimal existant ; une archive Santé antérieure seule ne l’étend pas. La bande sait lire cinq ans et toutes les périodes sélectionnables, avec un journal sportif de cinq ans testé. La question d’une étendue Santé seule et de son expression avec le héros de journal vide est isolée, sans changer la définition des faits. Ce reçu ne clôt pas les autres capacités P6/performance physique du relais CW-UX27-005.

C0/C1/C5 documentaires, M4 PROPOSED, cinq M6 PROXY, relation candidate, runtime/dispatch false, adaptateurs NOT_IMPLEMENTED, **C2 fermé**. Aucun programme préfabriqué, schéma, format d’archive, KDF, permission, paramètre de signature, Release, APK utilisateur ou fusion main. Archives indépendantes ; PHANTOM-02 ouvert et SEC-O2 inchangée. Branches sources préservées ; Claude `ab208a6a` revérifié.

[Reçu, sources, empreintes, mesures et limites](docs/evidence/p5-continuity-20261029/RECEPTION.md) · [Recette physique P5 : lectures et écritures isolées](docs/evidence/p5-continuity-20261029/RECETTE-PHYSIQUE.md). Le commit portant ce reçu est le HEAD documentaire final, sans modification du code qualifié.

---

# Santé dense et C5 reçus — 29 octobre 2026

**Code qualifié `22eb37a5082c2a02afc4240d0747f24bfcdbfa82`**, base reçue `7e16754f`. Parcours numérique sans preuves d’affichage par point, ordre de pages demandé, empreinte canonique en flux et suppression de lectures/conversions répétées. Douze chemins runtime changés (onze modifiés/un profil opt-in ajouté), 1 360 main identiques ; LocalStore.kt et AssistantScreen.kt inchangés. Originaux, deux sources, précision, consentements, corrections, curseurs et limites préservés ; aucun schéma/format/KDF/permission/paramètre de signature modifié.

SQLCipher/ART API34/KVM, même runner et pilote, 1 095 600 points : **première lecture 38463 → 27463 ms (−28.6 %)**. Objectif −30 % non atteint ; dette initiale reste ouverte. Médiane des trois reconstructions 34834 → 24778 ms, distincte de la première lecture. Ingestion/confirmation, génération synthétique comprise : 192816 → 191663 ms ; pas une mesure isolée d’IO. Les anciennes paires restent historiques, sans comparaison causale entre runners.

**172 cas hôte réussis (138 JVM/34 Robolectric), 281 Python, deux natifs témoins et six natifs courants réussis**, zéro échec/erreur/ignoré dans la campagne reçue. Les échecs antérieurs et prototypes retirés restent archivés. Recréation, vrai clavier/200 %/rotation/Retour/P4, journal et retour Santé reçus au même SHA. Compilation AndroidTest distinguée des exécutions ; aucun APK utilisateur livré.

#238 `2bfdcee8a0522ccd9ccb3bf8516f326178372eaa` reçu : 58 ajouts exacts, 33 fiches, trois dossiers, 18 lacunes (0 résolue/8 réduites/10 bloquantes), 66 ancres, **CANDIDATE / NON QUALIFIÉE**. #237/row séparés ; C0/C1 documentaires, 47 M4 PROPOSED, relation candidate, cinq M6 PROXY, runtime/dispatch false, adaptateurs NOT_IMPLEMENTED, **C2 fermé**. Claude conserve l’admission des méthodes et les décisions M4/C5P-D-01 à D-04.

PHANTOM-02 ouvert sans reproduction causale, SEC-O2 inchangée. Galaxy/TalkBack réel/SDK Samsung et restauration SQLCipher physique non qualifiés par ces six cas ; archives indépendantes. [Reçu, mesures, inventaire, empreintes et reproduction](docs/evidence/health-performance-c5-20261029/RECEPTION.md). [Recette Galaxy : lectures et écritures isolées](docs/evidence/functional-convergence-20261029/RECETTE-GALAXY.md). Aucun merge main, Release, nouvelle clé manuelle ou modification des branches sources.

Le commit portant ce reçu est le HEAD documentaire final ; il ne change pas le code qualifié ci-dessus. Les reçus suivants gardent leurs anciens SHA et limites, y compris les anciens statuts « #238 non reçue » désormais remplacés.

---

# Convergence fonctionnelle reçue — 29 octobre 2026

Code `45c9dee648bf89d3fb71b26353718d7caf405830`, base `95cfb4d3`. Deux corrections démontrées : RESET_STEP publie PARTIAL/ABANDONED sans ressusciter CANCELLED ; le retour à la source Santé survit à la longue conversation. 1 369 des 1 371 fichiers runtime identiques à la base, aucun build Android/schéma/chiffrement/permission modifié.

60 cas Robolectric UI, huit data-local, 52 moteur et quatre contrats JVM reçus ; 37 cas CI sous-ensemble, C0/C1/C5 verts. Natif : trois parcours reçus au SHA 42131640, puis deux reprises Santé réussies au SHA 45c9dee6. Sept invocations, deux échecs initiaux conservés ; aucun passage renommé au nouveau binaire. [Reçu complet et empreintes](docs/evidence/functional-convergence-20261029/RECEPTION.md).

SQLCipher : 1 095 600 points exacts, première agrégation 34 841 ms, chaude 19 ms, réouverture 2 759 ms ; dette initiale toujours ouverte, aucune accélération revendiquée. PHANTOM-02 non reproduit et ouvert, SEC-O2 inchangée. Galaxy/TalkBack réel/Samsung/Gemma non qualifiés ; [procédure physique séparant lectures et écritures](docs/evidence/functional-convergence-20261029/RECETTE-GALAXY.md).

C0/C1/C5 documentaires préservés, #237/#238 non reçues, M4 PROPOSED, M6 PROXY, runtime/dispatch false, adaptateurs NOT_IMPLEMENTED, **C2 fermé**. Aucun APK utilisateur, nouvelle clé manuelle, Release ou fusion main. Le commit de ce reçu est le HEAD documentaire final ; le code qualifié reste épinglé ci-dessus.

---

# Convergence #209 — C5 candidat reçu, 29 octobre 2026

Base `70d70d494f3f51ae64fab1155ff69f67597ba556`. C5 #236 `64fc1b4b` reçu après revue indépendante sur #227 `858c50b7` : **CANDIDATE / NON QUALIFIÉE**, huit dossiers de recherche, aucun moteur opérationnel. 24 tests C5 et 74 fixtures négatives reproduits ; C0/C1/M6 restent verts. Formulation d’équivalence scientifique restreinte et trois titres bibliographiques corrigés ; conditions C0 complètes jointes au contrôle sans réécrire les instantanés épinglés.

Les 19 archétypes #230 restent des instantanés candidats au SHA `f15076f2`. Les trois fichiers de #237 `e2c318a6` sont examinés mais non reçus ; `modality=row` et réépinglage attendent Claude. Tous les fichiers runtime/build Android sont identiques à 70d70d49 ; aucune APK ni qualification native nouvelle. C0/C1 antérieurs préservés, M4 PROPOSED, soutiens M6 PROXY, runtime/dispatch false, adaptateurs NOT_IMPLEMENTED, **C2 fermé**.

[Reçu C5, empreintes, tests, revue scientifique et décisions Claude](docs/evidence/c5-reception-20261029/RECEPTION.md). Le commit portant ce reçu est le HEAD de réception, publié sur #209. Les reçus précédents ci-dessous gardent leur SHA et leurs limites.

---

# Convergence #209 — C1 candidat et audit technique M6, 29 octobre 2026

Base `113079b5ad381051a399ffa9f5827168daf31aef`. C1 #225 `e917de9b` + seul delta empilé #235 `02a564a8` reçus sélectivement, **CANDIDAT NON APPROUVÉ**. Corpus 200/40 et 583 exigences inchangés/unregistered ; 27 ALIGNE et 35 A_REVOIR sont des annotations candidates, pas des décisions. C0 #226 reste identique, 47 périmètres et une relation PROPOSED, cinq soutiens PROXY.

Banc de sceaux corrigé sur contre-épreuves : tuple cible contrôlé avant adaptation, rôle futur sans contrat refusé, self-test compatible avec C0 présent. Raccord de ressources JVM de #225 reçu seulement pour les tests. Aucun runtime Android ou moteur changé, aucune APK nouvelle. Runtime/dispatch false, adaptateurs NOT_IMPLEMENTED, **C2 fermé**.

[Réception, 12 preuves M6 nommées, empreintes, tests et questions Claude](docs/evidence/c1-m6-reception-20261029/RECEPTION.md). Les preuves techniques restent distinctes de l’approbation ontologique et n’entrent pas automatiquement dans technical_qualifications. Les résultats antérieurs ci-dessous restent historiques avec leurs propres limites.

---

# Convergence #209 — réception C0 M1–M6 et fiabilité des restaurations, 29 octobre 2026

Base de réception `9592afcb5ed125e94dd8a72c5a078764586968d3`. Sources sélectives : #226 `4b9a99442e4a4a98406ca097a882d9b85ac0419f` et #234 `b84738e372ca1f64a667f64a17612f98c031dd11`. Le HEAD final est celui du commit portant ce reçu, vérifiable sur la PR #209.

C0 est intégré comme données/outillage documentaires : 42 capacités, six familles, inventaires exhaustifs, 47 périmètres et une relation candidate **PROPOSED**. Cinq soutiens restent PROXY. Runtime/dispatch false, adaptateurs NOT_IMPLEMENTED. **C2 fermé** ; C1 demeure propriété de GrokBot, sans réécriture de corpus. Claude doit relire les périmètres et leur relation avant toute approbation.

Sauvegarde : seuls les cinq fichiers #234 sont reçus, plus deux contre-épreuves de nettoyage au niveau SQLite. Aucun format, KDF, clé, permission ou schéma changé. Sport, Santé et Outdoor restent trois archives distinctes. Les preuves historiques C0 sur d573d71a ne qualifient pas cette convergence ; sa frontière est réévaluée contre 9592afcb.

[Reçu courant, fichiers, tests et réserves](docs/evidence/convergence-c0-backup-20261029/RECEPTION.md). Pas de nouvelle APK. L’APK historique ci-dessous reste la preuve de son propre code ; elle ne contient pas le nouveau correctif de restauration. Aucun appareil ADB ni /dev/kvm local : pas de nouvelle qualification native, SQLCipher ou Galaxy revendiquée. Les résultats hôte et les qualifications historiques restent séparés.

Prochaine action : revue Claude M4 et raccord sémantique C1 par GrokBot ; qualification physique future des restaurations sur un journal de test, avec une construction contenant le correctif lorsqu’elle sera autorisée.

---

# Candidate Android — clavier du Copilote reçu, 28 octobre 2026

Reprise de #209 depuis d573d71a, sans repartir de main. **Source qualifiée : 6baeba765b9a4a2193d61cd1f967ad2f74bad3b7** ; production corrigée à f8d7a23d, deltas suivants limités au banc et aux fixtures. La longue réponse et le brouillon restent intégraux ; le fil garde sa place avec le vrai clavier, y compris en paysage à 200 % et après recréation. Le défilement attend le placement de sa liste et les ancres restent celles des vrais tours.

**33 tests CI ciblés réussis, 102 contrôles du banc réussis, deux parcours natifs API 34/KVM réussis (2/2, zéro échec, zéro ignoré)** : clavier/P4 puis retour contextuel isolé. Saisie/envoi restent entièrement au-dessus du clavier ; le premier Retour le ferme sans perdre le brouillon, le second retrouve la revue et sa section. Reçu P4, ouverture, démarrage et clôture gardent la même activité sans performance inventée. Les 4 268 contrôles historiques ne sont pas relancés ; les seize autres modules restent identiques à D.

[APK exacte, SHA-256, mesures et preuves](docs/evidence/candidate-20261028/COPILOT-IME.md) · [recette Galaxy : lectures et écritures séparées](docs/evidence/candidate-20261028/RECETTE-PHYSIQUE.md). Galaxy et service TalkBack physique ne sont pas attestés par l’arbre Android ; GPS réel, poids Gemma, SDK Samsung officiel, voix et vibrations restent séparés.

La réception sélective #222 et le delta qualifié #223 sont conservés : onze guides admis et cinq candidats hors registres. Les décisions Claude #228 sont préservées ; C0 reste isolé et non activé, C2 n’est pas commencé. Aucun programme préfabriqué ajouté, changement sensible ou fusion main. Les états ci-dessous sont historiques lorsqu’ils sont remplacés par ce reçu, notamment l’ancien statut de #223.

---

# Convergence suivante — revue riche et P0 #222, 28 octobre 2026

Reprise de #209 à `8e122b03`, sans repartir de main. Réception sélective des sept fichiers #222 ; revue commune Jour/Planning/Copilote/orbe, sources et apprentissages, prescriptions, aperçu et confirmation P4 existants. Retrait des anciennes propositions pendant recalcul et de l'aperçu P4 préparé après correction du journal. Aucun nouveau moteur ni changement sensible.

[Portée, qualification et limites de ce lot](docs/evidence/candidate-20261028/WEEK-REVIEW-CANDIDATE.md) · [procédure Galaxy](docs/evidence/candidate-20261028/RECETTE-PHYSIQUE.md). HEAD, tests finaux, recette KVM et nouvel APK dans le reçu courant de la PR #209. La PR #223 reste non promue : son reçu fournisseur contient encore un échec et un ignoré. Aucun test Galaxy physique revendiqué.

Les preuves ci-dessous sont historiques lorsqu'elles précèdent ce lot.

---

# Convergence centrale — candidate reçue par parcours, 28 octobre 2026

PR brouillon [#209](https://github.com/paulhug/programme-sport/pull/209), branche `codex/integration-experience-190-20261027` ; cible `integration/experience-2027@b940c1b9286a8ce3b9667a289b9efb0685ab4c86`. Claude `9e118f188d91b67e30a3d5c1f2bf785ef6e720ca`, inchangé et revérifié.

- **Produit :** `9c22eb238c1b6f8767d3581edc170373c8a02927`. **Source APK/recette :** `80867250b4371d5393ff45cc2bd60c5fe02c9ead`, mêmes sources main/debug/Gradle ; le checkpoint suivant ne publie que preuves et relais.
- **[APK Debug interne](https://github.com/paulhug/programme-sport/actions/runs/40665573803/artifacts/12807176103)** : SHA-256 `83769fd5540acb2de058009d8d19c7c1a14f38343098ef01f2c0573117ed1d46`. Run `40665573803` vert, build strict 14 min 7, notification Android reçue. Pas de Preview/Release ni installation physique.
- **Raccords :** deltas #219/#220/#221, revue/adoption/disponibilités via catalogue partagé UI/Copilote et P4 ; activité prévue datée → aperçu → runtime → même identité au bilan. Records P8, Fil/Demain/widget cohérents ; cache complet et tombstones d'annulation réparés. Atlas/P8 antérieurs, pause/reprise #214, onze guides et restauration préservés.
- **Correctif produit avéré :** 45 actions d'accessibilité pour une limite Android de 32 ; groupes accessibles sans cible retirée. Dix tests verts et parcours Android complet reçu. Les derniers raccords ne changent que les fixtures et le contrôle disque du runner.
- **Tests :** complet `740` : engine 1930 et data 36 verts, Experience 454 avec 1 échec, app-ui 1657 avec 3 échecs. Corrections ciblées : 20 app-ui puis 456 Experience verts ; 10 explorateur verts, AndroidTest strict compilé, 95 harnais verts. Pas de campagne app-ui complète verte au dernier SHA revendiquée.
- **Android :** 11 lignes de réception sur plusieurs passages ciblés, pas une campagne globale unique : semaine/P4, séance, Records/Corps, 29 captures, carte, notification réelle, widgets/partage/confidentialité, restauration et Outdoor (15 exécutions/14 méthodes).
- **Limites :** présentation riche hebdomadaire non reçue, Wear contractuel, ancienne semaine restaurable seulement via undo du reçu sous conditions. Aucun téléphone accessible ; pas de mesure Galaxy/GPS/Gemma/Samsung officiel/voix/TalkBack physique. La vue 24 montre l'attente de figure, pas une preuve de fidélité ; densité 200 % à revoir avec Claude.
- **Suite :** recette physique avec l'APK exact et procédure ci-dessous quand un appareil autorisé sera accessible ; retour Claude sur l'UX. Aucune nouvelle campagne sur code inchangé, signature, permission sensible, modification de schéma/sauvegarde/chiffrement, fusion main ou Release.

[Résultats et réserves](docs/evidence/candidate-20261028/CANDIDATE-20261028.md) · [Reçus consolidés](docs/evidence/candidate-20261028/native-received-scopes.json) · [Contrat P4 hebdomadaire](docs/contracts/WEEK-ACTIONS-RECEPTION-20261028.md) · [Recette physique non exécutée](docs/evidence/candidate-20261028/RECETTE-PHYSIQUE.md).

---

Les états ci-dessous sont historiques lorsqu'ils sont remplacés par ce checkpoint.

# Refonte « instrument vivant » — 26 octobre 2026

Le propriétaire a donné carte blanche totale sur l'expérience. Les gels d'écran et les directives de présentation antérieurs ne s'appliquent plus. Les données, les garanties, la sécurité et le format de sauvegarde restent intacts.

- **Branche :** `claude/ux-entrainement-20261026`.
- **PR brouillon :** paulhug/programme-sport#165.
- **Direction de l'expérience :** [EXPERIENCE-FUTUR-2026](docs/EXPERIENCE-FUTUR-2026.md), qui décrit le Corps vivant, l'arène, le métronome, la signature, l'orbe et les règles de vérité.
- **Relais Work :** CW-UX27-001 à CW-UX27-009.
- **Absence de Claude jusqu'au vendredi 30/10, 21 h :** état de GitHub, écarts, ordre des travaux, organisation et délégations (Copilot #202, #203, #204 ; tâches pour Jules) dans [RAPPORT-CLAUDE-ABSENCE-20261027](docs/RAPPORT-CLAUDE-ABSENCE-20261027.md).
- **P10, Chapitres, Galerie et Coup d'œil (27/10) :** dans Jour, onglet « Chapitres » : l'histoire en années et en mois composée depuis le journal (moments réels, périodes significatives, souvenirs « Ce jour-là », corps estimé, signatures), la galerie des signatures et l'aperçu exact du widget ; partage en texte sans corps ni santé ([CHAPITRES-GALERIE-COUP-D-OEIL-P10](docs/CHAPITRES-GALERIE-COUP-D-OEIL-P10.md)) ; widget, notification et partage en image : contrats CW-UX27-008.
- **P7, Corps numérique (27/10) :** quatre couches de natures distinctes, le temps comme dimension, l'histoire d'une région avec retour ; formes de P4 (actions), P6 (avenirs comparés) et Atlas (ruban) prêtes à intégrer ([CORPS-NUMERIQUE-P7-ET-SURFACES](docs/CORPS-NUMERIQUE-P7-ET-SURFACES.md)) ; contrats CW-UX27-007.
- **P1/P2, intelligence incarnée (27/10) :** appui long « Demander » sur tout objet, cartes vivantes, brief du matin, orbe incarné, avenirs du Fil ([INTELLIGENCE-INCARNEE-P1-P2](docs/INTELLIGENCE-INCARNEE-P1-P2.md)) ; contrats Codex dans CW-UX27-006.
- **P5, Fil du temps (27/10) :** livré, dans Jour, onglet « Le Fil » ([FIL-DU-TEMPS-P5](docs/FIL-DU-TEMPS-P5.md)). Les capacités demandées à Codex sont dans CW-UX27-005.
- **Bible de direction, à suivre en l'absence de Claude :** [DIRECTION-CLAUDE](docs/DIRECTION-CLAUDE.md) (vision, valeurs exactes de la direction artistique, composants, grille de réception, répartition des chantiers, besoins, réserves).
- **Plans et lots P0 à P10 :** [PLANS-INSTRUMENT-VIVANT](docs/PLANS-INSTRUMENT-VIVANT.md) ; répartition dans paulhug/programme-sport#166.
- **Avant reprise :** vérifier le HEAD distant.

---

# Convergence graphique — réception Codex, 25 octobre 2026

Branche `claude/ux-refonte-20261025`. Parent vérifié `55dae6ec8ce907bd009217f1ec204825d05a0d21`. Le SHA final est le commit portant ce HANDOFF et le reçu ci-dessous ; vérifier le HEAD distant avant reprise. Claude reste directeur principal, ChatGPT assure coordination/suppléance, Codex intègre Android.

Moteur Code `3afb1a907a7d1bfe43c570e436696621cd2c89bf` reçu sélectivement ; modèles GrokBot `26e1fac657119e4b1b5fc8146aa7a0e7584f6c25` reçus sans fusion générale. Deux guides réellement admis : row et RDL ; sept guides complets au total. Six modèles restent candidats isolés, deux machines bloquées. Treize démos Code non admises. Hip90 différé après comparaison visuelle réelle. Toutes les postures antérieures et leurs verrous sont conservés.

Compilation Android standard stricte réussie, 83 tests distincts ciblés réussis (dont 8 Android), 1 486 empreintes historiques et 72 rendus L-CL-36 identiques. 214 images natives Canvas/CPU Skia. Les 97 preuves v3 restent applicables aux sources protégées identiques, sans nouvelle campagne. Un raccord manquant des lectures 3D row/RDL a été corrigé, assertion conservée.

**Verdict : dépendance Galaxy ou propriétaire.** Sources prêtes pour qualification finale, pas d’APK installable nouvelle. SDK Samsung authentique non transportable localement (connecteur binaire/CLI Forbidden). Workflow historique inchangé : son gate complet autorise seulement l’ancienne branche Codex et exige le même SHA pour workflow/source ; il refuse donc actuellement la branche de refonte. Ne pas dispatcher ni signer sans décision/autorisation portant sur la candidate ; ne pas déplacer une autre branche. Aucun nouveau visa Claude revendiqué.

[Réception, preuves, candidats et gestes Galaxy](docs/evidence/graphics-convergence-20261026/RECEPTION.md) · [Préparation qualification et blocage exact](docs/evidence/graphics-convergence-20261026/QUALIFICATION.md).

---

## Historique conservé — mandat précédent

# Experience v3 — carte, Santé durable, parcours UX

Branche : `claude/ux-refonte-20261025`. Base du mandat courant : `edf4984559a75f24c8087eb3e5721f340460ee60`. Le HEAD publié portant ce fichier est la convergence ; le vérifier à distance avant reprise.

Claude reste directeur principal. ChatGPT coordonne pendant son indisponibilité. Codex est responsable de l’implémentation et de l’intégration Android. Référence prioritaire : [MAITRE-D-OEUVRE](docs/MAITRE-D-OEUVRE-20261025.md), complétée par le mandat du coordinateur reçu dans cette session.

## Mandat courant et reprise

Trois lots autorisés : Grok/carte diagnosticable → Santé longue dans le worker existant → UX générale. Codex seul édite HANDOFF et le registre des relais. Aujourd’hui reste référence de qualité. Pas de nouvelle permission, service, schéma, clé, secret, SEC-O2, APK utilisateur ni Release. APK local d’essai seulement autorisé après le lot 3 ; ne pas créer de clé.

Lot 1 reçu : Grok `6de19da8` par `f0f0ef88`, puis relevé en mémoire des réponses de tuiles (fournisseur, vrai code HTTP, taille, réseau/file, compteurs), refus OSM et choix IGN explicite, état visible sur la carte principale, mètres de refus vélo conservés jusqu’à l’écran. Compilation et 52 tests ciblés réussis. Plafond OSM 2 conservé : test de six réponses simulées confirme le plafond et sépare file/réseau, mais n’établit pas la cause Galaxy. [Preuves](docs/evidence/experience-v3-20261026/LOT1.json).

Lot 2 reçu : historique Health Connect confirmé confié au worker existant sous les accords déjà donnés ; compilation standard et 28 tests ciblés réussis. [Réception et limites](docs/evidence/experience-v3-20261026/LOT2.md). Samsung reste au premier plan faute de SDK authentique qualifiable ici ; aucun nouveau droit supposé. Lot 3 reçu : consignes des neuf croquis, recalcul du planning dérivé, barre accessible en grand texte et retour Santé/Progrès ; compilation et neuf tests UX ciblés réussis. [Réception UX](docs/evidence/experience-v3-20261026/LOT3.md). Mandat terminé : relais Grok parcours longs `d70dbad8` reçu sélectivement par `33f0ac5b`, 33 tests ciblés et compilation réussis. [Réception finale](docs/evidence/experience-v3-20261026/RECEPTION.md) : 97 cas distincts au total, aucun APK, pas de qualification Galaxy. Le code de production qualifié est `33f0ac5b9e7a28a3463f96b17f0c2f19a6843812` ; le commit de réception suivant ne change que le test UI et les preuves. Réceptions futures Code/GrokBot et Grok uniquement après signalement et lecture sélective ; ne pas les attendre.

## Reçu et raccordé

- Code : inventaire `8b5b7bcc`, Assistant `dda45199`, moteur de figures `77db4312`, relais `1b3df148`.
- Grok : seul écart restant `1bd6dff7` (boucles et échecs). Chargement/tuiles/navigation précédents préservés.
- GrokBot : `10bfdef3` L-CL-34 admis, `8c155673` L-CL-35 reçu comme ressources candidates.
- Assistant : engagements courants du journal Sport ; budget de tour transmis au processus LiteRT et borné par le profil. Lectures en lecture seule et consentement existant conservés.
- Boucles : code d’échec jusqu’à l’interface, motif conservé, réessai sans fausse route.
- Figures : deux nouvelles fiches réellement accessibles sans ancienne planche ; commandes existantes conservées ; vue issue de la posture ; 1 486 empreintes historiques inchangées.

Réception précédente `125d807` : compilation Android et **202 cas ciblés distincts reçus**, zéro échec/erreur/ignoré au terme de la réception. Pas de campagne générale ni de workflow. [Preuves, limites et recette](docs/evidence/convergence-20261025/RECEPTION.md) ; [registre de relais](docs/contracts/CLAUDE-WORK-RELAYS.md).

Réception L-CL-36 : **compilation Android et 46 tests ciblés distincts réussis** ; neuf fiches en clair/sombre, 18 captures Android, 72 rendus source vérifiés et 1 486 empreintes historiques préservées. [Reçu et limites](docs/evidence/lcl36-reception-20261025/RECEPTION.md).

## Suite réalisable et limites

- L-CL-35 : dix guides JSON sans moteurs de mouvement ; ne pas les admettre dans `Guides.IDS` / `GuideThumbnails.CHOICES` tant que les démonstrations complètes manquent. Les cinq guides existants restent reçus.
- L-CL-36 : source `6057f723`, neuf postures raccordées et quatre LEGACY remplacées. Chaîne d’admission stricte, étapes issues des postures et notes/limites visibles dans les fiches. [Réception et treize limites restantes](docs/evidence/lcl36-reception-20261025/RECEPTION.md).
- GPS dans l’Assistant : conserver le filtre existant ; séparer les consentements Outdoor/Santé reste une décision de confidentialité propriétaire.
- Samsung : AAR local vide, transport privé absent ; aucune compilation de variante Samsung ni faux SDK. Gemma réel, rendu natif/GPS et recette Galaxy non qualifiés.

Aujourd’hui, données, schéma, sauvegardes et SEC-O2 inchangés. Aucun nouvel APK, clé, signature, secret, permission, Release ou citation dans cette réception. La Preview historique run 102 ne qualifie pas cette refonte. Aucune fusion main ni écriture sur les branches sources.

[Historique complet avant cette réception, conservé à c5ed23b3](https://github.com/paulhug/programme-sport/blob/c5ed23b3dbccd6126669207ae9ffd54329c994c8/HANDOFF.md).

## Convergence Experience et P4 — PR #181, 27 octobre 2026

Branche `codex/experience-convergence-p4-20261027`, base Claude `23123626`. Réceptions propres #171/#177/#164/#160/#175/#176 et candidats #162/#173/#178 ; corrections #163/#172 conservées hors admission. Deux opérations P4 : pause d’objectif et annulation d’activité planifiée, avec aperçu partagé, permis unique, transaction canonique, reçu et annulation contrôlée. Santé pluriannuelle et retours à la mesure conservés ; P6/Atlas raccordés aux lectures existantes. Sources et verdict : `docs/evidence/convergence-p4-20261027/`. Pas de signature, installation, Release ni fusion générale. La recette Galaxy reste distincte de la qualification hôte.


## Checkpoint Santé dense / C5 — 29 octobre 2026

Optimisation numérique des projections et canonisation source à identité inchangée ; réception exacte de #238 candidate documentaire. [Implémentation et protocole comparatif](docs/evidence/health-performance-c5-20261029/IMPLEMENTATION.md). Qualification native comparative requise avant clôture ; les anciens résultats ne sont pas renommés. C2 fermé, M4 PROPOSED, PHANTOM-02 ouvert et SEC-O2 inchangé.

</details>
