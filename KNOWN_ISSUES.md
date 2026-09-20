# Limites, anomalies et essais ouverts

Dernière version **publiée** : **0.34.0/code44** —
[Release v0.34.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.34.0-beta),
lot de stabilisation répondant au retour de recette Galaxy qui invalide la 0.33.0. Source
`16560b5`, SHA-256 `83da5f6a7adee9e101a2675c7004e379911c4f1a32e1ba974feab713b4801a22`.
Provenance complète dans `HANDOFF.md`.
Statut global : **`release_go=false`**. La 0.34.0 a été **partiellement recettée** sur Galaxy :
plusieurs corrections sont confirmées sur appareil, d'autres points restent ouverts et de
nouveaux sont apparus (tableau ci-dessous). Aucun point n'est déclaré résolu sur la seule foi du
code.

## Retour de recette physique de la 0.34.0 — points ouverts

Constats après essai sur Galaxy de la 0.34.0. **Aucun n'est traité** : ils constituent l'entrée
du prochain cycle. Analyse complète et état vérifié dans le code : `HANDOFF.md`, section
« Retour de recette physique 0.34.0 ».

| # | Constat | État vérifié dans le code |
| --- | --- | --- |
| A | Gemma : « moteur interrompu » puis « délai dépassé » | Le diagnostic 0.34.0 fonctionne et le garde mémoire ne bloque plus — le moteur est tenté. Mais le processus `:inference` meurt (`ENGINE_PROCESS_LOST`) ou dépasse 28 s (`TIMEOUT`). L'application ne se ferme pas : la containment tient. **Cause de la mort du processus non établie.** |
| B | 23 km en 1 h 45 → 4:34/km compris | **Confirmé sur appareil.** Le chaînon conversation → objectif canonique → allure chiffrée fonctionne, y compris sans Gemma. |
| C | Question de suivi (6:00/km → objectif) non comprise | Lacune structurelle : `AssistantIntake.parse` est sans état. Le contexte conversationnel n'existe que dans le chemin modèle, qui n'aboutit pas (point A). **A et C sont liés.** |
| D | Pas de véritable espace Paramètres | Les réglages existent, à trois niveaux : Plus → Profil → Préférences. **Régression introduite par la refonte de navigation de la 0.34.0** (Profil était un onglet). |
| E | Gestion incomplète objectifs/programmes | Les six statuts d'objectif et les quatre d'un programme existent, mais seulement dans les formulaires d'édition ; la suppression d'objectif est un bouton séparé ; **la suppression de programme n'existe pas**. |
| F | Réinitialiser les données de test | `vm.reset()` existe (Plus → Profil → Effacer le journal local), protégée par authentification. Enfouie, et présentée comme un effacement définitif plutôt qu'une remise à zéro d'essai. **Ne pas affaiblir la protection.** |
| G | Apparence : Système / Clair / Sombre | Le sélecteur existe avec ces trois valeurs, mais la première est libellée « Suivre l'appareil » et l'ensemble est au fond du chemin du point D. Le mécanisme (thème nuit, barres système) est en place. |
| H | Chantier UX/UI global demandé | Interface plus simple et « premium », sans perdre la richesse fonctionnelle. **Non commencé** ; cadrage dans `HANDOFF.md`, section « Passation ». |

---

## Statut des dix points du retour Galaxy sur la 0.33.0 (20 septembre 2026)

Diagnostic complet et causes racines : `docs/DIAGNOSTIC-RECETTE-0.33.md`. Les dix points se
ramènent à six défauts structurels ; « corrigé » signifie ici *corrigé dans le code et vérifié
par le gate CI*, jamais *confirmé sur appareil*.

