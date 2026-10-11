# Programme Sport — Direction générale multi-agents
## Cadre opérationnel v1 · 11 octobre 2026 · maître d'ouvrage : propriétaire de Programme Sport

**Statut : plan de coordination, non fusionné au produit.** Ce document n'est pas une modification de PROJECT-LAWS ni du registre canonique tenu par Claude. Hiérarchie impérative : instruction la plus récente du propriétaire → `PROJECT-LAWS.md` → `docs/BOUNDARIES-2027.md` → contrats Experience adoptés → décisions actives → preuves opérationnelles. La branche de coordination est indépendante : ne jamais la fusionner automatiquement dans Work, Claude ou `main`.

### Références au moment de la rédaction (toujours relire les vrais HEAD)
- Produit privé : `paulhug/programme-sport`.
- Work, plateforme Android : `chatgpt/samsung-health-android-043` @ `103205be27c1d6afe764ee242d492ff8febf9b2c`.
- Claude, direction Experience : `claude/v2-specialized-systems` @ `62e1cd697ede8d1bf0a184f8cc8c79d7b0fe3928`.
- Work 2, réserve culturelle indépendante : `paulhug/programme-sport-editorial-collecte`, branche `main` ; ne pas y intervenir.
- `main` reste protégée contre des intégrations automatiques. Dernière APK utilisateur **historique** : 0.46.0/code56 ; aucune nouvelle bêta autorisée à ce stade.

## 1. Vision du projet
Construire une application Android de préparation sportive profonde et fiable : entraînement adaptatif, objectifs multiples, courses, tests physiques, force, HYROX, journal, reprise de séance, santé multiorigine, assistant personnel généraliste, Outdoor cartographique et pédagogie anatomique interactive. L'application doit être perceptiblement excellente, pas une collection de bibliothèques sans parcours utilisateur. Les données, droits, provenance, historique, consentements, sauvegardes et compatibilité sont des garanties non négociables ; les anciennes UI peuvent évoluer selon Claude.

**Ne pas inverser les étapes** : (A) finir corrections et capacités déjà voulues ; (B) faire aboutir Experience 2027 et raccords ; (C) sélectionner avec le propriétaire puis développer des fonctions inédites ; (D) convergence et contrôle complet ; (E) une bêta majeure seulement quand le produit a substantiellement progressé et sur décision explicite. Aucune date ni objectif de livraison inventé.

## 2. Direction et délégation par grands pôles
| Pôle | Responsable | Mandat et autorité | N'intervient pas |
| --- | --- | --- | --- |
| Maîtrise d'ouvrage | Propriétaire | Priorités et arbitrages majeurs, permissions, secrets, données et dépenses | N'est pas obligé de valider chaque écran ou méthode locale |
| Direction de programme | ChatGPT, tant que l'accès et les outils le permettent | Carte des dépendances, missions pluridisciplinaires, cohérence, revue des preuves, transmission et plan de continuité **via GitHub**, jamais supervision permanente fictive | Ne peut pas lancer ou superviser des sessions Mistral/Grok par magie |
| Direction produit / Experience | Claude | UX/UI, navigation, pédagogie, visuels, animations, 3D, décisions de conception et Editorial | Pas de réparation native Android présentée comme validée sans Work |
| Plateforme / intégration | Work | Android, Samsung/HC, SQLCipher/Keystore, MapLibre natif, confidentialité, persistance, CI, tests, convergence finale | Pas de deuxième UX ou de validation éditoriale imposée |
| Grand programme SPORT | Mistral Vibe | Améliorer/achever transversalement les moteurs de prescription sportive et leurs preuves sur un atelier isolé ; livrer un domaine cohérent et intégrable | Ne refait pas `Coach`/nouvelle UI sans contrat, ne décide pas les règles Experience |
| Grand programme OUTDOOR | Grok Bot | Recherche géospatiale, moteurs et données de terrain, tests par trajets réels publics, exports et fiabilité de la planification sur un atelier isolé | Pas de verdict « sûr », de permission GPS élargie ou d'UI MapLibre concurrente |
| Bibliothèque culturelle | Work 2 | Collecte séparée de candidats ; Claude sélectionnera plus tard | Pas d'écriture sur le dépôt produit |

