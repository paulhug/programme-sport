# File de réception — convergence bêta Android

Ce registre complète les 72 décisions CV et conserve tout le périmètre prévu. Un moteur disponible au laboratoire n'est pas déclaré accessible dans Android. Les ports en cours chez Planning, Grokmistral et Grok ne sont pas redéveloppés en parallèle. Le premier arbre commun est déjà réel : #107 + Oki + #108 + #109, puis SportNames Claude.

## Déjà réunis dans la branche commune

| Lot | Source exacte | Moteur / parcours réel | Qualification du nouvel arbre |
|---|---|---|---|
| Sport 48–54, G50–G55 et contenus historiques | #106 `82461af4a587ba1b3bebe72b944c81dd36d7b124` | `SessionChangeSheet` → moteur/aperçu → séance/journal ; `SportPlanningScreen` → engagements ; `RoutePlanner`/runtime de guidage et enregistrement | Non vérifiée. Les preuves historiques restent liées aux SHA sources. Aucune capacité CV restante présumée achevée. |
| Première évaluation | #107 `8eab4968ee14b1dfc4b4ce64618a8166c06fe003` | Programmes → Tractions → `FirstPullupAssessment` → séance → bilan/référence → test/Programmes | Correctifs source qualifiés par Oki, assemblage à recevoir. |
| Correctifs planning | #110, code `fab9b455801a71544ed5b6a68a086190e4395177`, reçu `9f43bf42c1a8feaa30fcc9ee997fec22ed09709e` | Reçu/annulation conservés après recalcul, feuille réellement défilante | Compilé/testé chez Oki sur fab9b455 ; pas sur le HEAD commun. |
| Correctifs tractions | #111, code `7bdf63735a20fc6a406766b03f0d8549d5effe4e`, reçu `614da4bd83ee3f585572ab5fb8cce1cfedfb7250` | Attente de publication réelle et refus des commandes périmées, assertions précises | Compilé/testé chez Oki sur 7bdf6373 (dont 40/40 parcours répétés) ; pas sur le HEAD commun. |
| Santé v2 | #108 `3e701cc75116fc841e4e5fb6abc93ec0b74e0bf7` | Health Connect et Samsung → lectures/confirmations → archive unique + registre exact | 34 contre-épreuves autonomes exécutées ici sur assemblage ; Android/SDK/SQLite à qualifier. |
| Fuseau Outdoor | #109 `5924b2541b691af942d1c4eb76c04df6a5c5c48c` | Départ → trace persistée → journal → mêmes dates sur fiche/calendrier | 43 contre-épreuves autonomes exécutées ici ; sérialiseurs/archives complètes/Android à qualifier. |
| SportNames Claude | source `06429c102fd6bdb6b5a6006a5b8e03494275b7ee`, réception `74c4b8c75af20abcf0ee789b57ed03e2f4d8bb47` | Journal/fiche, Outdoor, Aujourd'hui, Progrès, sélection de séance et recherches | Deux méthodes via adaptateur autonome et quatre contrôles purs réussis ; deux cas Robolectric écrits, non exécutés. |

Aucun de ces lots n'est déclaré prêt pour recette Galaxy. JVM Gradle, Robolectric et instrumentation ne sont pas confondus avec les bancs autonomes.

## Ports externes attendus — prêts à recevoir sans attendre les autres

HEAD laboratoire revérifiés le 19/10/2026, dépôt `paulhug/programme-sport-lab`. Relevé actualisé : port Sport #113 f74c57624b0dff13816985e65a51851cdcc2a7a8 reçu sélectivement ; Outdoor c2679c898fe0caa3563844973057ae82cf2649ac examiné, raccord écran/multipartie encore chez Grok ; port Planning encore attendu. L'absence de port produit vérifiable est un **état de file**, pas une exclusion de la bêta.