| # | Point | État | À vérifier en recette |
| --- | --- | --- | --- |
| 1 | Gemma installé mais non utilisé | Cause racine trouvée et corrigée : le garde mémoire exigeait 4 002 Mio disponibles en se fondant sur la **taille du fichier** de poids, que LiteRT-LM mappe au lieu de l'allouer. Politique recalibrée et testée. | **Le badge sous chaque réponse doit afficher « Gemma local ».** S'il affiche « Repli déterministe », il en donne désormais la raison exacte : c'est cette raison qu'il faut relever. |
| 1b | Diagnostic du moteur | Ajouté : moteur, modèle, raison du repli et latence, persistés par échange. | Que le badge soit lisible et que la raison affichée corresponde au comportement constaté. |
| 2 | Clavier masquant le fil | Corrigé : insets IME consommés (edge-to-edge imposé par targetSdk 37). | Saisie multi-lignes, clavier Samsung **et** Gboard, rotation, reprise du défilement manuel. |
| 3 | Layout cassé, « Outils » vertical | Corrigé : navigation ramenée à 5 destinations, actions secondaires en menu de débordement, barre supérieure allégée. | Largeur réelle du Galaxy, et au moins une autre taille d'écran. |
| 4 | Fil affichant des reçus et doublons | Corrigé : réponse en langage naturel d'abord, reçu replié, salutation émise une seule fois. | Que les réponses se lisent comme une conversation, y compris après réouverture d'un fil. |
| 5 | « 23 km en 1 h 45 » mal compris | Corrigé à la racine : aucun outil conversationnel ne pouvait porter distance + chrono, et tout objectif créé par l'Assistant était forcé à `custom_progress`. | Que la revue affiche distance, chrono **et allure (4:34/km)** avant confirmation. |
| 6 | Plan d'entraînement inatteignable | Corrigé : l'objectif créé est désormais résolvable par le moteur, et confirmer ouvre directement la feuille de route. | Le parcours complet : demande → revue → confirmation → objectif → feuille de route → séances. |
| 7 | Modale « J'ai compris » géante | Corrigé dans la primitive partagée : la hauteur épouse le contenu. | Que **toutes** les modales de l'application soient à la taille de leur contenu. |
| 8 | « Tout enregistrer » grisé sans raison | Corrigé : la raison est affichée à côté du bouton. | Qu'aucun bouton désactivé ne reste muet, ailleurs aussi. |
| 9 | Apparence Système/Clair/Sombre | Le sélecteur existait et persistait ; le thème de plateforme était figé en clair. Thème nuit ajouté, barres système pilotées par le mode choisi. | Que Clair et Sombre s'appliquent vraiment, y compris fond de fenêtre et barre d'état, en contradiction avec le thème du téléphone. |
| 10 | Ergonomie encore insuffisante | Partiellement traité : navigation, densité des modales, hiérarchie du fil. Le design system reste partiel et le chantier n'est pas déclaré clos. | Impression d'ensemble : est-ce enfin une application mobile cohérente ? |

## Incident CI — cause principale trouvée, clôture non prononcée

Treize gates consécutifs échouaient sur `ComposeTimeoutException`. Cause principale identifiée le
20 septembre : trois `performClick()` sans `performScrollTo()` sur une tuile hors champ — le clic
tombait à côté de sa cible, sans erreur. Premier gate entièrement vert au run 35507425921.

**Le run suivant a toutefois de nouveau échoué**, avec **un seul** test sur 366 au lieu de 2 à 7 :
une attente budgétée à 10 s là où le reste de la suite en accorde 15, sur un écran lourd à
composer. Corrigée séparément. L'amplitude du problème est donc passée de 2-7 échecs à 1, puis à 0
sous réserve de confirmation : **la clôture demande plusieurs runs verts consécutifs, pas un seul.**
Détail : `docs/INCIDENT-CI-INSTABILITE-2026-09-19.md`.

## Banc de vérification local

`tools/local-jvm-harness/` compile et teste `domain-model`, `content` et `engine-core` hors
Gradle en ~12 s (Maven Central reste accessible alors que `dl.google.com` et
`downloads.gradle.org` sont bloqués). **`app-ui` n'est pas couvert** : Compose/Robolectric exigent
le SDK Android, le gate CI reste la seule validation de cette couche.

## Points hérités du premier retour physique, à reconfirmer

Le premier retour physique avait aussi signalé : compression/squeeze de l'écran pendant le téléchargement du modèle, absence de bouton d'activation Cloud IA utilisable, absence de bouton de synchronisation visible. Le Centre de synchronisation (Sync Hub) et les cartes d'accueil Assistant/Feuille de route/Synchro ont depuis été ajoutés (voir DECISIONS.md, 2026-09-19). Ces points restent à reconfirmer sur appareil réel et ne doivent pas être déclarés résolus sans nouvelle recette physique.

---

## 1. Anomalies critiques issues des derniers tests réels (19 septembre 2026)

Les tests sur appareil physique réel ont invalidé la stabilité utilisateur et mis en évidence les blocages suivants :

