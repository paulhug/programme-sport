# GLM lot 1 — Chapitres réactifs, jambes d'itinéraire et bande Santé au jour civil

Base reçue : **21e629feeecd71e37036f60b94690ab37b106e4e** (convergence `codex/integration-experience-190-20261027`, PR #209). Checkpoint de code : **4dc973e86df595c0b2b812ec196155653970321b** (Chantier A), compléments **bbd10b88** (routes), **610d2aa9** (cache disque), **a80bf9b8** (bande Santé), **7f72d20a** (métadonnées de vérification). Le HEAD documentaire final est le commit portant ce reçu.

Mandat : grand lot transversal GLM du 30 octobre 2026 (intégration, Santé, Assistant, performance, qualification Android). MiniMax conserve la continuité sportive ; PR #241 (Outdoor GPS/caméra/raster) inchangée ; Claude conserve la direction Experience ; le Chemin C0/C1/C3/C5, SEC-O2, données privées, signature et politique de sauvegarde ne sont pas touchés.

## Chantier A — Chapitres P10 : la réactivité sans divergence

**Reprise qualifiée de la proposition cloud [41054684100](https://github.com/paulhug/programme-sport/actions/runs/41054684100)** (archive `glm-p10-proposed-changes`, source 21e629f) : son refactor de `Chapters.book` était correct dans son principe mais son test ne compilait pas (`Lane` non résolu, ligne 191) et deux assertions pause/reprise contredisaient leur propre fixture (deux pauses ≥ 21 jours réelles, donc `single{}` faux ; pause close légitime dans le monde « ongoing », donc `assertNull` faux). Le patch a été appliqué tel quel côté moteur, l'import corrigé, les deux assertions rectifiées contre les faits du journal synthétique.

**Ce qui a changé** : une préparation unique par lecture (jours locaux précalculés, séances closes triées une fois, séances groupées par mois/année de leurs séries réelles) ; découpe par recherche bornée au lieu de re-filtrer tout le journal pour chacun des ~65 chapitres d'un journal de cinq ans ; le corps de chaque chapitre reste calculé par `DigitalBody.scene` inchangé, sur le monde réduit aux séances ayant une série dans la période — mêmes séries, même ordre d'itération, donc la même scène. `weeks()` ne re-trie plus, `memories()` découpe par fenêtre bornée avec repli en balayage pour les appels publics à faits non triés.

**Preuve d'équivalence** (le mandat interdit toute différence silencieuse) :

- `ReferenceChapters` : copie fidèle de l'algorithme d'origine (vérifiée ligne à ligne, 265/265 identiques, seul le nom de l'objet change) vit dans les sources de test comme oracle.
- `ChaptersEquivalenceTest` : égalité structurelle du livre complet, de `shareFr` de chaque chapitre et de chaque relief hebdo, sur : mondes vide/singleton/durées inconnues, bords de mois/année/DST/29 février avec séance close à cheval sur minuit, doublons et égalités d'instant, fuseaux extrêmes (UTC+14, UTC−9), cinq ans avec et sans catalogue anatomique, cinq mondes aléatoires déterministes, et les surcharges publiques `periods`/`moments`/`memories` avec des faits non triés (le repli).
- `ChaptersLongJournalTest` : oracle indépendant qui recompte chaque mois et chaque année depuis les données brutes (~1 990 faits, 357 séances closes, 1 785 séries), et compare le corps de chaque chapitre à un `DigitalBody.scene` direct sur le monde entier.

**Mesures avant/après** (`ChaptersBenchmarkTest`, même JVM 17.0.20.1, mesures entrelacées oracle/optimisé, médiane) :

| Journal | Avant (oracle 21e629f) | Après | Gain |
|---|---:|---:|---:|
| 36 activités / 5 ans (67 chapitres) | 8 ms | 6 ms | ×1,3 |
| 2 000 activités / 5 ans (67 chapitres) | 35 ms | 17 ms | ×2,1 |
| 10 000 activités / 5 ans (67 chapitres) | 182 ms | 39 ms | ×4,7 |

Lecture froide sur la fixture réaliste (~1 990 faits) : 22 ms ; lectures répétées : ~16 ms ; `weeks` sur les 56 chapitres mensuels : 6 ms. La cible documentaire de 250 ms sur S21+ n'est **pas** revendiquée ici : ces nombres sont hôte Windows/JVM17, pas une mesure Galaxy.

## Chantier B — Santé : la bande du Fil relit au jour, pas à la minute

`TimelineHealthBand` invalidait sa lecture par `now.epochSecond / 60` : écran ouvert, la bande relisait toute l'archive Santé — jusqu'à cinq ans à l'échelle « Tout » — soixante fois par heure alors que le livre ne dépend de l'horloge que par le **jour civil** dans le fuseau (les cases à venir du compositeur quotidien sont tranchées à la journée ; vérifié dans `HealthDaily.build`). La clé devient `timelineHealthBandKey(...)` : jour civil, consentement, fenêtre, fuseau, révision du journal. Deux tests nouveaux : la clé suit le jour (bascule à minuit civil de Paris, pas à la minute ; consentement et fenêtre restent des invalidations immédiates) et deux instants du même jour civil produisent le même livre — la granularité ne cache aucune différence.

Le reste du chaînage a été audité et **conservé tel quel** : lecteurs canoniques bornés (`readHealthSummary`, `readHealthMetricAggregation`), cache mémoire par instance (`HealthReadCache`), cache persistant borné (`HealthMetricPersistentCache`), tampons avant/après, refus entiers plutôt que lectures partielles. La partie « cache chiffré » restante du relais CW-UX27-005-1 touche la politique de stockage : elle reste une décision réservée au propriétaire, documentée ici comme non ouverte par ce lot. L'horizon récurrent étendu du planner est laissé au périmètre sportif actif de MiniMax.

## Chantier D — deux régressions reçues de la convergence, prouvées puis corrigées

**Jambes d'itinéraire** (`bbd10b88`) : le budget partagé de recherche d'alternatives (L6, `bd515841`) arrêtait tout le calcul dès qu'une sonde primaire de jambe était interrompue **sans ban d'accès démontrée** ; les tronçons suivants échouaient sans jamais être tentés. `RouteOrderedServiceTest.aSuccessfulLaterLegRemainsAPartialRouteWithItsOwnOrigin` (contrat `5f1fcaf8` du 20 octobre) était donc rouge sur la base reçue — prouvé en worktree propre sur 21e629f, et dans la CI 41074194073 — bloquant le gate de validation de toute branche. `variants()` gagne `stopBudgetOnInterruption` (défaut true) ; `computeItinerary` passe false : chaque tronçon demandé garde droit à sa propre tentative. Le plafond partagé de trois relances, sa fenêtre de 20 s et l'arrêt sur hostilité démontrée (429/5xx/timeout en relance) restent inchangés — `RouteAlternativeIntegrationTest` vert assertion pour assertion, suite connectors 198/198 locale.

**Remplacement d'entrée de cache disque** (`610d2aa9`) : `File.renameTo` ne remplace jamais une destination existante sur Windows ; `MapDiskCache.write` sur un fichier déjà présent renvoyait false hors Linux. Les trois tests `MapResourceAuditTest` de remplacement étaient rouges en JVM Windows à la base (prouvé en worktree propre), verts en CI Linux — Android (noyau Linux) n'était pas touché. Remplacement explicite par NIO (`REPLACE_EXISTING` + `ATOMIC_MOVE`, repli non atomique si non supporté) : le contrat devient exact et portable.

## Chantier C — Assistant : audité, conservé

Chaîne relue de bout en bout : reprise (`AssistantResume` pur, fenêtre 6 h, repère de jour), pagination du fil (pages de 100, invalidation par version), brouillon hors état sauvegardé (SEC-O1), contextes typés invalidés s'ils deviennent illisibles, préparation de conversation dès l'ouverture, distinction conversation/prescription moteur, échecs fermés. Aucun défaut démontrable trouvé ; les micro-coûts relevés (monde reconstruit trois fois par tour) ne sont pas des défauts établis et ne justifient pas de réécrire une chaîne qualifiée. La mesure S21+ physique du relais CW-UX27-006 C-9 reste hors de portée de ce poste.

## Chantier E — autonomie de qualification

Poste Windows 11, JDK 17 Temurin, SDK Android (plateforme 37, build-tools 36/37, émulateur 37.2). Repairs d'environnement, sans changement produit :

- `core.autocrlf=true` du clone corrompait les empreintes de ressources (`Empreinte du pack invalide`) : config locale du clone passée à false, working tree LF — toute la suite `experience-2027` est verte depuis (les échecs étaient préexistants, prouvés par stash).
- `gradle/verification-metadata.xml` ne couvrait que le classifieur linux d'aapt2 : ajout du checksum sha256/sha512 du jar officiel windows (artefact Google déjà en cache), couverture additive, aucun assouplissement (`7f72d20a`).
- `local.properties` local, ignoré par git.

**Instrumentation locale opérationnelle** : image système API 34 google_apis x86_64 installée (4,26 Go), AVD `GLM_API34` créé, WHPX actif. `NativeFunctionalConvergenceTest` (17 cas, `nativePlatformFixture=true`) exécuté réellement sur l'émulateur : **8 réussis, 9 échecs, tous analysés** — huit `ComposeTimeoutException` de 60 s (GPU logiciel swiftshader ; la CI ubuntu/KVM reçue exécute les mêmes cas) et l'assertion d'inégalité de journal du parcours P5 : la capture `journalBefore` précède la visite de « nav-today », dont la génération asynchrone du brief du jour et de la revue de semaine écrit `daily-2026-10-30`/`week-2026-W44`/`preferences` après la capture — une course du test reçue, silencieuse sur runner rapide, manifeste ici ; aucun de mes changements n'écrit au journal. Première exécution sur AVD API 37 rejetée après diagnostic : `InputManager.getInstance()` n'y existe plus (le projet cible l'API 34, comme la CI native).

**Limites d'environnement documentées** (préexistantes, prouvées sur la base, non corrigeables raisonnablement côté dépôt) :

1. `FileProvider` androidx 1.18 compare le chemin canonique du fichier à une racine non canonisée avec un séparateur `/` codé dur : sur JVM Windows, `chapter-share-image-send` échoue (« L'image n'a pas pu être préparée ») et les trois parcours `ChaptersJourneyTest` qui partagent une image sont rouges localement (7/10 verts). Android/CI Linux ne sont pas touchés ; la CI tranche.
2. MAX_PATH 260 : `TimelineHealthBandTest.boundedDailyRead…` (nom de méthode long + base SQLite native) ne peut pas créer sa base sous le temp Robolectric Windows. Artefact local ; CI Linux verte.

## Qualification

Campagnes GitHub Actions sur la branche : les runs [41073613986](https://github.com/paulhug/programme-sport/actions/runs/41073613986) et [41074194073](https://github.com/paulhug/programme-sport/actions/runs/41074194073) (SHA 4dc973e8) se sont exécutés normalement et échouent sur `RouteOrderedServiceTest` — la régression connectors reçue de la base, depuis corrigée par `bbd10b88` ; aucun autre échec produit n'y est apparu avant l'arrêt du build. Les campagnes suivantes sur le SHA final n'ont pas pu conclure pour panne d'infrastructure Actions : [41114822013](https://github.com/paulhug/programme-sport/actions/runs/41114822013) annulé runner après une heure, puis 41124139698, 41125417654, 41127008379 et 41128193070 morts en deux secondes, zéro étape démarrée, aucun journal produit — cinq fois le même profil, indépendant du code. Le gate complet du SHA 7f72d20a/4ab0a934 reste donc **à exécuter** ; aucun vert n'est déduit d'avance et cette limite est la première action de la reprise.

Localement exécutés et verts : `experience-2027` complet (dont les 8+8+1 nouveaux tests Chapitres et le banc), `connectors` complet 198/198 (après les deux correctifs), `app-ui:TimelineHealthBandTest` 5/6 (l'échec étant l'artefact MAX_PATH ci-dessus ; les deux tests nouveaux passent), `ChaptersJourneyTest` 7/10 locaux (trois échecs = artefact FileProvider Windows documenté).

Aucun secret exposé, aucune donnée fabriquée, aucun seuil temporel en CI (les bancs impriment, n'assertent pas), aucune APK, Release, fusion, clé, permission ou schéma modifiés. Les branches Codex/Claude/MiniMax/GrokBot/Samsung sont préservées ; la proposition cloud source reste citée à son SHA.