| Réception / propriétaire | Livraison laboratoire | Contrat réel | Point de raccord et garanties à contrôler |
|---|---|---|---|
| Planning : jours privilégiés | #29 `3c0bea3f730603d002bed63be39de3f4027b30aa` | `docs/contracts/SPORTPLANNER-JOURS-PRIVILEGIES-PORTAGE-ANDROID.md` | `SportPlanner`, `CoachRecovery`, binding de planning ; préférence seulement sur historique admis, jamais contrainte inventée. Dans l'arbre courant, `preferredDays` est encore vide : ne pas déclarer cette capacité reçue. |
| Planning : budgets hebdomadaires | #31 `463ac5df0bc052d2c794cba7483c261fe885c80e` | `docs/contracts/SPORTPLANNER-BUDGETS-HEBDO-RELAIS-CODEX.md` | `SportDirector.overview`, `SportPlanningBinding`, saisie facultative si prévue ; null = historique, jour civil réel, jamais au-delà du budget. Aucun nouveau format persisté à inventer lors de réception. |
| Planning : exceptions contradictoires | #33 `353d31a01d913907201d0c27c2dd5d4e64a47c5c` | `docs/contracts/SPORTPLANNER-EXCEPTIONS-CONTRADICTOIRES-RECEPTION-CODEX.md` | `Plan.contradictions` calculé ; ne choisir aucune volonté, bloquer origine et toutes cibles. Conserver aussi le refus de doublons de `SportJournalValidation` et les gardes DST. |
| Grokmistral : objectifs de course libres | #24 `e6723468d2a4f09cd6f97594fe8530c761b0877b` | `docs/contracts/SPORT-FREE-RUN-GOALS-MISTRAL.md` | `RunningGoals`, `GoalProgress`, `RunningGoalsScreen` et journal canonique ; courses réalisées distinctes des tests et déclarations, corrections/remplacements et suppression sans double comptage. `realizedObservations` et série `realized:run` reçus de #113 ; consommateurs Coach/Progrès existants. Tests du nouvel arbre à exécuter. |
| Grokmistral : moteur explicable canonique | #30 `4b0b6e1da40051265c1b8a3f36ed8f95e45fa108`, suites #32 `6a21b22bdeea9e3f4624968d53163d1f929eb7f5`, #34 `f9a7f20592030c786f6c3682075f6b70d4656b8c` | CW-ENGINES-002 ; `docs/evidence/grokbot3/sport-canonical-port/RECEPTION.md` (#113) | Port canonique #113 reçu ; nouvelle qualification de l’assemblage requise. API explain présentes, raccord Experience encore partiel. Préserver codes/causes, unités VMA, sécurité, provenance des allures et seuils de refus. Aucun parsing supplémentaire de phrases en remplacement des types attendus. |
| Grok : préparation de sortie | #23 `e379c81b06930a497d12fdc0135ce8e94c62d17e` | `docs/grok/PREPARATION-SORTIE.md`, `CONTRACT-WORK-OUTDOOR.md`, preuve `CHECKPOINT-16-PREPARATION.md` | Recherche de lieux/poids porté/hors ligne/parcours existants ; réutiliser le contrôleur et les géométries réelles, pas de second GPS. |
| Grok : GPX longs | #25 `40a80c39f6ce48f9a46b7b3372a29f3039979408` | `docs/grok/GPX-LONG.md`, preuve `CHECKPOINT-17-GPX-LONG.md` | Import/segmentation/routes, coupures conservées, couverture hors ligne par sections ; aucun raccord entre points séparés déduit d'une simple proximité. |
| Grok : causes géographiques | #26 `719ee3f1d755170b657ade10641110e1294f4627` | `docs/grok/CAUSES-GEO.md`, preuve `CHECKPOINT-18-CAUSES-GEO.md` | `GeoCause`, `OutingFigures`, `RouteDuration`, guidage/roadbook ; absence ≠ zéro. Reprendre aussi les adaptations Android et les vrais tests du port. |

À chaque réception : relever HEAD/contrat/preuves, comparer au socle courant, recevoir uniquement le delta utile, conserver le journal unique et les structures persistées, publier un commit et un checkpoint, préparer les tests sur ce SHA exact. Aucune fusion aveugle de branches complètes.

## Composants Experience et contenus