**Capacité réelle** : Mistral et Grok portent chacun un grand programme autonome avec sous-chantiers cohérents, pas des tickets de peinture. Leur capacité à concevoir, coder et tester est présumée comme possibilité ; chaque réalisation n'est considérée acquise qu'après preuves, revue et intégration.

## 3. Code existant — source de vérité, ne pas reconstituer
- SPORT : `engine-core/Coach.kt`, `RunningPrograms.kt`, `RunningGoals.kt`, `GoalPrograms.kt`, `CoachPeriodization.kt`, `CoachRecovery.kt`, `SessionReducer.kt`, `GoalProgress.kt`, `TrainingPrograms.kt` ; `domain-model` et `content`. Tests/coaching déjà codés ; ne pas déployer un moteur sportif parallèle.
- UX sportive : `docs/contracts/PROGRAMS-2027.md`, `TRAINING-2027.md`, `PROGRESS-2027.md` (Claude).
- OUTDOOR : `connectors/RouteController.kt`, `RouteService.kt`, `OsmTopologyEvidence.kt` ; `engine-core/RouteMath.kt`, `RouteSegments.kt`, `RouteDuration.kt`, `GpxImport.kt`, `BicycleRoutes.kt`, `OfflineMapGeometry.kt` ; modules `map-v2`, `route-safety-v2`, `route-export-v2` et contrats Claude `OUTDOOR-2027.md`, `ROUTE-SAFETY-V2.md`. IGN/OSM ne sont pas automatiquement le même segment.
- Santé, Assistant, intégration GPS/MapLibre et protection des données restent sous Work ; les défauts physiques Galaxy et Gemma chargé avec vrais poids sont **ouverts**, même si des bancs sont verts.
- La nouvelle 3D pédagogique a déjà commencé **chez Claude** : `exercise-visual-2027/.../rig3d/` (HEAD Claude `62e1cd6`) ; ne pas demander à Mistral ou Grok une nouvelle 3D concurrente.
- Acquis Work : séance réductible, recherche globale, bas Today, recherche dense Santé, gestion d'objectifs ; conserver.

## 4. Atelier séparé et principe du « vrai contexte »
Dépôt privé proposé : `paulhug/programme-sport-lab` **à créer par le propriétaire**, car aucun outil de création de dépôt n'est actuellement disponible dans cette conversation. Ni Mistral ni Grok ne doivent recevoir l'écriture dans `paulhug/programme-sport` lors de l'installation initiale.

L'atelier **ne doit pas être vide**. Il doit recevoir des copies versionnées des seuls modules/contrats/tests nécessaires aux deux grands programmes, avec un `SOURCE-MANIFEST.md` reliant chaque copie à un commit et chemin source vérifiable. Pas de fichier de secrets, archive santé personnelle, clé Preview, token, localisation personnelle, base chiffrée ou données privées. Utiliser des fixtures publiques et synthétiques. Les transferts de code protégé/licencié doivent respecter les droits. Ne pas prétendre qu'une copie est à jour si Work ou Claude a progressé.

Mistral et Grok utilisent **des branches de travail différentes** dans le laboratoire, éventuellement des répertoires séparés, et publient des PR/livrables vérifiables. Work intègre ensuite **sélectivement** sur sa branche d'intégration après revue ; aucune fusion entre historiques sans examen, aucun force-push, aucune reprise des commits Editorial non autorisée. Toute proposition impactant l'Experience est candidate jusqu'à adoption Claude.

L'accès aux dépôts privés ne se crée pas par l'envoi d'un lien ; il exige connexion/autorisation du propriétaire. Refuser les scopes et permissions excessifs. Ne pas activer de workflows coûteux sans justification. Aucun compte GitHub supplémentaire n'est requis pour séparer les dépôts et les droits.