### A. Crashs et instabilités du runtime IA local (LiteRT-LM / Gemma) — cause racine traitée, confirmation physique requise
- **Crash immédiat sur salutation simple (« bonjour »)** et **crash post-inférence sur requête complexe** : le diagnostic retenu est qu'un échec d'allocation native ou un arrêt mémoire du système (low-memory killer Android) ne sont jamais des exceptions JVM interceptables, quel que soit le soin apporté au `try/catch` applicatif. Le moteur natif LiteRT-LM s'exécute désormais dans un processus Android isolé et dédié (`InferenceService`, `:inference`), relié à l'interface par IPC `Messenger` (`RemoteInferenceClient`, `NativeInferenceEngine`) : un crash natif ou un arrêt mémoire de ce processus se traduit côté interface par une erreur ordinaire et interceptée, plus jamais par la fermeture de l'application. Contrôle préalable de mémoire système avant de démarrer ce processus, budget mémoire natif réduit (`maxNumTokens` 1536, `maxOutputToken` 768). **Vérifié par le gate CI complet — [run 35465542980](https://github.com/paulhug/programme-sport/actions/runs/35465542980), succès total (compile, tests, Lint, audits) — mais non encore confirmé sur Galaxy physique — c'est la prochaine recette à faire.**
- **Comportement thermique critique** : la réduction du budget mémoire natif et l'absence de rechargement inutile du moteur limitent la charge CPU soutenue, et un contrôle explicite (`PowerManager.currentThermalStatus`) refuse désormais toute nouvelle inférence locale à partir du statut SEVERE plutôt que d'ajouter de la charge sur un appareil déjà en surchauffe — même chemin d'erreur ordinaire que le contrôle mémoire existant, jamais un crash. Non retesté sur appareil réel dans ce cycle : reste à confirmer que le seuil SEVERE se déclenche assez tôt en usage réel pour être utile, et non seulement en théorie.

### B. Ergonomie et persistance de l'Assistant conversationnel — traité par le code, à valider en usage réel
- **Paradigme « 1 message / 1 réponse / archivage »** : remplacé par un véritable fil de discussion persistant (liste virtualisée de tous les échanges, scroll automatique intelligent, génération annulable, erreur affichée dans le fil avec reprise, copie, pagination des échanges anciens). Aucune conversation n'est plus automatiquement archivée après un seul échange.
- **Reprise d'une conversation existante** : gestion complète des conversations ajoutée (liste, ouverture, renommage, archivage volontaire, suppression volontaire), sans perte des échanges déjà enregistrés.
- Non testé physiquement : fluidité réelle du scroll sur de longues conversations (50-100 messages), comportement après rotation/mise en arrière-plan prolongée sur appareil réel.

### C. Expérience utilisateur et interface graphique (UX/UI) — en cours, non figé sur un périmètre restreint
- **Palette et densité** : la couleur primaire du thème est passée du bleu dominant à un corail énergique (secondaire sarcelle et tertiaire ambre conservés), et les composants de mise en page partagés `Panel`/`Page` ont des marges, rayons et espacements réduits — effet appliqué automatiquement à tous les écrans qui les utilisent.
- **Écran Aujourd'hui** : la proposition du jour affiche désormais priorité (couleur sémantique via `Tokens.priorityColor`), intensité, durée estimée et objectifs servis, plus des actions rapides autre sport / douleur / sans matériel (ce dernier réellement câblé au calcul). Les trois panneaux secondaires (référence, course à pied, activité libre) sont regroupés en un seul panneau « Plus d'outils » pour réduire l'empilement de grandes cartes, sans changer un seul libellé ni une seule action.
- **Navigation globale** : le Coach multisport (objectifs, trajectoires, priorités) est désormais une destination permanente de la barre de navigation inférieure (« Objectifs »), plus seulement une tuile d'accès rapide. Les boutons Synchro/Assistant de la barre supérieure se masquent quand l'écran correspondant est déjà ouvert, pour réduire la redondance de navigation.
- **Design system** : `Tokens.priorityColor` couvre désormais Aujourd'hui, le Coach multisport, le programme d'objectifs, les objectifs de course et l'écran Progrès (couleur sémantique de la priorité partout où elle est affichée en texte). Couverture réelle mais toujours partielle : reste ouvert l'alignement de la typographie/des espacements sur le reste des écrans. Ce chantier n'est pas considéré terminé ni figé sur ce périmètre ; il se poursuit par lots vérifiés en CI plutôt que par une réécriture large non vérifiable (voir DECISIONS.md, 2026-09-19, « reprise après correction explicite »).

### D. Plans d'entraînement visualisables — déjà largement couvert, confirmé par audit
- **Allure chiffrée pour la course** : toute cible de course chronométrée (distance nommée du catalogue ou personnalisée) affiche sa durée et son allure cible en `m:ss/km` dans la feuille de route adaptative. Une prescription ne doit plus jamais se limiter à « course facile ».
- **Séries/répétitions/charge/repos/tempo/RIR pour la force** : audit du code confirme que `Step.label()` (utilisé par `PlanDialog` pour toute séance prévisualisée, course comme force) affichait déjà l'ensemble de ces informations avant ce cycle — poids du corps explicite, charge barre comprise, repos, tempo, RIR cible, allure. Ce n'est pas une lacune restée ouverte.
- **Horizon des prochaines séances** : déjà présent (Coach « Prochains entraînements », feuille de route « Prochaines séances probables »), confirmé et non réécrit dans ce cycle.

---