Source Claude initiale `06429c102fd6bdb6b5a6006a5b8e03494275b7ee`, puis nouvelle livraison reçue `f8e3f1aa61be7fd304900bcd4772c154606a66ed`. Le §5 du contrat CV déclare livrés `SportNames`, `RouteFigures`, `OutdoorStages`/`OutdoorStages2027` et des compléments de guidage. `SportNames` est reçu. Les autres se raccordent après réception des modèles Outdoor et comparaison au port de Grok ; ne pas écraser les signatures Work/Grok existantes.

Le §5 initial indiquait encore OnDemandWords à livrer. Ce point est maintenant actualisé : à `f8e3f1aa`, OnDemandWords, ses tests et la correction de l'arrêt sans série sont livrés, reçus au checkpoint **60fba80a898b1572ebd15c2ac5a9ee3a5df297d2**. Titres d'aperçu et nom accepté au journal sont raccordés ; blocs À savoir/actions de refus restent partiels, explicitement au registre. SessionSwitch2027 étendue, scènes Santé réconciliées et fiche du crawl restent à livrer/réconcilier. Ils restent au registre ; des versions antérieures ne sont pas présumées satisfaire les décisions CV. Les priorités P1 du registre sont conservées, pas supprimées du périmètre.

Les illustrations sont gelées. Aucun fichier graphique, registre d'admission, snapshot L-CL-24/L-CL-25, image ou catalogue visuel modifié par cette convergence. Une future réception de démonstrations déjà admises exige comparaison du snapshot et de la provenance avant tout report ; aucune admission nouvelle. Le texte essentiel doit rester disponible en absence d'illustration.

## Conditions de présentation et de sécurité avant recette

Les séances restent issues des moteurs existants. Afficher les charges réellement choisies avec unité et convention, le poids du corps si applicable, les allures avec leurs sources, les repos, échauffements et retours au calme. Les tests existants `SportLab46LoadUiTest`, `UnknownLoadIntegrationTest`, `OnDemandJournalStartTest` et `SessionChange*` appartiennent à la réception ; ils ne sont pas déclarés passés ici. Aucun chiffre ne remplit un champ inconnu.