## 5. Grands programmes — livrables finaux attendus
### Programme SPORT, porté par Mistral
Un ensemble de moteurs et tests compatiblement intégrables, couvrant la prescription sportive adaptative : tests Luc Léger/Cooper, distances 5–42 km déjà décidées, charge/progression force et exercices au poids du corps, plusieurs objectifs concurrents, récupération, restrictions, disponibilité et matériel ; cohérence objectifs → séance proposée → séance enregistrée → progrès mesurés. Toute allure de course doit être explicite, toute charge prescrite doit être explicitée, sans inventer les données du pratiquant. Ne pas substituer des prévisions au réalisé. Voir `MANDAT-MISTRAL-SPORT-2027.md`.

### Programme OUTDOOR, porté par Grok
Un ensemble de capacités reproductibles, axé planification fiable et lecture de terrain : identité des tronçons, chemins et accès explicitement attestés, relief/pentes situées, différences marche/course/vélo, itinéraires incomplets, données sources datées, offline, GPX/export/compatibilité, tests d'itinéraires publics, incertitudes et impossibilité d'affirmer une sécurité de terrain. Le rendu natif MapLibre/GPS restent à Work. Voir `MANDAT-GROK-OUTDOOR-2027.md`.

**Même définition de « livré »** : code et tests source dans une branche/PR, cas difficiles reproduits, non-régression vérifiée, entrée/sortie/API stable, provenance/limitations, instructions d'intégration et changements potentiellement incompatibles. Une analyse seule est un jalon, pas un programme terminé.

## 6. Réception, qualité et arbitrages
1. Chaque grand programme s'organise librement en sous-chantiers intégrés ; sauvegardes régulières, sans demande d'aval pour chaque petite étape.
2. Avant travail : vérifier les vrais HEAD Work/Claude et les contrats disponibles dans l'atelier ; les copies restent des snapshots. Rebaser intelligemment avant proposition.
3. Chaque jalon prouve son résultat par comportement et tests, pas par compte de lignes, commits, heures, prompts ou suites répétées.
4. Les livrables ne touchent jamais directement `main`, Work, Claude ou Work 2 ; ils ne sont pas intégrés automatiquement.
5. Claude arbitre les interfaces et règles Experience ; Work arbitre la compatibilité technique et la convergence ; le propriétaire conserve les décisions réservées (PROJECT-LAWS, loi VII).
6. Ne pas se bloquer indéfiniment sur un test physique impossible ; garder le niveau réel de preuve : codé, compilé, testé hôte, testé Android natif, validé Galaxy, accepté.
7. Sécurité : pas de secrets ni d'accès aux données personnelles, changements de permissions, achats, création de clés, nouveau fournisseur réseau ou modification de la politique de conservation sans décision requise.
8. Coûts : les quotas GitHub Actions, Copilot et les sessions de fournisseurs ne sont pas interchangeables. Budget et déclenchement des builds contrôlés ; pas de déclenchement en boucle.

## 7. Continuité même sans ChatGPT Pro
Ce document, les mandats, contrats, PR, tests et `HANDOFF` dans GitHub sont **la mémoire du programme**. La coordination par ChatGPT dépendra de son forfait, de son accès aux connecteurs et de l'intervention de l'utilisateur ; aucune supervision « toujours active » n'est revendiquée. Claude et Work doivent pouvoir lire les décisions et reprendre sans retrouver une conversation entière. Si ChatGPT n'est pas accessible, la revue technique reste chez Work, l'Experience chez Claude et les demandes propriétaires explicitement ouvertes.

## 8. Ouvertures et dépendances concrètes
- **À faire par le propriétaire** : créer le dépôt privé `programme-sport-lab` et connecter Mistral Vibe / Grok Bot **seulement** aux dépôts et permissions nécessaires. Sans cette action, aucun agent externe n'est effectivement lancé.
- **À faire lors de la mise en place** : préparer deux copies de travail versionnées, sans secrets, chacune basée sur du **vrai code**. Une copie source n'est pas un fork avec tous les droits.
- **À ne pas faire** : transférer tout le produit à des fournisseurs externes sans choix d'accès, publier une version utilisateur, démarrer les nouveautés inédites non sélectionnées ou interrompre les travaux Claude/Work déjà en cours.
- **Prochain checkpoint du directeur de programme** : vérifier la capacité réelle des deux environnements, obtenir les premiers résultats substantiels et décider des transferts à Work.