## 2. Connecteurs et synchronisation

- **Cloud IA** : désactivé par défaut, sans transport ni fournisseur payant configuré. Registre chiffré et passerelle étanches. **Corrigé (revue systématique du 20 septembre 2026)** : le panneau « Relais Cloud IA facultatif » de l'Assistant affichait jusque-là un bouton « Activer »/sélecteur Gemini/OpenAI purement décoratif — un `rememberSaveable` local sans aucun appel à `AssistantGateway.configureCloud`, affichant « Actif »/« Traitement distant » alors que rien ne changeait réellement (toujours 100% local). Remplacé par un état honnête et non interactif expliquant qu'aucun relais n'est disponible dans cette version. Le réglage du plafond budgétaire (`CloudBudgetLedger`), réel et fonctionnel, est conservé.
- **Samsung direct & Strava OAuth** : SDK officiel Samsung Health et clés Strava non embarqués ; Health Connect et imports GPX/FIT/TCX restent les voies physiques réelles.
- **Centre de synchronisation (Sync Hub)** : présent localement, mais synchronisation multi-appareils non livrée.

---

## 3. Synthèse et statut des essais

- Les tests unitaires et Robolectric JVM (807 tests) sont validés à 100 % en CI, mais ne reproduisent pas les contraintes réelles de mémoire native, de gestion thermique et de cycle de vie sur smartphone.
- **Instabilité CI identifiée, non résolue après trois hypothèses testées (19-20 septembre 2026)** — **détail complet, preuve par preuve et pistes de reprise dans `docs/INCIDENT-CI-INSTABILITE-2026-09-19.md`** : onze gates CI consécutifs ont échoué de façon non déterministe sur `androidx.compose.ui.test.ComposeTimeoutException`, toujours sur le même motif — une navigation ordinaire (cliquer une tuile d'accès rapide) dont l'écran cible n'apparaît jamais, y compris sur des parcours jusque-là toujours verts (`RunningProgramsJourneyTest`). Le sous-ensemble de tests touchés change à chaque run (2 à 7 échecs selon le run, toujours 366 tests au total) et **aucun des changements de code applicatif de ce cycle n'apparaît dans une seule des traces d'échec** : le motif était déjà présent sur `cad5c80`, avant toute modification de navigation ou de design system de ce lot. Un dump de l'arbre de sémantique (commit `6812d50`) confirme que l'application reste bloquée sur l'écran de départ (la tuile cliquée est toujours visible, aucune erreur affichée) plutôt que de simplement mettre du temps à afficher l'écran suivant.
  - Trois hypothèses distinctes, testées et **toutes infirmées par preuve** (pas seulement non confirmées) : (1) synchronisation insuffisante du test — un `waitUntil` actif de 15s ne change rien par rapport à `performScrollTo()` échouant immédiatement ; (2) pression mémoire du fork JVM de test — `maxHeapSize` relevé à 3 Go (commit `a9120f2`) ne change rien, motif identique au run suivant ; (3) accumulation d'état natif Robolectric à travers ~730 exécutions dans un seul fork — `forkEvery=40` (commit `26eb105`) ne change rien non plus, motif identique une nouvelle fois.
  - **Décision** : arrêt des correctifs à l'aveugle sur cette piste précise après trois tentatives raisonnées et documentées — la directive de ce cycle demande justement d'éviter ce genre de cycle répétitif sans nouvelle preuve, et cela s'applique aussi à l'instrumentation de test elle-même, pas seulement au code produit. Les réglages `maxHeapSize`/`forkEvery` sont conservés (défensifs, sans risque comportemental sur l'application) mais ne sont plus présentés comme un correctif de ce problème précis.
  - **Ce qui est établi avec confiance** : le code applicatif livré dans ce cycle (navigation, design system, regroupement des cartes d'Aujourd'hui, contrôle thermique de l'inférence) n'est impliqué dans aucune des dix traces d'échec observées — le motif est antérieur à ces changements et leur est indépendant. **Ce qui ne l'est pas** : la cause racine exacte de l'instabilité CI elle-même, qui nécessiterait un accès direct au runner (profilage mémoire/CPU en direct, reproduction locale avec un SDK Android réel) hors de portée de cet environnement de développement. Prochain pas utile si repris : comparer un run réussi archivé (par ex. `run 35468201182`) à un run échoué sur des métriques d'exécution Gradle (temps par tâche, usage mémoire du build scan) plutôt que sur le code des tests.
- Aucun ticket ne doit être clos tant que ces 8 points critiques ne sont pas résolus et validés sur appareil physique.

Références normatives : `HANDOFF.md`, `DECISIONS.md`, `docs/DIRECTIVE-MEGA-BETA-90.md`, `docs/RECETTE-MEGA-BETA.md`.