Décisions réservées non tranchées : WC-SEC-O2 (suppression et restauration d'une ancienne sauvegarde) et gouvernance historique des durées montagne signalée dans le contrat CV. Conserver les garanties actuelles et ne pas annoncer de suppression définitive. Une recette Galaxy attend une génération explicitement autorisée après qualification ; aucune APK/signature/Release n'est autorisée par le présent checkpoint.

## Cycle de réception suivant : objectifs libres à l’écran

#117 f43107c08aa05a62fd381c8a5f8f7dae62cc3e05 reçu par delta : RunningGoalRealizedRuns, RunningGoalsScreen, deux tests et relais source. Mes objectifs de course affiche la série realized:run, la provenance et les chronos admissibles ; aucune nouvelle série ou base. Évolution uniquement établie par le moteur. Analyse PSI locale réussie ; compilation et tests de l’assemblage non exécutés, réception indépendante Oki requise. Voir preuve 12.

## Planning #116 reçu

Source 0e74edc70e6fc5215122efa921f520ec0e3ae97c : delta #29/#31/#33 seul, trois fichiers moteur et dix tests ; contrats et reçu conservés. Aucun report de #27/#28 ni modification de CoachRecovery/SessionOnDemand. SportPlanningBinding existant transmet déjà les motifs des propositions et les refus via discarded. Les préférences et les contradictions ont ainsi un chemin utilisateur, à qualifier. weeklyAvailability reste facultatif, non saisi/persisté ici : Planning1 porte Settings.weeklyMinutes et le binding, Claude la scène. Ne pas déclarer la saisie intégrée. Voir preuve 13.

## Outdoor avancé reçu par delta

Source 0c9f3170a61dabf28e32acd0b4ee11b92f274cda : RoutePlanner existant, SAF multipartie, import complet, GeoFidelity/préparation et recherche PlaceGate reçus. Adaptations de sécurité de lot/annulation et trois contre-épreuves ajoutées ; treize méthodes GPX exécutées via banc autonome, pas Android. Le contrôle de l’identité d’export inclut désormais les coupures ; fichiers étiquetés par lot. Preuve 14. Trace réellement mesurée / affichage Grok1 restent distincts et non remplacés.

## Claude L-CL-26 : première réception indépendante

Source f11af17c2359e1236df4f71a76e3c728212b954e (livraison fonctionnelle 4a091c2d) : TraceDeletion reçu et raccordé aux vraies associations dans OutdoorRecordingPanel. Bouton, confirmation, annulation et accès à l’ajout au journal adaptés aux trois états. Aucun changement de backend/persistance ou de garantie de suppression définitive. Trois méthodes autonomes passent ; parcours Robolectric écrit, non exécuté. Preuve 15.

**Le reste de L-CL-26 n’est pas déclaré reçu.** SessionSwitch étendu : scene/Compose disponibles, mais l’hôte Android, les actions et le rapport À savoir doivent recevoir l’adaptateur typé Grokmistral1 ; aucune reconnaissance supplémentaire de texte moteur n’est introduite. PlanPreview source a des champs supplémentaires et ne doit pas remplacer staleFr/signatures qualifiées. Batteries : binding au vrai AssessmentBatteryEngine/journal à porter sans le prototype ni BatteryBlocks textuel ; santé v2/fiche canonique puis Outdoor/guides restent au programme, avec snapshots/illustrations gelés. Pas d’abandon de périmètre ni de classe pure présentée comme parcours complet.

## Réception supplémentaire #118 — trace mesurée

Livrée pendant ce cycle par Grok1, d39430b734a3a3f92f8eeca42c00b92168e95116, empilée sur le lot D. Delta de onze fichiers reçu ; carte existante (MapLibre et secours) alimentée par OutingStore, sans nouveau GPS/journal. Dates civiles #109 et confirmations Claude conservées. Trois méthodes géométriques + comparaison de GPX historique exécutées via banc autonome ; stockage, Compose/GPU et Galaxy non exécutés. Preuve 16 et commandes Oki. La fiche canonique Claude pour tous les univers reste partielle, pas confondue avec le retour à la fiche Work existante.

## Budgets hebdomadaires — réception #120 / L-CL-27

Planning1 : code `f057e2888699319cdfe483b3c40cb3e28f5df7a5`, reçu ajouté au HEAD `d22c283a104a4799ccd3563b0298bf189bec04c3` (aucun nouveau code). Claude : lot `4c20c4b8c707c770eb54247c8539389f7a3d067f`, HEAD relu `f8ffce658cd8e9d283d9a83f771c6176640d1b83`.

Dans le vrai `SportPlanningScreen`, les sept jours sont visibles même sans budget. La carte confirmée passe à `Repository.replaceWeeklyBudgets` : validation entière, CAS du journal, transaction unique, zéro révision en cas identique, relecture avant reçu. Undo ne remplace que la révision attendue et préserve les autres Settings. Le binding transmet le budget facultatif au moteur déjà reçu, et affiche la borne de la proposition depuis ses faits. Aucun prototype, moteur supplémentaire, cours ou activité fictive. Compilation produit/Robolectric et recette physique restent ouvertes : preuve `17-BUDGETS-HEBDOMADAIRES.md` et commandes ciblées associées.

Batteries Sport 54 : réception préparée dans `18-PREPARATION-BATTERIES.md`, pas un port achevé. #119 non reçu dans ce lot, correction de provenance piscine/vélo attendue.

## Réceptions du 19 octobre — #123/#124/#127/#122/#121/#126/#129

Inventaire exact et SHA : `docs/evidence/codex/beta-convergence-20261019/27-CONVERGENCE-LIVRAISONS.md`, preuves 19–26. Aucun réimport #120/#118. SessionSwitch réel aux trois entrées, confirmations ponctuelles et matériel distincts, pont typé corrigé #122, aperçu commun et départ revalidé ; journal unique et notes de confirmation sur la Decision seulement. Export mesuré et notification reçus depuis leurs bases comparées ; Ouvrir ne démarre aucun GPS. Anatomie crawl reçue, 201 anciennes entrées inchangées, aucune illustration admise en plus. Qualification Android ouverte ; test de coût notification en échec local conservé. Scènes Planning avancées et formulaires d'action spécialisés restent partiels. L-CL-28 Santé signalée, pas reçue dans ce mandat. Aucun verdict de bêta prête.
